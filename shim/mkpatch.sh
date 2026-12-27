#!/bin/bash
# mkpatch.sh BASE_CLONE: writes base.patch, our changes to MockBukkit (commit cb66132) kept as a git work tree.
D=$(dirname "$(realpath "$0")"); cd "$1" && git diff $(git rev-list --max-parents=0 HEAD) > "$D/new.patch" && { cmp -s "$D/new.patch" "$D/base.patch" && rm "$D/new.patch" || mv "$D/new.patch" "$D/base.patch"; }
