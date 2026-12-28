#!/usr/bin/env python3
"""diff.py REFERENCE_DIR OTHER_DIR: what players saw on the two servers, after the action `mark`; only the differences are shown.
A line counts as the same when the other side shows it within two actions: servers answer a little sooner or later."""
import collections, json, os, re, sys

def norm(l):
    l = re.sub(r'[\u00a0\u202f]|\\u(?:00a0|202f)', ' ', l)
    if l.startswith(('SPAWN', 'SWARM', 'PAYLOAD', 'SOUND', 'HOLDS Item ', 'LABEL  ', 'RIDE unknown', 'RIDE Spider')): return ''
    # Shown only when saving takes long.
    if 'Please wait... saving schematic' in l: return ''
    # The test summoning something: the game's own command.
    if '[Server: Summoned new ' in l: return ''
    # Errors of the game's own commands, in the colours of each server.
    if '<--[HERE]' in l: l = re.sub(r'\^\[[\d;]*m', '', l)
    l = l.replace('26.4.1-91-3e9f980', 'BUILD').replace('26.4.1-91-native', 'BUILD').replace('^[m', '').replace('^[38;2;255;255;255m', '')
    l = re.sub(r'(?:\^\[[\d;]*m)+(\s+)(?=\^\[)', r'\1', l) # colour of a space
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
    l = re.sub(r'runs/top/(paper|dev|native)/', '', l); l = re.sub(r'(Mob ID: (?:\^\[[\d;]*m)*)\d+$', r'\1N', l)
    l = re.sub(r'(luckperms.net/editor/|ajlb-viewer.\S+id=)\w+', r'\1ID', l); l = re.sub(r'(Ping: (?:\^\[[\d;]*m)*)\d+$', r'\1N', l)
    l = re.sub(r'(per prediction \(avg.*\): (?:\^\[[\d;]*m)*)[\d.]+$', r'\1N', l)
    # A title centred around the time left, which depends on when the test ran.
    if '» Restarting in' in l: l = 'CHAT ' + re.sub(r'\d+[dhms]( and)? ?', '', l[5:]).strip()
    # Pictures drawn with coloured text move all the time.
    if l.count('38;2;') > 60: l = re.sub(r'38;2;[\d;]+m', '#', l)
    if l.startswith('SCORE'): l = re.sub(r'\b\d+\b', 'N', l)
    l = re.sub(r'\b\d+ blocks/sec', 'N blocks/sec', l) # speed, as the time taken
    l = re.sub(r'\b\d{1,2}:\d\d(:\d\d)?( ?[AP]M)?\b|\d{4}-\d\d-\d\d|\d+/\d+/\d+', 'TIME', l)
    l = re.sub(r'(?:\b|(?<=\dm))\d+(,\d{3})*(\.\d+)? ?(ms|MB|MiB|GB|secs?|seconds?|min|minutes?|s)\b', 'T', l)
    l = re.sub(r'\b(\d+[dhm] (and )?)+(?=T\b)', '', l) # a server that has been up for more than a minute
    if '(Last restart happened' in l: l = 'CHAT ' + l[5:].strip() # centred around it
    l = re.sub(r'(?:\b|(?<=\dm))T( T)+\b', 'T', l); l = re.sub(r'(January|December) \d+, \d{4}', 'DATE', l); l = re.sub(r'\bTIME [AP]M\b', 'TIME', l)
    # Colours that move along a text, and a name being typed.
    if l.startswith('TABLIST'): l = re.sub(r'>> \w*_?(?=N?alice|N?bob)', '>> ', re.sub(r'\^\[#', '', re.sub(r'\^\[Nm', '', re.sub(r'\d+', 'N', l))))
    if l.startswith('SCORE'): l = re.sub(r'name: (None|Some\("\w+"\))', '', l)
    l = re.sub(r'(\d+\.\d)\d+', r'\1', l)
    l = re.sub(r'(\d)\.0\b', r'\1', l).rstrip(); return '' if l in ('CHAT', 'LABEL TextDisplay') else re.sub(r'Usage: .*\[(\w+\|)+\w+\]$', lambda m: ''.join(sorted(m[0])), l)

def board(a):
    """A side board drawn again as it was, or taken away and put back within an action: only what is on the screen in the end counts."""
    if {l for x in a for g in x['got'].values() for l in g if l.startswith('BOARD at')} != {'BOARD at Sidebar'}: return
    last = {}
    for x in a:
        for n, got in x['got'].items():
            if not any(l.startswith('BOARD') for l in got): continue
            title, up = was = last.get(n, (None, False))
            for l in got:
                if l == 'BOARD removed': up = False
                elif l == 'BOARD at Sidebar': up = True
                elif l.startswith('BOARD '): title = l
            last[n] = title, up
            got[:] = [l for l in got if not l.startswith('BOARD')]
            if was != (title, up): got.append(f'{title} on screen' if up else 'BOARD removed')

def teams(got):
    """A team made in one go, or empty and then filled: the same names above the same heads."""
    out, at = [], None
    for l in got:
        m = re.match(r"TEAM (?:join (\[.*\])|(prefix='.*' suffix='.*?')(?: (\[.*\]))?)$", l)
        if not m: out.append(l); continue
        join, look, who = m.groups(); last = out[at] if at is not None else None
        if last is None and (join or who is None): out.append(l); continue
        if join: last[2] += [x for x in json.loads(join) if x not in last[2]]
        elif who is None: last[1] = look
        elif last and last[1] == look and set(last[2]) <= set(json.loads(who)): last[2] = json.loads(who)
        else: at = len(out); out.append(['TEAM', look, json.loads(who)])
    return [f'TEAM {l[1]} {json.dumps(l[2])}' if isinstance(l, list) else l for l in out]

def flat(t, style=()):
    """The pieces of a text as they are drawn, whatever way they are nested."""
    if isinstance(t, str): return [(t, style)] if t else []
    if isinstance(t, list): return [x for e in t for x in flat(e, style)]
    style = tuple(sorted({**dict(style), **{k: v for k, v in t.items() if k not in ('text', 'extra')}}.items(), key=str))
    return flat(t.get('text', ''), style) + flat(t.get('extra', []), style)

def lines(d):
    a = json.load(open(d + '/chat.json')); board(a)
    for x in a:
        for got in x['got'].values(): got[:] = ['PING motd ' + repr(flat(json.loads(l[10:]))) if l.startswith('PING motd ') else l for l in got]
    m = max([i for i, x in enumerate(a) if x['act'] == 'mark'], default=-1) + 1
    out = collections.defaultdict(list); shown = {}
    for i, x in enumerate(a[m:]):
        for n, got in x['got'].items():
            # One message of several lines or several messages: the same on the screen.
            got = teams(got)
            if 'fastasyncworldedit' in d: got = [l for l in got if not re.search(r'elapsed \(history: \d+ changed', re.sub(r'\^\[[\d;]*m', '', l))] # how long a copy took, told when it took more than a moment
            if 'imageframe' in d: got = [l for l in got if not re.search(r'is (being processed\.*$|currently queue)', re.sub(r'\^\[[\d;]*m', '', l))] # dots that move while a picture is prepared
            if 'discordsrv' in d: got = [re.sub(r'(code is )\d{4}', r'\1N', re.sub(r'online for \d+ minutes|Last update: .*', 'NOW', l)) for l in got] # a number drawn at random; the hour
            if d.rstrip('/').endswith('/plan'): got = [re.sub(r'(Activity Index +(?:\^\[[\d;]*m)?)[\d.]+', r'\1N', re.sub(r'((?:Playtime|Session)\s+(?:\^\[[\d;]*m)?)(?:\d+[hms] ?|T)+', r'\1T', l)) for l in got] # how long the test has lasted
            if 'instantrestock' in d: got = [l for l in got if 'What a Deal!' not in l] # an advancement of the game itself, which the server does not have yet
            if '/bluemap' in d: got = [l for l in got if not re.search(r'maps? .*(updated|pending updates|up to date)|progress:|updating region|ETA|render-thread', re.sub(r'\^\[\[[\d;]*m', '', l))] # how much is drawn so far
            if d.rstrip('/').endswith('/grim'): got = [re.sub(r'(with (?:\^\[[\d;]*m)*)\d+((?:\^\[[\d;]*m)* violations)', r'\1N\2', l) for l in got] # the robots' own clocks run late and fast on a busy machine, on both servers: how often is a matter of load, the kinds of violation stay compared
            if 'quickshop-hikari' in d: got = [l for l in got if not l.startswith('MINE done')] # the robot's own guess of the block it hit; the block is asked after it
            if 'multiverse-portals' in d or 'advancedportals' in d: got = [l for l in got if not l.startswith(('GOTO', 'MINE done'))] # where the robot was when it stopped walking, before or after the portal took it, and what it thinks of the block it clicked: its place is asked next, and the block is replaced next, which the server answers only when it was still there
            if 'betterrtp' in d: got = [re.sub(r'(Queue Available(?:\^\[[\d;]*m)*: )\d+', r'\1N', re.sub(r'(?:\b|(?<=\dm))x=-?\d+ y=-?\d+ z=-?\d+', 'x=N y=N z=N', l)) for l in got] # places drawn at random, and how many it has found so far
            if 'coreprotect' in d: got = [re.sub(r'\d+ items? in queue', 'N items in queue', re.sub(r'\d+\.\d+/m ago', 'N/m ago', re.sub(r'\(x-?\d\d?/y1[01]\d/z-?\d\d?/world\)', 'SPAWN', l))) for l in got] # joined at a random place around the first point
            if '/graves' in d: got = [re.sub(r'(\| ).*?3(\^\[[\d;]*m)?h.*|(\| ).*?2(\^\[[\d;]*m)?h.*59.*', '| 3h', l) if 'LABEL' in l else l for l in got] # what is left of three hours, to the second
            if '/citizens' in d: got = [re.sub(r'(^TEAM .*\[).*"ID".*\]', r'\1"ID"]', l).replace('["Bob", "Joe"]', '["Joe", "Bob"]') for l in got] # in any order, without the names the NPC no longer has
            if 'pvpmanager' in d: got = [re.sub(r'(BOSSBAR progress) .*|\d+ (min|sec)\w* ?', r'\1 ', l) for l in got] # time left of a protection
            if 'bettermodel' in d: # the bar tells each file of the pack, as fast as the machine goes; the hit box and its carrier follow a bone that moves
                got = [re.sub(r'BOSSBAR (name|progress).*', 'BOSSBAR of the pack', re.sub(r'(ENT Some\((?:Interaction|ItemDisplay)\).*x: \d+)[\d.]*(.*z: \d+)[\d.]*', r'\1\2', l)) for l in got]
                got = sorted(set(got))
            if 'dynmap' in d: got = [re.sub(r', y:\d+', ', y:N', re.sub(r'(?<![\d.])\d+(\.\d+)?', 'N', l)) if re.search('processed=|queue size|hit rate|msec/chunk|_spawn_', l) else l for l in got] # how much is drawn so far
            if 'viaversion' in d: got = [re.sub(r'(dump\.viaversion\.com/)\w+', r'\1ID', l) for l in got] # an address of its own for each report
            if '/gsit' in d and n != 'alice': got = [l for l in got if l != 'RIDE ArmorStand 0'] # the seat goes away in the same instant: nothing to see
            if 'libsdisguises' in d: got = [re.sub(r'^CHAT (?=.*Currently disguised)', 'ACTIONBAR ', re.sub(r'(§L§D|\\u00a7L\\u00a7D)(?:(?:§|\\u00a7)\w)+', r'\1ID', l)) for l in got] # the same, and hidden names drawn at random
            if 'viabackwards' in d or 'viarewind' in d: # entity number; place of the first entry, drawn at random; the same sentence sent whole or in parts
                got = [re.sub(r"^CHAT chat\.type\.text\['(\w+)', '(.*)'\]$", r"CHAT %s['<\1> \2']", re.sub(r'^(JOIN) \d+', r'\1', re.sub(r'^POS \[-?\d\.\d, .*', 'POS at the start', l))) for l in got]
                if x['act'] == 'join': got = [l for l in got if l != 'PLAYER seen'] # it joins at a random place 130 to 160 blocks from the others, at the limit of sight
            if 'clickvillagers' in d: got = [re.sub(r'^CHAT (?=.*picked up a villager)', 'ACTIONBAR ', l) for l in got] # the same
            if 'auraskills' in d: got = [re.sub(r'^CHAT (?=.*❤.* Mana)', 'ACTIONBAR ', l) for l in got] # above the hotbar for the player: the original server may send it as a chat message marked so, which the robot does not tell apart
            if 'tab-reborn' in d: got = [re.sub(r'(Time|Date) [^\\]*', 'CLOCK', re.sub(r'>> (\^\[[\d;]*m)*\w*_?', '>> TYPED', l)) if l.startswith('TABLIST') else l for l in got] # typed letter by letter, and time and date in turn, without end
            if 'lagfixer' in d: got = [re.sub(r'(?<=\dm)\d+(?![\d.])', 'N', l) if re.search('Chunks|Entities|Creatures|Items|Tile entities', l) else l for l in got] # what happens to live around the players
            if 'npc-plugin' in d: # hidden team names drawn at random; a name shown empty and filled in the same instant
                got = [re.sub(r'\["(?:(?:§|\\u00a7)\w)+"\]', '["ID"]', l) for l in got if not (re.fullmatch(r'LISTED \S+ ', l) and any(o.startswith(l) and o != l for o in got))]
            if 'lagfixer' in d: got = [re.sub(r'(?<=\dm)(?!0(\.0)?\^)\d+(\.\d+)?', 'N', l) if re.search('Tps|Mspt|Memory|Cpu', l) else l for l in got] # load of the machine
            if 'netherportals' in d: got = [re.sub(r'^(POS Ok\(Vec3 \{).*?(\}.*other)', r'\1 N \2', l) for l in got] # the portal made at the other end
            if 'multiverse' in d: got = [re.sub(r'^(POS .*x: 0.5, y: )[\d.]+(.*overworld)', r'\1N\2', l) for l in got] # the tree that stands at the first point of the world
            seen = [y for l in got for y in (['CHAT ' + z for z in l[5:].split('\\n')] if l.startswith('CHAT ') else [l])]
            for l in dict.fromkeys(map(norm, seen)):
                # Drawn again with nothing new on the screen: animations do it at their own pace.
                w = l.split(' ', 2)
                if w[0] in ('TABLIST', 'SCORE', 'LABEL') or 'with the command: /' in l and 'authme' in d: # said again every few seconds
                    if (n, l) in shown: continue
                    shown[n, l] = True
                if l: out[n].append((i, l))
    return [(x['who'], x['act']) for x in a[m:]], out

def compare(ref, other):
    """(lines seen on both, [(action, player, sign, line)])"""
    acts, a = lines(ref); acts2, b = lines(other); same, diff = 0, []
    if acts != acts2: diff.append((0, 'both', '-', 'NOT THE SAME ACTIONS: one of the two runs is of an older case'))
    for n in sorted(set(a) | set(b)):
        x, y = a.get(n, []), list(b.get(n, []))
        for i, l in x:
            j = next((k for k, (i2, l2) in enumerate(y) if l2 == l and (abs(i2 - i) <= 2 or l.startswith(('TABLIST', 'SCORE', 'LABEL')) or 'with the command: /' in l)), None)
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
