"""meta.py AGENT.json SHIM_CLASSES OUT.json: keeps what our side needs (not what the test plugins used) and adds every data file."""
import json, os, sys
d = json.load(open(sys.argv[1])); root = sys.argv[2]
own = ('org.mockbukkit.', 'org.bukkit.', 'io.papermc.', 'com.destroystokyo.', 'org.spigotmc.', 'net.kyori.', 'java.', 'javax.', 'sun.', 'jdk.', 'com.mojang.', 'com.google.', 'org.yaml.', 'org.slf4j.', 'org.apache.', 'nativehost.', 'com.sun.', '[')
def keep(e):
    t = e.get('type')
    if isinstance(t, dict): return True
    return t is None or t.startswith(own) or '.' not in t and t in ('int', 'long', 'boolean', 'double', 'float', 'byte', 'short', 'char')
out = {'reflection': [e for e in d.get('reflection', []) if keep(e)], 'resources': [], 'jni': d.get('jni', [])}
for base, dirs, files in os.walk(root):
    # Folders are listed at run time.
    if files and base != root: out['resources'].append({'glob': os.path.relpath(base, root)})
    for f in files:
        if not f.endswith('.class'): out['resources'].append({'glob': os.path.relpath(os.path.join(base, f), root)})
# Made by reflection in ItemStackMock, one kind per item.
for f in sorted(os.listdir(root + '/org/mockbukkit/mockbukkit/inventory/meta')):
    t = 'org.mockbukkit.mockbukkit.inventory.meta.' + f[:-6]
    if f.endswith('.class'):
        out['reflection'] = [e for e in out['reflection'] if e.get('type') != t]
        out['reflection'].append({'type': t, 'allDeclaredConstructors': True, 'allPublicMethods': True, 'allDeclaredMethods': True})
for r in d.get('resources', []):
    g = r.get('glob', '')
    if g.startswith('META-INF/services/') or 'bundle' in r or g.startswith(('org/', 'net/', 'com/', 'mozilla/', 'sun/')): out['resources'].append(r)
json.dump(out, open(sys.argv[3], 'w'), indent=1)
print(len(out['reflection']), 'types', len(out['resources']), 'resources')
