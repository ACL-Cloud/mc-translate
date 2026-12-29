#!/usr/bin/env python3
"""top.py paper|dev|native [-j N] [KEY...]: runs the case of each plugin of the frozen list (cases/KEY.json, or a start-up check).
native: the program of its group (group.sh). Results in runs/top/KIND/KEY. dev: the plugin side runs on a JVM of the test machine, to find problems quickly; never counted as a success."""
import fcntl, json, os, signal, subprocess, sys, threading, queue
T = os.environ.get('MC_TRANSLATE_HOME', '/opt/mc-translate'); here = os.path.dirname(os.path.abspath(__file__)) + '/top100'
a = sys.argv[1:]; kind = a.pop(0); n = int(a[a.index('-j') + 1]) if '-j' in a else 1
if '-j' in a: del a[a.index('-j'):a.index('-j') + 2]
all_ = {e['key']: e for e in json.load(open(here + '/list.json'))}; deps = json.load(open(here + '/deps.json')); older = json.load(open(here + '/older.json'))
keys = a or [k for k in all_ if os.path.exists(f'{T}/top/jars/{k}.jar')]
q = queue.Queue(); [q.put(k) for k in keys]
def smoke(k):
    import zipfile, re
    z = zipfile.ZipFile(f'{T}/top/jars/{k}.jar'); y = z.read(all_[k]['yml'][0]).decode('utf8', 'replace')
    name = re.search(r'^name:\s*[\'"]?([^\'"\r\n#]+)', y, re.M)[1].strip()
    return [['alice', 'join', 4], ['console', 'op alice0', 1], ['alice', 'say /version ' + name, 1], ['alice', 'say /plugins', 1]]
def work(i):
    while True:
        try: k = q.get_nowait()
        except queue.Empty: return
        # KEY@NAME: another script, tests/check-NAME.json, to look at one thing.
        k, _, other = k.partition('@'); out = f'{T}/runs/top/{kind}/{k}' + ('@' + other if other else ''); os.makedirs(os.path.dirname(out), exist_ok=True)
        # Another run of the same case writes in the same place.
        lock = open(out + '.lock', 'w'); fcntl.flock(lock, fcntl.LOCK_EX)
        c = f'{here}/cases/{k}.json'
        if other: c = f'{here}/../check-{other}.json'
        if not os.path.exists(c): c = f'{T}/work/smoke-{k}.json'; json.dump(smoke(k), open(c, 'w'))
        env = dict(os.environ, STEPS=c, SLIM='1', SYNC='1', PORT=str({'paper': 25640, 'dev': 25660, 'native': 25680}[kind] + int(os.environ.get('SLOT', '0')) + i), SEED_DIR=f'{here}/seed/{k}', PUMPKIN=os.environ.get('PUMPKIN', T + '/bin/pumpkin'))
        if k in older: env['PAPER'] = older[k]
        if kind == 'dev': env.update(BRIDGE=T + '/bin/dev/plugin_bridge.so', PLUGIN_BRIDGE_DEV=T + '/repo/tests/devprog.sh')
        if kind == 'native': 
            # The server side part of the same day as the program: they speak to each other.
            own = os.path.dirname(os.path.realpath(f'{T}/work/programs/{k}')) + '/bridge/plugin_bridge.so'
            env.update(BRIDGE=own if os.path.exists(own) else T + '/bin/dev/plugin_bridge.so', PLUGIN_BRIDGE_PROGRAM=f'{T}/work/programs/{k}')
        jars = [f'{T}/top/jars/{x}.jar' for x in deps.get(k, []) + [k]]
        with open(out + '.txt', 'w') as o:
            # A case that never ends leaves a server on its port: the whole group is ended.
            p = subprocess.Popen(['python3', T + '/repo/tests/scenario.py', 'paper' if kind == 'paper' else 'native', out, *jars], stdout=o, stderr=o, env=env, start_new_session=True)
            try: r = p.wait(int(os.environ.get('LIMIT', '3600')))
            except subprocess.TimeoutExpired: r = 124
            try: os.killpg(p.pid, signal.SIGKILL)
            except ProcessLookupError: pass
        print(k, r, flush=True)
ts = [threading.Thread(target=work, args=(i,)) for i in range(n)]; [t.start() for t in ts]; [t.join() for t in ts]
