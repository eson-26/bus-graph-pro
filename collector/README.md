# collector

武汉公交线路与站点采集模块。抓取图吧公交武汉站的线路列表和详情，输出
`data/wuhan_bus.xlsx`，作为 Java 服务启动时的数据源。

## 运行

```bash
python -m pip install -r collector/requirements.txt
python collector/main.py                 # 采集 → Excel → 统计
python collector/main.py --skip-crawl    # 用已有 Excel 直接做统计
python collector/main.py --limit 80      # 指定采集条数
```

采集过程会请求公开页面，默认每条线路间隔 1–2 秒，失败最多重试 3 次。

## 输出

Excel 有两个 Sheet：

- `线路信息`：线路编号、起终点、首末班、票价、方向、站点总数等
- `途经站点`：线路 ID、方向、站点序号、站点名称

Java 服务启动时如果 `route` 表为空，会读取 `data/wuhan_bus.xlsx` 并导入
MySQL；之后通过 `POST /api/v1/admin/reimport` 重新导入。
