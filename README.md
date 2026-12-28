# mc-translate

**Run Minecraft Java plugins on a Rust server, with no Java on that server.**

You drop an ordinary Bukkit, Spigot or Paper `.jar` in `plugins/`. mc-translate compiles it ahead of time into a native Linux program and
connects it to [mc-engine](https://github.com/ACL-Cloud/mc-engine), a Minecraft server written in Rust.

> [!WARNING]
> Work in progress. It is not ready for a server you care about. The build still expects our test machine layout.

## Where we are

**92 of the 100 most used plugins work, which is 96.8 % of installs of that list.** The goal is 90. On 26 December 2026 three small plugins worked.

LuckPerms, EssentialsX, WorldEdit, WorldGuard, ViaVersion, ProtocolLib, Citizens, MythicMobs, mcMMO, Geyser and others are in the list:
see **[COMPATIBILITY.md](COMPATIBILITY.md)** for every plugin, its proof, and what fails.

A plugin counts only when robot players get the same visible result as on a real Paper server, with the plugin running natively.

## How it works

```mermaid
flowchart LR
    J["plugin.jar"] --> T["Translator<br/>reads, checks, adapts"]
    T --> N["Native program<br/>(GraalVM native-image)"]
    S["Bukkit API layer<br/>(shim)"] --> N
    N <-->|"Unix socket"| B["Bridge<br/>(Rust plugin)"]
    B <--> E["mc-engine<br/>(Rust server)"]
```

1. **Translator** (`crates/plugin-translate`, Rust): reads the plugin, refuses it with a reason or compiles it. Java is needed here, on the
   build machine only.
2. **API layer** (`shim/`, Java compiled to native): the Bukkit API the plugin calls, linked to the real server.
3. **Adapters** (`adapters/`): small replacements for plugins that reach into the internals of the original server.
4. **Bridge** (`crates/bridge`, Rust): carries events, commands and operations between the program and the server, and confines the program.

We fix causes, not plugins: one fix in the shared layer often unlocks several plugins. More detail in [docs/INTERNALS.md](docs/INTERNALS.md).

## Known limits

- One server version at a time: Minecraft Java 26.4.1.
- Translating is heavy: up to 14 GiB of memory by default, and from minutes to about an hour for a group of large plugins.
- Plugins that create code at run time or replace the server's own code need an adapter, or do not work.
- Tested with robot players, for minutes at a time. Not yet with real players for days.
- Plugins that read the files of the world need `type = "anvil"` under `[world.chunk]` in `pumpkin.toml`.
- Fabric and Forge mods are not supported.

## Help wanted

- **BlueMap, Dynmap**: finish the maps of the native programs.
- **Paid plugins**: owners of Vulcan, HeadDatabase or Nexo can test their own copy.
- **Setup**: make the build and the tests run on any Linux machine, without our folder layout.
- **Your plugin**: open an issue with its name, version and download page.

Read [CONTRIBUTING.md](CONTRIBUTING.md) first. A failing test is as useful as a fix.

## License

[GPL-3.0](LICENSE), with third-party parts listed in [NOTICE.md](NOTICE.md). A translated plugin keeps the license of the original: translate
the files you are allowed to use, and share the result only if that license lets you.

Made by [ACLClouds](https://aclclouds.com). Not associated with Mojang, Microsoft, PaperMC or Pumpkin.
