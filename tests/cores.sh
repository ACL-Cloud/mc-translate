#!/bin/bash
# cores.sh: keeps our running processes on cores 4-11 (0-3 belong to the engine measurements).
for u in $(systemctl list-units --plain --no-legend 'mcqa-mct-*' 'mct-*' | awk '{print $1}'); do systemctl set-property --runtime $u AllowedCPUs=4-11; done
for p in $(pgrep -f "${MC_TRANSLATE_HOME:-/opt/mc-translate}/|repo/tests/"); do taskset -apc 4-11 $p; done > /dev/null 2>&1
exit 0
