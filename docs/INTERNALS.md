# Internals

Runs existing Bukkit/Spigot/Paper plugins on a Pumpkin (Rust) Minecraft server, without Java on that server.

- `crates/plugin-translate`: reads a plugin, reports what it needs, refuses it with a reason or compiles it
  ahead of time to one native program (GraalVM native-image, on our build machine only).
- `crates/bridge`: Pumpkin native plugin. Finds `plugins/*.jar`, asks the translation service once per change,
  starts the program confined, carries events, commands and operations over a Unix socket.
- `shim/`: the Bukkit API side compiled into the program. Base: MockBukkit (MIT, branch `upgrade/v26.4`,
  commit cb66132), patched by `shim/patch_mock.py`; `shim/src/nativehost` links it to the server.
- `tests/`: `scenario.py` plays the same actions on Paper (reference) and on the Rust server, `diff.py` compares.

## Portable build

`setup.sh` prepares a private kit in `MC_TRANSLATE_HOME` (default `~/.cache/mc-translate`).
It verifies the SHA-256 pins in `tools/portable.lock` before using downloaded artifacts,
uses Cargo.lock for Rust crates, builds the shim and Prep with GraalVM 25.0.2 and compiles
the Rust worker with the optional `portable` feature. The compiler targets x86-64-v2.
The build host supplies the OS packages and Cargo. The preparation step uses the network.
`--prepare-only` allows the trusted build steps to run for diagnostics even when runtime
prerequisites are missing. It still returns nonzero in that case. No plugin is needed for setup.

The public entry point is `translate.sh`. A lock serializes setup and compilation per home.
The caller supplies a trusted output path and regular files. The CLI snapshots at most
16 inputs and 256 MiB combined. The cache key includes the ordered input SHA-256 values,
the source and toolchain lock fingerprint, the package version and the Minecraft version.
Cache hits verify checksums and retain the original build measurements. Keep the installation,
cache and checkout private to the builder. Run setup again after changes.

With a user manager, each cache miss starts a transient systemd service with a cgroup memory ceiling, swap
disabled, CPU affinity and a wall time limit. The limit covers archive analysis and compilation.
The manifest records the cgroup's memory.peak in bytes (`peak_memory_metric=cgroup`).
A failed service does not retry outside systemd.

Without a user manager the launcher uses GNU timeout (three seconds to force termination),
prlimit (hard and soft address space per process, 1 GiB per file, 512 tasks per real UID,
no core dumps) and taskset on CPUs available to the caller. A parent cgroup must enforce
aggregate limits and swap policy. The manifest reports the largest process RSS observed
by getrusage in bytes (`maxrss`), including child measurements inside the PID namespace.
It is not the sum of concurrent processes. GraalVM 25.0.2's native launcher and libgraal
reserve large virtual regions. The fallback runs its Java driver with HotSpot and reserves
5 GiB of the address space budget for non-heap allocations (minimum heap 1 GiB).

Duration includes input staging and sandbox startup. A kill may leave memory unknown.
Both paths run bubblewrap with
private namespaces, an empty environment rebuilt from fixed settings, read-only system tools,
kit and inputs, ephemeral /tmp and a writable job directory. Missing isolation fails the job.
Never invoke the internal isolated-worker subcommand directly.

Inside the sandbox, `tools/worker.py` checks entry paths and repacks the central directory
before Rust and Java read it. Prep combines the checked descriptor CRC with the original
snapshot length so the runtime can identify the unchanged input JAR. Combined limits are 60,000 entries and 512 MiB expanded.
Top-level plugin metadata comes from paper-plugin.yml or plugin.yml. The optional license
field is self-declared. Unknown fields are null. A refused dependency refuses the entire group.
The portable build uses static metadata without the VM's recorded reflection traces or captured
libraries. Plugins that load extra classes at runtime may fail even when compilation succeeds.
The output is intended for a confined bridge. Never execute it directly on the build host.

Run `python3 -B -I tests/portable.py` for offline tests with synthetic archives and a simulated
compiler. Run `cargo test --locked -p plugin-translate --features portable` for Rust tests.
A native integration check requires a provisioned host and separately obtained plugin files.

## Test VM

The existing helpers (`vm.sh`, `cargo.sh`, `tests/*.sh`) still require a dedicated test machine.
Their defaults remain `/opt/mc-translate` and `/opt/mc-qa`. Override them with `MC_TRANSLATE_HOME`
and `MC_QA_HOME` for a relocated VM with matching env.sh and tools. Keep these paths separate
from the portable kit. The VM service continues to use its original systemd isolation.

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
