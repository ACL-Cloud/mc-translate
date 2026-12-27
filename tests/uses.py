#!/usr/bin/env python3
"""Which API methods the plugins of the list call. usage: uses.py jars_dir > uses.json ({"class.method": [plugins]})"""
import collections, io, json, pathlib, struct, sys, zipfile

def refs(b):
    n, i, k, p = struct.unpack('>H', b[8:10])[0], 10, {}, 1
    while p < n:
        t = b[i]
        if t == 1: z = struct.unpack('>H', b[i+1:i+3])[0]; k[p] = b[i+3:i+3+z].decode('utf8', 'replace'); i += 3 + z
        elif t in (3, 4): i += 5
        elif t in (5, 6): i += 9; p += 1
        elif t in (7, 8, 16, 19, 20): k[p] = struct.unpack('>H', b[i+1:i+3])[0]; i += 3
        elif t in (9, 10, 11, 12, 17, 18): k[p] = (t, *struct.unpack('>HH', b[i+1:i+5])); i += 5
        elif t == 15: i += 4
        else: raise ValueError(t)
        p += 1
    for v in k.values():
        if isinstance(v, tuple) and v[0] in (10, 11):
            c, nt = k[k[v[1]]], k[v[2]]
            yield c, k[nt[1]]

def scan(data, out, depth=0):
    with zipfile.ZipFile(io.BytesIO(data)) as z:
        for e in z.namelist():
            if e.endswith('.class'):
                try:
                    for c, m in refs(z.read(e)):
                        if c.startswith(('org/bukkit/', 'io/papermc/paper/', 'com/destroystokyo/', 'org/spigotmc/')): out.add(c.split('/')[-1] + '.' + m)
                except (ValueError, KeyError, IndexError, struct.error): pass
            elif depth < 2 and e.endswith(('.jar', '.jarinjar')):
                try: scan(z.read(e), out, depth + 1)
                except zipfile.BadZipFile: pass

all_ = collections.defaultdict(list)
for j in sorted(pathlib.Path(sys.argv[1]).glob('*.jar')):
    s = set(); scan(j.read_bytes(), s)
    for r in s: all_[r].append(j.stem)
json.dump(all_, sys.stdout, sort_keys=True)
