"""Runs inside the private mount, network and PID namespaces."""
from pathlib import Path
import resource
import stat
import subprocess
import sys
import zipfile

MAX_ENTRIES = 60000
MAX_BYTES = 512 << 20


def normalize(sources, dest):
    # Repack the validated central directory. Java's sequential ZipInputStream
    # must never see extra local records or a different filename.
    left, count = MAX_BYTES, MAX_ENTRIES
    result = []
    for index, src in enumerate(sources):
        path = dest / f'{index}.jar'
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
                with z.open(e) as inp, out.open(name, 'w') as dst:
                    written = 0
                    while chunk := inp.read(65536):
                        written += len(chunk)
                        if written > e.file_size:
                            raise ValueError('Invalid entry length.')
                        dst.write(chunk)
                    if written != e.file_size:
                        raise ValueError('Truncated plugin archive.')
        result.append(str(path))
    return result


if __name__ == '__main__':
    try:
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
