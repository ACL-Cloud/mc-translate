"""meta.py AGENT.json SHIM_CLASSES OUT.json API_JAR...: keeps what our side needs (not what the test plugins used) and adds every data file."""
import json, os, sys, zipfile
d = json.load(open(sys.argv[1])); root = sys.argv[2]
own = ('org.mockbukkit.', 'org.bukkit.', 'io.papermc.', 'com.destroystokyo.', 'org.spigotmc.', 'net.kyori.', 'java.', 'javax.', 'sun.', 'jdk.', 'com.mojang.', 'com.google.', 'org.yaml.', 'org.slf4j.', 'org.apache.', 'nativehost.', 'org.eclipse.aether.', 'com.sun.', 'io.netty.', '[')
def keep(e):
    t = e.get('type')
    if isinstance(t, dict): return True
    return t is None or t.startswith(own) or '.' not in t and t in ('int', 'long', 'boolean', 'double', 'float', 'byte', 'short', 'char')
# Default methods of the interfaces are called through this one.
for e in d.get('reflection', []):
    if 'proxy' in (e['type'] if isinstance(e.get('type'), dict) else {}): e['methods'] = [{'name': 'proxyClassLookup', 'parameterTypes': ['java.lang.invoke.MethodHandles$Lookup']}]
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
def whole(t): out['reflection'][:] = [e for e in out['reflection'] if e.get('type') != t] + [{'type': t, 'allDeclaredConstructors': True, 'allDeclaredMethods': True, 'allPublicMethods': True, 'allDeclaredFields': True, 'unsafeAllocated': True}]
# What plugins look up by name: server classes outside the API, and the handler list of every event.
for base, dirs, files in os.walk(root):
    rel = os.path.relpath(base, root)
    if rel.startswith(('net/minecraft', 'org/bukkit/craftbukkit', 'com/mojang', 'io/papermc/paper/configuration')):
        for f in files:
            if f.endswith('.class'): whole((rel + '/' + f[:-6]).replace('/', '.'))
seen = {e['type'] for e in out['reflection'] if isinstance(e.get('type'), str) and e.get('allDeclaredMethods')}
for jar in [root] + sys.argv[4:]:
    names = [os.path.relpath(os.path.join(b, f), root) for b, _, l in os.walk(jar) for f in l] if os.path.isdir(jar) else zipfile.ZipFile(jar).namelist()
    for n in names:
        t = n[:-6].replace('/', '.')
        if n.endswith('Event.class') and t.startswith(('org.bukkit.event.', 'io.papermc.', 'com.destroystokyo.', 'org.spigotmc.')) and t not in seen:
            seen.add(t); out['reflection'].append({'type': t, 'allDeclaredMethods': True, 'allPublicMethods': True})
for r in d.get('resources', []):
    g = r.get('glob', '')
    if g.startswith('META-INF/services/') or 'bundle' in r or g.startswith(('org/', 'net/', 'com/', 'mozilla/', 'sun/')): out['resources'].append(r)
json.dump(out, open(sys.argv[3], 'w'), indent=1)
print(len(out['reflection']), 'types', len(out['resources']), 'resources')
