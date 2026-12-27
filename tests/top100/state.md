## Où on en est

- **Machine de test** : plafonnée à 2 cœurs depuis le 27/12 vers 12:00 UTC pour protéger les serveurs des clients. Une seule tâche lourde à la fois (compilation, traduction ou essai), derrière un verrou, en priorité basse. Un délai dépassé pendant une compilation ne compte pas comme un échec : l'essai est rejoué.
- **Moteur** : les essais utilisent la branche `feat/plugin-entity-nbt` du moteur, pas encore fusionnée. Les commandes du moteur qui portent le nom de celles d'un plugin (`/spawn`…) sont coupées pendant ses essais.
- **Validés avant ce jour à 10:50 UTC** : ces essais ont été faits avec un moteur et une couche plus anciens. Ils seront rejoués avec la version finale.
- **Identiques à Paper sur la JVM de test, programme natif à construire** (non comptés) : EssentialsX et ses modules, WorldGuard, ViaVersion (commandes), Citizens, ProtocolLib, packetevents, Multiverse, MythicMobs, Skript, CoreProtect, Shopkeepers, squaremap, GSit et une trentaine d'autres.
- **packetevents** (et ce qui le contient : Grim, AxGraves) : la traduction échouait au-delà de 20 Go de mémoire, à cause de méthodes de tables de près de 12 000 appels. Elles sont maintenant découpées avant la traduction : 4 Go suffisent. Essais natifs en cours.
- **ViaBackwards, ViaRewind, Floodgate** : Floodgate donne le même résultat que Paper sur la JVM de test. Un ancien client (1.12, 1.8) entre maintenant dans le jeu, mais il manquait les étapes de configuration que ViaVersion fait à sa place : ajouté au moteur, à revérifier.
- **Réglages particuliers** : AuthMe est essayé avec un délai de connexion de 900 s et sans fenêtre de dialogue ; Graves est comparé à Paper 1.20.4.
