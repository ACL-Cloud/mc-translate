"""Small offline regression tests. No Java, plugin execution or network."""
import hashlib
import io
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

    @staticmethod
    def archive(**files):
        stream = io.BytesIO()
        with zipfile.ZipFile(stream, 'w', zipfile.ZIP_DEFLATED) as archive:
            for name, body in files.items():
                archive.writestr(name, body)
        return stream.getvalue()

    def test_nested_and_isolated(self):
        leaf = self.archive(**{'lib/Test.class': b'class', 'config.yml': b'config'})
        inner = self.archive(**{'more/another.JAR': leaf})
        self.jar.write_bytes(self.archive(**{'dir/core.jarinjar': inner}))
        other = self.root / 'other.jar'
        other.write_bytes(self.archive(**{'dir/core.jarinjar': leaf}))
        worker.normalize([self.jar, other], self.root)
        for index, count in enumerate([2, 1]):
            captures = list((self.root / 'captured' / str(index)).glob('lib-*.jar'))
            self.assertEqual(len(captures), count)
            with zipfile.ZipFile(max(captures, key=lambda p: len(p.name))) as jar:
                self.assertEqual(jar.read('config.yml'), b'config')
                self.assertEqual(jar.read('lib/Test.class'), b'class')

    def test_nested_refusals(self):
        deep = self.archive(item=b'hello')
        for _ in range(9):
            deep = self.archive(**{'deep.jar': deep})
        for payload, reason in [(deep, 'levels'), (self.archive(**{'../bad': b'x'}), 'unsafe')]:
            self.jar.write_bytes(self.archive(**{'test.jar': payload}))
            with self.assertRaisesRegex(ValueError, reason):
                worker.normalize([self.jar], self.root)
        inner = self.archive(item=b'a' * 4096)
        self.jar.write_bytes(self.archive(**{'test.jar': inner}))
        for field, cap in [('MAX_ENTRIES', 1), ('MAX_BYTES', len(inner) + 1)]:
            with patch.object(worker, field, cap), self.assertRaises(ValueError):
                worker.normalize([self.jar], self.root)

    def test_locked_libraries(self):
        inner = self.archive(item=b'embedded')
        self.jar.write_bytes(self.archive(**{'custom.bin': inner}))
        source = worker.digest(self.jar)
        bundle = self.root / source
        bundle.mkdir()
        library = bundle / 'lib-000.jar'
        library.write_bytes(self.archive(item=b'library'))
        manifest = bundle / 'index.json'

        def lock(name, expected):
            manifest.write_text(json.dumps({'nested': {name: expected},
                                            'jars': {library.name: worker.digest(library)}}))
            (self.root / 'sources.json').write_text(json.dumps({source: worker.digest(manifest)}))

        lock('custom.bin', '0' * 64)
        with self.assertRaisesRegex(ValueError, 'Nested archive checksum'):
            worker.normalize([self.jar], self.root, self.root)
        lock('missing.bin', '0' * 64)
        with self.assertRaisesRegex(ValueError, 'Missing pinned'):
            worker.normalize([self.jar], self.root, self.root)
        lock('custom.bin', hashlib.sha256(inner).hexdigest())
        worker.normalize([self.jar], self.root, self.root)
        self.assertEqual(len(list((self.root / 'captured/0').glob('lib-*.jar'))), 2)
        library.write_bytes(b'changed')
        with self.assertRaisesRegex(ValueError, 'Library checksum'):
            worker.normalize([self.jar], self.root, self.root)
        manifest.write_text('{}')
        with self.assertRaisesRegex(ValueError, 'Invalid library index'):
            worker.normalize([self.jar], self.root, self.root)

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
