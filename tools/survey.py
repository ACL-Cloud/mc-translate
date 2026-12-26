#!/usr/bin/env python3
"""survey.py PLUGIN_TRANSLATE DIR OUT.json: static report of every DIR/*/plugin.jar."""
import collections, json, os, subprocess, sys
tool, root, out = sys.argv[1:]
rows = []
for d in sorted(os.listdir(root)):
    j = f'{root}/{d}/plugin.jar'
    if not os.path.exists(j): continue
    info = json.load(open(f'{root}/{d}/info.json')) if os.path.exists(f'{root}/{d}/info.json') else {'slug': d, 'downloads': 0}
    try:
        p = subprocess.run([tool, '--json', j], capture_output=True, text=True, timeout=120)
        r = json.loads(p.stdout); r = r[0] if isinstance(r, list) else r
    except Exception as e: r = {'error': str(e)[:200], 'stderr': p.stderr[:300]}
    rows.append({**info, 'report': r})
json.dump(rows, open(out, 'w'))
print(len(rows), collections.Counter(str(r['report'].get('accepted', r['report'].get('error', '?')))[:40] for r in rows))
