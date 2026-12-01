#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""统一维护本站的 canonical / hreflang / sitemap / robots，避免多页多语言时手改漏一处。

为什么需要：本站是「中文首页 + /en/ 英文页」两个地址、同一份结构生成的。
如果只改首页的 canonical，英文页还指着旧域名，等于让搜索引擎在两条 URL 之间
二选一，权重被拆散。约定是：

    只保留一个权威地址（canonical），所有页面、sitemap、robots 都指向它。

用法（在本目录运行）：
    python seo.py                       # 查看当前权威地址，并检查各页是否一致
    python seo.py --check               # 只检查，不一致返回码 1（可放进 CI）
    python seo.py --base https://x/     # 切换权威地址

会改的地方：
    1. index.html / en/index.html  的 canonical、og:url、og:image、twitter:image
    2. 两页的 hreflang 三向引用（zh-CN / en / x-default）
    3. sitemap.xml 整体重建（两条 URL + hreflang 交替 + lastmod）
    4. robots.txt 末尾的 Sitemap 行
"""

from __future__ import annotations

import argparse
import datetime
import io
import os
import re
import sys

ROOT = os.path.dirname(os.path.abspath(__file__))
SITEMAP = os.path.join(ROOT, "sitemap.xml")
ROBOTS = os.path.join(ROOT, "robots.txt")
DEFAULT_BASE = "https://neurotracee.github.io/auto-swipe/"

# 页面 → 相对路径（首页为空串）
PAGES = {"index.html": "", "en/index.html": "en/"}


def read(path):
    return io.open(path, encoding="utf-8").read()


def write(path, text):
    io.open(path, "w", encoding="utf-8", newline="\n").write(text)


def norm(base: str) -> str:
    """权威地址统一成 `https://host/path/`：带协议、以 / 结尾。"""
    base = base.strip()
    if not base.startswith(("http://", "https://")):
        base = "https://" + base
    if not base.endswith("/"):
        base += "/"
    return base


def current_base(html: str) -> str:
    m = re.search(r'<link rel="canonical" href="([^"]+)"', html)
    return norm(m.group(1)) if m else DEFAULT_BASE


def fix_hreflang(html: str, base: str) -> str:
    """逐条替换 hreflang 目标地址。

    中英两页的 hreflang 书写顺序并不相同（英文页是 en / zh-CN / x-default），
    所以不能按「连续三条」整块匹配，只能按语言各认各的。
    """
    def rep(m):
        lang = m.group(1)
        if lang == "en":
            return '<link rel="alternate" hreflang="en" href="%sen/">' % base
        if lang in ("zh-CN", "x-default"):
            return '<link rel="alternate" hreflang="%s" href="%s">' % (lang, base)
        return m.group(0)

    return re.sub(r'<link rel="alternate" hreflang="([^"]+)" href="[^"]+">', rep, html)


def apply_base(base: str, today: str) -> list[str]:
    base = norm(base)
    changed = []

    for page, rel in PAGES.items():
        path = os.path.join(ROOT, page)
        if not os.path.isfile(path):
            continue
        html = read(path)
        url = base + rel

        new = re.sub(r'(<link rel="canonical" href=")[^"]+(")',
                     lambda m, u=url: m.group(1) + u + m.group(2), html)
        new = re.sub(r'(<meta property="og:url" content=")[^"]+(")',
                     lambda m, u=url: m.group(1) + u + m.group(2), new)
        for prop in ("og:image", "twitter:image"):
            new = re.sub(r'(<meta (?:property|name)="%s" content=")[^"]+(")' % prop,
                         lambda m, b=base: m.group(1) + b + "assets/og-cover.png" + m.group(2), new)

        # hreflang：逐条按语言改写（两页书写顺序不同，整块匹配会漏）
        new = fix_hreflang(new, base)

        if new != html:
            write(path, new)
            changed.append(page)

    # sitemap：整体重建，避免「只替换第一条 loc」把多页压成一条的老坑
    sm = ('<?xml version="1.0" encoding="UTF-8"?>\n'
          '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" '
          'xmlns:xhtml="http://www.w3.org/1999/xhtml">\n')
    for page, rel in (("index.html", ""), ("en/index.html", "en/")):
        url = base + rel
        sm += ('  <url>\n'
               '    <loc>%s</loc>\n'
               '    <lastmod>%s</lastmod>\n'
               '    <changefreq>monthly</changefreq>\n'
               '    <priority>%s</priority>\n'
               '    <xhtml:link rel="alternate" hreflang="zh-CN" href="%s"/>\n'
               '    <xhtml:link rel="alternate" hreflang="en" href="%sen/"/>\n'
               '    <xhtml:link rel="alternate" hreflang="x-default" href="%s"/>\n'
               '  </url>\n' % (url, today, "1.0" if rel == "" else "0.9",
                                base, base, base))
    sm += '</urlset>\n'
    if read(SITEMAP) != sm:
        write(SITEMAP, sm)
        changed.append("sitemap.xml")

    rb = read(ROBOTS)
    new = re.sub(r"(?m)^Sitemap: .*$", "Sitemap: %ssitemap.xml" % base, rb)
    if new != rb:
        write(ROBOTS, new)
        changed.append("robots.txt")

    return changed


def check() -> int:
    problems = []
    base = None

    for page, rel in PAGES.items():
        path = os.path.join(ROOT, page)
        if not os.path.isfile(path):
            problems.append("%s 不存在" % page)
            continue
        html = read(path)
        if base is None:
            base = current_base(html)
        want = base + rel

        m = re.search(r'<link rel="canonical" href="([^"]+)"', html)
        if not m or m.group(1) != want:
            problems.append("%s canonical 应为 %s" % (page, want))
        m = re.search(r'<meta property="og:url" content="([^"]+)"', html)
        if not m or m.group(1) != want:
            problems.append("%s og:url 与 canonical 不一致" % page)
        for prop in ("og:image", "twitter:image"):
            m = re.search(r'<meta (?:property|name)="%s" content="([^"]+)"' % prop, html)
            if not m or m.group(1) != base + "assets/og-cover.png":
                problems.append("%s %s 不在权威地址下" % (page, prop))
        for lang, href in (("zh-CN", base), ("en", base + "en/"), ("x-default", base)):
            pat = r'<link rel="alternate" hreflang="%s" href="([^"]+)"' % lang
            m = re.search(pat, html)
            if not m or m.group(1) != href:
                problems.append("%s hreflang=%s 应为 %s" % (page, lang, href))

    want_locs = [base, base + "en/"]
    sm = read(SITEMAP)
    locs = re.findall(r"<loc>([^<]+)</loc>", sm)
    if locs != want_locs:
        problems.append("sitemap.xml 的 loc 应为 %s，实际 %s" % (want_locs, locs))
    if "<lastmod>" not in sm:
        problems.append("sitemap.xml 缺 lastmod")

    m = re.search(r"(?m)^Sitemap: (\S+)$", read(ROBOTS))
    if not m or m.group(1) != base + "sitemap.xml":
        problems.append("robots.txt 的 Sitemap 行与权威地址不一致")

    print("权威地址（canonical）：%s" % base)
    if problems:
        for p in problems:
            print("  ✗ " + p)
        print("修法：python seo.py --base %s" % base)
        return 1
    print("  ✓ 两页 canonical / og / hreflang、sitemap、robots 全部一致")
    return 0


def main() -> int:
    ap = argparse.ArgumentParser(description="统一本站 canonical / hreflang / sitemap / robots")
    ap.add_argument("--base", help="新的权威地址，例如 https://example.com/")
    ap.add_argument("--check", action="store_true", help="只检查一致性")
    args = ap.parse_args()

    if args.base:
        today = datetime.date.today().isoformat()
        changed = apply_base(args.base, today)
        print("权威地址已切换为 %s" % norm(args.base))
        print("改动：%s" % ("、".join(changed) if changed else "无（本来就是它）"))
        return 0

    return check()


if __name__ == "__main__":
    sys.exit(main())
