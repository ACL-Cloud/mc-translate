#!/usr/bin/env python3
"""diff.py REFERENCE_DIR OTHER_DIR: what players and the console saw, action by action; only the differences are shown."""
import json, re, sys
a, b = (json.load(open(d + '/chat.json')) for d in sys.argv[1:3])
def norm(l):
    l = re.sub(r'0\.\d+s|\d+(\.\d+)? ?ms', 'T', l)
    return l
same = diff = 0
for x, y in zip(a, b):
    assert x['act'] == y['act']
    for n in x['got']:
        p = sorted(norm(l) for l in x['got'][n] if not l.startswith(('SPAWN', 'SWARM'))); q = sorted(norm(l) for l in y['got'].get(n, []) if not l.startswith(('SPAWN', 'SWARM')))
        if p == q: same += 1
        else:
            diff += 1; print(f"# {x['who']} {x['act']}  seen by {n}")
            for l in p:
                if l not in q: print('   -', l)
            for l in q:
                if l not in p: print('   +', l)
            if set(p) == set(q): print('   repeated differently', len(p), len(q))
print(f'{same} identical, {diff} different')
