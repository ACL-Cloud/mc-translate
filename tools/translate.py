"""Public CLI. Only the worker opens archives. The host handles opaque files."""
import argparse
import fcntl
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import stat
import subprocess
import sys
import tempfile
import time
import tomllib

TOOLS = Path(__file__).resolve().parent
MC = '26.4.1'
VERSION = tomllib.loads((TOOLS.parent / 'Cargo.toml').read_text())['workspace']['package']['version']


class Refused(Exception):
    pass


def digest(path):
    h = hashlib.sha256()
    with path.open('rb') as f:
        while block := f.read(1 << 20):
            h.update(block)
    return h.hexdigest()


def snapshot(files, folder):
    if len(files) > 16:
        raise Refused('Supply at most 16 plugins together.')
    left = 256 << 20
    sums = []
    for i, path in enumerate(files):
        target = folder / f'{i}.jar'
        fd = os.open(path, os.O_RDONLY | os.O_NONBLOCK | os.O_NOFOLLOW)
        with os.fdopen(fd, 'rb') as src, target.open('xb') as dst:
            if not stat.S_ISREG(os.fstat(fd).st_mode):
                raise Refused('Supply a regular JAR file.')
            while block := src.read(1 << 20):
                left -= len(block)
                if left < 0:
                    raise Refused('The combined plugin files exceed 256 MiB.')
                dst.write(block)
        sums.append(digest(target))
    return sums


def limits():
    mem, cores, seconds = [int(os.environ.get('MC_TRANSLATE_' + key, default))
                           for key, default in [('MEMORY_GIB', 8), ('CORES', 4), ('SECONDS', 2400)]]
    if mem < 4 or cores < 1 or seconds < 1:
        raise ValueError('Minimum limits are 4 GiB, one core and one second.')
    cpus = sorted(os.sched_getaffinity(0))[:cores]
    return mem, cpus, seconds


def user_systemd():
    return bool(shutil.which('systemctl') and subprocess.run(
        ['systemctl', '--user', 'show', '-p', 'Version'],
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL).returncode == 0)


def compile_plugin(kit, tmp, count, bounds):
    mem, cpus, seconds = bounds
    managed = user_systemd()
    mode = 'cgroup' if managed else 'maxrss'
    if managed:
        cmd = ['systemd-run', '--user', '--quiet', '--wait', '--pipe', '--collect',
               '-p', f'MemoryMax={mem}G', '-p', 'MemorySwapMax=0', '-p', 'TasksMax=512',
               '-p', 'LimitFSIZE=1G', '-p', f'RuntimeMaxSec={seconds}', '-p', 'TimeoutStopSec=3',
               '-p', 'AllowedCPUs=' + ','.join(map(str, cpus)),
               '-p', 'NoNewPrivileges=yes', '-p', 'OOMPolicy=kill']
    else:
        cmd = ['timeout', '--kill-after=3', str(seconds), 'prlimit',
               f'--as={mem << 30}', '--fsize=1073741824', '--nproc=512', '--core=0', '--']
    cmd += ['taskset', '-c', ','.join(map(str, cpus)),
           sys.executable, '-I', TOOLS / 'measure.py', mode, str(mem), tmp / 'peak',
           'bwrap', '--unshare-all', '--die-with-parent', '--new-session', '--clearenv',
           '--setenv', 'PATH', '/kit/jdk/bin:/usr/bin:/bin', '--setenv', 'HOME', '/tmp',
           '--setenv', 'LANG', 'C.UTF-8', '--setenv', 'PLUGIN_TRANSLATE_MEMORY', str(max(1, mem - (2 if managed else 5))),
           '--setenv', 'PLUGIN_TRANSLATE_JOBS', str(len(cpus)), '--setenv', 'PLUGIN_TRANSLATE_OPT', 'b',
           '--ro-bind', '/usr', '/usr', '--proc', '/proc', '--dev', '/dev', '--tmpfs', '/tmp',
           '--ro-bind', kit, '/kit', '--ro-bind', TOOLS / 'worker.py', '/worker.py',
           '--ro-bind', tmp / 'inputs', '/inputs', '--bind', tmp / 'work', '/work', '--chdir', '/work']
    cmd += ['--setenv', 'MALLOC_ARENA_MAX', '2', '--setenv', 'JAVA_TOOL_OPTIONS',
            f'-XX:ActiveProcessorCount={len(cpus)} -XX:CompressedClassSpaceSize=128m -XX:-UseJVMCICompiler']
    if not managed:
        cmd += ['--setenv', 'MC_TRANSLATE_RLIMIT', '1']
    (tmp / 'metric').write_text(mode)
    for d in ['/bin', '/lib', '/lib64', '/etc/ld.so.cache', '/etc/fonts', '/etc/localtime']:
        if Path(d).exists():
            cmd.extend(['--ro-bind', d, d])
    cmd.extend(['/usr/bin/python3', '-I', '/worker.py', *[f'/inputs/{i}.jar' for i in range(count)]])
    with (tmp / 'log').open('wb') as log:
        return subprocess.run(cmd, stdin=subprocess.DEVNULL, stdout=log, stderr=log).returncode


def checks(folder):
    return ''.join(f'{digest(f)}  {f.name}\n' for f in sorted(folder.iterdir()) if f.name != 'SHA256SUMS')


def valid(folder, key):
    try:
        return ((folder / 'program').is_file() and
                json.loads((folder / 'manifest.json').read_text())['cache_key'] == key and
                checks(folder) == (folder / 'SHA256SUMS').read_text())
    except (OSError, KeyError, ValueError):
        return False


def regular(path, limit):
    st = path.lstat()
    if not stat.S_ISREG(st.st_mode) or st.st_size > limit:
        raise ValueError('Invalid compiler output.')
    return path


def translate(home, tmp, args, data, start):
    kit = home / 'kit'
    bounds = limits()
    inputs = tmp / 'inputs'
    inputs.mkdir()
    sums = snapshot(args.jars, inputs)
    data.update(source_sha256=sums[0], dependencies=sums[1:])
    if not (kit / 'id').is_file():
        raise ValueError('Run ./setup.sh first.')
    build = (kit / 'id').read_text().strip()
    key = hashlib.sha256(json.dumps([MC, VERSION, build, sums]).encode()).hexdigest()
    data.update(cache_key=key, build=build)
    cached = home / 'cache' / key
    if any(args.output.iterdir()):
        if valid(args.output, key):
            print('Already translated', key)
            return
        raise FileExistsError('Choose an empty output directory.')
    if valid(cached, key):
        print('Cache hit', key)
        shutil.copytree(cached, args.output, dirs_exist_ok=True)
        return
    work = tmp / 'work'
    work.mkdir()
    rc = compile_plugin(kit, tmp, len(sums), bounds)
    data['duration_seconds'] = round(time.monotonic() - start, 3)
    if (tmp / 'metric').exists():
        data['peak_memory_metric'] = (tmp / 'metric').read_text()
    if (tmp / 'peak').exists():
        data['peak_memory_bytes'] = int((tmp / 'peak').read_text())
    if (work / 'rss').exists() and data.get('peak_memory_metric') == 'maxrss':
        data['peak_memory_bytes'] = max(data['peak_memory_bytes'] or 0, int(regular(work / 'rss', 32).read_text()))
    if (work / 'info.json').exists():
        info = json.loads(regular(work / 'info.json', 65536).read_text())
        for field in ('name', 'version', 'license'):
            data[field] = info[field]
    if rc == 3 and (work / 'refusal').exists():
        raise Refused(' '.join(regular(work / 'refusal', 4096).read_text().split()))
    if rc or not data['peak_memory_bytes']:
        if not shutil.which('bwrap'):
            raise ValueError('Install bubblewrap on the build host and rerun setup.sh.')
        raise ValueError('The isolated build failed or reached a limit. Check systemd, bubblewrap and compiler prerequisites.')
    stage = tmp / 'result'
    stage.mkdir()
    out = work / 'build' / 'out'
    if out.resolve() != out:
        raise ValueError('Unexpected compiler output path.')
    for f in [out / 'program', *out.glob('*.so')]:
        if f.name == 'libawt_xawt.so':
            continue
        if not re.fullmatch(r'program|lib[A-Za-z0-9._+-]+\.so', f.name):
            raise ValueError('Unexpected compiler output name.')
        shutil.copyfile(regular(f, 1 << 30), stage / f.name)
    (stage / 'program').chmod(0o755)
    data['status'] = 'ok'
    write_result(stage, data)
    cached.parent.mkdir(exist_ok=True)
    if cached.exists():
        shutil.rmtree(cached)
    stage.rename(cached)
    shutil.copytree(cached, args.output, dirs_exist_ok=True)


def write_result(folder, data):
    (folder / 'manifest.json').write_text(json.dumps(data, indent=2) + '\n')
    (folder / 'SHA256SUMS').write_text(checks(folder))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('jars', nargs='+', type=Path)
    parser.add_argument('-o', dest='output', type=Path, required=True)
    args = parser.parse_args()
    home = Path(os.environ.get('MC_TRANSLATE_HOME', '~/.cache/mc-translate')).expanduser().resolve()
    home.mkdir(parents=True, exist_ok=True)
    args.output.mkdir(parents=True, exist_ok=True)
    with (home / 'lock').open('a') as lock:
        fcntl.flock(lock, fcntl.LOCK_EX)
        start = time.monotonic()
        data = dict(name=None, version=None, license=None, source_sha256=None,
                    minecraft_version=MC, mc_translate_version=VERSION, peak_memory_bytes=None)
        with tempfile.TemporaryDirectory(dir=home) as d:
            try:
                translate(home, Path(d), args, data, start)
                return 0
            except (Refused, OSError, ValueError) as error:
                if any(args.output.iterdir()):
                    parser.error('Choose an empty output directory.')
                refusal = isinstance(error, Refused)
                data.update(status='refused' if refusal else 'error', message=str(error),
                            duration_seconds=round(time.monotonic() - start, 3))
                write_result(args.output, data)
                print(error, file=sys.stderr)
                return 3 if refusal else 1


if __name__ == '__main__':
    sys.exit(main())
