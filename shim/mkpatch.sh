#!/bin/bash
# mkpatch.sh BASE_CLONE: writes base.patch, our changes to MockBukkit (commit cb66132) kept as a git work tree.
D=$(dirname "$(realpath "$0")"); cd "$1" && git add -AN && git diff > "$D/base.patch"
