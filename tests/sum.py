#!/usr/bin/env python3
"""sum.py KIND [KEY...]: one line for each plugin: time of the run, lines the same / missing / added against the reference."""
import json, os, sys, time
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__))); from diff import compare
R = os.environ.get('MC_TRANSLATE_HOME', '/opt/mc-translate') + '/runs/top/'; kind = sys.argv[1]
keys = sys.argv[2:] or [e['key'] for e in json.load(open(os.path.dirname(os.path.abspath(__file__)) + '/top100/list.json'))]
for k in keys:
    c = f'{R}{kind}/{k}/chat.json'
    try: _, same, diff = compare(f'{R}paper/{k}', f'{R}{kind}/{k}')
    except (OSError, ValueError) as e: print(f'{k:32} {"no reference" if os.path.exists(c) else "no result"}'); continue
    print(f'{k:32} {time.strftime("%H:%M", time.localtime(os.path.getmtime(c)))} {same:4} {sum(d[2] == "-" for d in diff):4} {sum(d[2] == "+" for d in diff):4}')
