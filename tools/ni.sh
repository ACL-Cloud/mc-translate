#!/bin/bash
# Development helper: native-image of a main class. ni.sh <out> <main> <metadata dirs> <plugin jar...>
. /opt/mc-translate/env.sh; wait_bench
OUT=$1 MAIN=$2 META=$3; shift 3; CP="$T/work/shim/classes:$(ls $T/libs-clean/*.jar | tr '\n' ':')$(echo "$@" | tr ' ' ':')"
mkdir -p $OUT; cd $OUT; time $JDK/bin/native-image -march=x86-64-v2 --gc=serial -J-Xmx10g -O${OPT:-1} -H:ConfigurationFileDirectories=$META --enable-url-protocols=jar $NIARGS -cp "$CP" $MAIN prog > build.log 2>&1
grep -vE '^\s+[0-9.]+(MiB|KiB|kB)' build.log | tail -${TAILN:-14}; ls -la prog
