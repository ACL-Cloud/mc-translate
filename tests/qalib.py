import subprocess,time,socket,json,os,struct,signal,shutil,threading,re,sys
R=os.environ.get('MC_QA_HOME', '/opt/mc-qa'); SEED='424242'
def dune(sig): subprocess.run(['pkill','-'+sig,'-f','DuneSandboxServer'])
def vi(n):
    o=b''
    while True:
        b=n&127; n>>=7
        if n: o+=bytes([b|128])
        else: return o+bytes([b])
def rvi(s):
    n=i=0
    while True:
        c=s.recv(1)
        if not c: raise EOFError
        n|=(c[0]&127)<<(7*i); i+=1
        if c[0]<128: return n
def ping(port=25565,proto=777,t=1.0):
    s=socket.create_connection(('127.0.0.1',port),t); s.settimeout(t)
    h=b'127.0.0.1'; p=b'\0'+vi(proto)+vi(len(h))+h+struct.pack('>H',port)+b'\1'
    s.sendall(vi(len(p))+p+b'\1\0'); rvi(s); rvi(s); n=rvi(s); d=b''
    while len(d)<n:
        c=s.recv(n-len(d))
        if not c: raise EOFError
        d+=c
    s.close(); return json.loads(d)
import atexit
_L=[]
@atexit.register
def _clean():
    for s in _L:
        if s.p.poll() is None:
            for p in s.pids():
                try: os.kill(p,9)
                except Exception: pass
class Srv:
    def __init__(s,name,cwd,cmd,cpus='0-3',mem='3G',quota=None,env=None,log='run.log',port=25565):
        s.name,s.cwd,s.port=name,cwd,port; s.unit='mcqa-'+re.sub(r'\W','-',name)+'-%d-%d'%(os.getpid(),time.time()%1e6)
        s.cg='/sys/fs/cgroup/system.slice/%s.scope'%s.unit
        s.logp=os.path.join(cwd,log); s.log=open(s.logp,'wb')
        a=['systemd-run','--scope','-q','--slice=system.slice','--unit='+s.unit,'-p','AllowedCPUs='+cpus,'-p','MemoryMax='+mem,'-p','MemorySwapMax=0']
        if quota: a+=['-p','CPUQuota='+quota]
        e=dict(os.environ); e.update(env or {})
        s.t0=time.time(); s.p=subprocess.Popen(a+cmd,cwd=cwd,stdin=subprocess.PIPE,stdout=s.log,stderr=subprocess.STDOUT,env=e)
    def wait(s,tmo=240):
        _L.append(s)
        while time.time()-s.t0<tmo:
            if s.p.poll() is not None: return None
            try: r=ping(s.port); s.tping=time.time()-s.t0; s.status={k:v for k,v in r.items() if k!='favicon'}; return s.tping
            except Exception: time.sleep(0.02)
        return None
    def cmd(s,c):
        try: s.p.stdin.write((c+'\n').encode()); s.p.stdin.flush()
        except Exception as x: print('stdin',x)
    def ask(s,c,w=1.5):
        n=os.path.getsize(s.logp); s.cmd(c); time.sleep(w)
        f=open(s.logp,'rb'); f.seek(n); return re.sub(r'\x1b\[[0-9;?]*[a-zA-Z]','',f.read().decode('utf8','replace'))
    def pids(s):
        try: return [int(x) for x in open(s.cg+'/cgroup.procs')]
        except Exception: return []
    def rss(s):
        t=0
        for p in s.pids():
            try: t+=int(re.search(r'^Rss:\s+(\d+)',open('/proc/%d/smaps_rollup'%p).read(),re.M)[1])
            except Exception: pass
        return t//1024
    def anon(s):
        try: return int(re.search(r'^anon (\d+)',open(s.cg+'/memory.stat').read(),re.M)[1])>>20
        except Exception: return -1
    def cpu(s):
        try: return int(re.search(r'usage_usec (\d+)',open(s.cg+'/cpu.stat').read())[1])/1e6
        except Exception: return 0
    def oom(s):
        try: return open(s.cg+'/memory.events').read().split()
        except Exception: return []
    def stop(s,how='stop',tmo=120):
        t=time.time()
        if how=='stop': s.cmd('stop')
        else:
            for p in s.pids():
                try: os.kill(p,getattr(signal,how))
                except Exception: pass
        try: rc=s.p.wait(tmo)
        except subprocess.TimeoutExpired:
            rc='HUNG'; [os.kill(p,9) for p in s.pids()]; s.p.wait()
        s.log.close(); return round(time.time()-t,2),rc
    def text(s): return re.sub(r'\x1b\[[0-9;?]*[a-zA-Z]','',open(s.logp,'rb').read().decode('utf8','replace'))
def drop(): subprocess.run('sync; echo 3 > /proc/sys/vm/drop_caches',shell=True)
def du(d): return int(subprocess.run(['du','-sm',d],capture_output=True,text=True).stdout.split()[0]) if os.path.exists(d) else 0
def bots(v,n,mode='load',cpus='4-11',env=None,**kw):
    e=dict(os.environ,BOTS=str(n),MODE=mode,RUST_LOG='error',**(env or {}))
    return subprocess.Popen(['taskset','-c',cpus,'%s/bin/mcqa-%s'%(R,v)],env=e,**kw)
PROPS=dict(seed=SEED,vd=8,sd=6)
def props(d,extra=''):
    open(d+'/server.properties','w').write(f"""level-seed={SEED}
online-mode=false
enforce-secure-profile=false
view-distance=8
simulation-distance=6
max-players=40
server-port=25565
spawn-protection=0
difficulty=normal
level-name=world
pause-when-empty-seconds=0
allow-flight=true
gamemode=survival
max-tick-time=-1
white-list=false
enforce-whitelist=false
{extra}""")
    open(d+'/eula.txt','w').write('eula=true\n')
