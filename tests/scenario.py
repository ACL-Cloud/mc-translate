#!/usr/bin/env python3
"""scenario.py paper|native OUT_DIR PLUGIN.jar... : same players, same actions, on the reference server or on the Rust server.
Writes chat.json (what each player saw after each action), console.txt, files/ (plugin folders) and facts.json."""
import json, os, re, shutil, subprocess, sys, threading, time
sys.dont_write_bytecode = True
sys.path.insert(0, os.environ.get('MC_QA_HOME', '/opt/mc-qa'))
import qalib
T = os.environ.get('MC_TRANSLATE_HOME', '/opt/mc-translate'); PORT = int(os.environ.get('PORT', '25611'))
kind, out, jars = sys.argv[1], sys.argv[2], sys.argv[3:]
steps = json.load(open(os.environ.get('STEPS', T + '/repo/tests/steps.json')))
d = out + '/server'; shutil.rmtree(out, ignore_errors=True); os.makedirs(d + '/plugins')
qalib.props(d); p = open(d + '/server.properties').read().replace('25565', str(PORT)).replace('view-distance=8', 'view-distance=4').replace('gamemode=survival', 'gamemode=creative' if os.environ.get('CREATIVE') else 'gamemode=survival')
open(d + '/server.properties', 'w').write(p)
for j in jars: shutil.copy(j, d + '/plugins/' + (os.path.basename(os.path.dirname(j)) + '.jar' if j.endswith('/plugin.jar') else os.path.basename(j)))
if os.path.isdir(os.environ.get('SEED_DIR', '')): shutil.copytree(os.environ['SEED_DIR'], d, dirs_exist_ok=True)
env = {}
if kind == 'paper':
    os.makedirs(d + '/plugins/bStats', exist_ok=True); open(d + '/plugins/bStats/config.yml', 'w').write('enabled: false\n')
    # Plugins without a release for the current version are compared on the version they were made for, joined through ViaVersion.
    version = os.environ.get('PAPER', '26.4'); old = '' if version == '26.4' else '-' + version
    if old and not any('viaversion' in j for j in jars): shutil.copy(T + '/top/jars/viaversion.jar', d + '/plugins/')
    cache = T + '/work/paper-cache' + old
    if os.path.isdir(cache): 
        for n in ('cache', 'libraries', 'versions'): 
            if os.path.isdir(f'{cache}/{n}'): shutil.copytree(f'{cache}/{n}', f'{d}/{n}', copy_function=os.link)
    # Ground already made, by an earlier run without plugins (KEEP_WORLD=1).
    if os.path.isdir(T + '/work/paper-world' + old): shutil.copytree(T + '/work/paper-world' + old, d + '/world')
    paper = [f'{x}/{f}' for x in (os.environ.get('MC_QA_HOME', '/opt/mc-qa') + '/dl', T + '/dl') for f in os.listdir(x) if f.startswith(f'paper-{version}') and f.endswith('.jar')][0]
    jdk = os.environ.get('PAPER_JDK') or [os.path.join(os.environ.get('MC_QA_HOME', '/opt/mc-qa'), 'jdk', x) for x in sorted(os.listdir(os.environ.get('MC_QA_HOME', '/opt/mc-qa') + '/jdk'))][0 if version.startswith('1.') else -1]
    # Versions of 2024 refuse a Java they do not know.
    cmd = [jdk + '/bin/java', '-DPaper.IgnoreJavaVersion=true', '-Xms1G', '-Xmx1G', '-jar', paper, 'nogui']
else:
    shutil.copy(os.environ.get('BRIDGE', T + '/bin/plugin_bridge.so'), d + '/plugins/plugin_bridge.so')
    env = {'PLUGIN_TRANSLATOR': os.environ.get('PLUGIN_TRANSLATOR', f'unix:{T}/run/translate.sock'), 'PLUGIN_BRIDGE_STATS': '1'}
    if not jars: os.remove(d + '/plugins/plugin_bridge.so')
    if os.path.isdir(T + '/work/native-cache'): shutil.copytree(T + '/work/native-cache', d + '/plugins/.translated')
    cmd = [os.environ.get('PUMPKIN', os.environ.get('MC_QA_HOME', '/opt/mc-qa') + '/dl/pumpkin-X64-Linux')]
    open(d + '/pumpkin.toml', 'w').write(f'''seed = "{qalib.SEED}"
spawn_protection = 0
allow_flight = true
use_favicon = false
# The files of the original server: plugins that draw maps read them.
[world.chunk]
type = "anvil"
[networking.java]
motd = "A Minecraft Server"
address = "0.0.0.0:{PORT}"
online_mode = false
encryption = false
max_players = 40
view_distance = 4
simulation_distance = 4
[networking.bedrock]
enabled = false
[telemetry]
enabled = false
[update_checker]
enabled = false
[commands.essentials]
enabled = false
[plugins]
ask_permission_confirmation = false
''')
# A plugin that speaks to Discord speaks to ours: tests/discord.py, which it reaches as its web proxy.
if any('discordsrv' in j for j in jars):
    k = T + '/work/discord'; tool = T + '/tools/graal/bin/keytool'
    if not os.path.exists(k + '/trust.p12'):
        os.makedirs(k, exist_ok=True)
        subprocess.run(['openssl', 'req', '-x509', '-newkey', 'rsa:2048', '-nodes', '-days', '3650', '-subj', '/CN=discord.com', '-addext', 'subjectAltName=DNS:discord.com,DNS:*.discord.com,DNS:gateway.discord.gg,DNS:*.discord.gg,DNS:*.discordapp.com', '-keyout', k + '/key.pem', '-out', k + '/cert.pem'], check=True, stderr=subprocess.DEVNULL)
        shutil.copy(T + '/tools/graal/lib/security/cacerts', k + '/trust.p12')
        subprocess.run([tool, '-importcert', '-noprompt', '-alias', 'discord', '-file', k + '/cert.pem', '-keystore', k + '/trust.p12', '-storepass', 'changeit'], check=True)
    shutil.copy(k + '/trust.p12', d + '/trust.p12'); f = d + '/plugins/DiscordSRV/config.yml'
    x = open(f).read(); open(f, 'w').write(x.replace('ProxyPort: 1234', f'ProxyPort: {PORT + 300}'))
    trust = '-Djavax.net.ssl.trustStore=trust.p12 -Djavax.net.ssl.trustStorePassword=changeit'
    env = dict(env, JAVA_TOOL_OPTIONS=trust) if kind == 'paper' else dict(env, PLUGIN_BRIDGE_ARGS=trust)
    guild = subprocess.Popen(['python3', '-I', os.path.dirname(os.path.abspath(__file__)) + '/discord.py', str(PORT + 300), k + '/cert.pem', k + '/key.pem', out + '/discord.txt'], stdin=subprocess.PIPE, text=True)
heard = 0
def discord(words):
    """Carol speaks on Discord, {code} being the number Alice was last given; then all that Discord has been told since the last time."""
    global heard
    if words:
        code = [m for l in bots['alice'].lines if l.startswith('CHAT') and ' code ' in l for m in re.findall(r'(?<!\d)\d{4}(?!\d)', re.sub(r'\^?\x1b?\[[\d;]*m', '', l))]
        guild.stdin.write(words.replace('{code}', code[-1] if code else '0000') + '\n'); guild.stdin.flush(); time.sleep(6)
    x = open(out + '/discord.txt').read().splitlines(); new = x[heard:]; heard = len(x)
    return ['DISCORD ' + l for l in new]
s = qalib.Srv('mct-' + kind, d, cmd, cpus='4-11', mem='3G', env=env, port=PORT)
facts = {'kind': kind}
start = s.wait(900)
facts['start_s'] = start
if start is None: print(s.text()[-6000:]); sys.exit('server did not start')
time.sleep(3)
if 'guild' in globals():
    t = time.time()
    while time.time() - t < 240 and 'CONNECTED' not in open(out + '/discord.txt').read(): time.sleep(1)

class Bot:
    def __init__(b, name):
        b.name = name; b.lines = []
        # The client adds a number to the name.
        # old47, old340: a client of an older version, by protocol number.
        old = ['python3', os.path.dirname(os.path.abspath(__file__)) + '/oldclient.py', str(PORT), name[3:], name] if re.fullmatch(r'old\d+', name) else [f"{T}/tools-js/node-v22.12.0-linux-x64/bin/node", os.path.dirname(os.path.abspath(__file__)) + '/bedrock/bot.js', re.search(r'^  port: (\d+)', open(out + '/server/plugins/Geyser-Spigot/config.yml').read(), re.M)[1], name] if name == 'bedrock' else [T + '/bin/robot']
        b.p = subprocess.Popen(['taskset', '-c', '4-11', *old], stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL, text=True,
                               env=dict(os.environ, BOTS='1', MODE='ctl', NAME=name, SERVER=f'127.0.0.1:{PORT}', RUST_LOG='error', NODE_PATH=T + '/tools-js/node_modules'))
        threading.Thread(target=lambda: [b.lines.append(l.rstrip('\n')) for l in b.p.stdout], daemon=True).start()
        t = time.time()
        while not any(l.startswith('SPAWN') for l in b.lines) and time.time() - t < 240: time.sleep(.1)
    def do(b, l):
        try: b.p.stdin.write(l + '\n'); b.p.stdin.flush()
        except BrokenPipeError: b.lines.append('DISCONNECT gone')
bots, log = {}, []
def ping():
    """What the server list of the game shows."""
    import socket
    def num(n):
        o = b''
        while True:
            o += bytes([n & 127 | (128 if n > 127 else 0)]); n >>= 7
            if not n: return o
    def pack(b): return num(len(b)) + b
    try:
        with socket.create_connection(('127.0.0.1', PORT), 5) as c:
            c.settimeout(20); c.sendall(pack(b'\0' + num(779) + pack(b'127.0.0.1') + PORT.to_bytes(2, 'big') + b'\1') + pack(b'\0'))
            f = c.makefile('rb')
            def read():
                n = i = 0
                while True:
                    x = f.read(1)[0]; n |= (x & 127) << i; i += 7
                    if x < 128: return n
            read(); read(); a = json.loads(f.read(read()))
    except (OSError, ValueError, IndexError) as e: return [f'PING {type(e).__name__}']
    p = a.get('players', {})
    return ['PING motd ' + json.dumps(a.get('description'), ensure_ascii=False, sort_keys=True), f"PING players {p.get('online')}/{p.get('max')}", *('PING sample ' + x['name'] for x in p.get('sample', [])),
            f"PING icon {bool(a.get('favicon'))}"]
def web(paths):
    """What a browser gets from the pages of a plugin: PORT/PATH, or the first of several that answers."""
    import urllib.request, urllib.error, gzip
    t = time.time(); said = ''
    while True:
        for p in paths.split('|'):
            try:
                with urllib.request.urlopen('http://127.0.0.1:' + p, timeout=32) as r: b, kind = r.read(), r.headers.get_content_type()
                if b[:2] == b'\x1f\x8b': b = gzip.decompress(b)
                if b[:4] == b'\x89PNG' and len(b) <= 1000 and '|' in paths and time.time() - t < 400: said = 'WEB picture empty'; continue # a tile not drawn yet
                if b[:4] == b'\x89PNG': return [f'WEB picture {int.from_bytes(b[16:20], "big")}x{int.from_bytes(b[20:24], "big")} {"drawn" if len(b) > 1000 else "empty"}']
                try: a = json.loads(b); return ['WEB ' + (' '.join(sorted(a)) if isinstance(a, dict) else f'list of {len(a)}')]
                except ValueError: return [f'WEB {kind} {"empty" if len(b) < 200 else "page"}']
            except urllib.error.HTTPError as e: said = f'WEB error {e.code}'
            except OSError as e: said = f'WEB {type(e).__name__}'
        if time.time() - t > (400 if '|' in paths else 180): return [said]
        time.sleep(2)
def said(words):
    """What the server has written about something players do not see, from these words on."""
    t = time.time()
    while True:
        l = [re.sub(r'\x1b\[[0-9;?]*[a-zA-Z]', '', x) for x in open(s.logp, errors='replace') if words in x]
        if l or time.time() - t > 120: return ['SAID ' + x[x.index(words):].strip() for x in l] or ['SAID nothing']
        time.sleep(1)
def voice(speaker, listener):
    """Two players with the voice mod: does one hear the other."""
    secret = lambda n: next((l[7:] for l in reversed(bots[n].lines) if l.startswith('SECRET ')), '')
    if not secret(speaker) or not secret(listener): return ['VOICE not offered']
    r = subprocess.run([T + '/tools-js/node-v22.12.0-linux-x64/bin/node', os.path.dirname(os.path.abspath(__file__)) + '/voice.js', f'{speaker}={secret(speaker)}', f'{listener}={secret(listener)}'], capture_output=True, text=True, timeout=60)
    return r.stdout.splitlines() or [r.stderr[-300:]]
def sync(n):
    """Waits until the server's main thread has done everything asked so far and every player has been told."""
    s.cmd('tellraw @a {"text":"~sync %d"}' % n); t = time.time()
    while time.time() - t < 80 and not all(b.p.poll() is not None or any(f'~sync {n}' in l for l in b.lines[-400:]) for b in bots.values()): time.sleep(.02)
def seen(): return {n: len(b.lines) for n, b in bots.items()}
try:
    for n, st in enumerate(steps):
        # A server that has fallen answers nobody.
        if getattr(s, 'p', None) is not None and s.p.poll() is not None: facts['died_before'] = st[1]; break
        who, act = st[0], st[1]; wait = st[2] if len(st) > 2 else 1.0
        before = seen(); cons = os.path.getsize(s.logp)
        if act == 'join':
            # The test client sometimes sends an invalid first movement and is refused (seen without any plugin too): new client.
            for _ in range(1 if who.startswith(("old", "bedrock")) else 5):
                bots[who] = b = Bot(who); time.sleep(3)
                if not any(l.startswith('DISCONNECT') for l in b.lines): break
                b.p.kill(); time.sleep(3); facts['refused_joins'] = facts.get('refused_joins', 0) + 1
        elif act == 'mark': pass
        elif act == 'ping': shown = ping()
        elif act.startswith('voice '): shown = voice(*act.split()[1:])
        elif act.startswith('web '): shown = web(act[4:])
        elif act.startswith('said '): shown = said(act[5:])
        elif act.split()[0] == 'discord' and who == 'console': shown = discord(act[8:])
        elif who == 'console': s.cmd(act)
        else: bots[who].do(act)
        time.sleep(wait)
        # The ground of the test: asked again while the server is still making that part of the world.
        for _ in range(10 if who == 'console' and act.startswith('fill 90 ') else 0):
            f = open(s.logp, 'rb'); f.seek(cons)
            if re.search(rb'uccessfully filled|No blocks were', f.read()): break
            time.sleep(1.5); s.cmd(act); time.sleep(wait)
        # Servers that start side by side starve each other: what players see is only compared once the machine has calmed down.
        if act == 'mark':
            t = time.time()
            def spent(): return [[int(x) for x in l.split()[1:9]] for l in open('/proc/stat') if re.match(r'cpu([4-9]|1[01]) ', l)]
            while time.time() - t < 40:
                a = spent(); time.sleep(2); b = [[y - x for x, y in zip(*r)] for r in zip(a, spent())]
                if sum(r[3] + r[4] for r in b) > .3 * sum(map(sum, b)): break
        if os.environ.get('SYNC') and act != 'quit': sync(n)
        got = {n: [l for l in b.lines[before.get(n, 0):] if not l.startswith(('>', 'STAT', 'SECRET')) and '~sync' not in l] for n, b in bots.items()}
        if act == 'ping' or act.startswith(('web ', 'voice ', 'said ')) or who == 'console' and act.split()[0] == 'discord': got['list'] = shown
        f = open(s.logp, 'rb'); f.seek(cons)
        con = re.sub(r'\x1b\[[0-9;?]*[a-zA-Z]', '', f.read().decode('utf8', 'replace')).splitlines()
        log.append({'who': who, 'act': act, 'got': got, 'console': con})
    facts['rss_mib'] = s.rss(); facts['anon_mib'] = s.anon()
    facts['processes'] = [subprocess.run(['ps', '-o', 'pid=,rss=,nlwp=,args=', '-p', str(x)], capture_output=True, text=True).stdout.strip()[:300] for x in s.pids()]
    if os.environ.get('HOLD'): time.sleep(float(os.environ['HOLD']))
finally:
    for b in bots.values(): b.p.kill()
    time.sleep(.5); facts['stop'] = s.stop()
    if 'guild' in globals(): guild.kill()
json.dump(log, open(out + '/chat.json', 'w'), indent=1, ensure_ascii=False); json.dump(facts, open(out + '/facts.json', 'w'), indent=1)
open(out + '/console.txt', 'w').write(s.text())
if kind == 'paper' and not os.path.isdir(cache):
    for n in ('cache', 'libraries', 'versions'):
        if os.path.isdir(f'{d}/{n}'): shutil.copytree(f'{d}/{n}', f'{cache}/{n}')
if os.environ.get('KEEP_WORLD'): shutil.copytree(d + '/world', T + '/work/paper-world' + old, ignore=shutil.ignore_patterns('playerdata', 'stats', 'advancements', 'session.lock', 'players'))
if os.environ.get('SLIM'):
    for n in ('cache', 'libraries', 'versions', 'world', 'plugins/.translated'): shutil.rmtree(f'{d}/{n}', ignore_errors=True)
for l in log:
    print('#', l['who'], l['act'])
    for n, x in l['got'].items():
        for y in x: print('   ', n, '|', y)
print(json.dumps(facts, indent=1))
