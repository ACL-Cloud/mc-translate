#!/usr/bin/env python3
"""worker.py: runs the lines "KIND KEY" of work/queue, as many at a time as work/workers says (1) and never the same one twice at once, until work/queue is removed.
Add work with: echo "dev KEY" >> /opt/mc-translate/work/queue. One line is printed for each run."""
import fcntl, os, subprocess, threading, time
T = os.environ.get('MC_TRANSLATE_HOME', '/opt/mc-translate'); Q = T + '/work/queue'; busy, lock = set(), threading.Lock()

def take():
    with open(Q, 'r+') as f:
        fcntl.flock(f, fcntl.LOCK_EX); lines = [l for l in f.read().split('\n') if l.strip()]
        x = next((l for l in lines if l not in busy), None)
        if x: lines = [l for l in lines if l != x]; f.seek(0); f.truncate(); f.write('\n'.join(lines + ['']))
        return x

def room():
    try: return int(open(T + '/work/workers').read())
    except (OSError, ValueError): return 1

def work(i):
    while os.path.exists(Q):
        if i >= room(): time.sleep(3); continue
        with lock:
            x = take()
            if x: busy.add(x)
        if not x: time.sleep(3); continue
        kind, key = x.split()
        r = subprocess.run(['flock', '-o', T + '/work/heavy.lock', 'nice', '-n', '19', 'python3', T + '/repo/tests/top.py', kind, '-j', '1', key], env=dict(os.environ, SLOT=str(100 + i)), capture_output=True, text=True)
        print(time.strftime('%H:%M'), kind, r.stdout.strip(), r.stderr.strip()[-300:], flush=True)
        with lock: busy.discard(x)

open(Q, 'a').close()
ts = [threading.Thread(target=work, args=(i,)) for i in range(8)]; [t.start() for t in ts]; [t.join() for t in ts]
