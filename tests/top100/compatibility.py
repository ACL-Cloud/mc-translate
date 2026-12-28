#!/usr/bin/env python3
"""Writes COMPATIBILITY.md from list.json and verdicts.json."""
import json, pathlib, re

here = pathlib.Path(__file__).parent
plugins = json.loads((here / "list.json").read_text())
verdicts = json.loads((here / "verdicts.json").read_text())
STATUS = {"passe": "works", "partiel": "partial", "équivalent": "replaced", "échec": "no"}
LABEL = {"works": "✅ works", "partial": "🟡 partial", "replaced": "🔁 replaced", "no": "❌ no", "todo": "⬜ not tested natively yet"}
NOTES = {
    "vulcan": "Paid plugin, no public file to test.",
    "headdatabase": "Paid plugin, no public file to test.",
    "nexo": "Paid plugin, no public file to test.",
    "entitylib-spigot": "A library, no plugin published under this name.",
    "vault2": "No plugin found under this name.",
    "itemnbtapi": "Loads and answers its commands. A plugin that depends on it still has to pass with this file.",
    "grim": "Same answers as Paper, being tested again: the robot fell through ground it had not received, and grim said so.",
    "discordsrv": "Loads and answers its commands. The Discord relay is not proven natively yet.",
    "vaultunlocked": "Loads and answers its commands. A plugin that depends on it still has to pass with this file.",
    "imageframe": "Same as Paper in development. The native program has to be built again.",
    "ajleaderboards": "Same as Paper in development, with a real leaderboard. The native program has to be built again.",
    "multiverse-portals": "Portals work. One difference left in the native program, to be built again.",
    "voidgen": "Same as Paper in development, with a real empty world. The native program has to be built again.",
}


def row(plugin):
    state, *text = verdicts.get(plugin["key"], [""])
    status, text = STATUS.get(state, "todo"), " ".join(text)
    found = [re.search(p, text) for p in (r"(\d+) actions? de robots", r"(\d+) résultats? identiques?", r"(\d+) Mio")]
    proof = [m and m[1] for m in found]
    note = NOTES.get(plugin["key"], "")
    if status == "works" and proof[1]:
        note = f"{proof[0] or '?'} player actions, {proof[1]} results identical to Paper, 0 different" + (f", {proof[2]} MiB in total" if proof[2] else "")
    return status, plugin["servers"], f"| {plugin['rank']} | {plugin['name']} | {plugin.get('version') or '-'} | {LABEL[status]} | {note} |"


rows = [row(p) for p in sorted(plugins, key=lambda p: p["rank"])]
total = sum(r[1] for r in rows)
summary = [f"| {LABEL[s]} | {sum(r[0] == s for r in rows)} | {100 * sum(r[1] for r in rows if r[0] == s) / total:.1f} % |"
           for s in LABEL if any(r[0] == s for r in rows)]
(here.parent.parent / "COMPATIBILITY.md").write_text(f"""# Plugin compatibility

The 100 most used Bukkit/Spigot/Paper plugins, listed on 26 December 2026 and never changed since. Most server counts come from
[bStats](https://bstats.org); seven plugins without a bStats page are estimated from public download numbers.

| Status | Plugins | Share of installs |
|---|---|---|
{chr(10).join(summary)}

**What "works" means.** Robot players play the same actions on a real Paper server and on ours, with the plugin running as a native
program and no Java. Messages, menus, inventories, blocks, positions, effects and sounds must be the same. It is not a promise that every
feature of the plugin works. Results come from development builds of [mc-engine](https://github.com/ACL-Cloud/mc-engine), and some were
measured with older builds than today's.

"Partial" is counted apart and never added to the total. This file is generated: run `tests/top100/compatibility.py`.

| Rank | Plugin | Version tested | Status | Proof or reason |
|---|---|---|---|---|
{chr(10).join(r[2] for r in rows)}
""")
