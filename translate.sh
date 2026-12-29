#!/usr/bin/env bash
set -eu
umask 077
exec python3 -I "$(dirname "$(realpath "$0")")/tools/translate.py" "$@"
