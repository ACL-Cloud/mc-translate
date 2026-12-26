#!/bin/bash
# Development helper: sync the sources to the test VM.
tar cz -C "$(dirname "$0")" --exclude=target --exclude=.git . | ~/tools/ops/qa411.sh 'rm -rf /opt/mc-translate/repo/shim/src; mkdir -p /opt/mc-translate/repo && tar xz -C /opt/mc-translate/repo'
