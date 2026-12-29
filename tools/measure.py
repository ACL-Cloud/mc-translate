"""Measure the isolated child, outside its writable mount namespace."""
from pathlib import Path
import resource
import subprocess
import sys

mode, gib, output, *command = sys.argv[1:]
limit = int(gib) << 30
if mode == 'cgroup':
    group = Path('/sys/fs/cgroup') / Path('/proc/self/cgroup').read_text().strip().split('::')[-1].lstrip('/')
    if int((group / 'memory.max').read_text()) > limit:
        sys.exit('Memory limit unavailable')
elif mode != 'maxrss' or resource.getrlimit(resource.RLIMIT_AS) != (limit, limit):
    sys.exit('Address space limit unavailable')

status = subprocess.run(command).returncode
peak = (int((group / 'memory.peak').read_text()) if mode == 'cgroup'
        else resource.getrusage(resource.RUSAGE_CHILDREN).ru_maxrss * 1024)
Path(output).write_text(str(peak))
sys.exit(status)
