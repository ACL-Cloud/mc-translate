#!/bin/bash
# Stops our own test runs, their servers and their players (they connect again for ever otherwise).
pkill -f "^python3 repo/tests/scenario.py"; pkill -f "^timeout .*scenario.py"; pkill -f "^${MC_TRANSLATE_HOME:-/opt/mc-translate}/bin/pumpkin"
for p in $(pgrep -f "^${MC_QA_HOME:-/opt/mc-qa}/bin/mcqa-26.4"); do grep -qaE "SERVER=127.0.0.1:2561[1-3]" /proc/$p/environ && kill $p; done
sleep 3; exit 0
