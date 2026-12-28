//! Framed link with the translated program (see `Rpc.java`): length, kind, id, parent, operation, tagged values.
use std::{
    collections::HashMap,
    io::{Read, Write},
    os::unix::net::UnixStream,
    sync::{
        Arc, Mutex,
        atomic::{AtomicBool, AtomicU32, Ordering},
        mpsc::{Receiver, RecvTimeoutError, Sender, channel},
    },
    time::{Duration, Instant},
};

const CALL: u8 = 1;
const CAST: u8 = 2;
const RESULT: u8 = 3;
const ERROR: u8 = 4;
/// Largest frame accepted from the plugin program.
const MAX_FRAME: usize = 8 << 20;

#[derive(Clone, Debug, PartialEq)]
pub enum V {
    Null,
    Bool(bool),
    Int(i64),
    Num(f64),
    Str(String),
    List(Vec<V>),
    Bytes(Vec<u8>),
}

impl V {
    pub fn str(&self) -> &str { if let V::Str(s) = self { s } else { "" } }
    pub fn int(&self) -> i64 {
        match self {
            V::Int(i) => *i,
            V::Num(f) => *f as i64,
            _ => 0,
        }
    }
    pub fn num(&self) -> f64 {
        match self {
            V::Int(i) => *i as f64,
            V::Num(f) => *f,
            _ => 0.0,
        }
    }
    pub fn bool(&self) -> bool { matches!(self, V::Bool(true)) }
    pub fn bytes(&self) -> &[u8] { if let V::Bytes(b) = self { b } else { &[] } }
    pub fn list(&self) -> &[V] { if let V::List(l) = self { l } else { &[] } }
    pub fn is_null(&self) -> bool { matches!(self, V::Null) }
    pub fn at(&self, i: usize) -> &V { self.list().get(i).unwrap_or(&V::Null) }
}
impl From<&str> for V { fn from(s: &str) -> Self { V::Str(s.into()) } }
impl From<String> for V { fn from(s: String) -> Self { V::Str(s) } }
impl From<bool> for V { fn from(b: bool) -> Self { V::Bool(b) } }
impl From<f64> for V { fn from(b: f64) -> Self { V::Num(b) } }
impl From<f32> for V { fn from(b: f32) -> Self { V::Num(b.into()) } }
impl From<i32> for V { fn from(b: i32) -> Self { V::Int(b.into()) } }
impl From<u32> for V { fn from(b: u32) -> Self { V::Int(b.into()) } }
impl From<i64> for V { fn from(b: i64) -> Self { V::Int(b) } }
impl From<Vec<V>> for V { fn from(b: Vec<V>) -> Self { V::List(b) } }
impl<T: Into<V>> From<Option<T>> for V { fn from(b: Option<T>) -> Self { b.map_or(V::Null, Into::into) } }
#[macro_export]
macro_rules! vals { ($($x:expr),* $(,)?) => { vec![$($crate::link::V::from($x)),*] } }

pub struct Frame {
    kind: u8,
    id: u32,
    parent: u32,
    pub op: String,
    pub args: Vec<V>,
}

/// Executes an operation asked by a plugin.
pub type Exec = fn(&str, &[V]) -> Result<V, String>;

thread_local! {
    /// Operation asked by a plugin this thread is executing: the events it raises are part of it.
    static SERVING: std::cell::Cell<u32> = const { std::cell::Cell::new(0) };
}

pub struct Link {
    write: Mutex<UnixStream>,
    ids: AtomicU32,
    /// Requests the server is waiting on. Operations the plugin does while answering run on the waiting thread:
    /// it may already hold locks of the world or the player.
    waiting: Mutex<HashMap<u32, Sender<Frame>>>,
    /// Requests about packets of a connection, by their number: what plugins send to it is ordered around their answers.
    asks: Mutex<HashMap<u32, i64>>,
    pub alive: AtomicBool,
    exec: Exec,
}

struct Buf<'a>(&'a [u8]);
impl Buf<'_> {
    fn take(&mut self, n: usize) -> Result<&[u8], String> {
        if n > self.0.len() { return Err("truncated frame".into()); }
        let (a, b) = self.0.split_at(n);
        self.0 = b;
        Ok(a)
    }
    fn u8(&mut self) -> Result<u8, String> { Ok(self.take(1)?[0]) }
    fn u32(&mut self) -> Result<u32, String> { Ok(u32::from_be_bytes(self.take(4)?.try_into().unwrap())) }
    fn str(&mut self) -> Result<String, String> {
        let n = self.u32()? as usize;
        Ok(String::from_utf8_lossy(self.take(n)?).into_owned())
    }
    fn value(&mut self, depth: u8) -> Result<V, String> {
        if depth > 32 { return Err("value too deep".into()); }
        Ok(match self.u8()? {
            0 => V::Null,
            1 => V::Bool(self.u8()? != 0),
            2 => V::Int(i64::from_be_bytes(self.take(8)?.try_into().unwrap())),
            3 => V::Num(f64::from_be_bytes(self.take(8)?.try_into().unwrap())),
            4 => V::Str(self.str()?),
            5 => {
                let n = self.u32()? as usize;
                if n > self.0.len() { return Err("bad list".into()); }
                V::List((0..n).map(|_| self.value(depth + 1)).collect::<Result<_, _>>()?)
            }
            6 => { let n = self.u32()? as usize; V::Bytes(self.take(n)?.to_vec()) }
            t => return Err(format!("bad tag {t}")),
        })
    }
}

fn put(o: &mut Vec<u8>, v: &V) {
    match v {
        V::Null => o.push(0),
        V::Bool(b) => o.extend([1, u8::from(*b)]),
        V::Int(i) => { o.push(2); o.extend(i.to_be_bytes()); }
        V::Num(f) => { o.push(3); o.extend(f.to_be_bytes()); }
        V::Str(s) => { o.push(4); put_str(o, s); }
        V::Bytes(b) => { o.push(6); o.extend((b.len() as u32).to_be_bytes()); o.extend(b); }
        V::List(l) => {
            o.push(5);
            o.extend((l.len() as u32).to_be_bytes());
            for x in l { put(o, x); }
        }
    }
}
fn put_str(o: &mut Vec<u8>, s: &str) {
    o.extend((s.len() as u32).to_be_bytes());
    o.extend(s.as_bytes());
}

impl Link {
    pub fn start(stream: UnixStream, exec: Exec, on_end: fn()) -> std::io::Result<Arc<Self>> {
        let mut read = std::io::BufReader::with_capacity(1 << 16, stream.try_clone()?);
        stream.set_write_timeout(Some(Duration::from_secs(5)))?;
        let link = Arc::new(Self {
            write: Mutex::new(stream), ids: AtomicU32::new(1), waiting: Mutex::default(), asks: Mutex::default(), alive: AtomicBool::new(true), exec,
        });
        // One ordered worker for the plugins when the server is not waiting on them, another for the chunks their other
        // threads wait for: making one takes long and must not hold the rest.
        let (chunk_tx, chunk_rx) = channel::<Frame>();
        let worker = link.clone();
        std::thread::Builder::new().name("plugins-chunks".into()).spawn(move || for f in chunk_rx { worker.serve(f) })?;
        let (main_tx, main_rx) = channel::<Frame>();
        let worker = link.clone();
        std::thread::Builder::new().name("plugins-main".into()).spawn(move || for f in main_rx { worker.serve(f) })?;
        let l = link.clone();
        std::thread::Builder::new().name("plugins-link".into()).spawn(move || {
            let mut head = [0u8; 4];
            let mut body = Vec::new();
            while read.read_exact(&mut head).is_ok() {
                let n = u32::from_be_bytes(head) as usize;
                if n > MAX_FRAME { break; }
                body.resize(n, 0);
                if read.read_exact(&mut body).is_err() { break; }
                let Ok(f) = Self::parse(&body) else { break };
                // Packets keep the order of the plugins: no other thread takes them.
                if f.kind == CAST && crate::packets::send(&f.op, &f.args) { continue; }
                if f.kind == RESULT || f.kind == ERROR { if let Some(c) = l.asks.lock().unwrap().remove(&f.id) { crate::packets::answered(c); } }
                l.route(f, &main_tx, &chunk_tx);
            }
            l.alive.store(false, Ordering::Release);
            l.waiting.lock().unwrap().clear();
            on_end();
        })?;
        Ok(link)
    }

    fn parse(b: &[u8]) -> Result<Frame, String> {
        let mut b = Buf(b);
        let (kind, id, parent, op, n) = (b.u8()?, b.u32()?, b.u32()?, b.str()?, b.u32()? as usize);
        if n > b.0.len() { return Err("bad frame".into()); }
        let args = (0..n).map(|_| b.value(0)).collect::<Result<_, _>>()?;
        Ok(Frame { kind, id, parent, op, args })
    }

    fn route(self: &Arc<Self>, f: Frame, main: &Sender<Frame>, chunks: &Sender<Frame>) {
        let key = if f.kind == RESULT || f.kind == ERROR { f.id } else { f.parent };
        // Sent under the lock: a request that ends removes itself first, then reads what is left.
        let f = {
            let waiting = self.waiting.lock().unwrap();
            match waiting.get(&key) {
                Some(tx) => match tx.send(f) { Ok(()) => return, Err(e) => e.0 },
                None => f,
            }
        };
        if f.kind == CALL || f.kind == CAST { let _ = if f.op == "w.make" { chunks } else { main }.send(f); }
    }

    fn serve(&self, f: Frame) {
        let t = Instant::now();
        let before = SERVING.replace(f.id);
        let r = std::panic::catch_unwind(|| (self.exec)(&f.op, &f.args));
        SERVING.set(before);
        let r = r.unwrap_or_else(|_| Err("operation failed in the server".into()));
        if t.elapsed() > Duration::from_secs(1) { crate::warn(&format!("The server took {} ms for '{}' asked by a plugin {}", t.elapsed().as_millis(), f.op, f.args.get(1).map_or("", V::str))); }
        if f.kind == CALL {
            match r {
                Ok(v) => self.send(RESULT, f.id, "", &[v]),
                Err(e) => self.send(ERROR, f.id, &e, &[]),
            }
        }
    }

    fn send(&self, kind: u8, id: u32, op: &str, args: &[V]) {
        let mut o = Vec::with_capacity(128);
        o.extend([0; 4]);
        o.push(kind);
        o.extend(id.to_be_bytes());
        o.extend(if kind == CALL { SERVING.get() } else { 0 }.to_be_bytes());
        put_str(&mut o, op);
        o.extend((args.len() as u32).to_be_bytes());
        for a in args { put(&mut o, a); }
        let n = (o.len() - 4) as u32;
        o[..4].copy_from_slice(&n.to_be_bytes());
        if self.write.lock().unwrap().write_all(&o).is_err() { self.alive.store(false, Ordering::Release); }
    }

    /// Asks the plugins and waits at most `limit`, running the operations they need meanwhile.
    pub fn call(&self, op: &str, args: &[V], limit: Duration) -> Option<V> { self.call_about(op, args, limit, None) }

    /// `connection`: the one whose packets plugins look at.
    pub fn call_about(&self, op: &str, args: &[V], limit: Duration, connection: Option<i64>) -> Option<V> {
        if !self.alive.load(Ordering::Acquire) { return None; }
        let id = self.ids.fetch_add(1, Ordering::Relaxed);
        let (tx, rx): (_, Receiver<Frame>) = channel();
        self.waiting.lock().unwrap().insert(id, tx);
        if let Some(c) = connection { self.asks.lock().unwrap().insert(id, c); }
        self.send(CALL, id, op, args);
        let end = Instant::now() + limit;
        let out = loop {
            match rx.recv_timeout(end.saturating_duration_since(Instant::now())) {
                Ok(f) if f.kind == RESULT && f.id == id => break f.args.into_iter().next(),
                Ok(f) if f.kind == ERROR && f.id == id => break None,
                Ok(f) => self.serve(f),
                Err(RecvTimeoutError::Timeout) => {
                    crate::warn(&format!("Plugins did not answer '{op}' within {} ms", limit.as_millis()));
                    if op != "generate" && !op.starts_with("pkt.") { crate::stalled(); }
                    break None;
                }
                Err(RecvTimeoutError::Disconnected) => break None,
            }
        };
        self.waiting.lock().unwrap().remove(&id);
        if connection.is_some() { self.asks.lock().unwrap().remove(&id); }
        // An operation can arrive between the last read and the removal.
        while let Ok(f) = rx.try_recv() { if f.kind == CALL || f.kind == CAST { self.serve(f); } }
        out
    }
}
