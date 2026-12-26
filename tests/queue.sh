#!/bin/bash
# queue.sh: whole set of comparisons, one after the other. JARS lists are test plugins and downloaded ones.
cd /opt/mc-translate; export PUMPKIN=$PWD/bin/pumpkin
run() { STEPS=$PWD/repo/tests/$2.json python3 repo/tests/scenario.py $1 $PWD/runs/$3 ${@:4} > runs/$3.txt 2>&1; echo "$3 done"; }
run paper homes paperh jars/just-tpa/plugin.jar jars/sethome/plugin.jar
run native homes nath jars/just-tpa/plugin.jar jars/sethome/plugin.jar
run native probe natp testjars/Tiny.jar testjars/Probe.jar jars/ProtocolLib/plugin.jar jars/LuckPerms/plugin.jar
