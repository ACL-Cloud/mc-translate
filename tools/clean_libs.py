"""Copies library jars without package-info/module-info classes, signatures and native-image options."""
import sys, zipfile, os, re
src, dst = sys.argv[1], sys.argv[2]
os.makedirs(dst, exist_ok=True)
bad = re.compile(r'(^|/)(package-info|module-info)\.class$|^META-INF/(native-image/|versions/\d+/module-info|.*\.(SF|RSA|DSA)$)')
for n in sorted(os.listdir(src)):
    if not n.endswith('.jar'): continue
    with zipfile.ZipFile(os.path.join(src, n)) as i, zipfile.ZipFile(os.path.join(dst, n), 'w', zipfile.ZIP_DEFLATED) as o:
        for e in i.infolist():
            if not bad.search(e.filename) and not e.is_dir(): o.writestr(e.filename, i.read(e))
