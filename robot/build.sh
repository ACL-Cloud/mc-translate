#!/bin/bash
# Builds the test player on the test machine, as an example of the client library (azalea, version of the game under test).
. /opt/mc-qa/env.sh; T=/opt/mc-translate; S=$T/work/azalea
[ -d $S/azalea ] || { mkdir -p $S; tar c -C /opt/mc-qa/src/azalea-26.4 --exclude=./target --exclude=./.git . | tar x -C $S; }
mkdir -p $S/azalea/examples/mcqa; rm -f $S/azalea/examples/mcqa.rs; cp $T/repo/robot/mcqa.rs $S/azalea/examples/mcqa/main.rs; cp $T/repo/robot/ui.rs $S/azalea/examples/mcqa/
cd $S && CARGO_TARGET_DIR=$T/target-robot CARGO_PROFILE_RELEASE_OPT_LEVEL=1 CARGO_PROFILE_RELEASE_LTO=off RUST_MIN_STACK=33554432 nice -n 5 taskset -c 4-11 cargo build --release --example mcqa -j 6 2>&1 | grep -E "^(error|warning: unused)|Finished|-->|^ *\|" | tail -60
cp $T/target-robot/release/examples/mcqa $T/bin/robot.new && mv $T/bin/robot.new $T/bin/robot
