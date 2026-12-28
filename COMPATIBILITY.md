# Plugin compatibility

The 100 most used Bukkit/Spigot/Paper plugins, listed on 26 December 2026 and never changed since. Most server counts come from
[bStats](https://bstats.org); seven plugins without a bStats page are estimated from public download numbers.

| Status | Plugins | Share of installs |
|---|---|---|
| ✅ works | 92 | 96.8 % |
| 🟡 partial | 1 | 1.3 % |
| ❌ no | 5 | 1.3 % |
| ⬜ not tested natively yet | 2 | 0.5 % |

**What "works" means.** Robot players play the same actions on a real Paper server and on ours, with the plugin running as a native
program and no Java. Messages, menus, inventories, blocks, positions, effects and sounds must be the same. It is not a promise that every
feature of the plugin works. Results come from development builds of [mc-engine](https://github.com/ACL-Cloud/mc-engine), and some were
measured with older builds than today's.

"Partial" is counted apart and never added to the total. This file is generated: run `tests/top100/compatibility.py`.

| Rank | Plugin | Version tested | Status | Proof or reason |
|---|---|---|---|---|
| 1 | LuckPerms | v5.5.95-bukkit | ✅ works | 19 player actions, 23 results identical to Paper, 0 different, 423 MiB in total |
| 2 | ViaVersion | 5.13.3-SNAPSHOT+1184 | ✅ works | 7 player actions, 16 results identical to Paper, 0 different, 420 MiB in total |
| 3 | PlaceholderAPI | 2.12.3 | ✅ works | 12 player actions, 32 results identical to Paper, 0 different, 487 MiB in total |
| 4 | packetevents | 2.15.1+spigot | ✅ works | 11 player actions, 117 results identical to Paper, 0 different, 506 MiB in total |
| 5 | EssentialsX | 2.22.1 | ✅ works | 62 player actions, 120 results identical to Paper, 0 different, 434 MiB in total |
| 6 | WorldEdit | 7.4.7-beta-01 | ✅ works | 46 player actions, 68 results identical to Paper, 0 different, 443 MiB in total |
| 7 | Floodgate | - | ✅ works | 14 player actions, 34 results identical to Paper, 0 different, 589 MiB in total |
| 8 | ViaBackwards | 5.13.3-SNAPSHOT+696 | ✅ works | 13 player actions, 26 results identical to Paper, 0 different, 472 MiB in total |
| 9 | WorldGuard | 7.0.22 | ✅ works | 25 player actions, 42 results identical to Paper, 0 different, 429 MiB in total |
| 10 | SkinsRestorer | 15.12.7 | ✅ works | 9 player actions, 47 results identical to Paper, 0 different, 431 MiB in total |
| 11 | TAB Reborn | 6.3.0 | ✅ works | 10 player actions, 82 results identical to Paper, 0 different, 522 MiB in total |
| 12 | Chunky | 1.5.123 | ✅ works | 15 player actions, 30 results identical to Paper, 0 different, 464 MiB in total |
| 13 | Geyser-Spigot | - | ✅ works | 16 player actions, 40 results identical to Paper, 0 different, 553 MiB in total |
| 14 | Multiverse-Core | 5.9.0 | ✅ works | 20 player actions, 43 results identical to Paper, 0 different, 475 MiB in total |
| 15 | ProtocolLib | 5.4.0 | ✅ works | 10 player actions, 25 results identical to Paper, 0 different, 485 MiB in total |
| 16 | Vault | 1.7.3 | ✅ works | 10 player actions, 25 results identical to Paper, 0 different, 484 MiB in total |
| 17 | ItemNBTAPI | 2.16.2 | ✅ works | 11 player actions, 9 results identical to Paper, 0 different, 434 MiB in total |
| 18 | SimpleVoiceChat | bukkit-2.6.28 | ✅ works | 11 player actions, 48 results identical to Paper, 0 different, 492 MiB in total |
| 19 | FastAsyncWorldEdit | 2.16.3 | ✅ works | 24 player actions, 35 results identical to Paper, 0 different, 438 MiB in total |
| 20 | CoreProtect | 25.0 | ✅ works | 20 player actions, 65 results identical to Paper, 0 different, 462 MiB in total |
| 21 | EssentialsXSpawn | 2.22.1 | ✅ works | 9 player actions, 8 results identical to Paper, 0 different, 513 MiB in total |
| 22 | GSit | 3.9.0 | ✅ works | 16 player actions, 22 results identical to Paper, 0 different, 402 MiB in total |
| 23 | Grim | 2.3.75-75ee45e | 🟡 partial | Same answers as Paper. Being tested again with robots that cheat. |
| 24 | Skript | 2.17.2 | ✅ works | 14 player actions, 28 results identical to Paper, 0 different, 425 MiB in total |
| 25 | EssentialsXChat | 2.22.1 | ✅ works | 6 player actions, 11 results identical to Paper, 0 different, 422 MiB in total |
| 26 | DecentHolograms | 2.10.2 | ✅ works | 15 player actions, 42 results identical to Paper, 0 different, 418 MiB in total |
| 27 | Citizens | - | ✅ works | 16 player actions, 49 results identical to Paper, 0 different, 427 MiB in total |
| 28 | Npc Plugin by OliverHD | 2.13.0 | ✅ works | 17 player actions, 76 results identical to Paper, 0 different, 418 MiB in total |
| 29 | BlueMap | 5.31-spigot | ✅ works | 15 player actions, 10 results identical to Paper, 0 different, 531 MiB in total |
| 30 | DeluxeMenus | 1.14.1-Release | ✅ works | 18 player actions, 25 results identical to Paper, 0 different, 497 MiB in total |
| 31 | AuthMe | 6.1.0 | ✅ works | 15 player actions, 51 results identical to Paper, 0 different, 508 MiB in total |
| 32 | DiscordSRV | 1.30.6 | ✅ works | 21 player actions, 38 results identical to Paper, 0 different, 451 MiB in total |
| 33 | FancyHolograms | 2.13.0 | ✅ works | 15 player actions, 45 results identical to Paper, 0 different, 476 MiB in total |
| 34 | ViaRewind | 4.2.2-SNAPSHOT+408 | ✅ works | 13 player actions, 26 results identical to Paper, 0 different, 491 MiB in total |
| 35 | InvseePlusPlus | v0.31.25 | ✅ works | 10 player actions, 11 results identical to Paper, 0 different, 417 MiB in total |
| 36 | VaultUnlocked | 2.21.1 | ✅ works | 10 player actions, 19 results identical to Paper, 0 different, 427 MiB in total |
| 37 | MythicMobs | 5.14.0 | ✅ works | 14 player actions, 41 results identical to Paper, 0 different, 507 MiB in total |
| 38 | ImageFrame | 2026.1.7 | ✅ works | 21 player actions, 29 results identical to Paper, 0 different, 425 MiB in total |
| 39 | ajLeaderboards | 2.11.0 | ✅ works | 23 player actions, 52 results identical to Paper, 0 different, 438 MiB in total |
| 40 | Multiverse-Inventories | 5.3.7 | ✅ works | 13 player actions, 22 results identical to Paper, 0 different, 488 MiB in total |
| 41 | GriefPrevention-legacy | 16.18.8 | ✅ works | 20 player actions, 17 results identical to Paper, 0 different, 481 MiB in total |
| 42 | ItemEdit by Emanon | 4.0.2 | ✅ works | 22 player actions, 28 results identical to Paper, 0 different, 472 MiB in total |
| 43 | Instantrestock | 2.6.8 | ✅ works | 17 player actions, 9 results identical to Paper, 0 different, 401 MiB in total |
| 44 | SkBee | 3.26.0 | ✅ works | 11 player actions, 57 results identical to Paper, 0 different, 444 MiB in total |
| 45 | Multiverse-Portals | 5.3.0 | ✅ works | 20 player actions, 24 results identical to Paper, 0 different, 468 MiB in total |
| 46 | VoidGen | 2.4.0 | ✅ works | 14 player actions, 22 results identical to Paper, 0 different, 396 MiB in total |
| 47 | ClickVillagers | paper-1.6.4 | ✅ works | 12 player actions, 15 results identical to Paper, 0 different, 416 MiB in total |
| 48 | InventoryRollbackPlus | 1.8.6 | ✅ works | 14 player actions, 31 results identical to Paper, 0 different, 429 MiB in total |
| 49 | EconomyShopGUI | 7.4.0 | ✅ works | 10 player actions, 25 results identical to Paper, 0 different, 484 MiB in total |
| 50 | Shopkeepers | - | ✅ works | 32 player actions, 29 results identical to Paper, 0 different, 389 MiB in total |
| 51 | PlayerKits 2 | 1.25.2 | ✅ works | 19 player actions, 32 results identical to Paper, 0 different, 491 MiB in total |
| 52 | BetterRTP | 3.7.4 | ✅ works | 10 player actions, 72 results identical to Paper, 0 different, 534 MiB in total |
| 53 | MiniMOTD | 2.2.5 | ✅ works | 4 player actions, 12 results identical to Paper, 0 different, 475 MiB in total |
| 54 | LibsDisguises | v26.12.15 | ✅ works | 11 player actions, 117 results identical to Paper, 0 different, 506 MiB in total |
| 55 | Vulcan | - | ❌ no | Paid plugin, no public file to test. |
| 56 | PlayerPoints | 3.3.5 | ✅ works | 12 player actions, 36 results identical to Paper, 0 different, 473 MiB in total |
| 57 | AuraSkills | 2.4.2 | ✅ works | 16 player actions, 77 results identical to Paper, 0 different, 414 MiB in total |
| 58 | AxGraves | 1.34.0 | ✅ works | 8 player actions, 19 results identical to Paper, 0 different, 466 MiB in total |
| 59 | HeadDatabase | - | ❌ no | Paid plugin, no public file to test. |
| 60 | Plan | 5.9+build.3986 | ✅ works | 8 player actions, 41 results identical to Paper, 0 different, 468 MiB in total |
| 61 | Nexo | - | ❌ no | Paid plugin, no public file to test. |
| 62 | QuickShop-Hikari | 6.3.0.6 | ✅ works | 27 player actions, 97 results identical to Paper, 0 different, 535 MiB in total |
| 63 | TAB-Bridge | 6.2.4 | ✅ works | 10 player actions, 19 results identical to Paper, 0 different, 391 MiB in total |
| 64 | WorldGuard Extra Flags | 4.2.4 | ✅ works | 13 player actions, 30 results identical to Paper, 0 different, 434 MiB in total |
| 65 | Multiverse-NetherPortals | 5.1.0 | ✅ works | 13 player actions, 8 results identical to Paper, 0 different, 482 MiB in total |
| 66 | AdvancedPortals | 2.8.1-spigot | ✅ works | 20 player actions, 30 results identical to Paper, 0 different, 396 MiB in total |
| 67 | StringDupersReturn | 1.0.15 | ⬜ not tested natively yet |  |
| 68 | dynmap | 3.7-beta-8 | ⬜ not tested natively yet |  |
| 69 | CommandWhitelistSpigot | 2.13.1 | ✅ works | 10 player actions, 18 results identical to Paper, 0 different, 481 MiB in total |
| 70 | AxTrade | 1.30.0 | ✅ works | 21 player actions, 42 results identical to Paper, 0 different, 442 MiB in total |
| 71 | MyCommand | v5.7.4 | ✅ works | 16 player actions, 64 results identical to Paper, 0 different, 387 MiB in total |
| 72 | VotingPlugin | 7.1.1 | ✅ works | 16 player actions, 29 results identical to Paper, 0 different, 514 MiB in total |
| 73 | MaintenanceSpigot | 5.1.1 | ✅ works | 15 player actions, 59 results identical to Paper, 0 different, 484 MiB in total |
| 74 | TreeTimber | 1.8.6 | ✅ works | 10 player actions, 10 results identical to Paper, 0 different, 502 MiB in total |
| 75 | skript-reflect | v2.6.3 | ✅ works | 3 player actions, 13 results identical to Paper, 0 different, 429 MiB in total |
| 76 | PvPManager | 4.0.30 | ✅ works | 11 player actions, 101 results identical to Paper, 0 different, 412 MiB in total |
| 77 | Graves | 4.9 | ✅ works | 16 player actions, 38 results identical to Paper, 0 different, 429 MiB in total |
| 78 | UltimateAutoRestart | 2026.11 | ✅ works | 7 player actions, 35 results identical to Paper, 0 different, 385 MiB in total |
| 79 | mcMMO | 2.0.0 | ✅ works | 15 player actions, 127 results identical to Paper, 0 different, 498 MiB in total |
| 80 | WorldGuardExtraFlagsPlus | 4.4.7 | ✅ works | 13 player actions, 30 results identical to Paper, 0 different, 458 MiB in total |
| 81 | EntityLib-Spigot | - | ❌ no | A library, no plugin published under this name. |
| 82 | GravesX | 2026.4.9.3 | ✅ works | 15 player actions, 41 results identical to Paper, 0 different, 435 MiB in total |
| 83 | EssentialsXProtect | 2.22.1 | ✅ works | 21 player actions, 20 results identical to Paper, 0 different, 416 MiB in total |
| 84 | squaremap | 1.3.13.6 | ✅ works | 12 player actions, 21 results identical to Paper, 0 different, 437 MiB in total |
| 85 | zMenu | 1.1.2.1 | ✅ works | 8 player actions, 11 results identical to Paper, 0 different, 444 MiB in total |
| 86 | ChunkyBorder | 1.2.89 | ✅ works | 15 player actions, 17 results identical to Paper, 0 different, 381 MiB in total |
| 87 | InteractiveChat | 2026.1.4 | ✅ works | 10 player actions, 25 results identical to Paper, 0 different, 485 MiB in total |
| 88 | SmartSpawner | 1.9.0 | ✅ works | 12 player actions, 11 results identical to Paper, 0 different, 423 MiB in total |
| 89 | AuthMeReloaded-Fork | 5.7.0-FORK-b53 | ✅ works | 16 player actions, 38 results identical to Paper, 0 different, 432 MiB in total |
| 90 | SimpleTpa | 2.5 | ✅ works | 10 player actions, 17 results identical to Paper, 0 different, 395 MiB in total |
| 91 | Let Me Despawn | 1.26.10.3 | ✅ works | 8 player actions, 13 results identical to Paper, 0 different, 394 MiB in total |
| 92 | LagFixer | 1.7.2 | ✅ works | 15 player actions, 39 results identical to Paper, 0 different, 441 MiB in total |
| 93 | DH Support | 0.14.0 | ✅ works | 11 player actions, 13 results identical to Paper, 0 different, 415 MiB in total |
| 94 | vault2 | - | ❌ no | No plugin found under this name. |
| 95 | ExecutableItems | 7.26.12.25 | ✅ works | 13 player actions, 14 results identical to Paper, 0 different, 573 MiB in total |
| 96 | BetterModel | 3.10.0-SNAPSHOT-566 | ✅ works | 10 player actions, 42 results identical to Paper, 0 different, 463 MiB in total |
| 97 | BetterTeams | 5.1.9 | ✅ works | 17 player actions, 65 results identical to Paper, 0 different, 461 MiB in total |
| 98 | ConditionalEvents | 4.81.1 | ✅ works | 9 player actions, 25 results identical to Paper, 0 different, 402 MiB in total |
| 99 | HuskHomes | 4.11.2-bf75bcb | ✅ works | 19 player actions, 38 results identical to Paper, 0 different, 469 MiB in total |
| 100 | PL-Hide | 2.0.8 | ✅ works | 8 player actions, 15 results identical to Paper, 0 different, 413 MiB in total |
