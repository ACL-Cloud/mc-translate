#!/bin/bash
# Stops our own test runs.
pkill -f "^python3 repo/tests/scenario.py"; pkill -f "^timeout .*scenario.py"; pkill -f "^/opt/mc-translate/bin/pumpkin"; sleep 3; exit 0
