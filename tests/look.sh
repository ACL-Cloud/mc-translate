#!/bin/bash
# look.sh KEY...: what differs from Paper and the first errors of the last dev run (KIND=native for the program).
cd ${MC_TRANSLATE_HOME:-/opt/mc-translate}; K=${KIND:-dev}
for k in "$@"; do echo "== $k"
  [ -f runs/top/$K/$k/chat.json ] || { echo "no result"; grep -v "^ \|Traceback" runs/top/$K/$k.txt | tail -2 | cut -c1-200; }
  [ -f runs/top/$K/$k/chat.json ] && W=${W:-140} python3 repo/tests/diff.py runs/top/paper/$k runs/top/$K/$k | grep -v "TABLIST\|SCORE" | head -${N:-24} 2>&1; W=20 python3 repo/tests/diff.py runs/top/paper/$k runs/top/$K/$k 2>/dev/null | tail -1 | sed "s/^/   = /"
  sed 's/\x1b\[[0-9;]*m//g' runs/top/$K/$k/server/run.log 2>/dev/null | grep -E "ERROR|SEVERE|Exception|Error:|not supported|Caused" | grep -v "Loader error\|server.properties" | sed 's/^[0-9:]* *//' | cut -c1-210 | awk '!s[$0]++' | head -${E:-8}
done
