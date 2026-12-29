#!/bin/bash
# Development helper: sync the sources to the test VM.
set -eo pipefail
root=${MC_TRANSLATE_HOME:-/opt/mc-translate}
[[ $root =~ ^/[a-zA-Z0-9_./-]+$ && $root != *..* && $root != / ]] || exit 2
tar cz -C "$(dirname "$0")" --exclude=target --exclude=.git . |
    ~/tools/ops/qa411.sh "set -e; mkdir -p '$root/repo'; cd '$root/repo'; rm -rf shim/src adapters; tar xz"
