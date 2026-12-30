"""Trusted setup only. Never resolve a coordinate supplied by a plugin."""
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys

root = Path(__file__).parent
stage, cache = map(Path, sys.argv[1:])


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def fetch(coord, sha):
    group, artifact, version = coord.split(':')
    url = (f'https://repo.maven.apache.org/maven2/{group.replace(".", "/")}/'
           f'{artifact}/{version}/{artifact}-{version}.jar')
    path = cache / (sha + ".jar")
    if not path.exists() or digest(path) != sha:
        part = stage / 'download.part'
        subprocess.run(['curl', '--proto', '=https', '--proto-redir', '=https',
                        '-fsSL', '--retry', '3', url, '-o', part], check=True)
        if digest(part) != sha:
            sys.exit(f'Checksum mismatch for {coord}')
        part.replace(path)
    return path


sources = {}
for lock in sorted(root.glob('*.json')):
    spec = json.loads(lock.read_text())
    folder = stage / 'captured' / lock.stem
    folder.mkdir()
    jars = {coord: fetch(coord, item['sha256']) for coord, item in spec['libraries'].items()}
    if any(item.get("relocate") for item in spec["libraries"].values()):
        classpath = f"{stage}:{stage}/libs/*:{jars['me.lucko:jar-relocator:1.7']}"
        subprocess.run([stage / "jdk/bin/javac", "-proc:none", "-cp", classpath,
                        "-d", stage, root / "Relocate.java"], check=True)
    output = {}
    for i, (coord, path) in enumerate(jars.items()):
        mode = '-types' if spec['libraries'][coord].get('reflection') == 'type' else ''
        target = folder / f'lib-{i:03}{mode}.jar'
        rules = spec['libraries'][coord].get('relocate')
        if rules:
            subprocess.run([stage / 'jdk/bin/java', '-cp', classpath, 'Relocate',
                            path, target, *[x for pair in rules.items() for x in pair]], check=True)
        else:
            shutil.copyfile(path, target)
        output[target.name] = digest(target)
    (folder / 'index.json').write_text(json.dumps(dict(nested=spec['nested'], jars=output)))
    sources[lock.stem] = digest(folder / 'index.json')
(stage / 'captured/sources.json').write_text(json.dumps(sources))
