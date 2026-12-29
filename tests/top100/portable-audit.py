"""Static indicators only. Fetch pinned files outside the offline archive reader."""
import hashlib
import json
from pathlib import Path
import re
import subprocess
import sys
import tempfile
import zipfile


def inspect(path):
    with zipfile.ZipFile(path) as z:
        meta = 'paper-plugin.yml' if 'paper-plugin.yml' in z.namelist() else 'plugin.yml'
        if meta not in z.namelist():
            return ['no-descriptor']
        if len(z.filelist) > 60000 or sum(i.file_size for i in z.filelist) > 512 << 20:
            return ['oversize']
        descriptor = z.read(meta)
        tags = []
        if re.search(rb'^libraries\s*:', descriptor, re.M):
            tags.append('libraries')
        if re.search(rb'^loader\s*:', descriptor, re.M):
            tags.append('loader')
        if any(n.lower().endswith(('.jar', '.jarinjar')) for n in z.namelist()):
            tags.append('nested')
        for n in z.namelist():
            if n.endswith('.class'):
                data = z.read(n)
                if b'java/net/URLClassLoader' in data and 'URLClassLoader' not in tags:
                    tags.append('URLClassLoader')
                if b'java/lang/reflect/' in data and 'reflection' not in tags:
                    tags.append('reflection')
        return tags


if len(sys.argv) > 1:
    for jar in sorted(Path('/inputs').glob('*.jar')):
        try:
            print(jar.stem, *inspect(jar), flush=True)
        except (ValueError, RuntimeError, zipfile.BadZipFile):
            print(jar.stem, 'unreadable')
    sys.exit()

with tempfile.TemporaryDirectory() as folder:
    for item in json.loads(Path(__file__).with_name('list.json').read_text()):
        key = item['key']
        if not item.get('sha256') or not item.get('url'):
            print(key, 'unavailable', flush=True)
            continue
        if key == 'geyser-spigot':
            item['url'] = item['url'].replace('versions/latest/builds/latest', 'versions/2.13.0/builds/1357')
        target = Path(folder) / (key + '.part')
        result = subprocess.run(['curl', '--proto', '=https', '--proto-redir', '=https', '-fsL',
                                 '--max-time', '30', '--max-filesize', str(item['size']),
                                 item['url'], '-o', target])
        if result.returncode or hashlib.sha256(target.read_bytes()).hexdigest() != item['sha256']:
            print(key, 'unverified', flush=True)
            continue
        target.rename(target.with_suffix('.jar'))
    subprocess.run(['timeout', '300', 'prlimit', '--as=4294967296', '--', 'bwrap',
                    '--unshare-all', '--die-with-parent', '--new-session', '--clearenv',
                    '--ro-bind', '/usr', '/usr', '--ro-bind', '/lib', '/lib', '--ro-bind', '/lib64', '/lib64',
                    '--proc', '/proc', '--dev', '/dev', '--ro-bind', folder, '/inputs',
                    '--ro-bind', Path(__file__).resolve(), '/audit.py',
                    '/usr/bin/python3', '-I', '/audit.py', 'inspect'], check=True)
