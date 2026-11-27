# bus-graph-pro

武汉公交换乘查询服务：真实线路数据 → MySQL → 内存图 → 字典序 Dijkstra → REST API → 两级缓存。

## 快速开始（本机）

```bash
scripts/dev-up.sh
# 浏览器打开 http://localhost:18080/swagger-ui/index.html
```

`dev-up.sh` 会起项目自己的 MySQL（3307）、Redis（6379）和应用；首次启动自动从 `data/wuhan_bus.xlsx` 导入数据。

```bash
curl -s -G "http://localhost:18080/api/v1/journeys" \
  --data-urlencode "from=汉口火车站" \
  --data-urlencode "to=武昌火车站综合体站"
```

详细架构、API、性能数据与设计取舍见后续补全的 README 章节；落地过程见 [WALKTHROUGH.md](WALKTHROUGH.md)。

## 技术栈

Java 21、Spring Boot 3.4、MyBatis、MySQL 5.7、Redis、Caffeine、JUnit 5 + MockMvc、GitHub Actions。
