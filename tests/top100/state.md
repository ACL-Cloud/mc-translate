## Où on en est

- **Machine de test** : plafonnée à 2 cœurs depuis le 27/12 vers 12:00 UTC pour protéger les serveurs des clients. Une seule tâche lourde à la fois (compilation, traduction ou essai), derrière un verrou, en priorité basse. Un délai dépassé pendant une compilation ne compte pas comme un échec : l'essai est rejoué.
- **Moteur** : les essais utilisent la branche `feat/plugin-entity-nbt` du moteur, pas encore fusionnée. Les commandes du moteur qui portent le nom de celles d'un plugin (`/spawn`…) sont coupées pendant ses essais.
- **Validés avant ce jour à 10:50 UTC** : ces essais ont été faits avec un moteur et une couche plus anciens. Ils seront rejoués avec la version finale.
- **Programmes natifs en cours de construction, un groupe à la fois (environ une heure chacun)** : Grim, EconomyShopGUI, QuickShop, AxTrade, InventoryRollbackPlus, InvSee++, InteractiveChat ; puis Skript et ses deux extensions, DiscordSRV, FastAsyncWorldEdit ; puis GSit, HuskHomes, BetterRTP, Graves, AuraSkills, ExecutableItems ; puis cartes (Dynmap, BlueMap, squaremap) et le reste. Presque tous sont déjà identiques à Paper sur la JVM de test, ce qui ne compte pas.
- **Correction à la baisse du 27/12, 20:35 UTC** : 12 plugins comptés « passe » ont été repassés en « partiel », car leur essai ne touchait pas leur fonction principale ou comparait deux refus identiques. De vrais essais ont été écrits ; les plugins repassent un par un quand ils réussissent en natif.
- **packetevents** (et ce qui le contient : Grim, AxGraves) : la traduction échouait au-delà de 20 Go de mémoire, à cause de méthodes de tables de près de 12 000 appels. Elles sont maintenant découpées avant la traduction : 4 Go suffisent, et packetevents passe.
- **Geyser et Floodgate** passent (joueur Bedrock réel).
- **DiscordSRV** : essayé contre un petit Discord écrit par nous (`tests/discord.py`), sans compte ni jeton réel : discussion dans les deux sens, liaison de compte, commandes, arrivées et départs. Référence Paper faite, programme natif à construire.
- **Grim (anti-triche)** : fonctionne en natif, mais signale encore des paquets dans le mauvais ordre que Paper ne signale pas. Correction faite (les envois d'autres fils prennent leur tour parmi les paquets du serveur), à vérifier en natif.
- **Skript** : le premier programme natif s'arrêtait au démarrage (tableaux de classes inconnues du compilateur). Corrigé pour tous les plugins, à reconstruire.
- **ViaVersion, ViaBackwards et ViaRewind** passent, avec de vrais clients 1.12 et 1.8. Aucun client plus récent que le serveur n'existe : ViaVersion est prouvé par les deux autres, qui passent par lui.
- **Réglages particuliers** : AuthMe est essayé avec un délai de connexion de 900 s et sans fenêtre de dialogue ; Graves est comparé à Paper 1.20.4.
