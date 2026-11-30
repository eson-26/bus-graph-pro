#!/usr/bin/env bash
# 采集最新数据，并通知运行中的服务重新导入。
# 需要先启动服务并设置 ADMIN_TOKEN；没有 token 时只更新 Excel。
set -euo pipefail
cd "$(dirname "$0")/.."

python collector/main.py "$@"

if [ -z "${ADMIN_TOKEN:-}" ]; then
  echo "ADMIN_TOKEN 未设置，跳过在线重导入；重启服务后加载新数据。"
  exit 0
fi

BASE_URL="${BASE_URL:-http://localhost:${SERVER_PORT:-18080}}"
curl -fsS -X POST \
  -H "X-Admin-Token: ${ADMIN_TOKEN}" \
  "${BASE_URL}/api/v1/admin/reimport"
echo
