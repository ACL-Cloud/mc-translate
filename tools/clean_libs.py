"""Copies library jars without package-info/module-info classes, signatures and native-image options."""
import sys, zipfile, os, re
src, dst = sys.argv[1], sys.argv[2]
os.makedirs(dst, exist_ok=True)
bad = re.compile(r'(^|/)(package-info|module-info)\.class$|^META-INF/(native-image/|versions/\d+/module-info|.*\.(SF|RSA|DSA)$)')
for n in sorted(os.listdir(src)):
    if not n.endswith('.jar'): continue
    with zipfile.ZipFile(os.path.join(src, n)) as i, zipfile.ZipFile(os.path.join(dst, n), 'w', zipfile.ZIP_DEFLATED) as o:
        for e in (x for x in i.infolist() if not x.is_dir()):
            # The database driver needs its own settings.
            if e.filename.startswith('META-INF/native-image/org.xerial/') or not bad.search(e.filename): o.writestr(e.filename, i.read(e))
