#!/bin/bash
# Starts the translation service of the test machine.
T=${MC_TRANSLATE_HOME:-/opt/mc-translate}; mkdir -p $T/run $T/work/svc
systemctl stop mct-service 2>/dev/null; systemctl reset-failed mct-service 2>/dev/null
rm -f $T/run/translate.sock
systemd-run -q --unit=mct-service -p Nice=19 -p AllowedCPUs=4-11 --setenv=PLUGIN_TRANSLATE_CPUS=4-11 -p AllowedCPUs=4-11 --setenv=PLUGIN_TRANSLATE_HOME=$T/home --setenv=PLUGIN_TRANSLATE_KEEP=1 --setenv=PLUGIN_TRANSLATE_JOBS=8 --setenv=PLUGIN_TRANSLATE_OPT=${OPT:-b} $T/bin/plugin-translate serve $T/run/translate.sock $T/work/svc
