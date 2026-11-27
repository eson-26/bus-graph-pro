#!/usr/bin/env bash
# 一键起本地依赖 + 应用。依赖已经在跑时会跳过。
set -euo pipefail
cd "$(dirname "$0")/.."

./scripts/mysql-dev.sh start
./scripts/redis-dev.sh start

export SERVER_PORT="${SERVER_PORT:-18080}"
exec ./mvnw -q spring-boot:run
