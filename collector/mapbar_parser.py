# -*- coding: utf-8 -*-
"""
图吧公交·武汉 线路解析器（命令行版）

用法：
    python mapbar_parser.py 811            # 线路号，自动补 lu 后缀
    python mapbar_parser.py 811lu          # 直接给 slug 也行
    python mapbar_parser.py YX703          # 夜间线路（大小写不敏感）
    python mapbar_parser.py 25路摆渡        # 中文名，会先去列表页查真实 slug
    python mapbar_parser.py --list 81      # 列出列表页里所有含 "81" 的线路

说明：
    线路号 -> slug 不是简单加 "lu"（如 25路摆渡 -> 25lubaidulu），
    所以中文名必须走列表页查找，不能猜。
"""
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request

# Windows 控制台默认 GBK，源码里的 ✓/✗/emoji 会直接抛 UnicodeEncodeError。
# 强制标准输出走 UTF-8，从根上避免这类崩溃。
try:
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
except (AttributeError, OSError):
    pass

BASE = "https://bus.mapbar.com/wuhan/"
LIST_URL = BASE + "xianlu/"
HEADERS = {
    "User-Agent": ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                   "(KHTML, like Gecko) Chrome/120.0 Safari/537.36"),
    "Accept-Language": "zh-CN,zh;q=0.9",
}
SLEEP = 0.8  # 限频，别把人家站点打疼了


def get(url):
    req = urllib.request.Request(url, headers=HEADERS)
    with urllib.request.urlopen(req, timeout=15) as r:
        return r.read().decode("utf-8", "ignore")


def list_routes():
    """返回 [(slug, 显示名), ...]，来自列表页。"""
    html = get(LIST_URL)
    # slug 区分大小写，含大写的线路（BRT1lu / H81luhuanxian / YX703lu）
    # 必须用 A-Za-z0-9_，否则会漏掉 91 条。
    found = re.findall(
        r'href="(?:https?:)?//bus\.mapbar\.com(/wuhan/xianlu/[A-Za-z0-9_]+/)"[^>]*>([^<]*)<',
        html,
    )
    out, seen = [], set()
    for path, name in found:
        slug = path.rstrip("/").split("/")[-1]
        if slug in seen:
            continue
        seen.add(slug)
        out.append((slug, name.strip()))
    return out


def parse(html):
    """从详情页 HTML 抠出线路信息。"""
    block = re.search(r'<ul[^>]*id=["\']scrollTr["\'][^>]*>(.*?)</ul>', html, re.S)
    stops = []
    if block:
        stops = [s.strip() for s in re.findall(r"<em>(.*?)</em>", block.group(1), re.S) if s.strip()]

    declared = re.search(r"共\s*(\d+)\s*站", html)
    price = re.search(r"全程票价\(元\)\s*[:：]?\s*([\d.]+)", html)
    timespan = re.search(
        r"起点站首末车时间\s*[:：]?\s*(\d{1,2}:\d{2}\s*[-—~至]\s*\d{1,2}:\d{2})", html)
    if not timespan:
        timespan = re.search(r"(\d{1,2}:\d{2})\s*[-—~至]\s*(\d{1,2}:\d{2})", html)
    ends = re.search(r"<h3>\s*<b>(.*?)</b>\s*——\s*<b>(.*?)</b>", html, re.S)
    updated = re.search(r"更新时间\s*[:：]\s*([\d-]+)", html)

    if timespan and timespan.lastindex == 2:
        tstr = "%s-%s" % (timespan.group(1), timespan.group(2))
    elif timespan:
        tstr = re.sub(r"\s+", "", timespan.group(1))
    else:
        tstr = None

    return {
        "stops": stops,
        "declared": int(declared.group(1)) if declared else None,
        "price": price.group(1) if price else None,
        "time": tstr,
        "first": ends.group(1).strip() if ends else None,
        "last": ends.group(2).strip() if ends else None,
        "updated": updated.group(1) if updated else None,
    }


def resolve(query):
    """把用户输入变成 slug。返回 (slug, 说明) 或抛 ValueError。"""
    q = query.strip()

    # 直接给了完整 URL
    m = re.search(r"/wuhan/xianlu/([a-z0-9_]+)/?", q, re.I)
    if m:
        return m.group(1), "从 URL 提取"

    # 纯 ASCII：先原样试，再补 lu
    if re.fullmatch(r"[A-Za-z0-9]+", q):
        for cand in ([q] if q.lower().endswith("lu") else [q + "lu", q]):
            try:
                get(BASE + "xianlu/%s/" % cand)
                return cand, "直接命中"
            except urllib.error.HTTPError:
                continue
        raise ValueError("线路 %s 不存在（试过 %s 和 %s）" % (q, q + "lu", q))

    # 含中文/其他：去列表页查
    for slug, name in list_routes():
        if q in name or q in slug:
            return slug, "列表页匹配到 %r" % name
    raise ValueError("列表页里找不到 %r" % q)


def main():
    args = sys.argv[1:]
    if not args:
        print(__doc__)
        return

    if args[0] == "--list":
        kw = args[1] if len(args) > 1 else ""
        for slug, name in list_routes():
            if kw in name or kw in slug:
                print("  %-16s %s" % (slug, name))
        return

    query = args[0]
    try:
        slug, how = resolve(query)
    except ValueError as e:
        print("✗ %s" % e)
        sys.exit(1)
    except urllib.error.URLError as e:
        print("✗ 网络不通：%s" % e)
        sys.exit(1)

    print("%s → slug=%s （%s）\n" % (query, slug, how))

    for suffix, label in [("", "上行"), ("1", "下行")]:
        url = BASE + "xianlu/%s/%s" % (slug, suffix)
        try:
            html = get(url)
        except urllib.error.HTTPError as e:
            print("[%s] HTTP %s  打不开" % (label, e.code))
            continue
        except urllib.error.URLError as e:
            print("[%s] 网络错误 %s" % (label, e))
            continue
        time.sleep(SLEEP)

        d = parse(html)
        n, dec = len(d["stops"]), d["declared"]
        flag = "✓" if dec and n == dec else ("?" if not dec else "✗ 数量对不上")
        print("[%s] 站点 %d / 宣称 %s  %s" % (label, n, dec, flag))
        print("     票价 %s | 时段 %s | 更新 %s"
              % (d["price"] or "无", d["time"] or "无", d["updated"] or "无"))
        print("     %s → %s" % (d["first"], d["last"]))
        if d["stops"]:
            print("     前3: %s" % " → ".join(d["stops"][:3]))
            print("     末3: %s" % " → ".join(d["stops"][-3:]))
        print()


if __name__ == "__main__":
    main()
