#!/bin/bash
# build.sh LIBS_DIR OUT_DIR JDK: compiles the test plugins against the public API.
set -e; cd "$(dirname "$0")"; mkdir -p "$2"
for p in Tiny Watcher Probe Views; do
  t=$(mktemp -d); "$3/bin/javac" --release 21 -nowarn -proc:none -cp "$1/*" -d "$t" $p/src/*.java
  cp $p/*.yml "$t"; "$3/bin/jar" --create --file "$2/$p.jar" -C "$t" .; rm -rf "$t"
done
