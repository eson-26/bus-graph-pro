# -*- coding: utf-8 -*-
"""
存储模块：把采集结果写入 Excel，以及从 Excel 读回做统计。

Sheet1「线路信息」 —— 每条线路一行
Sheet2「途经站点」 —— 每个站点一行
"""
import logging
import os
import shutil
from typing import List, Tuple

import pandas as pd

from models import BusRoute

logger = logging.getLogger("bus")

# Excel 列顺序固定
ROUTE_COLUMNS = [
    "线路唯一 ID", "线路编号", "起点站", "终点站", "首班车时间", "末班车时间",
    "票价（元）", "票制", "方向", "所属公司", "站点总数", "发车间隔", "线路类型",
]
STOP_COLUMNS = ["线路唯一 ID", "方向", "站点序号", "站点名称"]

SHEET_ROUTES = "线路信息"
SHEET_STOPS = "途经站点"

# 必填字段
REQUIRED_ROUTE_FIELDS = ("线路唯一 ID", "线路编号", "起点站", "终点站", "站点总数")
REQUIRED_STOP_FIELDS = ("线路唯一 ID", "方向", "站点序号", "站点名称")


def build_frames(routes: List[BusRoute]) -> Tuple[pd.DataFrame, pd.DataFrame]:
    """把实体对象列表转成两个 DataFrame。

    Args:
        routes: 采集到的线路列表

    Returns:
        (线路表, 站点表)，列顺序固定
    """
    route_rows = [r.to_row() for r in routes]
    stop_rows = [
        {
            "线路唯一 ID": s.route_id,
            "方向": s.direction,
            "站点序号": s.stop_seq,
            "站点名称": s.stop_name,
        }
        for r in routes for s in r.stops
    ]

    df_routes = pd.DataFrame(route_rows, columns=ROUTE_COLUMNS)
    df_stops = pd.DataFrame(stop_rows, columns=STOP_COLUMNS)
    return df_routes, df_stops


def validate(routes: List[BusRoute]) -> List[str]:
    """写入前的完整性校验。

    检查项：
        1. 必备字段非空
        2. 站点序号从 1 开始连续递增
        3. 每条线路至少有一个站点

    Args:
        routes: 线路列表

    Returns:
        问题描述列表，空列表表示全部通过
    """
    problems: List[str] = []
    for r in routes:
        row = r.to_row()
        for f in REQUIRED_ROUTE_FIELDS:
            if row.get(f) in (None, ""):
                problems.append("%s 缺少必备字段：%s" % (r.route_id, f))
        if not r.stops:
            problems.append("%s 没有站点" % r.route_id)
        for expect, stop in enumerate(r.stops, start=1):
            if stop.stop_seq != expect:
                problems.append("%s 站点序号不连续：期望 %d，实际 %d"
                                % (r.route_id, expect, stop.stop_seq))
                break
            if not stop.stop_name:
                problems.append("%s 第 %d 站站名为空" % (r.route_id, stop.stop_seq))
                break
    return problems


def save(routes: List[BusRoute], path: str = "wuhan_bus.xlsx") -> Tuple[int, int]:
    """写入 Excel，已存在则先备份。

    Args:
        routes: 线路列表
        path: 输出文件路径

    Returns:
        (线路表行数, 站点表行数)
    """
    if os.path.exists(path):
        backup = os.path.splitext(path)[0] + "_backup.xlsx"
        shutil.copy2(path, backup)
        logger.info("原文件已备份为 %s", backup)

    df_routes, df_stops = build_frames(routes)

    with pd.ExcelWriter(path, engine="openpyxl") as writer:
        df_routes.to_excel(writer, sheet_name=SHEET_ROUTES, index=False)
        df_stops.to_excel(writer, sheet_name=SHEET_STOPS, index=False)

    logger.info("已写入 %s：%s %d 行，%s %d 行",
                path, SHEET_ROUTES, len(df_routes), SHEET_STOPS, len(df_stops))
    return len(df_routes), len(df_stops)


def load(path: str = "wuhan_bus.xlsx") -> Tuple[pd.DataFrame, pd.DataFrame]:
    """从 Excel 读回两个工作表。

    Args:
        path: 文件路径

    Returns:
        (线路表, 站点表)

    Raises:
        FileNotFoundError: 文件不存在
    """
    if not os.path.exists(path):
        raise FileNotFoundError("找不到数据文件 %s，请先运行采集" % path)
    df_routes = pd.read_excel(path, sheet_name=SHEET_ROUTES)
    df_stops = pd.read_excel(path, sheet_name=SHEET_STOPS)
    logger.info("已读取 %s：%s %d 行，%s %d 行",
                path, SHEET_ROUTES, len(df_routes), SHEET_STOPS, len(df_stops))
    return df_routes, df_stops
