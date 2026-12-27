#!/bin/bash
# devbuild.sh: the API side and the bridge, for tests with the plugin side on a JVM.
. /opt/mc-translate/env.sh
FAST=${FAST-1} $T/repo/shim/build.sh $T/repo/shim $MB $LIBS $EXTRA $T/work/shim $JDK || exit 1
$T/repo/cargo.sh build --profile quick -p plugin-bridge --features dev -j 6 2>&1 | grep -E "^(error|warning)" -A9
mkdir -p $T/bin/dev; cp $T/target/quick/libplugin_bridge.so $T/bin/dev/plugin_bridge.so
