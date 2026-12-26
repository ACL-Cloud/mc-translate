#!/bin/bash
# Development only: runs the plugin side on a JVM (test machine), to try changes without a native build.
# With AGENT=DIR it also records the reflection and resources used, for the native build.
T=/opt/mc-translate; m=(); while [[ $1 == -* ]]; do m+=("$1"); shift; done
jars=$(printf '%s:' "${@:3}")
A=; [ -f $T/work/agent-on ] && A=-agentlib:native-image-agent=config-merge-dir=$T/work/agent
exec $T/tools/graal/bin/java $A "${m[@]}" -XX:TieredStopAtLevel=1 -cp "$T/work/shim/classes:$T/libs/*:$jars" nativehost.Main "$@"
