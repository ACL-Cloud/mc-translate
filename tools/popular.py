#!/usr/bin/env python3
"""popular.py OUT_DIR COUNT: downloads the most used Paper plugins of Modrinth, each in its own folder, never run."""
import json, os, sys, urllib.parse, urllib.request
out, count = sys.argv[1], int(sys.argv[2])
def get(u):
    return urllib.request.urlopen(urllib.request.Request(u, headers={'User-Agent': 'mc-research/1.0'}), timeout=60).read()
api = 'https://api.modrinth.com/v2/'
hits, off = [], 0
facets = urllib.parse.quote('[["project_type:plugin"],["categories:paper","categories:spigot","categories:bukkit"]]')
while len(hits) < count:
    h = json.loads(get(f'{api}search?limit=100&offset={off}&index=downloads&facets={facets}'))['hits']
    if not h: break
    hits += h; off += 100
for h in hits[:count]:
    d = f"{out}/{h['project_id']}"
    if os.path.exists(d + '/info.json'): continue
    try:
        loaders = urllib.parse.quote('["paper","spigot","bukkit"]')
        v = json.loads(get(f"{api}project/{h['project_id']}/version?loaders={loaders}"))
        f = next((x for x in v[0]['files'] if x['primary']), v[0]['files'][0])
        if not f['filename'].endswith('.jar') or f['size'] > 60 << 20: raise ValueError('not a jar of normal size')
        data = get(f['url']); os.makedirs(d, exist_ok=True); open(d + '/plugin.jar', 'wb').write(data)
        json.dump({'slug': h['slug'], 'downloads': h['downloads'], 'license': h['license'], 'version': v[0]['version_number']}, open(d + '/info.json', 'w'))
    except Exception as e: print(h['slug'], e)
