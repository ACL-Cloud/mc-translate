#!/bin/bash
# Development only: runs the plugin side on a JVM (test machine), to try changes without a native build. It is also the
# rehearsal: what the plugins load by themselves is kept in captured/, for the native build.
export PATH=/usr/bin:/bin; T=${MC_TRANSLATE_HOME:-/opt/mc-translate}; m=(); while [[ $1 == -* ]]; do m+=("$1"); shift; done
c=$T/captured; P=$(dirname "$1")/prepared; rm -rf "$P"
$T/repo/tools/prep/prep.sh "$P" $c "${@:3}" || exit 1
A=; [ -f $T/work/agent-on ] && A=-agentlib:native-image-agent=config-output-dir=$T/work/agent/{pid}-{datetime},config-write-period-secs=20,config-write-initial-delay-secs=15
exec $T/tools/graal/bin/java $A "${m[@]}" -XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Dnativehost.capture=$c $(cat $T/work/devopts 2>/dev/null) --add-opens java.base/java.net=ALL-UNNAMED --add-opens java.base/java.lang=ALL-UNNAMED -cp "$(realpath $T/work/live/now):$T/libs/*:$P/*" nativehost.Main "$@"
