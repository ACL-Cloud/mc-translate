# plugin-translate

Runs existing Bukkit/Spigot/Paper plugins on a Pumpkin (Rust) Minecraft server, without Java on that server.

- `crates/plugin-translate`: reads a plugin, reports what it needs, refuses it with a reason or compiles it
  ahead of time to one native program (GraalVM native-image, on our build machine only).
- `crates/bridge`: Pumpkin native plugin. Finds `plugins/*.jar`, asks the translation service once per change,
  starts the program confined, carries events, commands and operations over a Unix socket.
- `shim/`: the Bukkit API side compiled into the program. Base: MockBukkit (MIT, branch `upgrade/v26.4`,
  commit cb66132), patched by `shim/patch_mock.py`; `shim/src/nativehost` links it to the server.
- `tests/`: `scenario.py` plays the same actions on Paper (reference) and on the Rust server, `diff.py` compares.

Development runs on the test machine: `vm.sh` copies the sources, `tests/nat.sh` builds, `tests/bg.sh` runs in the background.
