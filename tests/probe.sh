#!/bin/bash
# probe.sh KEY COMMAND BREAKPOINT < debugger commands: runs one player command with a debugger on the plugin side (test machine JVM).
T=${MC_TRANSLATE_HOME:-/opt/mc-translate}; cd $T; o=runs/probe; $T/repo/tests/topstop.sh probe > /dev/null 2>&1; rm -rf $o; mkdir -p $o; cat > $o/jdb.in
echo "-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=5005" > work/devopts
python3 -c 'import json,sys; json.dump([["alice","join",4],["console","op alice0",1],["alice","sleep 12",1],["alice","say "+sys.argv[1],2],["alice","sleep 25",1]], open("work/probe.json","w"))' "$2"
export SLIM=1 SYNC=1 PORT=25699 PUMPKIN=$T/bin/pumpkin BRIDGE=$T/bin/dev/plugin_bridge.so PLUGIN_BRIDGE_DEV=$T/repo/tests/devprog.sh STEPS=$T/work/probe.json
d=$(python3 -c 'import json,sys; print(*json.load(open("repo/tests/top100/deps.json")).get(sys.argv[1], []))' $1)
timeout 200 python3 repo/tests/scenario.py native $o/run $(for k in $d $1; do echo $T/top/jars/$k.jar; done) > $o/out.txt 2>&1 &
w() { for i in $(seq 120); do grep -q "$1" $o/run/server/run.log 2>/dev/null && return; sleep 0.5; done; }
w "Made alice0\|a server operator\|alice0 joined"; rm work/devopts
(for b in $3; do echo "stop in $b"; done; w "server command: $2"; sleep 2; while read -r l; do echo "$l"; sleep 0.7; done < $o/jdb.in; echo quit) | tools/graal/bin/jdb -attach localhost:5005 > $o/jdb.txt 2>&1
wait
