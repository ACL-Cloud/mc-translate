#!/usr/bin/env python3
"""diff.py REFERENCE_DIR OTHER_DIR: what players saw on the two servers, after the action `mark`; only the differences are shown.
A line counts as the same when the other side shows it within two actions: servers answer a little sooner or later."""
import collections, json, os, re, sys

def norm(l):
    if l.startswith(('SPAWN', 'SWARM', 'PAYLOAD', 'SOUND', 'HOLDS Item ', 'RIDE unknown')): return ''
    # Shown only when saving takes long.
    if 'Please wait... saving schematic' in l: return ''
    # Errors of the game's own commands, in the colours of each server.
    if '<--[HERE]' in l: l = re.sub(r'\^\[[\d;]*m', '', l)
    l = l.replace('26.4.1-91-3e9f980', 'BUILD').replace('26.4.1-91-native', 'BUILD').replace('^[m', '').replace('^[38;2;255;255;255m', '')
    # Names and ids made at random.
    l = re.sub(r'(§[0-9a-fk-or]){6,}|(?<![0-9a-f])[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{8,12}\b', 'ID', l)
    l = re.sub(r'(Unique id:\W+(?:\^\[[\d;]*m\W*)*ID\W+(?:\^\[[\d;]*m\W*)*?(?:\^\[[\d;]*m)?)[0-9a-f]{4}\b', r'\1ID', l)
    l = re.sub(r'\b([A-Z]\w+@)[0-9a-f]{5,8}\b', r'\1ID', l)
    l = re.sub(r'(/mv confirm )\d+', r'\1N', l)
    # Animals and mobs of the ground around the arena, which is not the same on both servers.
    e = re.match(r'ENT .*?x: (-?[\d.]+), y: (-?[\d.]+), z: (-?[\d.]+)', l)
    if e and not (85 <= float(e[1]) <= 120 and 95 <= float(e[2]) <= 125 and 85 <= float(e[3]) <= 120): return ''
    # What the grass and leaves cleared away left on the ground.
    if e and l.startswith('ENT Some(Item)') and not (96 <= float(e[1]) <= 108 and 96 <= float(e[3]) <= 108): return ''
    l = re.sub(r'runs/top/(paper|dev|native)/', '', l); l = re.sub(r'(Mob ID: \D*)\d+$', r'\1N', l)
    # A title centred around the time left, which depends on when the test ran.
    if '» Restarting in' in l: l = 'CHAT ' + re.sub(r'\d+[dhms]( and)? ?', '', l[5:]).strip()
    # Pictures drawn with coloured text move all the time.
    if l.count('38;2;') > 60: l = re.sub(r'38;2;[\d;]+m', '#', l)
    if l.startswith('SCORE'): l = re.sub(r'\b\d+\b', 'N', l)
    l = re.sub(r'\b\d{1,2}:\d\d(:\d\d)?( ?[AP]M)?\b|\d{4}-\d\d-\d\d|\d+/\d+/\d+', 'TIME', l)
    l = re.sub(r'(?:\b|(?<=\dm))\d+(,\d{3})*(\.\d+)? ?(ms|MB|MiB|GB|secs?|seconds?|min|minutes?|s)\b', 'T', l)
    l = re.sub(r'\bT( T)+\b', 'T', l); l = re.sub(r'(January|December) \d+, \d{4}', 'DATE', l); l = re.sub(r'\bTIME [AP]M\b', 'TIME', l)
    # Colours that move along a text, and a name being typed.
    if l.startswith('TABLIST'): l = re.sub(r'>> \w*_?(?=N?alice|N?bob)', '>> ', re.sub(r'\^\[#', '', re.sub(r'\^\[Nm', '', re.sub(r'\d+', 'N', l))))
    if l.startswith('SCORE'): l = re.sub(r'name: (None|Some\("\w+"\))', '', l)
    l = re.sub(r'(\d+\.\d)\d+', r'\1', l)
    l = re.sub(r'(\d)\.0\b', r'\1', l).rstrip(); return '' if l == 'CHAT' else l

def lines(d):
    a = json.load(open(d + '/chat.json')); m = max([i for i, x in enumerate(a) if x['act'] == 'mark'], default=-1) + 1
    out = collections.defaultdict(list); shown = {}
    for i, x in enumerate(a[m:]):
        for n, got in x['got'].items():
            # One message of several lines or several messages: the same on the screen.
            if 'betterrtp' in d: got = [re.sub(r'\bx=-?\d+ y=-?\d+ z=-?\d+', 'x=N y=N z=N', l) for l in got] # places drawn at random
            if 'pvpmanager' in d: got = [re.sub(r'(BOSSBAR progress) .*|\d+ (min|sec)\w* ?', r'\1 ', l) for l in got] # time left of a protection
            seen = [y for l in got for y in (['CHAT ' + z for z in l[5:].split('\\n')] if l.startswith('CHAT ') else [l])]
            for l in dict.fromkeys(map(norm, seen)):
                # Drawn again with nothing new on the screen: animations do it at their own pace.
                w = l.split(' ', 2)
                if w[0] in ('TABLIST', 'SCORE'):
                    if (n, l) in shown: continue
                    shown[n, l] = True
                if l: out[n].append((i, l))
    return [(x['who'], x['act']) for x in a[m:]], out

def compare(ref, other):
    """(lines seen on both, [(action, player, sign, line)])"""
    acts, a = lines(ref); _, b = lines(other); same, diff = 0, []
    for n in sorted(set(a) | set(b)):
        x, y = a.get(n, []), list(b.get(n, []))
        for i, l in x:
            j = next((k for k, (i2, l2) in enumerate(y) if l2 == l and (abs(i2 - i) <= 2 or l.startswith(('TABLIST', 'SCORE')))), None)
            if j is None: diff.append((i, n, '-', l))
            else: same += 1; y.pop(j)
        diff += [(i, n, '+', l) for i, l in y]
    return acts, same, sorted(diff, key=lambda d: (d[0], d[1], d[2] == '+'))

if __name__ == '__main__':
    acts, same, diff = compare(*sys.argv[1:3]); last = None
    for i, n, s, l in diff:
        if i != last: print('#', *(acts[i] if i < len(acts) else ('(after)',))); last = i
        print('  ', n, s, l[:int(os.environ.get('W', '230'))])
    print(f'{same} the same, {sum(d[2] == "-" for d in diff)} missing, {sum(d[2] == "+" for d in diff)} added')
