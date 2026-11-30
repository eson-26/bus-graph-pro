# -*- coding: utf-8 -*-
"""
分析模块：读取 Excel 中的采集结果，完成 4 项统计并输出结论。

统计只读 Excel，不读内存对象 —— 这样既验证了持久化结果正确，
也让统计可以脱离网络独立运行。
"""
import logging
import unicodedata
from typing import List

import pandas as pd

from models import is_night_route

logger = logging.getLogger("bus")

# 重点路段关键词
ROAD_KEYWORDS = [
    "民族大道", "珞喻路", "雄楚大道", "中山大道", "解放大道",
    "武珞路", "建设大道", "和平大道", "关山大道", "发展大道",
]

TITLE_WIDTH = 46


# ---------------------------------------------------------------- 排版工具
def _width(text: str) -> int:
    """计算字符串在等宽终端里的显示宽度（中文按 2 计）。"""
    return sum(2 if unicodedata.east_asian_width(ch) in "WF" else 1
               for ch in str(text))


def _ljust(text, width: int) -> str:
    """按显示宽度左对齐补空格。"""
    text = str(text)
    return text + " " * max(0, width - _width(text))


def _title(text: str) -> None:
    """打印分隔标题。"""
    print("\n" + "=" * TITLE_WIDTH)
    print(text)
    print("=" * TITLE_WIDTH)


def _empty(msg: str) -> None:
    """空结果时输出说明性文字，而不是打印 0 或抛异常。"""
    print("  （无可统计数据）%s" % msg)


# ---------------------------------------------------------------- 统计项
def stat_stop_count(df_routes: pd.DataFrame, df_stops: pd.DataFrame) -> None:
    """站点数量统计。"""
    _title("一、站点数量统计（按线路 + 方向分组）")

    if df_stops.empty:
        _empty("站点表为空")
        return

    counts = (df_stops.groupby(["线路唯一 ID", "方向"])
              .size().reset_index(name="站点数"))
    if counts.empty:
        _empty("没有可统计的线路")
        return

    no_map = df_routes.set_index("线路唯一 ID")["线路编号"].to_dict()

    avg = counts["站点数"].mean()
    max_row = counts.loc[counts["站点数"].idxmax()]
    min_row = counts.loc[counts["站点数"].idxmin()]

    print("  参与统计的线路数：%d 条" % len(counts))
    print("  平均站点数：%.2f" % avg)
    print("  最多站点数：%d 站（%s）" % (max_row["站点数"],
                                     no_map.get(max_row["线路唯一 ID"], max_row["线路唯一 ID"])))
    print("  最少站点数：%d 站（%s）" % (min_row["站点数"],
                                     no_map.get(min_row["线路唯一 ID"], min_row["线路唯一 ID"])))


def stat_day_night(df_routes: pd.DataFrame) -> None:
    """日间 / 夜间线路统计。"""
    _title("二、日间 / 夜间线路统计")

    if df_routes.empty:
        _empty("线路表为空")
        return

    total = len(df_routes)
    night_routes: List[str] = []
    for _, row in df_routes.iterrows():
        first = row.get("首班车时间")
        last = row.get("末班车时间")
        first = None if pd.isna(first) else str(first)
        last = None if pd.isna(last) else str(last)
        if is_night_route(first, last, str(row.get("线路编号", ""))):
            night_routes.append(str(row.get("线路编号", "")))
    night = len(night_routes)
    day = total - night

    print("  判定规则：首班车晚于末班车（跨零点）或线路编号以 YX 开头 → 夜间线路")
    print()
    print("  %s%s%s" % (_ljust("类型", 10), _ljust("线路数", 10), "占比"))
    print("  " + "-" * 32)
    print("  %s%s%s" % (_ljust("日间线路", 10), _ljust(day, 10),
                        "%.2f%%" % (day / total * 100)))
    print("  %s%s%s" % (_ljust("夜间线路", 10), _ljust(night, 10),
                        "%.2f%%" % (night / total * 100)))
    print("  " + "-" * 32)
    print("  %s%s%s" % (_ljust("合计", 10), _ljust(total, 10), "100.00%"))

    if night == 0:
        print("\n  本次采集数据中未发现夜间线路。")
    else:
        print("\n  夜间线路清单：%s" % "、".join(night_routes))


def stat_price(df_routes: pd.DataFrame) -> None:
    """票价分布统计。"""
    _title("三、票价分布统计")

    if df_routes.empty:
        _empty("线路表为空")
        return

    total = len(df_routes)
    prices = pd.to_numeric(df_routes["票价（元）"], errors="coerce")
    missing = int(prices.isna().sum())

    valid = prices.dropna()
    if valid.empty:
        print("  本次采集数据中未解析到任何有效票价。")
        print("  票价字段缺失率：100.00%%（%d/%d）" % (missing, total))
        return

    dist = valid.value_counts().sort_index()

    print("  %s%s%s" % (_ljust("票价（元）", 14), _ljust("线路数", 10), "占全部线路"))
    print("  " + "-" * 40)
    for price, cnt in dist.items():
        print("  %s%s%s" % (_ljust("%.2f" % price, 14), _ljust(int(cnt), 10),
                            "%.2f%%" % (int(cnt) / total * 100)))
    print("  " + "-" * 40)
    print("  %s%s%s" % (_ljust("缺失", 14), _ljust(missing, 10),
                        "%.2f%%" % (missing / total * 100)))
    print()
    print("  票价字段缺失率：%.2f%%（%d/%d）" % (missing / total * 100, missing, total))


def stat_roads(df_routes: pd.DataFrame, df_stops: pd.DataFrame) -> None:
    """重点路段覆盖统计。"""
    _title("四、重点路段覆盖统计")

    if df_stops.empty:
        _empty("站点表为空")
        return

    names = df_stops["站点名称"].astype(str)
    results = []
    for kw in ROAD_KEYWORDS:
        ids = df_stops.loc[names.str.contains(kw, na=False, regex=False),
                           "线路唯一 ID"].unique()
        results.append((kw, len(ids)))

    results.sort(key=lambda x: (-x[1], x[0]))

    print("  %s%s" % (_ljust("重点路段", 16), "覆盖线路数"))
    print("  " + "-" * 32)
    for kw, cnt in results:
        print("  %s%s" % (_ljust(kw, 16), cnt))
    print("  " + "-" * 32)
    print("  说明：站点名称包含该路段即计入；同一条线路只计一次。")

    if all(cnt == 0 for _, cnt in results):
        print("\n  本次采集数据中没有任何重点路段被覆盖。")


def run_all(df_routes: pd.DataFrame, df_stops: pd.DataFrame) -> None:
    """依次执行 4 项统计并输出汇总。"""
    stat_stop_count(df_routes, df_stops)
    stat_day_night(df_routes)
    stat_price(df_routes)
    stat_roads(df_routes, df_stops)

    _title("统计汇总")
    print("  线路记录：%d 条" % len(df_routes))
    print("  站点记录：%d 条" % len(df_stops))
    print("  合计：%d 条" % (len(df_routes) + len(df_stops)))
