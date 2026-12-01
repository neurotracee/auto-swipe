#!/usr/bin/env python3
"""站点部署检查：确认 gh-pages 产物根目录里的常驻资产没被重建抹掉。

用法：
    python tools/check_site.py <本地构建目录>
    python tools/check_site.py https://neurotracee.github.io/auto-swipe/

背景：gh-pages 每次整分支重建（orphan / force push）都会丢掉不属于构建产物的文件，
BingSiteAuth.xml 因此被抹过一次，必应复验随即失败。这个脚本把"必须存在"变成可执行检查，
返回码 0 才是部署合格。
"""

from __future__ import annotations

import sys
import urllib.request
from pathlib import Path

BING_TOKEN = "C0023F5A3488A635F1B6A82C1323A6E2"
INDEXNOW_KEY = "dfd83aed6bba591c1943d55a078f7986"
RAW_BASE = "https://raw.githubusercontent.com/neurotracee/auto-swipe/gh-pages/"

# 根目录必须存在的文件（名字 -> 说明）
REQUIRED = {
    "index.html": "中文首页",
    "en/index.html": "英文首页",
    ".nojekyll": "关闭 Jekyll",
    "robots.txt": "爬虫规则",
    "sitemap.xml": "站点地图",
    "llms.txt": "AI 摘要入口",
    "BingSiteAuth.xml": "必应站长验证",
    f"{INDEXNOW_KEY}.txt": "IndexNow key",
}


def read_local(root: Path, name: str) -> str | None:
    p = root / name
    if not p.is_file():
        return None
    return p.read_text(encoding="utf-8", errors="replace")


def read_url(base: str, name: str) -> str | None:
    # .nojekyll 这类点文件交给 raw 通道，Pages 静态站点不一定外显
    url = (RAW_BASE if name.startswith(".") else base.rstrip("/") + "/") + name
    req = urllib.request.Request(url, headers={"User-Agent": "AutoSwipe-site-check/1.0"})
    try:
        with urllib.request.urlopen(req, timeout=30) as resp:
            if resp.status != 200:
                return None
            return resp.read().decode("utf-8", errors="replace")
    except Exception:
        return None


def main() -> int:
    if len(sys.argv) != 2:
        print("usage: python tools/check_site.py <dir|url>")
        return 2
    target = sys.argv[1]
    is_url = target.startswith("http://") or target.startswith("https://")
    read = (lambda n: read_url(target, n)) if is_url else (lambda n: read_local(Path(target), n))

    ok, bad = [], []
    for name, desc in REQUIRED.items():
        body = read(name)
        if body is None:
            bad.append(f"缺失 {name}（{desc}）")
        else:
            ok.append(name)

    auth = read("BingSiteAuth.xml")
    if auth is not None and BING_TOKEN not in auth:
        bad.append("BingSiteAuth.xml 内容不含必应验证串，可能被替换成占位文件")

    key = read(f"{INDEXNOW_KEY}.txt")
    if key is not None and key.strip() != INDEXNOW_KEY:
        bad.append("IndexNow key 文件内容与文件名不一致（主机校验会失败）")

    where = "线上站点" if is_url else "本地产物"
    print(f"[站点检查] {where}: {target}")
    print(f"  通过 {len(ok)}/{len(REQUIRED)} 项")
    for item in bad:
        print(f"  ✗ {item}")
    if bad:
        print("结论：部署不合格——根目录常驻资产不全，先补齐再对外宣布完成。")
        return 1
    print("结论：通过，必应验证与 IndexNow 资产都在根目录。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
