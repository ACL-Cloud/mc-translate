## Règles de mesure, fixées avant les essais et jamais changées

- **Liste** : les 100 plugins Bukkit/Spigot/Paper les plus utilisés le 26/12/2026, datapacks déguisés exclus. Source : `https://bstats.org/api/v1/datatable`, 93 premiers « Bukkit / Spigot » par serveurs en ligne, et 7 sans fiche bStats Bukkit estimés à partir de chiffres publics : LuckPerms 108 000, ViaVersion 98 100, ViaBackwards 57 700, ViaRewind 15 000 (téléchargements Spigot × 0,0119), Floodgate 59 800 et Geyser-Spigot 47 300 (bStats global × part Spigot), Simple Voice Chat 41 300 (téléchargements Hangar × 0,57). Total : 1 758 884 serveurs.
- **Passe** : le plugin charge et ses fonctions principales donnent à deux joueurs robots le même résultat visible que sur Paper (messages, menus, inventaires, blocs, positions, effets, sons). Les mêmes actions sont jouées sur les deux serveurs, dans `tests/top100/cases/`.
- **Partiel** : charge, une partie des fonctions principales marche. Compté à part, jamais dans le total.
- **Équivalent** : fonction rendue par un remplaçant écrit par nous. Compté à part, jamais comme traduit.
- **Seul le programme natif compte** : 0 Java. Les essais sur une JVM de la machine de test servent à trouver les défauts, ils ne valent pas un « passe ».
- Référence : Paper 26.4.1 build 91. Les plugins dont aucune version ne marche sur Paper 26.4.1 sont comparés à Paper dans la version pour laquelle ils sont faits (`tests/top100/older.json`).
- Cinq entrées n'ont pas de fichier public utilisable : Vulcan, HeadDatabase et Nexo (payants), EntityLib-Spigot (bibliothèque), vault2 (introuvable). Elles restent dans la liste et comptent comme échecs : le plafond est 95 %.
- **Correction du 27/12/2026, 20:35 UTC** : la règle ne change pas, mais 8 plugins étaient comptés à tort. Leur essai ne touchait pas leur fonction principale. Ils repassent en « partiel » jusqu'à un essai qui la montre. Une bibliothèque compte quand un plugin qui s'en sert passe en natif avec ce fichier.
