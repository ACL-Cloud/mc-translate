# Internals

Runs existing Bukkit/Spigot/Paper plugins on a Pumpkin (Rust) Minecraft server, without Java on that server.

- `crates/plugin-translate`: reads a plugin, reports what it needs, refuses it with a reason or compiles it
  ahead of time to one native program (GraalVM native-image, on our build machine only).
- `crates/bridge`: Pumpkin native plugin. Finds `plugins/*.jar`, asks the translation service once per change,
  starts the program confined, carries events, commands and operations over a Unix socket.
- `shim/`: the Bukkit API side compiled into the program. Base: MockBukkit (MIT, branch `upgrade/v26.4`,
  commit cb66132), patched by `shim/patch_mock.py`; `shim/src/nativehost` links it to the server.
- `tests/`: `scenario.py` plays the same actions on Paper (reference) and on the Rust server, `diff.py` compares.

Our own helper scripts (`vm.sh`, `cargo.sh`, `tests/*.sh`) expect a dedicated Linux test machine with everything under
`/opt/mc-translate` and the test library `tests/qalib.py` in `/opt/mc-qa`. Making this run anywhere is a good first contribution.

## Adapters (`adapters/NAME/`)

Classes that replace the part of a plugin tied to the internals of the original server. `adapter.txt` says when and how:

| Rule | Meaning |
|---|---|
| `root PATH` | the plugin holds a class ending in PATH, whatever it was relocated to; `ROOT` in the sources is that prefix |
| `needs CLASS` / `unless CLASS` | applies only when the plugin has / does not have the class |
| `drop PREFIX` | removes the plugin's own classes |
| `property KEY=VALUE` | system property of the program |
| `presents GAME API PAPER` | version announced to this plugin only |
| `classpath CLASS` | classes compiled against another jar of the group |
| `views TYPE CLASS` | `instanceof TYPE` and casts to TYPE go through `CLASS.view(Object)` |

## What runs where

- The runtime's libraries (`libawt.so`, ...) are delivered beside the program, line `file NAME SIZE SUM` of the service.
- `PLUGIN_TRANSLATE_MEMORY` (GiB, 14): memory of one translation. More than about eight large plugins at once do not fit.
- `PLUGIN_BRIDGE_PROGRAM`, `PLUGIN_BRIDGE_MEMORY_MB` (256): program and heap on the server side.
- An operation asked to the server fails after 20 s. A chunk asked by a plugin stays loaded 10 s (`held.rs`).
- The program writes in `plugins/`, `world/`, `commands.yml` and the folders of `sandbox::OWN` only.
- `crates/bridge/wit` must be the files of the engine it is loaded by: a plugin built with others is refused at start.
