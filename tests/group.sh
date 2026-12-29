#!/bin/bash
# One heavy task at a time on the test machine, after everything else: it shares its host with customers.
[ "$HEAVY" ] || HEAVY=1 exec flock -o ${MC_TRANSLATE_HOME:-/opt/mc-translate}/work/heavy.lock nice -n 19 "$0" "$@"
# group.sh NAME KEY...: one native program with these plugins of the frozen list and what they need; top.py native then runs each of them with it.
. ${MC_TRANSLATE_HOME:-/opt/mc-translate}/env.sh; cd $T; G=$T/work/groups/$1; mkdir -p $G work/programs; n=$1; shift
chmod -R a+rX $T/captured
j=$(python3 -c 'import json,sys
d=json.load(open("repo/tests/top100/deps.json")); print(*dict.fromkeys(f"top/jars/{x}.jar" for k in sys.argv[1:] for x in d.get(k, [])+[k]))' "$@")
PLUGIN_TRANSLATE_HOME=$T/home PLUGIN_TRANSLATE_CPUS=4-11 PLUGIN_TRANSLATE_MEMORY=${MEM:-20} PLUGIN_TRANSLATE_JOBS=2 PLUGIN_TRANSLATE_SECONDS=9600 PLUGIN_TRANSLATE_OPT=${OPT:-b} bin/plugin-translate build $G $j > $G.txt 2>&1
s=$?; tail -3 $G.txt; [ $s = 0 ] || { cp $G/build/build.log $G.log 2>/dev/null; exit 1; }
rm -f $G/*.so; for f in $G/build/out/*.so; do case $f in */libawt_xawt.so|*/\*.so) ;; *) mv $f $G/;; esac; done; mv $G/build/out/program $G/program; cp $G/build/build.log $G.log; rm -rf $G/build $G/cache
mkdir -p $G/bridge; cp work/shim/plugin_bridge.so $G/bridge/
for k in "$@"; do ln -sfn $G/program work/programs/$k; done
