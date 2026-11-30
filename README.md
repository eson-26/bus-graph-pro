# 武汉公交换乘查询服务

武汉公交线路与站点数据的采集、导入和换乘查询。给定起点和终点，返回换乘次数最少、其次总站数最少的方案。

## 数据流

```text
collector/ (Python)  →  data/wuhan_bus.xlsx  →  MySQL  →  内存图  →  字典序 Dijkstra  →  REST API
```

- 采集：Python 抓取图吧公交武汉站的线路和站点，输出 Excel（65 条线路、923 个站点、1430 行站序）。
- 导入：服务启动时如果 `route` 表为空，读取 Excel 写入 MySQL；也支持运行中重导入。
- 查询：图放内存，状态为「当前站点 + 当前线路」，按换乘次数、站数做字典序比较。
- 缓存：Caffeine（L1）+ Redis（L2），key 带 `graphVersion`，重导入后旧缓存自然失效。

## 技术栈

| 层 | 选型 |
|---|---|
| 语言 / 运行时 | Java 21、虚拟线程 |
| 框架 | Spring Boot 3.4、Spring MVC、Bean Validation |
| 持久化 | MyBatis 3、HikariCP、MySQL 5.7 |
| 缓存 | Caffeine（L1）、Redis 8 / Lettuce（L2） |
| 文档 | springdoc-openapi（Swagger UI） |
| 测试 | JUnit 5、MockMvc、真实 MySQL / Redis |
| 交付 | Maven Wrapper、Dockerfile、docker-compose、GitHub Actions |

## 快速开始

前置：JDK 21、Maven、MySQL 5.7、Redis。

```bash
./scripts/dev-up.sh
```

首次启动时如果 `route` 表为空，会自动从 `data/wuhan_bus.xlsx` 导入；重复启动只加载内存图。

- 查询页：http://localhost:18080/
- Swagger：http://localhost:18080/swagger-ui/index.html

也可以直接请求接口：

```bash
curl -s -G "http://localhost:18080/api/v1/journeys" \
  --data-urlencode "from=汉口火车站" \
  --data-urlencode "to=武昌火车站综合体站"
```

```json
{
  "from": "汉口火车站",
  "to": "武昌火车站综合体站",
  "transfers": 0,
  "totalStops": 13,
  "legs": [
    {"routeNo": "10路", "board": "汉口火车站", "alight": "武昌火车站综合体站", "stops": 13}
  ],
  "graphVersion": 1
}
```

跑测试（需要本地 MySQL / Redis 已启动）：

```bash
./mvnw verify
```

## 更新数据

仓库里带了采集好的 Excel，直接启动即可。需要重新采集时：

```bash
python -m pip install -r collector/requirements.txt
./scripts/collect.sh                 # 抓取并覆盖 data/wuhan_bus.xlsx
```

服务已经在运行时，可以采集后直接在线重导入：

```bash
export ADMIN_TOKEN=<你的 token>
./scripts/collect-and-reimport.sh
```

`ADMIN_TOKEN` 在 `.env` 里配置；导入接口默认不暴露。

## API

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/v1/journeys?from=&to=&maxTransfers=&maxStops=&preference=` | 最优换乘方案 |
| POST | `/api/v1/journeys/batch` | 批量查询，一次最多 200 条 |
| GET | `/api/v1/stations/search?q=&limit=` | 站名搜索，前缀优先 |
| GET | `/api/v1/stations/{name}/routes` | 经过某站的线路 |
| GET | `/api/v1/routes/{no}` | 线路详情（站序） |
| GET | `/api/v1/meta/stats` | 线路 / 站点 / 连通片 / 图版本 / 缓存统计 |
| POST | `/api/v1/admin/reimport` | 重导入，需要 `X-Admin-Token` |
| GET | `/actuator/health`、`/actuator/metrics` | 健康与指标 |

错误统一返回：

```json
{"code": "NO_PATH", "message": "两站不在同一片公交网", "details": {"reachable": 875, "total": 923}, "traceId": "cd284db0"}
```

## 性能

2000 次请求、32 并发，压测同一对已预热站点：

```json
{"requests":2000,"concurrency":32,"qps":2676.6,"p50Ms":8.27,"p95Ms":28.24,"p99Ms":58.10,"errors":0}
{"requests":2000,"concurrency":32,"qps":3575.8,"p50Ms":6.47,"p95Ms":24.59,"p99Ms":44.21,"errors":0}
```

这是缓存命中路径的 HTTP 吞吐。冷查询走字典序 Dijkstra，状态约 1430 个，单次约 5 ms 量级。完整记录见 [docs/benchmark.md](docs/benchmark.md)。

## 测试

`./mvnw verify` 共 62 个测试：

- 算法：直达 / 一次换乘 / 多次换乘 / 不连通 / 同站 / 约束 / 偏好
- 对拍：字典序 Dijkstra 与分层 BFS 比较最少换乘次数
- 数据：真实数据导入、重复导入幂等、版本递增
- 接口：MockMvc 覆盖 200 / 400 / 404、错误码、中文站名、批量顺序
- 缓存：L1 / L2 命中、空结果缓存、重导入后版本失效、Redis 故障降级
- 并发：8 线程持续查询 + 3 次重导入

CI 使用 MySQL 5.7 + Redis 7 service 跑 `./mvnw -B verify`。

## 目录

```text
collector/            Python 采集模块（输出 data/wuhan_bus.xlsx）
data/                 线路数据
scripts/              本地启动、采集、导入、压测脚本
src/main/java/        Spring Boot 服务
src/test/java/        单元测试与集成测试
docs/benchmark.md     压测记录
```

## 说明

- 数据分成 4 个连通片：875（主城）/ 32（阳逻·新洲）/ 11（光谷二路富士康一带）/ 5（宋家岗·黄花涝）。跨片查询返回 `NO_PATH`。
- 每条线路只有上行方向，查询时按无向处理。
- 换乘查询要求精确站名；站名搜索支持前缀和包含匹配。
- 站名使用 `utf8mb4_bin`，避免「巨龙大道F阳光城站」和「巨龙大道f阳光城站」被合并。
- 导入时以只读模式打开 xlsx，不会回写源文件。
