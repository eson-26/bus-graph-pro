# 压测记录

- 日期：2026-11-27
- 机器：Windows 11，JDK 21.0.12（Temurin），MySQL 5.7（127.0.0.1:3307），Redis 8.8.0（127.0.0.1:6379）
- 应用：Spring Boot 3.4.5，端口 18080，Web 层虚拟线程
- 命令：`scripts/bench.sh 2000 32`（预热 100 次，再发 2000 次，32 并发）

## 结果

第一次：

```json
{"requests":2000,"concurrency":32,"qps":2676.6,"p50Ms":8.27,"p95Ms":28.24,"p99Ms":58.10,"errors":0}
```

缓存统计：

```json
{"l1.hit":2099,"l1.miss":1,"l2.hit":1,"l2.miss":0,"error":0}
```

第二次（重导入到 graphVersion=2 后复测）：

```json
{"requests":2000,"concurrency":32,"qps":3575.8,"p50Ms":6.47,"p95Ms":24.59,"p99Ms":44.21,"errors":0}
```

## 说明

- 2000 次请求查询同一对站点，预热后基本命中 L1，因此这是缓存命中路径的 HTTP 吞吐。
- 冷查询走字典序 Dijkstra，状态约 1430 个，单次约 5 ms 量级。
- 两次差异主要来自 JIT 预热和缓存版本切换。
- `errors=0` 表示没有超时或 5xx。

复现：`scripts/dev-up.sh` 启动 MySQL、Redis 和应用，另开终端执行 `scripts/bench.sh 2000 32`。
