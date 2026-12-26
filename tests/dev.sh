#!/bin/bash
# dev.sh OUT JAR...: builds the bridge with the development switch and runs the scenario with the plugin side on a JVM.
. /opt/mc-translate/env.sh; O=$1; shift
FAST=${FAST-1} $T/repo/shim/build.sh $T/repo/shim $MB $LIBS $EXTRA $T/work/shim $JDK || exit 1
$T/repo/cargo.sh build --release -p plugin-bridge --features dev -j 6 2>&1 | grep -E "^(error|warning)" -A9
mkdir -p $T/bin/dev; cp $T/target/release/libplugin_bridge.so $T/bin/dev/plugin_bridge.so
cd $T; BRIDGE=$T/bin/dev/plugin_bridge.so PUMPKIN=$T/bin/pumpkin PLUGIN_BRIDGE_DEV=$T/repo/tests/devprog.sh timeout ${LIMIT:-300} python3 repo/tests/scenario.py native $T/runs/$O "$@"
