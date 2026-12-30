# Portable builds on Linux

Only the build is tested here. A successful build proves that Native Image linked an
executable. The tests never launch it. Gameplay results in `tests/top100/verdicts.json`
come from a different installation.

## Reproduce

Use the packages in the [README](../README.md) and a private build account. These
commands assume a parent CI scope, no user manager, and twelve available logical CPUs.

```bash
export MC_TRANSLATE_MEMORY_GIB=10 MC_TRANSLATE_CORES=12 MC_TRANSLATE_SECONDS=2400
./setup.sh
python3 -B -I tests/portable-limits.py
python3 -B -I tests/portable-real.py
```

The first test substitutes a probe for the worker and checks the network namespace,
CPU affinity, memory, process and file limits, a nonzero RSS and a one-second timeout.
The second downloads pinned public inputs, rejects a synthetic non-plugin JAR (exit 3),
and checks each sample in two fresh output directories. It verifies ELF magic, metadata,
checksums and a cache hit on the second invocation. For cold measurements start with
a fresh `MC_TRANSLATE_HOME` before setup. A cache hit retains the original measurements.

## Cold builds on PBS, 2026-12-29

Kit `a8c67abc1ebd13b73ef719e365ca5bb08f5fb7b1b9a6f6600517995d999ccd56`.
The same kit and flags were used for all three builds, one at a time.
Peak RSS is the largest process measurement, not aggregate memory.

| Input | Seconds | Peak RSS (bytes) | Second directory |
| --- | ---: | ---: | --- |
| SetHome 6.2 | 125.411 | 4,748,718,080 | Cache hit |
| LuckPerms Bukkit 5.5.95 | 194.822 | 4,951,736,320 | Cache hit |
| EssentialsX 2.22.1 | 129.270 | 6,140,370,944 | Cache hit |

## Nested archives and startup libraries

Run `python3 -B -I tests/portable.py` for offline regression tests. After setup,
`python3 -B -I tests/portable-nested.py` fetches the pinned LuckPerms sample, runs
the worker normalization and Prep in a network namespace and checks the actual
classes and resources in the prepared JAR. It never starts the plugin.

The portable worker recursively stages embedded `.jar` and `.jarinjar` entries
(case insensitive) as libraries of their containing input. No plugin loader runs.
The outer JAR remains the server input. Limits apply across the entire job,
including expanded libraries (60,000 entries, 512 MiB, at most eight nested levels).
Each level uses the same path, size, duplicate and ZIP checks. Unknown plugins
receive no external downloads. Their nested content is covered by the input
digest used for the cache, without independent publisher verification.

For reviewed inputs, add `tools/libraries/<original-jar-sha256>.json` and rerun
setup. The `nested` map pins exact top-level paths to SHA-256, including archives
with custom extensions. The `libraries` map pins Maven Central coordinates to
SHA-256 and optionally maps package prefixes under `relocate`. Include the pinned
jar-relocator 1.7 coordinate when using relocation. Only setup fetches these
artifacts and runs the relocator. It hashes the resulting files and indexes them
by input digest. Translation checks the index, prepared files and pinned payload
offline. The setup fingerprint covers the lock files and worker code.

The LuckPerms Bukkit 5.5.95 lock uses checksums from its Dependency enum for
the six global dependencies, four Bukkit dependencies, three relocation tools
and the default H2 driver. Optional storage and messaging backends need their own
review. Compiling these classes does not establish that the plugin's dynamic
loader, file cache or reflection paths work under Native Image.

## Isolated gameplay procedure (unverified)

Use a disposable network namespace with loopback only, no JDK, and one writable
server directory per plugin. Check the engine's `crates/pumpkin-plugin-wit/v0.2`
against `crates/bridge/wit` (matching tree at mc-engine 33c7c7ee5). Build the
bridge with `cargo build --locked -j2 -p plugin-bridge --features dev`, copy
`libplugin_bridge.so` to `plugins/plugin_bridge.so` and place the original verified
JAR there. Keep the verified result outside the writable server directory.
Set `PLUGIN_BRIDGE_PROGRAM` to its absolute program path with sibling shared
libraries. This selects the confined native launcher. Keep Landlock enabled.
The bridge opens `plugins/.translated/link` and passes the socket and JAR paths.

Use the native settings from `tests/scenario.py` with `[networking.java]` address
`127.0.0.1:25611`, Bedrock, telemetry and update checks off. The scenario script
itself binds all interfaces and clears its output directory on entry. Start the
engine directly for a persistence test. Drive the repository robot with
`MODE=ctl SERVER=127.0.0.1:25611 NAME=alice`. Check a saved home and teleport
for SetHome and EssentialsX, then a group and inherited permission for LuckPerms.
Stop cleanly, reuse the same server directory, reconnect with the same name and
verify the saved values before any cleanup steps in the scenarios.

## What is missing at runtime

`tools/prep/Prep.java` generates reflection metadata for plugin classes, known named
platform types and proxies. `tools/meta.py` adds static shim and event metadata.
A reference to a reflection API alone cannot tell us whether those rules suffice.

* SetHome 6.2 (Modrinth project 1apsbntF, release j33t7krR) is absent from the top 100.
  The integration test pins its SHA-256 separately. Its bundled Adventure code uses
  reflective lookups. No declared loader, library list, nested JAR or direct
  URLClassLoader reference was found. Original key `ee520916-972022`.
* LuckPerms Bukkit 5.5.95 uses BukkitLoaderPlugin and JarInJarClassLoader. The outer
  archive contains `luckperms-bukkit.jarinjar`. The original measurements above predate
  the nested archive worker and startup library lock. Test the default H2 configuration
  first. Original key `8e8350b3-1509558`.
  Prep recognizes the 5.5.95 event factory by SHA-256. It emits 42 implementations
  from the dispatcher list and inherited `@Param` getters, replacing Byte Buddy
  with direct constructor calls. These conventions are specific to LuckPerms.
  Failed dispatch also affects command list refresh and auto-op when enabled.
  Offline JVM check with the kit JDK on PATH and a local copy of the pinned JAR:
  `bash tests/luckperms-events.sh /path/to/LuckPerms.jar /path/to/kit/libs`.
* EssentialsX 2.22.1 reports plugin name Essentials. No declared loader, library list,
  nested JAR or direct URLClassLoader reference was found. Enchantments, MaterialUtil
  and VersionUtil use reflection. Check these paths in a rehearsal. Original key
  `7d045ba9-4825842`.

## Regenerate without the original VM

This is a recipe for a separate, disposable test environment. The portable CLI does
not perform a rehearsal. Keep downloads, rehearsal and offline compilation separate.

1. Use the same pinned JARs, GraalVM, shim, API and adapters. Store reviewed dependency
   coordinates, source URLs and SHA-256 values under `tools/rehearsal/<source-sha256>/`.
   Download and verify during trusted setup. For LuckPerms extract the nested payload
   from the verified archive in isolation. Keep third-party binaries outside Git.
2. Stage libraries under `captured/<key>/`. The key is the lowercase hexadecimal CRC32
   of paper-plugin.yml (otherwise plugin.yml), a hyphen and the decimal **original**
   archive length. Verify SHA-256 separately. Use `lib-*.jar` for libraries whose resources
   must be kept. Prep also imports other JAR classes and generated .class files.
   Fetch.java handles declared dependencies but can execute a plugin's loader. Keep it
   out of trusted setup and out of the offline compiler.
3. In an isolated test installation with the bridge, generate the prepared classpath
   with Prep. Follow `tests/devprog.sh` for the JVM launch of nativehost.Main, passing
   the bridge arguments, `-Dnativehost.capture=<scratch>/captured` and
   `-agentlib:native-image-agent=config-output-dir=<scratch>/agent`. Use prefilled
   dependency caches and no network. Replay the relevant scripts in `tests/top100/cases/`
   or the SetHome commands from `tests/homes.json`. Keep inputs and captures separate per
   version. Re-run Prep after collecting dynamically loaded classes.
4. Review the agent's reachability-metadata.json. Filter it through `tools/meta.py`
   in place of setup's empty base.json. The filter keeps shared platform entries.
   Review plugin-specific omissions separately. Version only sanitized metadata and
   pins, never raw logs, player data or server configuration. Include these files under
   tools/ in the kit fingerprint and copy verified captures into the staging kit before
   installation. Changing an installed kit in place leaves stale cache keys.
5. Compare isolated native runs with and without each set of metadata and libraries,
   using identical actions and a Paper reference. Only that comparison establishes
   which reflection traces are essential for the tested paths.

## Top 100 inventory

Run `python3 -B -I tests/top100/portable-audit.py` to download public inputs from
the test list, verify SHA-256 and inspect them in a network namespace without running
Java. Geyser's moving URL is resolved to 2.13.0 build 1357 by its listed hash.
Names below are keys in list.json. This inventory covers the selected descriptor
(Paper first) and outer classes. It cannot see configuration-dependent downloads.

* **Declared libraries** (`libraries:`). Resolve and pin for auraskills, authme,
  citizens, coreprotect, economyshopgui, lagfixer, mythicmobs, playerpoints and pvpmanager.
* **Paper loader** (`loader:`). Inspect the loader's chosen classpath for bettermodel,
  fancyholograms, huskhomes, npc-plugin-by-oliverhd and zmenu.
* **Nested implementation**. LuckPerms contains LPBukkitBootstrap and DependencyRegistry
  inside the 1,468,345-byte payload, SHA-256
  `26d97c270f146f43104e3dd30b0650a82bfce2f39d3a3a215dea16be998404a9`.
* **URLClassLoader references outside the preceding groups**. Rehearsal candidates are
  ajleaderboards, authmereloaded-fork, axgraves, axtrade, betterteams, bluemap,
  deluxemenus, discordsrv, dynmap, floodgate, geyser-spigot, gravesx, imageframe, interactivechat,
  inventoryrollbackplus, libsdisguises, mcmmo, pl-hide, placeholderapi, plan,
  protocollib, quickshop-hikari, skript-reflect and votingplugin. These may be
  references in optional or bundled code. A reference does not prove a missing JAR.
* **No pinned input** for vulcan, headdatabase, nexo, entitylib-spigot and vault2.
* **Reflection**. Of 95 verified archives, 88 reference java/lang/reflect/ in outer
  class bytes. The seven without this marker are essentialsxchat, essentialsxprotect,
  essentialsxspawn, multiverse-netherportals, multiverse-portals, simpletpa and viarewind.
  This scan cannot detect every reflective call or shared shim requirement.
