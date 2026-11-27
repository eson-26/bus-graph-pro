#!/usr/bin/env bash
# 运行中重导入：需要应用已启动，并设置 ADMIN_TOKEN。
set -euo pipefail

BASE_URL="${BASE_URL:-http://localhost:${SERVER_PORT:-18080}}"
: "${ADMIN_TOKEN:?请先 export ADMIN_TOKEN=...}"

curl -s -X POST \
  -H "X-Admin-Token: ${ADMIN_TOKEN}" \
  "${BASE_URL}/api/v1/admin/reimport"
echo
