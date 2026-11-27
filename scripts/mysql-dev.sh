#!/usr/bin/env bash
# 项目自己的 MySQL 5.7 实例：127.0.0.1:3307，数据目录在 ~/.bus-graph-pro。
# 不动系统里 3306 那个实例。
set -euo pipefail

MYSQL_HOME="${MYSQL_HOME:-/c/Program Files/MySQL/MySQL Server 5.7}"
BASE_DIR="${HOME}/.bus-graph-pro"
DATADIR="${BASE_DIR}/mysql-data"
INI="${BASE_DIR}/mysql-my.ini"
LOGFILE="${BASE_DIR}/mysqld.log"
PIDFILE="${BASE_DIR}/mysqld.pid"
PORT="${MYSQL_PORT:-3307}"

MYSQLD="${MYSQL_HOME}/bin/mysqld.exe"
MYSQLADMIN="${MYSQL_HOME}/bin/mysqladmin.exe"
MYSQL="${MYSQL_HOME}/bin/mysql.exe"

mkdir -p "$BASE_DIR"

# Git Bash 的 /c/... 路径 MySQL 不认；转成 C:/...。
winpath() {
  if command -v cygpath >/dev/null 2>&1; then
    cygpath -m "$1"
  else
    printf '%s\n' "$1" | sed -E 's|^/c/|C:/|'
  fi
}

# 按当前用户的 HOME 生成配置，别把作者路径写死进仓库。
write_ini() {
  cat > "$INI" <<EOF
[mysqld]
basedir=$(winpath "$MYSQL_HOME")
datadir=$(winpath "$DATADIR")
port=${PORT}
bind-address=127.0.0.1
character-set-server=utf8mb4
collation-server=utf8mb4_unicode_ci
EOF
}

is_up() {
  # 用真实查询而不是 mysqladmin ping：ping 在 access denied 时也返回 0，会骗过等待循环
  "$MYSQL" --protocol=TCP -h127.0.0.1 -P"$PORT" -uroot -e "SELECT 1" >/dev/null 2>&1
}

init_db() {
  "$MYSQL" --protocol=TCP -h127.0.0.1 -P"$PORT" -uroot <<'SQL'
CREATE DATABASE IF NOT EXISTS bus_graph CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS bus_graph_test CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER IF NOT EXISTS 'bus'@'%' IDENTIFIED BY 'buspass';
GRANT ALL PRIVILEGES ON bus_graph.* TO 'bus'@'%';
GRANT ALL PRIVILEGES ON bus_graph_test.* TO 'bus'@'%';
FLUSH PRIVILEGES;
SQL
}

start() {
  if is_up; then
    echo "MySQL 已在 127.0.0.1:${PORT} 运行"
    return 0
  fi

  write_ini

  if [ ! -d "$DATADIR" ] || [ -z "$(ls -A "$DATADIR" 2>/dev/null || true)" ]; then
    echo "初始化 MySQL 数据目录 ${DATADIR} ..."
    mkdir -p "$DATADIR"
    "$MYSQLD" --defaults-file="$INI" --initialize-insecure
  fi

  echo "启动 MySQL ..."
  nohup "$MYSQLD" --defaults-file="$INI" --console > "$LOGFILE" 2>&1 &
  echo $! > "$PIDFILE"

  for _ in $(seq 1 60); do
    if is_up; then
      init_db
      echo "MySQL 已启动：127.0.0.1:${PORT}（库 bus_graph / bus_graph_test，用户 bus）"
      return 0
    fi
    sleep 1
  done

  echo "MySQL 启动失败，日志：${LOGFILE}" >&2
  tail -20 "$LOGFILE" >&2 || true
  return 1
}

stop() {
  if is_up; then
    "$MYSQLADMIN" --protocol=TCP -h127.0.0.1 -P"$PORT" -uroot shutdown
    echo "MySQL 已停止"
  else
    echo "MySQL 没在运行"
  fi
  rm -f "$PIDFILE"
}

status() {
  if is_up; then
    echo "MySQL 运行中：127.0.0.1:${PORT}"
  else
    echo "MySQL 未运行"
    return 1
  fi
}

case "${1:-start}" in
  start) start ;;
  stop) stop ;;
  status) status ;;
  *) echo "用法: $0 {start|stop|status}" >&2; exit 2 ;;
esac
