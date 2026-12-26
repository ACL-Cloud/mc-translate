#!/bin/bash
# hang.sh SCENARIO RUNS: repeats a scenario; when nothing happens for 4 s, writes every thread to /tmp/bt.txt.
cd /opt/mc-translate; export PUMPKIN=$PWD/bin/pumpkin L=runs/hang/server/run.log
rm -f /tmp/bt.txt
for r in $(seq 1 $2); do
  rm -rf runs/hang
  STEPS=$PWD/repo/tests/$1.json python3 repo/tests/scenario.py native $PWD/runs/hang testjars/Tiny.jar testjars/Watcher.jar jars/Vault/plugin.jar > runs/hang.txt 2>&1 &
  S=$!; n() { grep -ac "issued\|Made\|<alice0>\|Hello Con\|executed\|players only\|Server Plugins\|joined" $L 2>/dev/null; }
  until [ "$(n)" -gt 0 ] 2>/dev/null; do sleep .5; done
  while kill -0 $S 2>/dev/null && ! grep -aq "Stopping the server\|\[Server\] done" $L; do a=$(n); sleep 5; [ "$a" = "$(n)" ] || continue
    P=$(pgrep -f "^/opt/mc-translate/bin/pumpkin" | tail -1); timeout 40 gdb -p $P -batch -ex "set pagination off" -ex "thread apply all bt 60" > /tmp/bt.txt 2>/dev/null; echo caught run $r at $a: "$(tail -1 $L)"; wait; exit; done
  wait; echo run $r fine; done
