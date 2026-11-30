# -*- coding: utf-8 -*-
"""
实体类模块。

定义公交线路（BusRoute）与途经站点（BusStop）两个实体，
以及夜间线路的判定函数。

一条线路对应多条站点，靠 route_id 关联。
"""
from dataclasses import dataclass, field
from typing import List, Optional

# 方向常量。当前只采集上行，保留字段以支持下行扩展。
DIRECTION_UP = "上行"
DIRECTION_DOWN = "下行"

# 线路类型常量
ROUTE_DAY = "日间"
ROUTE_NIGHT = "夜间"


@dataclass
class BusStop:
    """途经站点。

    Attributes:
        route_id: 所属线路的唯一 ID，外键关联 BusRoute.route_id
        direction: 方向，"上行" 或 "下行"
        stop_seq: 行车顺序，从 1 开始连续递增
        stop_name: 站点名称
    """

    route_id: str
    direction: str
    stop_seq: int
    stop_name: str


@dataclass
class BusRoute:
    """公交线路。

    Attributes:
        stops: 该线路的站点列表（内存中持有，不写入线路表）
    """

    route_id: str
    route_no: str
    start_stop: str
    end_stop: str
    direction: str
    stop_count: int
    route_type: str
    first_bus: Optional[str] = None
    last_bus: Optional[str] = None
    price: Optional[float] = None
    ticket_type: Optional[str] = None
    company: Optional[str] = None
    interval: Optional[str] = None
    stops: List[BusStop] = field(default_factory=list)

    def to_row(self) -> dict:
        """转成写入 Excel 的一行，列顺序固定。"""
        return {
            "线路唯一 ID": self.route_id,
            "线路编号": self.route_no,
            "起点站": self.start_stop,
            "终点站": self.end_stop,
            "首班车时间": self.first_bus,
            "末班车时间": self.last_bus,
            "票价（元）": self.price,
            "票制": self.ticket_type,
            "方向": self.direction,
            "所属公司": self.company,
            "站点总数": self.stop_count,
            "发车间隔": self.interval,
            "线路类型": self.route_type,
        }


def is_night_route(first_bus: Optional[str],
                   last_bus: Optional[str],
                   route_no: str) -> bool:
    """判定是否为夜间线路。

    判定规则：
        1. 线路编号以 YX 开头（如 YX703路）→ 夜间线路；
        2. 首班车时间 **晚于** 末班车时间，说明运营时段跨越零点
           （如 23:30-05:00，字符串比较即可，HH:MM 定长格式下字典序等价于时间序）。

    注意：不能用"末班车 ≥ 23:00 或首班车 ≤ 05:00"判断——
    夜行线跨零点时首班车是 23:30（不 ≤05:00），末班车是 05:00（不 ≥23:00），
    两个条件都不满足，会把该线路漏掉。

    Args:
        first_bus: 首班车时间，形如 "23:30"，可能为 None
        last_bus: 末班车时间，形如 "05:00"，可能为 None
        route_no: 线路编号

    Returns:
        True 表示夜间线路
    """
    if route_no and route_no.upper().startswith("YX"):
        return True
    if first_bus and last_bus:
        return first_bus > last_bus
    return False
