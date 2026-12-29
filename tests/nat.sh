#!/bin/bash
# One heavy task at a time on the test machine, after everything else: it shares its host with customers.
[ "$HEAVY" ] || HEAVY=1 exec flock -o ${MC_TRANSLATE_HOME:-/opt/mc-translate}/work/heavy.lock nice -n 19 "$0" "$@"
# The API classes are built apart from those of the development runs, which may be rebuilt during a translation.
# nat.sh: rebuilds what changed and restarts the translation service, with everything the rehearsals recorded.
. ${MC_TRANSLATE_HOME:-/opt/mc-translate}/env.sh; cd $T
repo/cargo.sh build --release -p plugin-translate -p plugin-bridge -j 2 2>&1 | grep -E "^error" -A9 && exit 1
systemctl stop mct-service 2>/dev/null; cp target/release/plugin-translate bin/; cp target/release/libplugin_bridge.so bin/plugin_bridge.so
FAST=1 repo/shim/build.sh $T/repo/shim $MB $LIBS $EXTRA $T/work/shim $JDK || exit 1
rm -rf libs-clean; python3 -I repo/tools/clean_libs.py libs libs-clean
cp=$T/work/shim/classes$(ls $T/libs/*.jar | sed 's/^/:/' | tr -d '\n'); repo/tools/prep/build.sh $T/work/prep "$cp" $JDK/bin || exit 1
repo/cargo.sh build --profile quick -p plugin-bridge --features dev -j 2 2>&1 | grep -E "^error" -A9 && exit 1
cp target/quick/libplugin_bridge.so work/shim/plugin_bridge.so # the groups built with these classes keep it
chmod -R a+rX captured # the build runs under an account of its own
rm -rf home/adapters; cp -r repo/adapters home/; ln -sfn $T/work/prep home/prep; ln -sfn $T/captured home/captured
# Copies: a rehearsal that was cut short leaves its lock, or half a file.
rm -rf work/agent-in; i=(); n=0; for f in $(find work/agent work/agent-base -name reachability-metadata.json -size +0); do d=work/agent-in/$((n++)); python3 -Ic 'import json, sys; json.load(open(sys.argv[1]))' $f 2> /dev/null || continue; mkdir -p $d; cp $f $d; i+=(--input-dir=$d); done
mkdir -p work/agent-all; $JDK/bin/native-image-utils generate "${i[@]}" --output-dir=work/agent-all || exit 1
python3 -I repo/tools/meta.py work/agent-all/reachability-metadata.json work/shim/classes home/meta/reachability-metadata.json libs/paper-api-*.jar
