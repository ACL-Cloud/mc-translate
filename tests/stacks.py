"""stacks.py: the useful frames of /tmp/bt.txt."""
import re
for x in open('/tmp/bt.txt').read().split('\nThread '):
    h = x.split('\n')[0]
    fr = [re.sub(r'^#(\d+) +(0x\w+ in )?', r'\1 ', l)[:200] for l in x.split('\n') if l.startswith('#')]
    fr = [f for f in fr if re.search('pumpkin|plugin', f)]
    if len(fr) > 1 or 'plugins-' in h or 'native-wit' in h: print('##', h[:90]); print('\n'.join(fr[:22]))
