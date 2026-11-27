#!/usr/bin/env bash
# 用法: scripts/bench.sh [请求数] [并发数]；应用需先启动。
set -euo pipefail
cd "$(dirname "$0")/.."

REQUESTS="${1:-2000}"
CONCURRENCY="${2:-32}"
BASE_URL="${BASE_URL:-http://localhost:${SERVER_PORT:-18080}}"

./mvnw -q compile exec:java \
  -Dexec.mainClass=com.wuhanbus.pro.bench.BenchmarkRunner \
  -Dexec.args="--requests=${REQUESTS} --concurrency=${CONCURRENCY} --url=${BASE_URL}/api/v1/journeys"
