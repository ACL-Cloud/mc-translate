# Contributing

Thank you for helping. Issues and pull requests are welcome in English or French.

## Report a plugin

Give its name, version, download page, what you did, what happens on Paper and what happens here. Do not attach the `.jar`.

## Send a change

1. Fix the shared layer (`shim/`, `crates/bridge`) when you can. Write an adapter only when the plugin uses server internals.
2. Add or extend the test in `tests/top100/cases/`. It must exercise the main function of the plugin. Two identical refusals prove nothing.
3. Compare with Paper: same actions, same visible result (`tests/scenario.py`, then `tests/diff.py`).
4. Never change a test to hide a difference. If something is not covered, say so.
5. Run `tests/top100/compatibility.py` when a verdict changes.

## Rules for code

- **Write it yourself, or use code under a compatible license and name it in `NOTICE.md`.** No decompiled Minecraft code and no decompiled
  plugin code. Public documentation, interfaces and observed behaviour are fine.
- No plugin files, no translated plugins, no Mojang files, no tokens.
- Commit messages follow Conventional Commits: `fix(bridge): keep the item a plugin gives`.
- Your contribution is published under GPL-3.0.

Problems of the server itself, without any plugin, belong to [mc-engine](https://github.com/ACL-Cloud/mc-engine/issues).
