"""Opt-in integration test. Download pinned public samples and build them sequentially."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
samples = [{
    'name': 'SetHome',
    'url': 'https://cdn.modrinth.com/data/1apsbntF/versions/j33t7krR/SetHome-6.2.jar',
    'sha256': 'da3ed6dff822acb721ad323e2ba8167f7c6e58a284550666408fe08d5b69a645',
}]
top = {p['name']: p for p in json.loads((ROOT / 'tests/top100/list.json').read_text())}
metadata = {
    'SetHome': ('SetHome', '6.2'),
    'LuckPerms': ('LuckPerms', '5.5.95'),
    'EssentialsX': ('Essentials', '2.22.1'),
}
samples.extend(top[name] for name in ('LuckPerms', 'EssentialsX'))


def translate(src, out, expected=0):
    proc = subprocess.run([ROOT / 'translate.sh', src, '-o', out], stdout=subprocess.PIPE, text=True)
    print(proc.stdout, end='', flush=True)
    subprocess.run(['sha256sum', '-c', 'SHA256SUMS'], cwd=out, check=True)
    info = json.loads((out / 'manifest.json').read_text())
    print(info, flush=True)
    assert proc.returncode == expected
    assert info['source_sha256'] == hashlib.sha256(src.read_bytes()).hexdigest()
    assert info['dependencies'] == [] and info['minecraft_version'] == '26.4.1'
    if expected:
        assert info['status'] == 'refused' and info['message'] and not (out / 'program').exists()
    else:
        assert info['status'] == 'ok' and info['name'] and info['version']
        assert info['peak_memory_bytes'] > 0 and info['duration_seconds'] > 0
        assert os.access(out / 'program', os.X_OK)
        with (out / 'program').open('rb') as program:
            assert program.read(4) == b'\x7fELF'
    return proc.stdout, info


with tempfile.TemporaryDirectory() as tmp:
    folder = Path(tmp)
    jar = folder / 'sample.jar'
    with zipfile.ZipFile(jar, 'w') as archive:
        archive.writestr('META-INF/MANIFEST.MF', 'Manifest-Version: 1.0\n')
    translate(jar, folder / 'invalid', 3)
    for plugin in samples:
        name = plugin['name']
        subprocess.run(['curl', '--proto', '=https', '--proto-redir', '=https', '-fsSL',
                        '--retry', '3', plugin['url'], '-o', jar], check=True)
        assert hashlib.sha256(jar.read_bytes()).hexdigest() == plugin['sha256']
        first = folder / name
        second = folder / (name + '-cache')
        _, info = translate(jar, first)
        assert (info['name'], info['version']) == metadata[name]
        home = Path(os.environ.get('MC_TRANSLATE_HOME', '~/.cache/mc-translate')).expanduser()
        assert info['build'] == (home / 'kit/id').read_text().strip()
        assert info['peak_memory_metric'] in ('maxrss', 'cgroup')
        log, cached = translate(jar, second)
        assert 'Cache hit ' + info['cache_key'] in log and cached == info
        assert (first / 'SHA256SUMS').read_bytes() == (second / 'SHA256SUMS').read_bytes()
