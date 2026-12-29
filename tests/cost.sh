#!/bin/bash
# cost.sh: the same players without any plugin, then with translated plugins.
cd ${MC_TRANSLATE_HOME:-/opt/mc-translate}; export PUMPKIN=$PWD/bin/pumpkin STEPS=$PWD/repo/tests/cost.json
r() { python3 repo/tests/scenario.py native $PWD/runs/$1 ${@:2} > runs/$1.txt 2>&1; echo "== $1"; grep -a "MSPT" runs/$1/server/run.log; grep -a "plugin tick" runs/$1/server/run.log; grep "refused" runs/$1/facts.json; grep -A3 processes runs/$1/facts.json; }
r cost-alone; r cost-homes jars/just-tpa/plugin.jar jars/sethome/plugin.jar; r cost-watch testjars/Tiny.jar testjars/Watcher.jar jars/Vault/plugin.jar
