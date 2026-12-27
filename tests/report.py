#!/usr/bin/env python3
"""report.py > PLUGINS-90.md: the table of the frozen list from top100/list.json and top100/verdicts.json.
A verdict is written by a person who read the difference with Paper (diff.py) of a run of the NATIVE program: {key: [state, what was tried, what differs or why it fails]}, state = passe, partiel, équivalent or échec."""
import json, os, datetime
h = os.path.dirname(os.path.abspath(__file__)) + '/top100/'; l = json.load(open(h + 'list.json')); v = json.load(open(h + 'verdicts.json')); total = sum(e['servers'] for e in l)
sums = {}
for e in l: s = v.get(e['key'], ['à tester'])[0]; n, w = sums.get(s, (0, 0)); sums[s] = n + 1, w + e['servers']
part = lambda s: f"{sums.get(s, (0, 0))[0]} %, {sums.get(s, (0, 0))[1] / total * 100:.1f} % des serveurs"
now = datetime.datetime.now(datetime.timezone.utc).strftime('%d/%m/%Y %H:%M UTC')
print(f"""# Les 100 plugins les plus utilisés sur notre serveur sans Java

**{now} : {part('passe')} pondérés passent en programme natif, comparés à Paper en jeu.** Objectif : 90 %.

| État | Plugins | Part des serveurs |
|---|---|---|""")
for s in ['passe', 'partiel', 'équivalent', 'échec', 'à tester']:
    n, w = sums.get(s, (0, 0)); print(f"| {s} | {n} sur 100 | {w / total * 100:.1f} % |")
print("""
""" + open(h + 'state.md').read() + "\n" + open(h + 'method.md').read() + """
## Tableau

| Rang | Plugin | Version essayée | Serveurs | État | Essai et raison |
|---|---|---|---|---|---|""")
for e in l:
    s = v.get(e['key'], ['à tester', '', '']); print(f"| {e['rank']} | {e.get('name') or e['key']} | {e.get('version') or '-'} | {e['servers']} | {s[0]} | {' '.join(x for x in s[1:] if x).replace('|', '/')} |")
