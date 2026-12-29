#!/bin/bash
# hang.sh SCENARIO RUNS: repeats a scenario and reports each time the server or the plugins waited.
cd ${MC_TRANSLATE_HOME:-/opt/mc-translate}; export PUMPKIN=$PWD/bin/pumpkin
for r in $(seq 1 $2); do
  STEPS=$PWD/repo/tests/$1.json python3 repo/tests/scenario.py native $PWD/runs/hang testjars/Tiny.jar testjars/Watcher.jar jars/Vault/plugin.jar > runs/hang.txt 2>&1
  echo "run $r: $(python3 repo/tests/diff.py runs/$1-paper runs/hang | tail -1)"; grep -a "took .* ms for\|did not answer\|keep up" runs/hang/server/run.log
  python3 repo/tests/diff.py runs/$1-paper runs/hang > runs/hang-$r.diff
  grep -aq "did not answer" runs/hang/server/run.log && cp runs/hang/server/run.log runs/hang-$r.log
done
