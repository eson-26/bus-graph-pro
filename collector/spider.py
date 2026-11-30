# -*- coding: utf-8 -*-
"""
爬虫模块：抓取图吧公交（武汉）的线路列表与线路详情。

本模块只负责"发请求 + 解析 HTML"，产出 BusRoute / BusStop 对象，
不接触 Excel、不做统计 —— 保持职责单一。

数据来源：https://bus.mapbar.com/wuhan/xianlu/
"""
import html as html_lib
import logging
import random
import re
import time
from typing import Dict, List, Optional, Tuple

import requests

from models import (BusRoute, BusStop, DIRECTION_UP, ROUTE_DAY, ROUTE_NIGHT,
                    is_night_route)

logger = logging.getLogger("bus")

# ---------------------------------------------------------------- 常量区
BASE = "https://bus.mapbar.com/wuhan/"
LIST_URL = BASE + "xianlu/"

HEADERS = {
    "User-Agent": ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
                   "AppleWebKit/537.36 (KHTML, like Gecko) "
                   "Chrome/120.0 Safari/537.36"),
    "Accept-Language": "zh-CN,zh;q=0.9",
}

TIMEOUT = 10          # 单次请求超时（秒）
MAX_RETRY = 3         # 失败重试次数
PARSE_RETRY = 3       # 解析不到站点时的重抓次数（偶发页面不完整）
SLEEP_MIN = 1.0       # 限频下限（秒）
SLEEP_MAX = 1.8       # 限频上限（秒）

# 过滤轨道交通线路
EXCLUDE_KEYWORDS = ("轨道交通",)

# 列表页共 524 条，全量约 13 分钟；默认采集 60 条
DEFAULT_LIMIT = 60

# 额外补采的夜间线路条数。
# 原因：列表页把 29 条 YX 夜间线路全部排在末尾（第 494~524 位），
# 按"前 N 条"采样会一条都取不到，导致日夜统计恒为 0。
# 补采后总条数约 65 条。
NIGHT_EXTRA = 5

# ------------------------------------------------- 选择器 / 正则（集中管理）
# 页面改版时只需改这一段
# 注意：slug 是区分大小写的，含大写字母的线路不少
# （BRT1lu、H81luhuanxian、YX703lu……共 91 条）。
# 写成 [a-z0-9_]+ 会静默漏掉这 91 条，其中包含全部 YX 夜间线路。
RE_LIST_LINK = re.compile(
    r'href="(?:https?:)?//bus\.mapbar\.com(/wuhan/xianlu/[A-Za-z0-9_]+/)"[^>]*>([^<]*)<')
RE_ROUTE_NO = re.compile(r"<h1>\s*武汉(.+?)(?:上行|下行)公交线路\s*</h1>")
RE_ENDS = re.compile(r"<h3>\s*<b>(.*?)</b>\s*——\s*<b>(.*?)</b>", re.S)
RE_INTERVAL = re.compile(r"<p>\s*发车间隔\s*[:：]\s*([^<]*)</p>")
RE_FIRST_LAST = re.compile(
    r"起点站首末车时间\s*[:：]\s*(\d{1,2}:\d{2})\s*[-—~至]\s*(\d{1,2}:\d{2})")
# 注意：个别页面的票价后面会粘一段垃圾，如 "2.00.5"（应为 2.00）。
# 所以只取第一个完整的数字，不能写成 [\d.]+，否则会把 "2.00.5" 整段吞掉。
RE_PRICE = re.compile(r"全程票价\s*\(\s*元\s*\)\s*[:：]\s*(\d+(?:\.\d+)?)")
RE_TICKET_TYPE = re.compile(r'<h3 class="tit">\s*票制\s*[:：]\s*(.+?)</h3>', re.S)
RE_COMPANY = re.compile(r"<li>\s*<span>\s*汽车公司\s*[:：]\s*</span>\s*([^<]*)</li>")
RE_UPDATED = re.compile(r"更新时间\s*[:：]\s*([\d-]+)")
RE_DECLARED = re.compile(r"共\s*(\d+)\s*站")
RE_STOP_BLOCK = re.compile(
    r'<ul[^>]*id=["\']scrollTr["\'][^>]*>(.*?)</ul>', re.S)
RE_STOP_NAME = re.compile(r"<em>(.*?)</em>", re.S)
RE_TAG = re.compile(r"<[^>]+>")


# ---------------------------------------------------------------- 工具函数
def _clean(text: Optional[str]) -> Optional[str]:
    """去掉 HTML 标签、实体和首尾空白；空串返回 None。"""
    if text is None:
        return None
    text = html_lib.unescape(RE_TAG.sub("", text))
    text = re.sub(r"[\s ]+", " ", text).strip()
    return text or None


def fetch(url: str) -> str:
    """带超时与指数退避重试的 GET。

    Args:
        url: 目标地址

    Returns:
        页面 HTML 文本

    Raises:
        requests.RequestException: 重试耗尽后仍失败
    """
    last_err: Optional[Exception] = None
    for attempt in range(1, MAX_RETRY + 1):
        try:
            resp = requests.get(url, headers=HEADERS, timeout=TIMEOUT)
            resp.raise_for_status()
            resp.encoding = "utf-8"
            return resp.text
        except requests.RequestException as exc:
            last_err = exc
            if attempt == MAX_RETRY:
                break
            backoff = 2 ** (attempt - 1)          # 1s, 2s, 4s
            logger.warning("请求失败（第 %d/%d 次）：%s，%d 秒后重试",
                           attempt, MAX_RETRY, exc, backoff)
            time.sleep(backoff)
    raise last_err if last_err else RuntimeError("请求失败：%s" % url)


# ---------------------------------------------------------------- 核心逻辑
def list_routes() -> List[Tuple[str, str]]:
    """抓取线路列表页，返回 [(slug, 显示名), ...]。

    Returns:
        去重后的线路列表，顺序与页面一致
    """
    html = fetch(LIST_URL)
    result: List[Tuple[str, str]] = []
    seen = set()
    for path, name in RE_LIST_LINK.findall(html):
        slug = path.rstrip("/").split("/")[-1]
        if slug in seen:
            continue
        seen.add(slug)
        result.append((slug, _clean(name) or slug))
    logger.info("列表页解析出 %d 条唯一线路", len(result))
    return result


def parse_detail(html: str, slug: str) -> Optional[BusRoute]:
    """解析单个线路详情页（上行）。

    Args:
        html: 详情页 HTML
        slug: 线路 slug，用于构造 route_id

    Returns:
        BusRoute 对象；若关键字段缺失导致无法建模，返回 None
    """
    route_no = None
    m = RE_ROUTE_NO.search(html)
    if m:
        route_no = _clean(m.group(1))

    m = RE_ENDS.search(html)
    start_stop = _clean(m.group(1)) if m else None
    end_stop = _clean(m.group(2)) if m else None

    m = RE_FIRST_LAST.search(html)
    first_bus, last_bus = (m.group(1), m.group(2)) if m else (None, None)

    m = RE_PRICE.search(html)
    try:
        price = float(m.group(1)) if m else None
    except ValueError:
        logger.warning("[%s] 票价无法解析：%r", slug, m.group(1))
        price = None

    m = RE_TICKET_TYPE.search(html)
    ticket_type = _clean(m.group(1)) if m else None

    m = RE_COMPANY.search(html)
    company = _clean(m.group(1)) if m else None

    m = RE_INTERVAL.search(html)
    interval = _clean(m.group(1)) if m else None

    # 站点列表
    block = RE_STOP_BLOCK.search(html)
    raw_stops = RE_STOP_NAME.findall(block.group(1)) if block else []
    stop_names = [n for n in (_clean(s) for s in raw_stops) if n]

    if not stop_names:
        logger.warning("[%s] 未解析到站点，跳过", slug)
        return None

    # 端点缺失时用首末站兜底
    start_stop = start_stop or stop_names[0]
    end_stop = end_stop or stop_names[-1]

    if not route_no:
        route_no = start_stop

    route_id = "WH_%s_%s" % ("UP", slug)
    stops = [
        BusStop(route_id=route_id, direction=DIRECTION_UP,
                stop_seq=i, stop_name=name)
        for i, name in enumerate(stop_names, start=1)
    ]

    route = BusRoute(
        route_id=route_id,
        route_no=route_no,
        start_stop=start_stop,
        end_stop=end_stop,
        direction=DIRECTION_UP,
        stop_count=len(stops),
        route_type=(ROUTE_NIGHT if is_night_route(first_bus, last_bus, route_no)
                    else ROUTE_DAY),
        first_bus=first_bus,
        last_bus=last_bus,
        price=price,
        ticket_type=ticket_type,
        company=company,
        interval=interval,
        stops=stops,
    )

    # 与页面自述的"共 N 站"交叉校验，不一致只告警不中断
    m = RE_DECLARED.search(html)
    if m and int(m.group(1)) != route.stop_count:
        logger.warning("[%s] 站点数对不上：解析 %d / 页面宣称 %s",
                       slug, route.stop_count, m.group(1))

    return route


def crawl(limit: int = DEFAULT_LIMIT,
          night_extra: int = NIGHT_EXTRA) -> Tuple[List[BusRoute], List[str]]:
    """采集前 limit 条线路（上行），并额外补采若干条夜间线路。

    Args:
        limit: 按列表顺序最多采集多少条
        night_extra: 额外补采的夜间线路条数

    Returns:
        (成功列表, 失败 slug 列表)
    """
    routes: List[BusRoute] = []
    failed: List[str] = []

    try:
        all_targets = list_routes()
    except requests.RequestException as exc:
        logger.error("列表页抓取失败：%s", exc)
        return routes, failed

    # 过滤轨道交通
    all_targets = [(s, n) for s, n in all_targets
                   if not any(k in n or k in s for k in EXCLUDE_KEYWORDS)]

    targets = all_targets[:limit]

    # 补采夜间线路：YX 线路在列表末尾，前 limit 条里取不到
    seen = {s for s, _ in targets}
    night_picked = 0
    for slug, name in all_targets:
        if night_picked >= night_extra:
            break
        if slug.upper().startswith("YX") and slug not in seen:
            targets.append((slug, name))
            seen.add(slug)
            night_picked += 1
    if night_picked:
        logger.info("额外补采夜间线路 %d 条", night_picked)

    total = len(targets)
    logger.info("本次计划采集 %d 条线路（上行）", total)

    for idx, (slug, name) in enumerate(targets, start=1):
        url = BASE + "xianlu/%s/" % slug
        try:
            # 偶尔会拿到不完整的 HTML（站点区块还没渲染出来），
            # 这时换个时间重抓通常就好了，所以解析失败也重试，不是直接判死。
            route = None
            for attempt in range(1, PARSE_RETRY + 1):
                html = fetch(url)
                route = parse_detail(html, slug)
                if route is not None:
                    break
                if attempt < PARSE_RETRY:
                    logger.warning("[%s] 第 %d 次解析不到站点，重试", slug, attempt)
                    time.sleep(1.5)

            if route is None:
                failed.append(slug)
            else:
                routes.append(route)
                logger.info("[%d/%d] %s（%s） %d 站",
                            idx, total, route.route_no, slug, route.stop_count)
        except requests.RequestException as exc:
            logger.error("[%d/%d] %s 抓取失败：%s", idx, total, slug, exc)
            failed.append(slug)

        # 限频，最后一个不用等
        if idx < total:
            time.sleep(random.uniform(SLEEP_MIN, SLEEP_MAX))

    return routes, failed
