"""Check the real classpath before Native Image, including resources and relocations."""
import hashlib
import io
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import zipfile


def probe():
    sys.path.insert(0, '/tools')
    import worker

    files = worker.normalize(['/inputs/0.jar'], Path('/work'))
    assert len(list(Path('captured/0').glob('lib-*.jar'))) == 15
    platform = ':'.join(['/kit/shim', *sorted(map(str, Path('/kit/libs').glob('*.jar')))])
    subprocess.run(['/kit/jdk/bin/java', '-XX:-UseJVMCICompiler', '-XX:+UseSerialGC',
                    '-Xmx3g', '-Dnativehost.originals=/inputs', '-Dadapters=/kit/adapters',
                    '-cp', '/kit/prep:' + platform, 'Prep', platform,
                    '/kit/shim/nativehost-renames.txt', 'ready', '/kit/captured', *files], check=True)
    with zipfile.ZipFile('ready/p0.jar') as jar:
        prefix = 'me/lucko/luckperms/'
        for name in ['bukkit/LPBukkitBootstrap', 'common/dependencies/DependencyRegistry',
                     'lib/adventure/text/Component', 'lib/adventure/platform/bukkit/BukkitAudiences',
                     'lib/caffeine/cache/Caffeine', 'lib/bytebuddy/ByteBuddy', 'lib/okio/Buffer',
                     'lib/okhttp3/OkHttpClient', 'lib/eventbus/EventBus', 'lib/commodore/Commodore']:
            assert prefix + name + '.class' in jar.namelist(), name
        assert 'org/h2/Driver.class' in jar.namelist()
        with zipfile.ZipFile(io.BytesIO(jar.read('nativehost-files/8e8350b3-1509558'))) as resources:
            for name in ['config.yml', 'luckperms_en.properties', prefix + 'schema/h2.sql']:
                assert resources.read(name)
        print('LuckPerms implementation, relocated libraries, H2 and resources OK')


if __name__ == '__main__' and sys.argv[1:] == ['--probe']:
    probe()
elif __name__ == '__main__':
    root = Path(__file__).resolve().parents[1]
    home = Path(os.environ.get('MC_TRANSLATE_HOME', '~/.cache/mc-translate')).expanduser()
    sample = next(x for x in json.loads((root / 'tests/top100/list.json').read_text())
                  if x['name'] == 'LuckPerms')
    with tempfile.TemporaryDirectory() as tmp:
        jar = Path(tmp) / '0.jar'
        subprocess.run(['curl', '--proto', '=https', '--proto-redir', '=https', '-fsSL',
                        '--retry', '3', sample['url'], '-o', jar], check=True)
        assert hashlib.sha256(jar.read_bytes()).hexdigest() == sample['sha256']
        cmd = ['bwrap', '--unshare-all', '--die-with-parent', '--new-session', '--clearenv',
               '--setenv', 'LANG', 'C.UTF-8', '--ro-bind', '/usr', '/usr', '--proc', '/proc',
               '--dev', '/dev', '--tmpfs', '/tmp', '--tmpfs', '/work', '--chdir', '/work',
               '--ro-bind', home / 'kit', '/kit', '--ro-bind', jar, '/inputs/0.jar',
               '--ro-bind', root / 'tools/worker.py', '/tools/worker.py',
               '--ro-bind', Path(__file__).resolve(), '/probe.py']
        for path in ['/bin', '/lib', '/lib64', '/etc/ld.so.cache']:
            if Path(path).exists():
                cmd.extend(['--ro-bind', path, path])
        subprocess.run([*cmd, '/usr/bin/python3', '-B', '-I', '/probe.py', '--probe'],
                       timeout=240, check=True)
