#!/bin/bash
# prep.sh OUT CAPTURED JAR...: classes of these plugins, ready for the compiler (or, in development, for a JVM).
T=/opt/mc-translate; J=$T/tools/graal/bin; D=$(dirname "$(realpath "$0")"); ASM=$(ls $T/libs/asm-*.jar | tr '\n' ':')
P=$T/work/shim/classes$(ls $T/libs/*.jar | sed 's/^/:/' | tr -d '\n')
exec 9> $T/work/prep.lock; flock 9; [ $T/work/prep/Prep.class -nt "$D/Prep.java" ] && [ $T/work/prep/Fetch.class -nt "$D/Fetch.java" ] || { mkdir -p $T/work/prep; $J/javac -nowarn -proc:none -cp "$P" -d $T/work/prep "$D"/*.java || exit 1; }
exec 9>&-
O="-XX:TieredStopAtLevel=1 -XX:+UseSerialGC"
for j in "${@:3}"; do [ -e "$2/$(basename "$j")/fetched" ] || { mkdir -p $T/work/fetch; (cd $T/work/fetch && flock lock $J/java $O -cp "$T/work/prep:$P" Fetch "$2" "${@:3}") || exit 1; break; }; done
mkdir -p "$1"; exec $J/java $O -cp "$T/work/prep:$ASM" Prep "$P" "$D/../../shim/resources/nativehost-renames.txt" "$1" "$2" "${@:3}"
