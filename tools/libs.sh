#!/bin/bash
# libs.sh DIR: public libraries the original server gives to plugins, from Maven Central, same versions. Replaces other versions in DIR.
while IFS=: read -r g a v; do
  [ -f "$1/$a-$v.jar" ] && continue
  curl -fsSL -o "$1/$a-$v.tmp" "https://repo1.maven.org/maven2/${g//.//}/$a/$v/$a-$v.jar" || { rm -f "$1/$a-$v.tmp"; echo "absent: $a $v"; continue; }
  rm -f "$1/$a"-[0-9]*.jar; mv "$1/$a-$v.tmp" "$1/$a-$v.jar"
done < "$(dirname "$(realpath "$0")")/libs.txt"
