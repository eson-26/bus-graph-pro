# bus-graph-pro

武汉公交换乘查询服务：真实线路数据 → MySQL → 启动时构建内存图 → 字典序 Dijkstra → REST API → Caffeine + Redis 两级缓存。

不是玩具 demo：数据是真的（65 条线路、923 个站点），算法有交叉验证，缓存和并发有指标，随项目附带压测脚本和 CI 配置。

## 功能

- **换乘查询**：任意次换乘，先比换乘次数、再比总站数；支持 `maxTransfers`、`maxStops` 约束和 `preference=stops` 偏好。
- **站点搜索**：前缀优先、包含次之，`%`/`_` 按字面量处理。
- **线路详情**：线路站序、首末站。
- **批量查询**：一次最多 200 条，单条失败不影响整批，按输入顺序返回。
- **两级缓存**：L1 Caffeine + L2 Redis，命中率可在 `/api/v1/meta/stats` 查看。
- **运维入口**：带 token 的重导入，导入后图原子替换、缓存版本自然失效。
- **可观测**：Actuator、Micrometer 指标、每个请求的 `X-Trace-Id`、统一错误码。

## 架构

```mermaid
flowchart LR
  C[查询页 / curl / Swagger] --> W[Controller<br/>校验 / 统一响应]
  W --> S[Service<br/>查询编排 / 缓存]
  S --> L1[Caffeine L1]
  S --> L2[Redis L2]
  S --> G[内存图<br/>启动时构建]
  S --> R[MyBatis Mapper]
  R --> DB[(MySQL 5.7)]
  DB -->|启动 / 重导入| G
  G --> A[字典序 Dijkstra]
  A --> S
  W --> M[Micrometer / Actuator]
```

## 技术栈

| 层 | 选型 |
|---|---|
| 语言 / 运行时 | Java 21、虚拟线程 |
| 框架 | Spring Boot 3.4、Spring MVC、Bean Validation |
| 持久化 | MyBatis 3、HikariCP、MySQL 5.7 |
| 缓存 | Caffeine（L1）、Redis 8 / Lettuce（L2） |
| 文档 | springdoc-openapi（Swagger UI） |
| 测试 | JUnit 5、MockMvc、真实 MySQL/Redis |
| 交付 | Maven Wrapper、Dockerfile、docker-compose、GitHub Actions |

## 快速开始

前置：JDK 21、MySQL 5.7、Redis（脚本会检查/启动本机实例）。

```bash
scripts/dev-up.sh
```

- 首次启动如果 `route` 表为空，会自动从 `data/wuhan_bus.xlsx` 导入；重复启动只加载内存图。
- 查询页：<http://localhost:18080/>
- Swagger：<http://localhost:18080/swagger-ui/index.html>
- 换端口：`SERVER_PORT=9000 scripts/dev-up.sh`。默认 18080 是因为开发机 8080 被别的服务占用。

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

跑测试（需要本地 MySQL/Redis 已启动）：

```bash
./mvnw verify
```

## API

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/v1/journeys?from=&to=&maxTransfers=&maxStops=&preference=` | 最优换乘方案 |
| POST | `/api/v1/journeys/batch` | 批量查询，body `{"queries":[{...}]}` |
| GET | `/api/v1/stations/search?q=&limit=` | 站名搜索，limit 夹在 1~100 |
| GET | `/api/v1/stations/{name}/routes` | 经过某站的线路 |
| GET | `/api/v1/routes/{no}` | 线路详情（站序） |
| GET | `/api/v1/meta/stats` | 线路/站点/连通片/图版本/缓存统计 |
| POST | `/api/v1/admin/reimport` | 内部重导入，需要 `X-Admin-Token` |
| GET | `/actuator/health`、`/actuator/metrics` | 健康与指标 |

错误统一为：

```json
{"code": "NO_PATH", "message": "两站不在同一片公交网", "details": {"reachable": 875, "total": 923}, "traceId": "cd284db0"}
```

错误码：`INVALID_PARAM`、`SAME_STATION`、`STATION_NOT_FOUND`、`NO_PATH`、`ROUTE_NOT_FOUND`、`UNAUTHORIZED`、`NOT_FOUND`、`INTERNAL_ERROR`。

## 性能

2000 次请求、32 并发（命中同一对站点，缓存已预热）。两次复测：

```json
{"requests":2000,"concurrency":32,"qps":2676.6,"p50Ms":8.27,"p95Ms":28.24,"p99Ms":58.10,"errors":0}
{"requests":2000,"concurrency":32,"qps":3575.8,"p50Ms":6.47,"p95Ms":24.59,"p99Ms":44.21,"errors":0}
```

缓存统计（首轮）：`l1.hit=2099, l1.miss=1, l2.hit=1, error=0`。两次差异来自 JIT 预热和缓存版本切换，写区间更诚实。

这组数代表**缓存命中路径**的 HTTP 吞吐；冷查询走字典序 Dijkstra，状态约 1430 个，单次约 5 ms 量级。完整记录见 [docs/benchmark.md](docs/benchmark.md)。

## 设计取舍

1. **图放内存，MySQL 只做事实来源**：923 站、约 1430 个状态，全量图很小；每次查询查库会退化成 N+1，数据库变成热点。数据涨到百万级时再换成邻接表预计算 + Redis 图缓存。
2. **状态是「站点 + 当前线路」**：只记站点分不清「接着坐」和「要换乘」。继续坐的代价是站数，换乘的代价是换乘次数，两个代价非负可累加，所以字典序 Dijkstra 正确。
3. **两级缓存 + 版本号**：`graphVersion` 落 `app_meta` 表，缓存 key 带版本；重导入后版本 +1，旧 key 靠 TTL 淘汰，不会出现重启后命中旧图结果的静默 bug。
4. **并发口径不吹牛**：Web 层用虚拟线程，收益在缓存未命中时的 Redis/MySQL 阻塞 I/O；批量主体是纯 CPU 图算法，用核数个平台线程的固定池。虚拟线程不会让 CPU 并行度超过核数。
5. **站名用 `utf8mb4_bin`**：数据里同时存在「巨龙大道F阳光城站」和「巨龙大道f阳光城站」，大小写不敏感的排序规则会把 923 并成 922；精确站名必须区分大小写。
6. **导入先建图、再事务替换、最后原子切换**：导入失败不会把库里数据删空；查询要么看到旧图、要么看到新图，不会看到半成品。

## 数据说明

- 数据源：`data/wuhan_bus.xlsx`，65 条线路、923 个站点、1430 行站序。
- 数据分成 4 个连通片：875（主城）/ 32（阳逻·新洲）/ 11（光谷二路富士康一带）/ 5（宋家岗·黄花涝）。跨片查询返回 `NO_PATH`，不是算法缺陷。
- 每条线路只有上行方向，查询时按无向处理。
- xlsx 里的 `sharedStrings.xml` 有损坏，POI 能跳过；读取时显式用只读模式，因为 POI 默认读写模式会在关闭时“修复”并回写源文件。
- 读取源文件不会修改它：有测试对文件做前后字节比对。
- 站点名可以搜索，但换乘查询要求**精确站名**。

## 测试

当前 `./mvnw verify`：**62 个测试全绿**。

- 算法：直达 / 一次换乘 / 多次换乘 / 不连通 / 同站 / 约束超限 / 偏好切换。
- 对拍：字典序 Dijkstra 与暴力分层 BFS 比对最少换乘次数。
- 数据层：真实数据导入、重复导入幂等、版本递增、内存图可用。
- 接口：MockMvc 覆盖 200/400/404、错误码、中文站名、批量顺序与单条隔离。
- 缓存：L1/L2 命中、空结果缓存、重导入后版本失效、Redis 故障降级。
- 并发：8 线程持续查询 + 3 次重导入，不允许异常。
- CI：GitHub Actions 起 MySQL 5.7 + Redis 7 service 跑 `./mvnw -B verify`。

## 部署

```bash
cp .env.example .env      # 改 ADMIN_TOKEN
docker compose up --build
```

应用映射到宿主机 `18080`。Docker 相关文件在开发机上没有实际运行（本机未装 Docker），CI 负责构建与测试。

## 目录结构

```
src/main/java/com/wuhanbus/pro/
├── algo/       内存图、字典序 Dijkstra
├── cache/      Caffeine + Redis 两级缓存
├── config/     应用配置、启动引导
├── data/       xlsx 读取、导入记录
├── mapper/     MyBatis Mapper
├── service/    查询、导入、批量
├── support/    错误码、traceId、LIKE 转义
└── web/        Controller、DTO、全局异常
```

## 局限

- 不接实时公交位置、首末班、票价；数据是静态快照。
- 只有上行站序，按无向处理；不区分线路方向。
- 「换乘次数优先」在稀疏数据上可能给出 5~7 次换乘的走法，数学最优但体验不如地铁；可以用 `preference=stops` 换一种偏好。
- 重导入接口默认不暴露，需要 `ADMIN_TOKEN`。

## 文档

- [docs/benchmark.md](docs/benchmark.md)：压测记录与读法。
- [WALKTHROUGH.md](WALKTHROUGH.md)：项目落地的七个阶段（需求 → 数据 → 算法 → 服务 → 并发 → 测试 → 交付）。
- [RESUME.md](RESUME.md)：简历 bullet 与 20 个面试追问。
