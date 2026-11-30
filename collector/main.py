# -*- coding: utf-8 -*-
"""武汉公交数据采集入口：采集 → Excel → 统计。

用法：
    python collector/main.py
    python collector/main.py --skip-crawl
    python collector/main.py --limit 80
    python collector/main.py --out data/wuhan_bus.xlsx
"""
import argparse
import logging
import sys
from pathlib import Path

import analysis
import spider
import storage

ROOT = Path(__file__).resolve().parent.parent
DEFAULT_DATA_FILE = ROOT / "data" / "wuhan_bus.xlsx"
DEFAULT_LOG_FILE = ROOT / "data" / "collector.log"
MIN_ROUTES = 50


def setup(log_file):
    """初始化标准输出编码与日志。"""
    try:
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    except (AttributeError, OSError):
        pass

    logger = logging.getLogger("bus")
    logger.setLevel(logging.INFO)
    logger.handlers.clear()

    fmt = logging.Formatter("%(asctime)s [%(levelname)s] %(message)s",
                            datefmt="%H:%M:%S")

    console = logging.StreamHandler(sys.stdout)
    console.setFormatter(fmt)
    logger.addHandler(console)

    Path(log_file).parent.mkdir(parents=True, exist_ok=True)
    file_handler = logging.FileHandler(log_file, encoding="utf-8")
    file_handler.setFormatter(fmt)
    logger.addHandler(file_handler)

    return logger


def parse_args():
    parser = argparse.ArgumentParser(description="武汉公交数据采集与分析")
    parser.add_argument("--skip-crawl", action="store_true",
                        help="跳过采集，直接对已有 Excel 做统计")
    parser.add_argument("--limit", type=int, default=spider.DEFAULT_LIMIT,
                        help="本次最多采集多少条线路（默认 %d）" % spider.DEFAULT_LIMIT)
    parser.add_argument("--out", default=str(DEFAULT_DATA_FILE),
                        help="输出 Excel 路径（默认 data/wuhan_bus.xlsx）")
    return parser.parse_args()


def main():
    logger = setup(DEFAULT_LOG_FILE)
    args = parse_args()
    data_file = Path(args.out)
    data_file.parent.mkdir(parents=True, exist_ok=True)

    try:
        if args.skip_crawl:
            logger.info("已指定 --skip-crawl，跳过采集")
        else:
            logger.info("开始采集武汉公交线路数据（上限 %d 条）", args.limit)
            routes, failed = spider.crawl(limit=args.limit)

            logger.info("采集完成：成功 %d 条，失败 %d 条",
                        len(routes), len(failed))
            if failed:
                logger.warning("失败线路：%s", ", ".join(failed))
            if len(routes) < MIN_ROUTES:
                logger.warning("成功条数少于 %d 条，请检查网络或数据源", MIN_ROUTES)

            if not routes:
                logger.error("没有采集到任何线路，流程终止")
                return 1

            problems = storage.validate(routes)
            if problems:
                logger.warning("数据校验发现 %d 个问题，前 5 条：", len(problems))
                for p in problems[:5]:
                    logger.warning("  %s", p)
            else:
                logger.info("数据校验通过")

            n_route, n_stop = storage.save(routes, str(data_file))
            print()
            print("已生成 %s" % data_file)
            print("  %s：%d 条" % (storage.SHEET_ROUTES, n_route))
            print("  %s：%d 条" % (storage.SHEET_STOPS, n_stop))

        df_routes, df_stops = storage.load(str(data_file))
        analysis.run_all(df_routes, df_stops)

    except PermissionError:
        logger.error("无法写入 %s —— 文件正被其他程序占用", data_file)
        logger.error("请先关闭正在打开该文件的 WPS / Excel，然后重新运行")
        return 1
    except FileNotFoundError as exc:
        logger.error("%s", exc)
        logger.error("提示：先去掉 --skip-crawl 跑一次采集，或确认 %s 存在", data_file)
        return 1
    except KeyboardInterrupt:
        logger.warning("用户中断")
        return 130
    except Exception as exc:                      # noqa: BLE001 顶层兜底
        logger.exception("程序运行出错：%s", exc)
        logger.error("建议：检查网络连接后重试；若问题持续，请查看 %s", DEFAULT_LOG_FILE)
        return 1

    return 0


if __name__ == "__main__":
    sys.exit(main())
