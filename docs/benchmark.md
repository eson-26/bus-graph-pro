# 压测记录

- 日期：2026-11-27
- 机器：Windows 11，JDK 21.0.12（Temurin），MySQL 5.7（127.0.0.1:3307），Redis 8.8.0（127.0.0.1:6379）
- 应用：Spring Boot 3.4.5，端口 18080，Web 层虚拟线程，批量池按核数
- 命令：`scripts/bench.sh 2000 32`（先预热 100 次，再发 2000 次，32 并发）

## 结果

```json
{"requests":2000,"concurrency":32,"qps":2676.6,"p50Ms":8.27,"p95Ms":28.24,"p99Ms":58.10,"errors":0}
```

缓存统计（压测后 `/api/v1/meta/stats`）：

```json
{"l1.hit":2099,"l1.miss":1,"l2.hit":1,"l2.miss":0,"error":0}
```

## 怎么读这组数

- 2000 次请求查的是同一对站点，预热后基本都命中 L1，所以这是**缓存命中路径**的 HTTP 吞吐，不是冷查询的算法耗时。
- 冷查询走字典序 Dijkstra：状态约 1430 个，单次约 5 ms 量级（与上一版命令行项目一致）；缓存把重复查询从「算图」降到「查表」。
- p99 高于 p50 主要来自 JIT 预热、GC 和单机 32 并发的调度抖动；`errors=0` 说明没有超时或 5xx。
- 想复现：`scripts/dev-up.sh` 起 MySQL/Redis/应用，另开终端跑 `scripts/bench.sh 2000 32`。
