#!/usr/bin/env bash
# 运行 Python 采集模块，默认输出 data/wuhan_bus.xlsx。
set -euo pipefail
cd "$(dirname "$0")/.."

python collector/main.py "$@"
