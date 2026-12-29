#!/bin/bash
# topstop.sh KIND: stops top.py KIND with its servers and players.
pkill -f "^python3 repo/tests/top.py $1"; pkill -f "^nice .*top.py $1"
for p in $(pgrep -f "scenario.py (paper|native) ${MC_TRANSLATE_HOME:-/opt/mc-translate}/runs/top/$1/"); do for c in $(pgrep -P $p); do pkill -P $c; kill $c; done; kill $p; done
P=2566; [ $1 = paper ] && P=2564; [ $1 = native ] && P=2568
for p in $(pgrep -f "^${MC_TRANSLATE_HOME:-/opt/mc-translate}/bin/robot") $(pgrep -f mcbot); do grep -qaE "SERVER=127.0.0.1:$P" /proc/$p/environ && kill $p; done
for u in $(systemctl list-units --plain --no-legend 'mcqa-mct-*' | awk '{print $1}'); do for p in $(cat /sys/fs/cgroup/system.slice/$u/cgroup.procs 2>/dev/null); do grep -qa "runs/top/$1/" /proc/$p/cmdline && kill -9 $p; readlink /proc/$p/cwd | grep -q "runs/top/$1/" && kill -9 $p; done; done
exit 0
