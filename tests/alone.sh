#!/bin/bash
# alone.sh SCENARIO RUNS: the same actions on the engine without any plugin, each run compared with the first one.
cd ${MC_TRANSLATE_HOME:-/opt/mc-translate}; export PUMPKIN=$PWD/bin/pumpkin
for r in $(seq 1 $2); do
  STEPS=$PWD/repo/tests/$1.json python3 repo/tests/scenario.py native $PWD/runs/alone-$r > /dev/null 2>&1
  echo "run $r: $(python3 repo/tests/diff.py runs/alone-1 runs/alone-$r | tail -1)"
done
