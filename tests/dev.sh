#!/bin/bash
# dev.sh OUT JAR...: builds the bridge with the development switch and runs the scenario with the plugin side on a JVM.
. ${MC_TRANSLATE_HOME:-/opt/mc-translate}/env.sh; O=$1; shift
$T/repo/tests/devbuild.sh || exit 1
cd $T; BRIDGE=$T/bin/dev/plugin_bridge.so PUMPKIN=$T/bin/pumpkin PLUGIN_BRIDGE_DEV=$T/repo/tests/devprog.sh timeout ${LIMIT:-300} python3 repo/tests/scenario.py native $T/runs/$O "$@"
