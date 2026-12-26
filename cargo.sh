#!/bin/bash
# cargo.sh ARGS: builds on the test machine with its installed toolchain, low priority.
. /opt/mc-translate/env.sh; wait_bench
export RUSTUP_HOME=/opt/mc-qa/rustup CARGO_HOME=$T/cargo CARGO_TARGET_DIR=$T/target RUST_MIN_STACK=33554432
export PATH=$(ls -d /opt/mc-qa/rustup/toolchains/*/bin | head -1):$PATH
cd $T/repo && nice -n 19 cargo "$@"
