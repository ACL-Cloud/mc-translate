"""Small offline regression tests. No Java, plugin execution or network."""
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / 'tools'))
import translate
import worker


class Portable(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory(dir=ROOT)
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.jar = self.root / 'file.jar'
        self.home = self.root / 'home'
        (self.home / 'kit').mkdir(parents=True)
        (self.home / 'kit/id').write_text('build1')
        self.env = patch.dict(os.environ, MC_TRANSLATE_HOME=str(self.home))
        self.env.start()
        self.addCleanup(self.env.stop)
        self.make('plugin.yml')

    def make(self, *names):
        with zipfile.ZipFile(self.jar, 'w') as archive:
            for n in names:
                archive.writestr(n, b'hello')

    def test_paths(self):
        for name in ('../escape', '/absolute', 'x/../../', 'C:/bad', 'a\\b', 'a//b'):
            self.make(name)
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, 'unsafe'):
                worker.normalize([self.jar], self.root)
        self.make('safe/item')
        normalized, = worker.normalize([self.jar], self.root)
        with zipfile.ZipFile(normalized) as archive:
            self.assertEqual(archive.read('safe/item'), b'hello')

    def test_combined_limits(self):
        for field, cap in [('MAX_ENTRIES', 1), ('MAX_BYTES', 9)]:
            with patch.object(worker, field, cap), self.assertRaises(ValueError):
                worker.normalize([self.jar, self.jar], self.root)

    def test_cli_refusal(self):
        output = self.root / 'result'
        rc = subprocess.run([ROOT / 'translate.sh', *([self.jar] * 17), '-o', output]).returncode
        self.assertEqual(rc, 3)
        self.assertEqual(json.loads((output / 'manifest.json').read_text())['status'], 'refused')
        subprocess.run(['sha256sum', '-c', 'SHA256SUMS'], cwd=output, check=True)

    def test_confinement_command(self):
        with patch.object(translate, 'user_systemd', return_value=True), patch.object(subprocess, 'run') as run:
            translate.compile_plugin(self.home / 'kit', self.root, 1, (6, [1, 2], 7))
        cmd = run.call_args.args[0]
        for arg in ('--unshare-all', '--clearenv', 'MemoryMax=6G', 'MemorySwapMax=0',
                    'RuntimeMaxSec=7', '1,2', 'bwrap', '/inputs/0.jar'):
            self.assertIn(arg, cmd)
        with patch.dict(os.environ, MC_TRANSLATE_CORES='0'), self.assertRaises(ValueError):
            translate.limits()

    def test_without_user_manager(self):
        with patch.object(translate, 'user_systemd', return_value=False), patch.object(subprocess, 'run') as run:
            translate.compile_plugin(self.home / 'kit', self.root, 1, (8, [2, 4], 13))
        cmd = run.call_args.args[0]
        self.assertEqual(cmd[:4], ['timeout', '--kill-after=3', '13', 'prlimit'])
        for arg in ('--as=8589934592', '--nproc=512', '--fsize=1073741824', 'taskset',
                    '2,4', 'maxrss', 'bwrap', '--unshare-all', '--clearenv', '--die-with-parent'):
            self.assertIn(arg, cmd)
        self.assertNotIn('systemd-run', cmd)

    def invoke(self, name, *extra):
        out = self.root / name
        with patch.object(sys, 'argv', list(map(str, ['translate', self.jar, *extra, '-o', out]))):
            rc = translate.main()
        return rc, json.loads((out / 'manifest.json').read_text())

    def test_failure_is_not_cached(self):
        def refuse(kit, tmp, *args):
            (tmp / 'work/refusal').write_text('Missing dependency.')
            return 3
        with patch.object(translate, 'compile_plugin', side_effect=refuse):
            rc, info = self.invoke('bad')
            self.assertEqual((rc, info['message']), (3, 'Missing dependency.'))
        with patch.object(translate, 'compile_plugin', return_value=124):
            self.assertEqual(self.invoke('timeout')[0], 1)
        self.assertFalse((self.home / 'cache').exists())

    def test_cache(self):
        def compiler(kit, tmp, *args):
            folder = tmp / 'work/build/out'
            folder.mkdir(parents=True)
            (folder / 'program').write_bytes(b'placeholder')
            (tmp / 'peak').write_text('123')
            return 0
        with patch.object(translate, 'compile_plugin', side_effect=compiler) as build:
            rc, first = self.invoke('one')
            self.assertEqual(rc, 0)
            self.assertEqual(first['source_sha256'], hashlib.sha256(self.jar.read_bytes()).hexdigest())
            self.jar = self.jar.rename(self.root / 'renamed.jar')
            self.assertEqual(self.invoke('one'), (0, first))
            self.assertEqual(self.invoke('two'), (0, first))
            self.assertEqual(build.call_count, 1)
            (self.home / 'cache' / first['cache_key'] / 'program').write_bytes(b'damaged')
            self.invoke('three')
            self.invoke('four', self.jar)
            (self.home / 'kit/id').write_text('build2')
            self.invoke('five')
            self.assertEqual(build.call_count, 4)


if __name__ == '__main__':
    unittest.main()
