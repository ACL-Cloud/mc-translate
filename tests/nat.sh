#!/bin/bash
# nat.sh: rebuilds what changed and restarts the translation service, with everything the rehearsals recorded.
. /opt/mc-translate/env.sh; cd $T
repo/cargo.sh build --release -p plugin-translate -p plugin-bridge -j 6 2>&1 | grep -E "^error" -A9 && exit 1
systemctl stop mct-service 2>/dev/null; cp target/release/plugin-translate bin/; cp target/release/libplugin_bridge.so bin/plugin_bridge.so
FAST=1 repo/shim/build.sh $T/repo/shim $MB $LIBS $EXTRA $T/work/shim $JDK || exit 1
rm -rf libs-clean; python3 -I repo/tools/clean_libs.py libs libs-clean
cp=$T/work/shim/classes$(ls $T/libs/*.jar | sed 's/^/:/' | tr -d '\n'); repo/tools/prep/build.sh $T/work/prep "$cp" $JDK/bin || exit 1
ln -sfn $T/work/prep home/prep; ln -sfn $T/repo/adapters home/adapters; ln -sfn $T/captured home/captured
i=(); for d in $(find work/agent work/agent-base -name reachability-metadata.json); do i+=(--input-dir=$(dirname $d)); done
mkdir -p work/agent-all; $JDK/bin/native-image-utils generate "${i[@]}" --output-dir=work/agent-all || exit 1
python3 -I repo/tools/meta.py work/agent-all/reachability-metadata.json work/shim/classes home/meta/reachability-metadata.json libs/paper-api-*.jar
repo/tests/svc.sh; sleep 3
