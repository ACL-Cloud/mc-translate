"""Trusted systemd service entry point. Record the whole cgroup, including javac and gcc."""
from pathlib import Path
import subprocess
import sys

group = Path('/sys/fs/cgroup') / Path('/proc/self/cgroup').read_text().strip().split('::')[-1].lstrip('/')
if int((group / 'memory.max').read_text()) > int(sys.argv[1]) << 30:
    sys.exit('Memory limit unavailable')
status = subprocess.run(sys.argv[3:]).returncode
Path(sys.argv[2]).write_text(str(int((group / 'memory.peak').read_text())))
sys.exit(status)
