#!/usr/bin/env bash
# 项目用的 Redis：127.0.0.1:6379。优先用 PATH 里的 redis-server，
# 否则用本机解压的 Windows 版 Redis。
set -euo pipefail

BASE_DIR="${HOME}/.bus-graph-pro"
PORT="${REDIS_PORT:-6379}"
LOGFILE="${BASE_DIR}/redis.log"
PIDFILE="${BASE_DIR}/redis.pid"
REDIS_HOME="${REDIS_HOME:-/c/Users/ins/dev/redis-8.8.0/Redis-8.8.0-Windows-x64-msys2}"

if command -v redis-server >/dev/null 2>&1; then
  REDIS_SERVER="redis-server"
  REDIS_CLI="redis-cli"
else
  REDIS_SERVER="${REDIS_HOME}/redis-server.exe"
  REDIS_CLI="${REDIS_HOME}/redis-cli.exe"
fi

mkdir -p "$BASE_DIR"

is_up() {
  "$REDIS_CLI" -p "$PORT" ping 2>/dev/null | grep -q PONG
}

start() {
  if is_up; then
    echo "Redis 已在 127.0.0.1:${PORT} 运行"
    return 0
  fi
  if [ ! -x "$REDIS_SERVER" ]; then
    echo "找不到 redis-server：$REDIS_SERVER（设 REDIS_HOME 或装 redis）" >&2
    return 1
  fi
  nohup "$REDIS_SERVER" --port "$PORT" --bind 127.0.0.1 --save "" --appendonly no \
    > "$LOGFILE" 2>&1 &
  echo $! > "$PIDFILE"
  for _ in $(seq 1 30); do
    if is_up; then
      echo "Redis 已启动：127.0.0.1:${PORT}"
      return 0
    fi
    sleep 1
  done
  echo "Redis 启动失败，日志：${LOGFILE}" >&2
  tail -20 "$LOGFILE" >&2 || true
  return 1
}

stop() {
  if is_up; then
    "$REDIS_CLI" -p "$PORT" shutdown nosave || true
    echo "Redis 已停止"
  else
    echo "Redis 没在运行"
  fi
  rm -f "$PIDFILE"
}

status() {
  if is_up; then
    echo "Redis 运行中：127.0.0.1:${PORT}"
  else
    echo "Redis 未运行"
    return 1
  fi
}

case "${1:-start}" in
  start) start ;;
  stop) stop ;;
  status) status ;;
  *) echo "用法: $0 {start|stop|status}" >&2; exit 2 ;;
esac
