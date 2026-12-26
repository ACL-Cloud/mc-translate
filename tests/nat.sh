#!/bin/bash
# nat.sh: rebuilds what changed and restarts the translation service.
. /opt/mc-translate/env.sh; cd $T
repo/cargo.sh build --release -p plugin-translate -p plugin-bridge -j 6 2>&1 | grep -E "^error" -A9
systemctl stop mct-service 2>/dev/null; cp target/release/plugin-translate bin/; cp target/release/libplugin_bridge.so bin/plugin_bridge.so
FAST=1 repo/shim/build.sh $T/repo/shim $MB $LIBS $EXTRA $T/work/shim $JDK
python3 -I repo/tools/meta.py work/agent/reachability-metadata.json work/shim/classes home/meta/reachability-metadata.json
repo/tests/svc.sh; sleep 3
