#!/bin/bash
# prep.sh OUT CAPTURED JAR...: classes of these plugins, ready for a JVM of the test machine (rehearsal). The translation service calls Prep itself.
T=/opt/mc-translate; J=$T/tools/graal/bin; D=$(dirname "$(realpath "$0")"); H=$T/home
P=$(realpath $T/work/live/now)$(ls $T/libs/*.jar | sed 's/^/:/' | tr -d '\n')
exec 9> $T/work/prep.lock; flock 9; "$D/build.sh" $T/work/prep "$P" $J || exit 1; exec 9>&-
O="-XX:TieredStopAtLevel=1 -XX:+UseSerialGC"
mkdir -p $T/work/fetch; (cd $T/work/fetch && flock lock $J/java $O -cp "$T/work/prep:$P" Fetch "$2" "${@:3}") || exit 1
mkdir -p "$1"; exec $J/java $O -Dadapters="$D/../../adapters" -cp "$T/work/prep:$P" Prep "$P" "$D/../../shim/resources/nativehost-renames.txt" "$1" "$2" "${@:3}"
