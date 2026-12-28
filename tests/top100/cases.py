#!/usr/bin/env python3
"""The functional case of each plugin of the list: its main functions, used the way players and administrators use them.
Written once, played on the reference server and on ours. One action a line: `a` and `b` are players, `c` the console; `@n` waits n seconds (0.6 by default), then for the server."""
import json, pathlib, sys

ARENA = '''a join @4
b join @4
c op alice0
c gamerule minecraft:advance_time false
c gamerule minecraft:advance_weather false
c gamerule minecraft:spawn_mobs false
c tp alice0 100 102 100
c fill 90 99 90 115 99 115 minecraft:stone
c fill 90 100 90 115 108 115 minecraft:air
c tp alice0 100 100 100 0 0
c tp bob0 103 100 100 90 0 @3
c kill @e[type=!player] @2
c kill @e[type=!player] @1
c effect give @a minecraft:instant_health 1 5
c effect give @a minecraft:saturation 3 20 @4
c mark'''

CASES = {
'luckperms': '''c lp info @2
c lp creategroup vip @2
c lp group vip permission set minecraft.command.time true @2
c lp group vip meta setprefix 10 "&6[VIP] " @2
c lp user bob0 parent add vip @2
c lp user bob0 info @2
c lp group vip info
b say /weather clear
c lp user bob0 permission check minecraft.command.time @2
c lp group vip permission info
c lp user bob0 permission set minecraft.command.weather false
c lp user bob0 permission info
c lp user bob0 parent remove vip @2
b say /weather clear
c lp listgroups
a say /lp user bob0 parent info
a say /lp editor @4
c lp deletegroup vip
c lp search minecraft.command.weather''',
'viaversion': '''a say /viaversion
a say /viaversion list
a say /viaversion player
a say /viaversion dump @4
c viaversion list
c viaversion displayleaks
a say hello''',
'viabackwards': '''a say /viaversion list
c viaversion list
a say hello
o join @6
o say hello from an old game @2
o pos
o chunks
o inv
c give old340 diamond 3 @2
o inv
c tp old340 102 100 102 @2
o pos
a say hello you @2''',
'viarewind': '''a say /viaversion list
c viaversion list
a say hello
p join @6
p say hello from an old game @2
p pos
p chunks
p inv
c give old47 diamond 3 @2
p inv
c tp old47 102 100 102 @2
p pos
a say hello you @2''',
'placeholderapi': '''a say /papi version
a say /papi list
a say /papi parse me %player_name%
a say /papi ecloud download Player @8
a say /papi reload @2
a say /papi parse me %player_name% %player_level% %player_world%
a say /papi parse bob0 %player_name%
a say /papi list
a say /papi info player
a say /papi bcparse me hi %player_name%
a say /papi ecloud list all @3
a say /papi unregister Player''',
'packetevents': '''a say /version packetevents
a say hello
c plugins''',
'essentialsx': '''a say /spawn
a say /sethome base
a say /home
a say /homes
a say /home base @5
a say /setwarp shop
a say /warp
a say /warp shop @5
a say /balance
a say /eco give bob0 500
b say /balance
b say /pay alice0 100
a say /baltop @2
a say /msg bob0 salut
b say /r bien
a say /god
a say /fly
a say /heal
a say /feed
a say /gamemode creative alice0
a say /gmc
a say /gms
a say /nick Ally
a say hello
a say /nick off
a say /item diamond 5
a inv
a say /kit
a say /kit tools
a inv
a say /mail send bob0 coucou
b say /mail read
a say /afk
a say /afk
a say /whois bob0
a say /list
a say /seen bob0
a say /tpahere bob0
b say /tpaccept @5
b pos
a say /mute bob0 10m
b say cannot
a say /unmute bob0
a say /workbench
a menu
a close
a say /vanish
b say /list
a say /vanish
a say /broadcast hey
c gamerule minecraft:keep_inventory true
a say /suicide @2
a release @2
a say /back @5
a say /motd
a say /rules
a say /worth diamond
a say /near
a say /ptime day
a say /hat
a say /time set noon
a say /essentials version''',
'worldedit': '''c fill 90 95 90 115 98 115 minecraft:stone
c tp bob0 114 100 92
a say /version WorldEdit
a say //wand
a inv
a say //pos1 95,100,95
a say //pos2 98,103,98
a say //size
a say //set stone
a block 96 101 96
a say //count stone
a say //replace stone glass
a block 96 101 96
a say //undo
a block 96 101 96
a say //redo
a block 96 101 96
a say //walls oak_planks
a block 95 101 96
a say //copy
a say /tp 105 100 105
a say //paste
a hash 95 100 95 98 103 98
a hash 105 100 105 110 104 110
a say //rotate 90
a say //paste -a
a hash 100 100 100 112 105 112
a say //sphere glowstone 3 @2
a hash 100 99 100 112 108 112
a say //cyl gold_block 2 3
a hash 100 99 100 112 108 112
a say //undo 2
a hash 100 99 100 112 108 112
a say //schem save test
a say //schem list
a say //schem load test
a say //expand 2 up
a say //stack 1 up
a hash 95 100 95 98 110 98
a say //distr
a say //drain 5
a say /brush sphere stone 2
a say //setbiome desert
a say /biomeinfo -p
a say //hollow
a hash 95 100 95 98 110 98''',
'floodgate': '''a say /version floodgate
c plugins
a say /linkaccount
a say hello
g join @8
g say hello from a phone @2
c tp .bedrock 104.5 100 104.5 @5
g pos
c give .bedrock diamond 3 @2
g inv
g say /linkaccount @2
c list
c kick .bedrock bye @2
c fwhitelist add bedrock @4''',
'worldguard': '''a say //pos1 94,99,94
a say //pos2 106,108,106
a say /rg define zone
a say /rg info zone
a say /rg flag zone greeting Welcome here
a say /rg flag zone farewell Bye
a say /rg flag zone pvp deny
a say /rg list
b mine 102 99 100 @4
b block 102 99 100
c tp bob0 112 100 112 @2
c tp bob0 103 100 100 90 0 @2
b attack bob0
a say /rg addmember zone bob0
b mine 102 99 100 @12
b block 102 99 100
a say /rg removemember zone bob0
a say /rg flag zone block-break allow
a say /rg setpriority zone 5
a say /rg redefine zone
a say /rg claim zone2
a say /god
a say /heal
a say /rg remove zone
a say /rg list''',
'skinsrestorer': '''a say /sr status @3
a say /skin set Notch @6
a say /skins @3
a menu
a close
a say /skin clear @3
a say /sr info player alice0 @3
c sr status @3
b say /skin''',
'tab-reborn': '''a sleep 2 @3
a say /tab
a say /tab reload @2
a say /tab debug alice0
c tab player bob0 tabprefix &6[V]&r @3
c tab player bob0 tabsuffix &a* @3
c tab player bob0 remove @2
a say /tab bossbar
a say /tab scoreboard
a say /tab parse alice0 %online%''',
'chunky': '''a say /chunky world world
a say /chunky center 0 0
a say /chunky radius 48
a say /chunky shape square
a say /chunky selection
a say /chunky start @15
a say /chunky progress
a say /chunky spawn
a say /chunky corners 0 0 64 64
a say /chunky pattern loop
a say /chunky quiet 5
a say /chunky silent
a say /chunky trim @3
a say /chunky cancel
a say /chunky help''',
'geyser-spigot': '''c geyser version @4
c geyser list
c geyser help
c geyser statistics @2
a say /geyser help
a say hello
g join @8
g say hello from a phone @2
c tp bedrock 104.5 100 104.5 @5
g pos
g chunks
c give bedrock diamond 3 @2
g inv
a say hello you @2
g say /geyser help @2
c geyser list''',
'multiverse-core': '''c mv version @2
c mv create sky NORMAL -t FLAT @25
a say /mv list
a say /mv tp sky @6
a pos
a say /mv who
a say /mv info sky
a say /mvsetspawn
a say /mv spawn @3
a say /mv gamerule set keep_inventory true sky
a say /mv modify sky set gamemode creative @2
a say /mv modify sky set pvp false
a say /mv tp world @4
a pos
a say /mv unload sky @3
a say /mv load sky @5
a say /mv delete sky @3
a say /mv confirm @5
a say /mv list
a say /mv clone world copy @12''',
'protocollib': '''a say /protocol version
a say /protocol listeners
a say /packet add server CHAT
a say /packet names
a say /protocol config
a say hello
c protocol version''',
'vault': '''a say /vault-info
c vault-info
a say /balance''',
'itemnbtapi': '''c said Success! This version of NBT-API
a say /version NBTAPI
c give alice0 diamond_sword @2
a say /score run-player-command player:alice0 ADD_ITEM_NBT slot:0 keyValue:owner=alice type:string mode:nbtapi @3
a say /score run-player-command player:alice0 ADD_ITEM_NBT slot:0 keyValue:level=7 type:int mode:nbtapi @3
a say /data get entity alice0 Inventory[0].components."minecraft:custom_data".level @2
a say /data get entity alice0 Inventory[0].components."minecraft:custom_data".owner @2
a say /score run-player-command player:alice0 ADD_ITEM_NBT slot:0 keyValue:level=8 type:int mode:nbtapi @3
a say /data get entity alice0 Inventory[0].components."minecraft:custom_data".level @2
a say /data get entity alice0 Inventory[0].components."minecraft:custom_data".owner @2
a inv''',
'simplevoicechat': '''a say /voicechat help
a say /voicechat test bob0
a say /voicechat invite bob0
a say /voicechat join x
c plugins
a send voicechat:request_secret 00000014 @2
b send voicechat:request_secret 00000014 @2
c voice alice bob @16
c voice bob alice
c tp bob0 100 200 100 @16
c voice alice bob''',
'fastasyncworldedit': '''c gamemode creative bob0
a say /version FastAsyncWorldEdit
a say //pos1 95,100,95 @9
a say //pos2 98,103,98
a say //set stone @8
a block 96 101 96
a say //replace stone glass @8
a block 96 101 96
a say //undo @8
a block 96 101 96
a say //redo @8
a block 96 101 96
a say //walls oak_planks @8
a hash 95 100 95 98 103 98
a say //copy @5
a say /tp 105 100 105
a say //paste @8
a hash 100 99 100 112 108 112
a say //sphere glowstone 3 @8
a hash 100 99 100 112 108 112
a say //undo 1 @8
a say //schem save test @8
a say //schem list @5
a say /fawe version''',
'coreprotect': '''b sleep 10 @10
b mine 102 99 100 @12
b block 102 99 100
c give bob0 dirt 5
b say hello
a say /co status @3
a say /co inspect
a lookat 102 98 100
a use 101 99 100 @2
a say /co inspect
a say /co lookup u:bob0 t:1h @4
a say /co lookup u:bob0 t:1h a:block @4
a say /co lookup u:bob0 t:1h a:chat @4
a say /co lookup u:bob0 t:1h a:session @4
a say /co rollback u:bob0 t:1h r:20 @6
a block 102 99 100
a say /co restore u:bob0 t:1h r:20 @6
a block 102 99 100
a say /co near @3
a say /co version''',
'essentialsxspawn': '''a say /setspawn
a say /tp 110 100 110
a say /spawn @6
a pos
a say /setspawn newbies
b say /spawn @6
b say /suicide @2
b release @3
b pos''',
'gsit': '''a say /gsit
a say /sit @2
a say /sit @2
a say /lay @2
a say /lay @2
a say /bellyflop @2
a say /bellyflop @2
a say /spin @2
a say /spin @2
a say /crawl @2
a say /crawl @2
c setblock 101 100 100 oak_stairs
a use 101 100 100 @2
a sneak 1
a sneak 0 @2
a say /gsitreload @2''',
'grim': '''a say /grim help
a say /grim alerts
a say /grim profile bob0
a say /grim version @3
a say /grim history bob0 @2
a say /grim history alice0 @2
b walk 90 2 @3
b jump @2
c gamemode survival @a
c tp bob0 102.5 100 100.5 90 0 @3
b attack player @3
a pos
c effect give alice0 minecraft:instant_health 1 5 @3
c tp bob0 105.5 100 100.5 90 0 @3
b attack player @3
b attack player @3
a pos
b fly 6 @3
b pos
a say /grim history bob0 @2
a say /grim spectate bob0 @2
a say /grim stopspectating @2
a say /grim perf''',
'skript': '''a say /skript info
a say /sk reload test @4
a say /hi
a say /hi bob
a say /menu
a menu
a click l 4
a say marco
a say /counter
a say /counter
a mine 101 99 101 @12
a say /skript list
a say /sk disable test @2
a say /hi''',
'essentialsxchat': '''a say hello
b say hi there
a say !shout
a say /nick Ally
a say &cred
a say /me waves''',
'decentholograms': '''a say /dh create hub @2
a say /dh line add hub 1 &aSecond line @2
a say /dh line set hub 1 1 &bChanged @2
a say /dh lines hub 1
a say /dh list
a say /dh info hub
a say /dh line add hub 1 #ICON: DIAMOND @2
a say /dh movehere hub @2
a say /dh page add hub Other page
a say /dh page switch hub 2 @2
a say /dh disable hub @2
a say /dh enable hub @2
a say /dh delete hub @2
a say /dh list
a say /dh version''',
'citizens': '''a say /npc create Bob @10
a say /npc list
a say /npc id
a say /npc lookclose
a say /npc rename Joe @8
a say /npc type villager @3
a say /npc skin Notch @3
a say /npc tphere @2
a say /npc text
a say /npc speech hello @2
a say /npc glowing @2
a ents
a interact villager @2
a say /npc remove @2
a say /npc list
a say /citizens version''',
'npc-plugin-by-oliverhd': '''a say /npc create guard @3
a say /npc list
a say /npc info guard
a say /npc displayname guard <gold>Guard @2
a say /npc equipment guard set mainhand diamond_sword @2
a say /npc turn_to_player guard true @2
a say /npc glowing guard red @2
a say /npc action guard any_click add message <green>Hello! @2
a ents
a interact player @2
a say /npc skin guard Notch @4
a say /npc type guard zombie @3
a say /npc copy guard guard2 @2
a say /npc move_here guard @2
a say /npc remove guard @2
a say /npc list
a say /fancynpcs version @3''',
'bluemap': '''c say wait @90
c bluemap version @3
c save-all flush @10
c bluemap reload @90
c bluemap maps
c bluemap render overworld @150
c bluemap storages
c web 8100/maps/overworld/tiles/1/x0/z0.png|8100/maps/overworld/tiles/1/x0/z0.png
a say /bluemap
a say /bluemap marker create @8
c web 8100/index.html
c web 8100/settings.json
c web 8100/maps/world/settings.json
c web 8100/maps/world/textures.json.gz
c web 8100/maps/world/live/players.json''',
'deluxemenus': '''a say /dm list
a say /dm open basics_menu alice0 @2
a menu
a click l 10 @2
a close
a say /basicsmenu @2
a menu
a close
a say /dm open requirements_menu alice0 @2
a menu
a close
a say /dm open advanced_menu bob0 @2
b menu
b close
a say /dm reload @2
a say /dm execute alice0 [message] &ahello
a say /dm meta list alice0 STRING
a say /dm help''',
'authme': '''b say hello
b say /register secret123 secret123 @4
a say /register secret456 secret456 @4
b say hello
b say /logout @2
b say hello
b say /login wrong @8
b say /login secret123 @8
b say hi again
a say /authme version
a say /authme accounts bob0 @2
a say /authme lastlogin bob0 @2
a say /authme changepassword bob0 other123 @3
b say /changepassword other123 third123 @3
a say /authme unregister bob0 @3''',
'authmereloaded-fork': '''a sleep 7 @7
b say hello
b say /register secret123 secret123 @4
a say /register secret456 secret456 @4
b say hello
b say /logout @2
b say hello
b say /login wrong @8
b say /login secret123 @8
b say hi again
a say /authme version
a say /authme accounts bob0 @2
a say /authme lastlogin bob0 @2
a say /authme changepassword bob0 other123 @3
b say /changepassword other123 third123 @3
a say /authme unregister bob0 @3''',
'discordsrv': '''c discord @10
a say hello from the game @6
c discord
c discord say hello from discord @2
c discord say playerlist @4
c discord say !c say hi from the owner @4
a say /discord
a say /discord link @2
c discord dm {code} @6
a say /discord linked @2
c discord say linked now @2
a say /discord broadcast news for all @4
b quit @4
b join @6
c kill alice0 @4
c discord
a say /discord unlink @2
a say /discord linked @2
a say /discordsrv debug @4
c discordsrv reload @2
c discord''',
'fancyholograms': '''a say /hologram create text hub @2
a say /hologram list
a say /hologram edit hub addLine <gold>Second @2
a say /hologram edit hub setLine 1 <green>First @2
a say /hologram edit hub scale 2 @2
a say /hologram edit hub billboard fixed @2
a say /hologram edit hub background red @2
a say /hologram info hub
a say /hologram create item it @2
a say /hologram create block bl @2
a say /hologram edit bl block diamond_block @2
a say /hologram edit hub moveHere @2
a say /hologram copy hub hub2 @2
a say /hologram remove hub @2
a say /hologram list''',
'invseeplusplus': '''c give bob0 diamond 3
a say /invsee bob0 @2
a menu
a click s 0 @2
b inv
a close
a say /endersee bob0 @2
a menu
a close
a say /invsee nobody123 @4''',
'vaultunlocked': '''a say /vault-info
c vault-info
c eco give alice0 500 @1
a say /team create reds @2
a say /team deposit 120 @2
a say /balance @1
a say /team bal @2
a say /team withdraw 20 @2
a say /balance
a say /vault-convert''',
'mythicmobs': '''a say /mm version
a say /mm mobs list @2
c gamemode creative alice0
c gamemode creative bob0
a say /mm mobs spawn SkeletonKing 1 @3
a ents
a say /mm items list
a say /mm items get KingsCrown
a inv
a say /mm mobs kill SkeletonKing @2
c gamemode survival alice0
a say /mm mobs info SkeletonKing
a say /mm egg get SkeletalKnight 1
a say /mm reload @4''',
'imageframe': '''c give alice0 map 1
a say /imageframe create test https://www.w3.org/assets/logos/w3c-2025-transitional/w3c-72x48.png 1 1 @10
a inv
a slot 0 @4
a slot 1 @4
a map
c setblock 100 101 104 stone
c summon item_frame 100 101 103 {Facing:2b} @2
a slot 0 @1
a interact itemframe @6
a inv
b map
a say /imageframe list @2
a say /imageframe info test @2
c give alice0 map 1
a say /imageframe get test @4
a inv
a say /imageframe rename test logo @2
a say /imageframe list @2
a say /imageframe delete logo @2
a say /imageframe list''',
'ajleaderboards': '''a say /ajlb @2
a say /points give alice0 120 @2
a say /points give bob0 45 @2
a say /ajlb add playerpoints_points @4
a say /ajlb list @2
c deop alice0 @1
c ajlb updateplayer playerpoints_points alice0 @4
c ajlb updateplayer playerpoints_points bob0 @4
c op alice0 @1
a say /ajlb updateplayer playerpoints_points bob0 @3
a say /papi parse me %ajlb_lb_playerpoints_points_1_alltime_name% @2
a say /papi parse me %ajlb_lb_playerpoints_points_1_alltime_value% @2
a say /papi parse me %ajlb_lb_playerpoints_points_2_alltime_name% @2
a say /papi parse bob0 %ajlb_position_playerpoints_points_alltime% @6
a say /ajlb list playerpoints_points @3
a say /papi parse me %ajlb_lb_playerpoints_points_1_alltime_name% @2
a say /papi parse me %ajlb_lb_playerpoints_points_1_alltime_value% @2
a say /papi parse me %ajlb_lb_playerpoints_points_2_alltime_name% @2
a say /papi parse bob0 %ajlb_position_playerpoints_points_alltime% @2
a say /ajlb signs @2
a say /ajlb remove playerpoints_points @2
a say /ajlb remove playerpoints_points @3
a say /ajlb list''',
'multiverse-inventories': '''c mv create sky NORMAL -t FLAT @25
c give alice0 diamond 5
a inv
a say /mvinv list @2
a say /mv tp sky @5
a inv
c give alice0 dirt 3
a say /mv tp world @5
a inv
a say /mvinv info world
a say /mvinv create-group test @2
a say /mvinv list
a say /mvinv toggle health''',
'griefprevention-legacy': '''c give alice0 golden_shovel
c give alice0 stick
a say /abandonallclaims
a say /adjustbonusclaimblocks alice0 1000
a slot 0
a use 95 99 95 @2
a use 105 99 105 @2
a say /claimslist @2
b mine 102 99 100 @8
b block 102 99 100
a say /trust bob0 @2
a say /trustlist
b mine 102 99 100 @12
b block 102 99 100
a say /untrust bob0
a say /claimexplosions
a say /abandonclaim @2
a say /claimslist @2
a say /basicclaims
a say /adminclaims''',
'itemedit-by-emanon': '''c give alice0 diamond_sword
a slot 0
a say /itemedit rename &6Excalibur
a inv
a say /itemedit lore add &7Old blade
a say /itemedit lore set 1 &8Older
a inv
a say /itemedit enchant sharpness 7
a inv
a say /itemedit unbreakable true
a say /itemedit hide enchants true
a say /itemedit amount 3
a inv
a say /itemedit color
a say /itemstorage save blade
a say /serveritem save blade
a say /serveritem list
a say /serveritem give bob0 1 blade
b inv
a say /itemedit repaircost 5
a say /itemedit lore reset
a inv''',
'instantrestock': '''c summon villager 102 100 100 {NoAI:1b,VillagerData:{profession:"minecraft:farmer",level:1,type:"minecraft:plains"},Offers:{Recipes:[{buy:{id:"minecraft:wheat",count:1},sell:{id:"minecraft:emerald",count:1},maxUses:2,xp:0,rewardExp:0b}]}}
c give alice0 wheat 64
a sleep 2 @3
a interact villager @2
a trade 0 @2
a click s 2 @2
a menu
a trade 0 @2
a click s 2 @2
a menu
a close @2
a interact villager @2
a trade 0 @2
a click s 2 @2
a menu
a close @2
a inv''',
'skbee': '''a say /skbee info
a say /sk reload bee @4
a say /tag
a inv
a say /board @2
c scoreboard objectives add kills dummy
c scoreboard objectives setdisplay sidebar kills
c scoreboard players set alice0 kills 3 @2
a say /bound
a say /text @2
a say /skbee nbt''',
'multiverse-portals': '''c mv create sky NORMAL -t FLAT @25
c setblock 105 100 105 minecraft:stone
c setblock 107 102 107 minecraft:stone @2
a say /mvp wand @2
a inv
a slot 0 @1
c tp alice0 104 100 107 @2
a use 105 100 105 @2
a mine 107 102 107 @8
c setblock 105 100 105 minecraft:air
c setblock 107 102 107 minecraft:air @2
a say /mvp create gate w:sky @2
a say /mvp list
a say /mvp info gate
a say /mvp select gate
a goto 106 100 106 @10
a pos
c mv tp alice0 world @6
a say /mvp remove gate @2
a say /mvp list''',
'multiverse-netherportals': '''c mvnp version @2
c mvnp link nether world world_nether @2
a say /mvnp show
a say /mvnp unlink nether world
a say /mvnp linktp nether world world_nether
c mvnp show
c mv create other NORMAL -t FLAT @8
c mvnp link nether world other @2
c fill 104 99 104 107 104 104 minecraft:obsidian
c fill 105 100 104 106 103 104 minecraft:nether_portal[axis=x]
c tp alice0 105.5 100 104.5 @12
a pos
a block 105 100 104''',
'voidgen': '''c plugins
a say /version VoidGen
c mv create void NORMAL -g VoidGen @25
a say /mv info void @2
c execute in minecraft:void run forceload add 8 8 @3
c execute in minecraft:void run fill 7 89 7 9 89 9 minecraft:stone @2
c execute in minecraft:void run tp alice0 8 90 8 @8
a pos
a column 8 8
a column 0 0
a column 40 40
a block 8 0 8
c execute in minecraft:overworld run tp alice0 100 100 100 @5
a pos''',
'clickvillagers': '''c summon villager 102 100 100 {NoAI:1b,VillagerData:{profession:"minecraft:farmer",level:1,type:"minecraft:plains"},Offers:{Recipes:[{buy:{id:"minecraft:wheat",count:20},sell:{id:"minecraft:emerald",count:1},maxUses:16,xp:2,rewardExp:1b}]}}
a sleep 2 @3
a sneak 1
a interact villager @2
a sneak 0
a inv
a ents
a use 104 99 104 @3
a ents
a inv
a say /clickvillagers @2
a say /clickvillagers reload @2''',
'inventoryrollbackplus': '''c give bob0 diamond 7
a say /irp forcebackup player bob0 @3
c clear bob0
a say /irp restore bob0 @3
a menu
a click l 6 @2
a menu
a click l 0 @2
a menu
a click l 48 @3
b inv
a close
a say /irp version
a say /irp help''',
'economyshopgui': '''a say /shop @3
a menu
a click l 10 @2
a menu
a close
c give alice0 dirt 10
a say /sellall inventory @2
a say /editshop
a say /sreload @4
a say /shopgive''',
'shopkeepers': '''a say /shopkeeper version
a lookat 102 99 100
a say /shopkeeper admin villager @3
a say /shopkeeper list @2
a ents
a sneak 1
c give alice0 emerald 5
c give alice0 diamond 2
c give bob0 emerald 12
a interact villager @3
a menu
a click l 72 @1
a click l 18 @1
a click l 72 @1
a click l 73 @1
a click l 0 @1
a click l 73 @1
a menu
a sneak 0
a close @2
b interact villager @3
b menu
b trade 0 @2
b click s 2 @2
b close
b inv
c clear alice0
a say /shopkeeper give 1
a inv
a say /shopkeeper giveCurrency
a say /shopkeeper remove @2
a say /shopkeeper reload @3''',
'playerkits-2': '''a say /kit
a menu
a close
c give alice0 diamond 5
a say /kit create gems @2
a say /kit list
c clear alice0
a say /kit claim gems @2
a inv
a say /kit give gems bob0 @2
b inv
a say /kit preview gems @2
a menu
a close
a say /kit edit gems @2
a menu
a close
a say /kit delete gems @2
a say /kit reload @2''',
'betterrtp': '''a say /rtp info
a say /rtp @75
a say /rtp version @4
a say /rtp world world @75
a say /rtp player bob0 @75
a say /rtp settings @8
a menu
a close
a say /rtp reload @8
a say /rtp help @8''',
'minimotd': '''a say /minimotd about
a say /minimotd reload @2
a say /minimotd help
a ping @2''',
'libsdisguises': '''a say /libsdisguises version
a say /disguise zombie @2
b ents
a say /undisguise @2
b ents
a say /disguiseplayer bob0 cow @2
a ents
a say /undisguiseplayer bob0 @2
a say /disguisehelp
a say /disguiseradius 10 pig @2
a say /disguise player Notch @4''',
'playerpoints': '''a say /points
a say /points give bob0 100 @2
b say /points me
b say /points pay alice0 30 @2
a say /points look bob0 @2
a say /points lead @2
a say /points set bob0 5 @2
a say /points take bob0 2 @2
a say /points reset bob0 @2
a say /points broadcast bob0
a say /points help
a say /points version''',
'auraskills': '''a say /skills @2
a menu
a click l 10 @2
a menu
a close
a say /stats @2
a menu
a close
a say /sk version
a say /skills xp add bob0 mining 500 @2
b say /skills top @2
b mine 102 99 100 @12
a say /skills skill setlevel bob0 fighting 5 @2
a say /mana
a say /skills rank
a say /skills lang en''',
'axgraves': '''c give bob0 diamond 5
c kill bob0 @3
b release @3
a ents
a say /axgraves list
a interact armorstand @3
a menu
a click s 0 @2
a close
a inv
a say /axgraves reload @2
a say /axgraves tp @2''',
'plan': '''c plan info @3
c plan servers @3
a say /plan players @3
a say /plan search alice0 @3
a say /plan ingame alice0 @3
a say /plan help @3
c web 8804/
c web 8804/v1/health|8804/v1/whoami|8804/v1/serverOverview?server=1''',
'quickshop-hikari': '''c give alice0 diamond 74
c setblock 101 100 102 chest
a use 101 100 102 @2
a click s 55 @2
a menu
a close
c eco give bob0 1000
c eco give alice0 1000 @2
a slot 0
a sleep 1
a say /quickshop create 5 @3
a lookat 101 100 102
a say /quickshop create 5 @3
a say 5 @2
a say /quickshop info @2
a say /quickshop price 7 @2
a say /quickshop find diamond @2
b slot 5
b lookat 101 100 102
b mine 101 100 102 @3
b say 2 @3
b block 101 100 102
b inv
b say /balance
a say /quickshop info @2
a say /quickshop help
a say /quickshop about''',
'tab-bridge': '''c plugins
a say /version TAB-Bridge
a send minecraft:register 7461623a6272696467652d36 @2
a send tab:bridge-6 000a506c617965724a6f696e000000060100000002000725776f726c6425000003e80008256865616c746825000003e800000000 @4
a send tab:bridge-6 000a5065726d697373696f6e00146d696e6563726166742e636f6d6d616e642e7470 @2
c gamemode creative alice0 @3
c effect give alice0 minecraft:invisibility 5 @3
a send tab:bridge-6 0006556e6c6f6164 @2
c gamemode survival alice0 @3
a say hello''',
'worldguard-extra-flags': '''a say //pos1 94,99,94
a say //pos2 106,108,106
a say /rg define zone
a say /rg flag zone fly allow @2
a say /rg flag zone give-effects speed 1 @2
a say /rg flag zone command-on-entry /list
a say /rg flag zone teleport-on-exit 100,101,100
a say /rg flag zone walk-speed 0.5
a say /rg info zone
c tp bob0 112 100 112 @2
c tp bob0 103 100 100 90 0 @3
c gamemode survival bob0
a say /rg flag zone godmode allow''',
'worldguardextraflagsplus': '''a say //pos1 94,99,94
a say //pos2 106,108,106
a say /rg define zone
a say /rg flag zone fly allow @2
a say /rg flag zone give-effects speed 1 @2
a say /rg flag zone command-on-entry /list
a say /rg flag zone teleport-on-exit 100,101,100
a say /rg flag zone walk-speed 0.5
a say /rg info zone
c tp bob0 112 100 112 @2
c tp bob0 103 100 100 90 0 @3
c gamemode survival bob0
a say /rg flag zone godmode allow''',
'advancedportals': '''a say /portal selector @2
a inv
a say /destination create there @2
c setblock 108 100 108 minecraft:stone
c setblock 110 102 110 minecraft:stone @2
a slot 0 @1
c tp alice0 107 100 110 @2
a mine 108 100 108 @8
a use 110 102 110 @2
c setblock 108 100 108 minecraft:air
c setblock 110 102 110 minecraft:air @2
a say /portal create name:gate triggerblock:air destination:there @3
a say /portal list @2
a say /destination list @2
a say /portal info gate @2
c tp alice0 109 100 109 @2
a jump @4
a pos
a say /portal remove gate @2
a say /portal version''',
'stringdupersreturn': '''c plugins
a say /version StringDupersReturn
c setblock 98 100 106 stone
c setblock 103 100 106 stone
c setblock 99 100 106 tripwire_hook[facing=east]
c setblock 102 100 106 tripwire_hook[facing=west]
c setblock 100 100 106 tripwire
c setblock 101 100 106 tripwire @2
a block 100 100 106
a block 101 100 106
c setblock 100 100 107 oak_trapdoor[waterlogged=true,open=true,facing=north] @5
a block 100 100 106
a ents
c setblock 100 100 107 air @3
c fill 97 100 105 104 100 109 air
c setblock 98 100 106 stone
c setblock 103 100 106 stone
c setblock 99 100 106 tripwire_hook[facing=east]
c setblock 102 100 106 tripwire_hook[facing=west]
c setblock 100 100 106 tripwire
c setblock 101 100 106 tripwire @2
c kill @e[type=item]
c give bob0 shears
c tp bob0 101 100 104 0 0 @2
b slot 0 @1
b mine 101 100 106 @3
a block 101 100 106
a block 100 100 106
a ents
a say hello''',
'dynmap': '''b sleep 45 @200
a say /dynmap stats @2
a say /dynmap render @3
a say /dmarker add test @2
a say /dmarker list
a say /dynmap hide
a say /dynmap show
a say /dynmap version @60
c web 8123/index.html
c web 8123/up/configuration
c web 8123/up/world/world/0
c web 8123/tiles/world/t/0_0/0_0.jpg|8123/tiles/world/t/0_0/0_0.jpg
c web 8123/tiles/world/ct/0_0/0_0.jpg|8123/tiles/world/ct/0_0/0_0.jpg''',
'commandwhitelistspigot': '''b say /plugins
b say /help
b say /seed
a say /cw
a say /cw add default seed
a say /cw list
a say /cw remove default seed
a say /cw reload @2
b say /version
b say /bukkit:plugins''',
'axtrade': '''c give alice0 diamond 5
c give bob0 dirt 5
a say /trade bob0 @2
b say /trade accept alice0 @3
a menu
b menu
a click l 81 @2
a click l 9 @2
a click s 81 @2
b click s 81 @2
b menu
a click l 0 @2
b click l 0 @12
a inv
b inv
a say /trade bob0 @2
b say /trade accept alice0 @3
a close @2
a inv
a say /axtrade reload @2
b say /trade toggle''',
'mycommand': '''a say /mycmd
a say /mycommand
b say /mycmd-playerinfo
b say /mycmd-online
a say /mycmd-broadcast hello there @2
a say /mycmd-runconsole @2
a say /mycmd-shortcut coucou @2
a say /iconmenu @3
a menu
a click l 14 @3
a menu
a close
b say /clearchat @2
a say /mycommand reload @2
b say /mycmd-help
a say /mycommand version''',
'votingplugin': '''a say /vote @2
a say /vote url
a say /vote help
a say /vote total @2
a say /vote top @2
a menu
a close
a say /av user bob0 settotal 5 @2
b say /vote total @2
a say /av version @2
a say /av vote bob0 PlanetMinecraft @4
a say /vote next @2
a say /vote last @2
a say /av gui @2
a menu
a close''',
'maintenancespigot': '''a say /maintenance
a say /maintenance status
a say /maintenance add alice0 @3
a say /maintenance on @3
b sleep 1
a say /maintenance whitelist
a say /maintenance setmotd 1 1 &cClosed
c ping
a say /maintenance motd
a say /maintenance off @3
c ping
a say /maintenance starttimer 1m @2
a say /maintenance aborttimer
a say /maintenance reload @2
a say /maintenance version''',
'treetimber': '''a say /timber @2
c give alice0 iron_axe
c fill 105 100 105 105 104 105 minecraft:oak_log
c setblock 105 105 105 oak_leaves
a slot 0
a tp
c tp alice0 104 100 105
a mine 105 100 105 @8
a column 105 105 100 6
a say /timber toggle''',
'skript-reflect': '''a say /sk reload refl @4
a say /refl
a say /skript info''',
'pvpmanager': '''a say /pvp
a say /pvp off @2
b attack alice0 @2
a say /pvp on @2
b attack alice0 @2
b say /spawn
a say /pvp status bob0
a say /pvpmanager @2
a say /pmr @2
a say /pvplist
a say /newbie''',
'graves': '''c give bob0 diamond 5
c kill bob0 @3
b release @3
b say /graves list @2
b say /graves @2
b menu
b close
a ents
c tp bob0 101 100 100 -90 0 @3
b use 103 100 100 @3
b menu
b click s 0 @2
b close
b inv
a say /graves cleanup
a say /graves help''',
'gravesx': '''c give bob0 diamond 5
c kill bob0 @3
b release @3
b say /graves @2
b menu
b close
a ents
c tp bob0 101 100 100 -90 0 @3
b use 103 100 100 @3
b menu
b click s 0 @2
b close
b inv
a say /gravesx help
a say /gravesx reload @2''',
'ultimateautorestart': '''a say /uar
a say /uar version
a say /uar time
a say /restarttime
a say /uar reload @2
a say /uar start 60 @3
a say /uar stop @2''',
'mcmmo': '''a say /mcstats
a say /mining
a say /addxp bob0 mining 5000 @2
b say /mcstats
b mine 102 99 100 @12
a say /mctop @3
a say /mmoedit bob0 swords 100 @2
b say /swords
a say /party create team
a say /party info
a say /mcability
a say /mcmmo help
a say /inspect bob0 @2
a say /ptp bob0
a say /mcrank @2''',
'essentialsxprotect': '''a say /version EssentialsProtect
b sleep 6
c summon creeper 101 100 103 {ignited:1b,Fuse:20} @4
a hash 95 99 95 108 100 108
b pos
c summon tnt 101 100 103 {fuse:20} @4
a hash 95 99 95 108 100 108
b pos
c tp bob0 103 114 100 @3
b pos
c gamemode survival alice0
c tp alice0 101 100 100 -90 0 @1
c setblock 97 100 97 water @4
a hash 95 99 95 99 100 99
c setblock 97 100 97 air @1
c summon cow 104 100 104 @1
a ents
c setblock 103 100 100 lava @3
b pos
c setblock 103 100 100 air @1
c list''',
'squaremap': '''a say /squaremap help
a say /squaremap radiusrender minecraft:overworld 64 @90
a say /squaremap progresslogging
a say /squaremap hide @2
a say /squaremap show @2
a say /squaremap cancelrender minecraft:overworld
a say /squaremap reload @8
c web 8124/index.html
c web 8124/tiles/settings.json
c web 8124/tiles/minecraft_overworld/settings.json
c web 8124/tiles/minecraft_overworld/3/0_0.png
c web 8124/tiles/players.json''',
'zmenu': '''a say /zmenu version
a say /zmenu list
a say /zmenu open basic_inventory @2
a menu
a click l 4 @2
a close
a say /zmenu reload @3
a say /zmenu players''',
'chunkyborder': '''a say /chunky world world
a say /chunky center 100 100
a say /chunky radius 20
a say /chunky shape circle
a say /chunky border add @2
a say /chunky border list
c tp alice0 140 100 100 @4
a pos
a say /chunky border wrap none
a say /chunky border load
a say /chunky border bypass alice0
c tp alice0 140 100 100 @4
a pos
a say /chunky border remove world @2
a say /chunky border list''',
'interactivechat': '''c give alice0 diamond_sword
a slot 0
a say look [item] @2
a say [inv] @2
a say [ender] @2
a say hey bob0 @2
b say [ping]
a say /interactivechat list
a say /ic reload @3
a say /chat''',
'smartspawner': '''a say /ss give bob0 pig 1 @2
b inv
b slot 0
b use 104 99 104 @3
b block 104 100 104
b use 104 100 104 @3
b menu
b close
a say /ss list @2
a menu
a close
a say /ss reload @2''',
'simpletpa': '''b say /tpa alice0 @2
a say /tpaccept @6
b pos
a say /tpahere bob0 @2
b say /tpdeny @2
b say /tpa alice0
b say /tpcancel
a say /tpatoggle @2
b say /tpa alice0 @2
a say /back''',
'let-me-despawn': '''a say /version LetMeDespawn
c summon husk 107 100 101 {NoAI:1b,CanPickUpLoot:1b} @2
a say /data get entity @e[type=husk,limit=1] PersistenceRequired
c summon item 107 100.5 101 {Item:{id:"minecraft:iron_sword",count:1},PickupDelay:0} @4
a ents
a say /data get entity @e[type=husk,limit=1] equipment.mainhand.id
a say /data get entity @e[type=husk,limit=1] PersistenceRequired
a say hello''',
'lagfixer': '''a say /lagfixer @2
a say /lagfixer menu @2
a menu
a close
a say /lagfixer monitor @2
c summon item 101 100 103 {Item:{id:"minecraft:dirt",count:5},PickupDelay:32767}
c summon item 103 100 105 {Item:{id:"minecraft:stone",count:3},PickupDelay:32767} @2
a ents
a say /lagfixer clear items @4
a ents
c summon arrow 101 100 104 @2
a say /lagfixer clear projectiles @4
a ents
a say /lagfixer reload @20
a say /lagfixer map''',
'dh-support': '''a say /dhs
a say /dhs status @2
a send minecraft:register 64697374616e745f686f72697a6f6e733a6d7367 @2
a send distant_horizons:msg 000f0003 @3
a send distant_horizons:msg 000f0004010000008000000000000000000000000000000014010000008001000000800000001400000000 @3
a send distant_horizons:msg 000f0007000000010005776f726c64000000100000010600 @25
a send distant_horizons:msg 000f0007000000020005776f726c64000000100000010700 @3
a send distant_horizons:msg 000e0004 @3
a say /dhs reload @2
a say /dhs pregen status
a say /version DHSupport''',
'executableitems': '''a say /ei list @2
a say /ei give alice0 Free_MagicStick 1 @2
a say /ei give alice0 Free_Heal_v1_8 2 @2
a say /ei give bob0 Free_FLAT_solstice_v1_21_4 1 @2
b inv
a inv
a slot 0
a useitem @3
a say /ei editor @2
a menu
a close
a say /ei reload @20
a say /ei show @2''',
'bettermodel': '''c gamemode creative @a @1
a say /bettermodel version @3
a say /bettermodel reload @25
a say /bettermodel spawn demon_knight @0.6
c data merge entity @e[type=husk,limit=1] {NoAI:1b} @3
a ents
a say /bettermodel limb
a say /bettermodel play demon_knight idle @4
a say /bettermodel disguise demon_knight @4
a say /bettermodel undisguise @3''',
'betterteams': '''a say /team create reds @2
a say /team invite bob0 @2
b say /team join reds @2
a say /team info reds @2
a say /team list @2
a say /team color
a say /team desc Best team @2
a say /team chat hi mates @2
a say /team sethome @2
b say /team home @6
a say /team promote bob0 @2
a say /team deposit 10
b say /team leave @2
a say /team top @2
a say /team disband @2
a say /team disband @2
a say /teama version''',
'conditionalevents': '''a say /ce @2
a say /ce debug event1
a useitem
c setblock 101 100 101 stone_button
a use 101 100 101 @2
a say /ce enable event1
a say /ce reload @2
a say /ce item save test
a say /ce version''',
'huskhomes': '''a say /sethome base @6
a say /tp 110 100 110 @8
a say /home base @12
a pos
a say /homelist @8
a say /setwarp shop @8
a say /warplist @8
a say /warp shop @12
a say /setspawn @8
a say /spawn @12
b say /tpa alice0 @8
a say /tpaccept @12
b pos
a say /back @12
a say /edithome base description Nice @8
a say /delhome base @8
a say /homelist @8
a say /rtp @60
a say /huskhomes version @8''',
'pl-hide': '''b say /plugins
b say /pl
b say /version
b say /?
b say /bukkit:help
a say /plhide
a say /plugins
b say /help''',
}

CASES = {k: ARENA + '\n' + v for k, v in CASES.items()}
# The ground is made before anybody goes there: the robot falls until then, Grim reports it and AuraSkills counts the fall. The ground is made before it goes there.
for k in ('grim', 'auraskills', 'huskhomes', 'axgraves'): CASES[k] = CASES[k].replace('c tp alice0 100 102 100', 'c forceload add 84 84 122 122 @20', 1)
# A robot that has much to receive stops, then moves in one burst, which Grim reports on both servers: everything is ready before they join.
start, rest = CASES['grim'].split('c mark', 1)
first = [l for l in start.splitlines() if ' join ' in l or l.startswith(('c op', 'c tp', 'c effect'))]
CASES['grim'] = '\n'.join([l for l in start.splitlines() if l and l not in first] + ['c list @5'] + first + ['c mark']) + rest
CASES['huskhomes'] = CASES['huskhomes'].replace('c tp ', 'c execute as @a[limit=1] run minecraft:tp ') # its own /tp answers later
WHO = {'a': 'alice', 'b': 'bob', 'c': 'console', 'o': 'old340', 'p': 'old47', 'g': 'bedrock'}

def steps(text):
    for l in text.splitlines():
        act, _, wait = l.rpartition(' @') if l.rpartition(' @')[2].replace('.', '', 1).isdigit() and ' @' in l else (l, '', '.6')
        yield [WHO[act[0]], act[2:], float(wait)]

if __name__ == '__main__':
    out = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else pathlib.Path(__file__).parent / 'cases'); out.mkdir(exist_ok=True)
    for k, v in CASES.items(): (out / f'{k}.json').write_text(json.dumps(list(steps(v))))
    print(len(CASES), sum(map(len, map(str.splitlines, CASES.values()))))
