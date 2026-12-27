#!/usr/bin/env python3
"""oldclient.py PORT 47|340 NAME: a small Minecraft 1.8 or 1.12.2 client written from the public protocol description, to see what older players get. Commands on standard input: say TEXT, pos, chunks, inv."""
import json, os, socket, struct, sys, threading, time, zlib
port, proto, name = int(sys.argv[1]), int(sys.argv[2]), sys.argv[3]
# Packet numbers: from the server, then to the server.
IN = {47: dict(alive=0x00, join=0x01, chat=0x02, pos=0x08, chunk=0x21, bulk=0x26, player=0x0c, block=0x23, slot=0x2f, items=0x30, bye=0x40, title=0x45),
      340: dict(alive=0x1f, join=0x23, chat=0x0f, pos=0x2f, chunk=0x20, player=0x05, block=0x0b, slot=0x16, items=0x14, bye=0x1a, title=0x48)}[proto]
OUT = {47: dict(alive=0x00, chat=0x01, look=0x06), 340: dict(alive=0x0b, chat=0x02, look=0x0e, ok=0x00)}[proto]
KIND = {v: k for k, v in IN.items()}
def var(n):
    n &= 0xffffffff; o = b''
    while n > 127: o += bytes([n & 127 | 128]); n >>= 7
    return o + bytes([n])
def text(s): s = s.encode(); return var(len(s)) + s
class In:
    def __init__(s, b): s.b, s.i = b, 0
    def take(s, n): s.i += n; return s.b[s.i - n:s.i]
    def var(s):
        r = k = 0
        while True:
            c = s.take(1)[0]; r |= (c & 127) << k; k += 7
            if c < 128: return r
    def fmt(s, f): return struct.unpack('>' + f, s.take(struct.calcsize('>' + f)))
    def text(s): return s.take(s.var()).decode('utf8', 'replace')
c = socket.create_connection(('127.0.0.1', port)); f = c.makefile('rb'); limit = -1; lock = threading.Lock()
def send(i, b=b''):
    b = var(i) + b
    if limit >= 0: b = var(len(b)) + zlib.compress(b) if len(b) >= limit else b'\0' + b
    with lock: c.sendall(var(len(b)) + b)
def read():
    n = k = 0
    while True:
        x = f.read(1)
        if not x: raise EOFError
        n |= (x[0] & 127) << k; k += 7
        if x[0] < 128: break
    b = f.read(n)
    if limit < 0: return In(b)
    r = In(b); size = r.var()
    return In(zlib.decompress(b[r.i:]) if size else b[r.i:])
def plain(j):
    if isinstance(j, str): return j
    if isinstance(j, list): return ''.join(map(plain, j))
    return j.get('text', '') + (j['translate'] + str([plain(x) for x in j.get('with', [])]) if 'translate' in j else '') + ''.join(map(plain, j.get('extra', [])))
def say(*a): print(*a, flush=True)
send(0, var(proto) + text('localhost') + struct.pack('>H', port) + var(2)); send(0, text(name))
while True:
    p = read(); i = p.var()
    if i == 0: say('DISCONNECT', plain(json.loads(p.text()))); sys.exit()
    if i == 3: limit = p.var()
    if i == 2: break
at, chunks, slots = [None], set(), {}
def commands():
    for l in sys.stdin:
        w, _, r = l.strip().partition(' ')
        if w == 'say': send(OUT['chat'], text(r))
        if w == 'pos': say('POS', at[0])
        if w == 'chunks': say('CHUNKS', 'enough' if len(chunks) > 40 else len(chunks))
        if w == 'inv': say('INV', sorted(slots.items()))
threading.Thread(target=commands, daemon=True).start()
def slot(p):
    i, = p.fmt('h')
    if i < 0: return None
    n, d = p.fmt('bh'); return i, n, d
while True:
    try: p = read()
    except (EOFError, OSError): say('DISCONNECT closed'); break
    k = KIND.get(p.var())
    try:
        if k == 'alive': send(OUT['alive'], p.b[p.i:])
        elif k == 'join': say('JOIN', *p.fmt('iB'))
        elif k == 'chat':
            t = plain(json.loads(p.text())); bar = p.take(1) == b'\2'
            say('BAR' if bar else 'CHAT', t.replace('\n', '\\n'))
        elif k == 'pos':
            x, y, z, a, b, fl = p.fmt('dddffB')
            if at[0] is None: say('SPAWN')
            at[0] = [round(v, 1) for v in (x, y, z)]
            if proto == 340: send(OUT['ok'], var(p.var()))
            send(OUT['look'], struct.pack('>dddff?', x, y, z, a, b, True))
        elif k == 'chunk': chunks.add(p.fmt('ii'))
        elif k == 'bulk':
            p.fmt('?')
            for _ in range(p.var()): chunks.add(p.fmt('ii')); p.fmt('H')
        elif k == 'player': say('PLAYER seen')
        elif k == 'slot':
            w, n = p.fmt('bh'); s = slot(p)
            if w == 0: slots.pop(n, None); s and slots.update({n: s})
        elif k == 'bye': say('DISCONNECT', plain(json.loads(p.text()))); break
    except Exception as x: say('BAD', k, repr(x))
