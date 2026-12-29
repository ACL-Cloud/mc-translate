#!/usr/bin/env python3
"""topsum.py KIND [KEY...]: first problems of each run of top.py."""
import json, os, re, sys
T = os.environ.get('MC_TRANSLATE_HOME', '/opt/mc-translate'); here = os.path.dirname(os.path.abspath(__file__)) + '/top100'; kind = sys.argv[1]
n = {'ok': 0}
for e in json.load(open(here + '/list.json')):
    k = e['key']; f = f'{T}/runs/top/{kind}/{k}/console.txt'
    if sys.argv[2:] and k not in sys.argv[2:]: continue
    if not os.path.exists(f):
        n['no run'] = n.get('no run', 0) + 1; continue
    L = open(f, errors='replace').read().splitlines()
    # The same message on the original server is not ours to fix.
    ref = f'{T}/runs/top/paper/{k}/console.txt'; ref = open(ref, errors='replace').read() if kind != 'paper' and os.path.exists(ref) else ''
    ex = []
    for i, l in enumerate(L):
        if re.search(r'(Exception|Error)\b(:|$)|Could not (load|pass)|Error occurred|UnimplementedOp', l) and not re.search(r'^\s+at |suppressed', l):
            at = next((x.strip() for x in L[i + 1:i + 12] if re.search(r'\s+at ', x) and not re.search(r'java\.base|nativehost\.(Rpc|Main)|jdk\.internal', x)), '')
            m = re.sub(r'^.*?(INFO|WARN|ERROR)[^:]*:\s*', '', l)[:210]
            if (m, at) not in ex and re.sub(r'^(\[[^\]]*\] )+', '', m).strip()[:120] not in ref: ex.append((m, at))
    # Without a line saying the server enabled it, an absence of errors proves nothing.
    name = json.load(open(here + '/names.json'))[k]
    if not any(re.search(r'Enabling ' + re.escape(name) + r'\b', l, re.I) for l in L): ex.insert(0, ('never enabled', ''))
    v = any(re.search(r'version', y) for x in json.load(open(f.replace('console.txt', 'chat.json'))) if '/version' in x['act'] for y in x['got'].get('alice', []))
    st = 'ok' if not ex else 'PROBLEM'
    n[st] = n.get(st, 0) + 1
    print(f"{e['rank']:3} {k}: {st}{'' if v else ' (not in /version)'}")
    for m, at in ex[:int(os.environ.get('N', 4))]: print('      ', m, '\n          ', at[:170])
print(n)
