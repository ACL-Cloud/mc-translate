#!/bin/bash
# Offline: pass the pinned Bukkit jar and the kit's libs directory. Use the kit JDK.
set -eu
cd "$(dirname "$0")/.."
echo "f559bad1effa0eaa00f44191d13512dcce962f271186043ed7ee1c10f39f36cf  $1" | sha256sum -c -
mkdir -p .check
out=$(mktemp -d .check/events-XXXXXXXX)
mkdir -p "$out/captured/8e8350b3-1509558"
unzip -p "$1" luckperms-bukkit.jarinjar > "$out/captured/8e8350b3-1509558/core.jar"
javac -proc:none -cp "$2/*" -d "$out" tools/prep/*.java
java -Dadapters="$out" -cp "$out:$2/*" Prep '' /dev/null "$out" "$out/captured" "$1"
java -Xverify:all -cp "$out/p0.jar:$2/*" tests/CheckLuckPermsEvents.java
