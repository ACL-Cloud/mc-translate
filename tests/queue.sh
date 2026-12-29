#!/bin/bash
# queue.sh SCENARIO PLUGIN.jar...: the same scenario on the reference server, then on the Rust server.
cd ${MC_TRANSLATE_HOME:-/opt/mc-translate}; export PUMPKIN=$PWD/bin/pumpkin STEPS=$PWD/repo/tests/$1.json
for k in ${KINDS:-paper native}; do python3 repo/tests/scenario.py $k $PWD/runs/$1-$k ${@:2} > runs/$1-$k.txt 2>&1; done
python3 repo/tests/diff.py runs/$1-paper runs/$1-native
