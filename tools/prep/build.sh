#!/bin/bash
# build.sh OUT CLASSPATH JDK_BIN: compiles the tools of this folder when they changed.
D=$(dirname "$(realpath "$0")"); [ $1/LuckPermsEvents.class -nt "$D/LuckPermsEvents.java" ] && [ $1/Prep.class -nt "$D/Prep.java" ] && [ $1/Fetch.class -nt "$D/Fetch.java" ] && exit 0
mkdir -p $1; exec $3/javac -nowarn -proc:none -cp "$2" -d $1 "$D"/*.java
