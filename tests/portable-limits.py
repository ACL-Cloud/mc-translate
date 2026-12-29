"""Linux host check for the fallback. No plugin or compiler required."""
import json
import os
from pathlib import Path
import sys
import tempfile
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'tools'))
import translate

with tempfile.TemporaryDirectory() as folder:
    tmp = Path(folder)
    for name in ('kit', 'work', 'inputs'):
        (tmp / name).mkdir()
    cpus = sorted(os.sched_getaffinity(0))[:2]
    (tmp / 'measure.py').symlink_to(translate.TOOLS / 'measure.py')
    worker = tmp / 'worker.py'
    worker.write_text("""
import json, os, resource
from pathlib import Path
Path('state').write_text(json.dumps([
    os.readlink('/proc/self/ns/net'), sorted(os.sched_getaffinity(0)),
    resource.getrlimit(resource.RLIMIT_AS), resource.getrlimit(resource.RLIMIT_FSIZE),
    resource.getrlimit(resource.RLIMIT_NPROC)
]))
""")
    with patch.object(translate, 'TOOLS', tmp), patch.object(translate, 'user_systemd', return_value=False):
        assert translate.compile_plugin(tmp / 'kit', tmp, 0, (6, cpus, 10)) == 0, (tmp / 'log').read_text()
        net, actual, memory, size, tasks = json.loads((tmp / 'work/state').read_text())
        assert net != os.readlink('/proc/self/ns/net')
        assert actual == cpus and memory == [6 << 30] * 2
        assert size == [1 << 30] * 2 and tasks == [512, 512]
        assert int((tmp / 'peak').read_text()) > 0
        worker.write_text('import time; time.sleep(20)')
        assert translate.compile_plugin(tmp / 'kit', tmp, 0, (6, cpus, 1)) == 124
        print('Network namespace, affinity, rlimits, peak and timeout OK')
