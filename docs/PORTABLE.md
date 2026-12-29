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

## What is missing at runtime

`tools/prep/Prep.java` generates reflection metadata for plugin classes, known named
platform types and proxies. `tools/meta.py` adds static shim and event metadata.
A reference to a reflection API alone cannot tell us whether those rules suffice.

* SetHome 6.2 (Modrinth project 1apsbntF, release j33t7krR) is absent from the top 100.
  The integration test pins its SHA-256 separately. Its bundled Adventure code uses
  reflective lookups. No declared loader, library list, nested JAR or direct
  URLClassLoader reference was found. Original key `ee520916-972022`.
* LuckPerms Bukkit 5.5.95 uses BukkitLoaderPlugin and JarInJarClassLoader. The outer
  archive contains `luckperms-bukkit.jarinjar`. Prep reads top-level classes and captures,
  skipping that payload. The native build therefore lacks the implementation. Supply the
  embedded archive and the libraries selected by the configured storage and messaging
  backends before testing runtime behavior. Original key `8e8350b3-1509558`.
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
