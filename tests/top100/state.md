## Où on en est

- **Machine de test** : plafonnée à 2 cœurs depuis le 27/12 vers 12:00 UTC pour protéger les serveurs des clients. Une seule tâche lourde à la fois (compilation, traduction ou essai), derrière un verrou, en priorité basse. Un délai dépassé pendant une compilation ne compte pas comme un échec : l'essai est rejoué.
- **Moteur** : les essais utilisent notre version modifiée, publiée dans `ACL-Cloud/mc-engine`. Les commandes du moteur qui portent le nom de celles d'un plugin (`/spawn`…) sont coupées pendant ses essais.
- **Validés avant ce jour à 10:50 UTC** : ces essais ont été faits avec un moteur et une couche plus anciens. Ils seront rejoués avec la version finale.
- **Derniers en cours** : BlueMap (identique à Paper sur la JVM de test), Dynmap, Grim, AxGraves.
- **Correction à la baisse du 27/12, 20:35 UTC** : 12 plugins comptés « passe » ont été repassés en « partiel », car leur essai ne touchait pas leur fonction principale ou comparait deux refus identiques. De vrais essais ont été écrits ; les plugins repassent un par un quand ils réussissent en natif.
- **packetevents** (et ce qui le contient : Grim, AxGraves) : la traduction échouait au-delà de 20 Go de mémoire, à cause de méthodes de tables de près de 12 000 appels. Elles sont maintenant découpées avant la traduction : 4 Go suffisent, et packetevents passe.
- **Geyser et Floodgate** passent (joueur Bedrock réel).
- **DiscordSRV** passe, contre un petit Discord écrit par nous (`tests/discord.py`), sans compte ni jeton réel : discussion dans les deux sens, liaison de compte, commandes, arrivées et départs.
- **Grim (anti-triche)** : les signalements « TransactionOrder » venaient de l'ordre des paquets et de paquets perdus avec les lots de morceaux de monde (défaut 44 du moteur), corrigés tous les deux. Les signalements « Simulation » étaient justes : le robot, parti avant que le sol soit prêt, tombait vraiment. Restent des signalements « Timer » quand les robots reçoivent beaucoup d'un coup, sur Paper aussi ; l'essai prépare maintenant le monde avant leur arrivée et doit être rejoué.
- **Skript, skript-reflect et SkBee** passent depuis la correction des tableaux de classes inconnues du compilateur, valable pour tous les plugins.
- **Défaut du compilateur GraalVM contourné** : les constantes d'une interface restaient vides quand une autre interface à méthodes par défaut en hérite (HuskHomes ne démarrait pas). Corrigé pour tous les plugins au moment de la traduction.
- **ViaVersion, ViaBackwards et ViaRewind** passent, avec de vrais clients 1.12 et 1.8. Aucun client plus récent que le serveur n'existe : ViaVersion est prouvé par les deux autres, qui passent par lui.
- **Réglages particuliers** : AuthMe est essayé avec un délai de connexion de 900 s et sans fenêtre de dialogue ; Graves est comparé à Paper 1.20.4.
