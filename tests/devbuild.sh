#!/bin/bash
# One heavy task at a time on the test machine, after everything else: it shares its host with customers.
[ "$HEAVY" ] || HEAVY=1 exec flock -o ${MC_TRANSLATE_HOME:-/opt/mc-translate}/work/heavy.lock nice -n 19 "$0" "$@"
# devbuild.sh: the API side and the bridge, for tests with the plugin side on a JVM.
. ${MC_TRANSLATE_HOME:-/opt/mc-translate}/env.sh
FAST=${FAST-1} $T/repo/shim/build.sh $T/repo/shim $MB $LIBS $EXTRA $T/work/shim-dev $JDK || exit 1
$T/repo/cargo.sh build --profile quick -p plugin-bridge --features dev -j 2 2>&1 | grep -E "^(error|warning)" -A9
mkdir -p $T/bin/dev; cp $T/target/quick/libplugin_bridge.so $T/bin/dev/new.so; mv $T/bin/dev/new.so $T/bin/dev/plugin_bridge.so
# A copy of its own for each build: servers that already run keep theirs.
mkdir -p $T/work/live; cd $T/work/live; n=$(date +%s); cp -a ../shim-dev/classes $n; ln -sfn $n now
for d in [0-9]*; do [ $d = $n ] || pgrep -f "live/$d:" > /dev/null || rm -r $d; done; true
