"""Runs inside the private mount, network and PID namespaces."""
from contextlib import nullcontext
import hashlib
import json
from pathlib import Path
import resource
import stat
import subprocess
import sys
import zipfile

MAX_ENTRIES = 60000
MAX_BYTES = 512 << 20


def digest(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


def normalize(sources, dest, library_root=Path('/kit/captured')):
    # Repack the validated central directory. Java's sequential ZipInputStream
    # must never see extra local records or a different filename.
    left, count = MAX_BYTES, MAX_ENTRIES
    result = []
    catalog = library_root / "sources.json"
    locked = json.loads(catalog.read_text()) if catalog.exists() else {}

    def repack(src, path, folder, pins, depth):
        nonlocal count, left
        if depth > 8:
            raise ValueError('Too many nested archive levels.')
        children = []
        seen = set()
        with zipfile.ZipFile(src) as z, zipfile.ZipFile(path, 'w') as out:
            count -= len(z.filelist)
            if count < 0:
                raise ValueError('Too many files in the plugin archives.')
            for e in z.infolist():
                name = e.orig_filename
                parts = name.removesuffix('/').split('/')
                if (any(p in ('', '.', '..') for p in parts) or ':' in name or
                        '\\' in name or any(ord(c) < 32 for c in name) or
                        stat.S_ISLNK(e.external_attr >> 16) or name in seen):
                    raise ValueError('The archive contains an unsafe or duplicate path.')
                seen.add(name)
                left -= e.file_size
                if left < 0 or (name.endswith('.yml') and e.file_size > 1 << 20):
                    raise ValueError('The plugin is too large when unpacked.')
                if e.is_dir():
                    continue
                nested = name.lower().endswith(('.jar', '.jarinjar')) or name in pins
                if nested:
                    folder.mkdir(parents=True, exist_ok=True)
                    stem = path.stem if depth or path.parent == folder else 'lib-embedded'
                    raw = folder / f'{stem}-{len(children):05}.raw'
                    children.append((raw, pins.get(name)))
                with z.open(e) as inp, out.open(name, 'w') as dst, (
                        raw.open('wb') if nested else nullcontext()) as copy:
                    written = 0
                    while chunk := inp.read(65536):
                        written += len(chunk)
                        if written > e.file_size:
                            raise ValueError('Invalid entry length.')
                        dst.write(chunk)
                        if copy is not None:
                            copy.write(chunk)
                    if written != e.file_size:
                        raise ValueError('Truncated plugin archive.')
        if pins.keys() - {n for n in seen if not n.endswith('/')}:
            raise ValueError('Missing pinned nested archive.')
        for raw, expected in children:
            if expected is not None and digest(raw) != expected:
                raise ValueError('Nested archive checksum mismatch.')
            repack(raw, raw.with_suffix('.jar'), folder, {}, depth + 1)
            raw.unlink()

    for index, source in enumerate(sources):
        src = Path(source)
        path = dest / f'{index}.jar'
        folder = dest / 'captured' / path.stem
        source_id = digest(src)
        bundle = library_root / source_id
        spec = {}
        if source_id in locked:
            manifest = bundle / "index.json"
            if not manifest.is_file() or digest(manifest) != locked[source_id]:
                raise ValueError("Invalid library index.")
            spec = json.loads(manifest.read_text())
        repack(src, path, folder, spec.get('nested', {}), 0)
        for name, expected in spec.get('jars', {}).items():
            if not (bundle / name).is_file() or digest(bundle / name) != expected:
                raise ValueError('Library checksum mismatch.')
            folder.mkdir(parents=True, exist_ok=True)
            repack(bundle / name, folder / name, folder, {}, 0)
        result.append(str(path))
    return result


if __name__ == '__main__':
    try:
        if not Path("/kit/captured/sources.json").is_file():
            sys.exit("Missing library catalog. Rerun setup.")
        files = normalize(sys.argv[1:], Path('/work'))
    except (ValueError, RuntimeError, zipfile.BadZipFile, EOFError) as error:
        reason = str(error) if type(error) is ValueError else 'The plugin archive is damaged or unsupported.'
        Path('/work/refusal').write_text(reason[:240])
        sys.exit(3)
    # Bubblewrap's PID namespace can hide grandchildren from the outer wait4.
    status = subprocess.run(['/kit/plugin-translate', 'isolated-worker', *files]).returncode
    peak = max(resource.getrusage(who).ru_maxrss for who in (resource.RUSAGE_SELF, resource.RUSAGE_CHILDREN))
    Path('/work/rss').write_text(str(peak * 1024))
    sys.exit(status)
