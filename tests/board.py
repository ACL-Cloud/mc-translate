#!/usr/bin/env python3
"""board.py KIND [KEY...]: for each plugin of the frozen list, what players saw with KIND (dev or native) against Paper. A difference is read by a person before a verdict: see top100/verdicts.json."""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from diff import compare
T = os.environ.get('MC_TRANSLATE_HOME', '/opt/mc-translate') + '/runs/top'; kind = sys.argv[1]; here = os.path.dirname(os.path.abspath(__file__)) + '/top100'
for e in json.load(open(here + '/list.json')):
    k = e['key']
    if sys.argv[2:] and k not in sys.argv[2:]: continue
    p, o = f'{T}/paper/{k}', f'{T}/{kind}/{k}'
    if not os.path.exists(o + '/chat.json'): print(f'{k:27} not run' if not os.path.isdir(o) else f'{k:27} did not start'); continue
    if not os.path.exists(p + '/chat.json'): print(f'{k:27} no reference'); continue
    _, same, d = compare(p, o); a = {x[0] for x in d}
    f = json.load(open(o + '/facts.json')) if os.path.exists(o + '/facts.json') else {}
    log = open(o + '/console.txt', errors='replace').read()
    bad = [l for l in ('was not loaded', 'Error occurred while enabling', 'UnimplementedOperationException', 'NoClassDefFoundError', 'NoSuchMethodError', 'Command exception', 'Could not pass event', 'store driver') if l in log]
    print(f'{k:27} same {same:3}  missing {sum(x[2] == "-" for x in d):3}  added {sum(x[2] == "+" for x in d):3}  actions {len(a):2}  {f.get("rss_mib", 0):4} MiB  {"; ".join(bad)}')
