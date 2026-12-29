#!/bin/bash
# bg.sh NAME CMD...: runs a command in the background on the test machine; output in runs/NAME.txt, ends with FINI.
n=$1; shift; mkdir -p ${MC_TRANSLATE_HOME:-/opt/mc-translate}/runs; cd ${MC_TRANSLATE_HOME:-/opt/mc-translate}
setsid nohup taskset -c 4-11 bash -c '"$@"; echo "FINI $?"' _ "$@" > runs/$n.txt 2>&1 < /dev/null &
