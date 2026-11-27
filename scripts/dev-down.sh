#!/usr/bin/env bash
# 停掉项目自己的 MySQL（和以后加的 Redis）。
set -uo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"

"${SCRIPT_DIR}/mysql-dev.sh" stop || true

if [ -x "${SCRIPT_DIR}/redis-dev.sh" ]; then
  "${SCRIPT_DIR}/redis-dev.sh" stop || true
fi
