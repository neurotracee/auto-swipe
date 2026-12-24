#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""统一维护本站的 canonical / hreflang / sitemap / robots，避免多页多语言时手改漏一处。

本站现有六页、三组中英对照：
    首页      /            /en/
    FAQ       /faq.html    /en/faq.html
    边界与限制 /limits.html /en/limits.html

约定：每对中英页面互为 hreflang 交替，x-default 指向中文页；所有页面的 canonical、
og:url、og:image、twitter:image 都落在当前权威地址（base）下；sitemap 包含全部六页。

用法（在本目录运行）：
    python seo.py                       # 查看当前权威地址，并检查各页是否一致
    python seo.py --check               # 只检查，不一致返回码 1（可放进 CI）
    python seo.py --base https://x/     # 切换权威地址

会改的地方：
    1. 六页的 canonical、og:url、og:image、twitter:image
    2. 六页的 hreflang 三向引用（zh-CN / en / x-default，按同一组中英页面配对）
    3. sitemap.xml 整体重建（六条 URL + hreflang 交替 + lastmod）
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

# (中文相对路径, 英文相对路径, 中文 priority, 英文 priority)；空串代表目录首页
PAGE_PAIRS = [
    ("", "en/", "1.0", "0.9"),
    ("faq.html", "en/faq.html", "0.7", "0.7"),
    ("limits.html", "en/limits.html", "0.7", "0.7"),
]


def file_of(rel: str) -> str:
    """相对 URL 路径 → 站内文件路径。"""
    return os.path.join(ROOT, (rel + "index.html") if rel.endswith("/") or rel == "" else rel)


def entries():
    """展开成 sitemap 的六条记录： (url_rel, priority, zh_rel, en_rel)。"""
    out = []
    for zh_rel, en_rel, p_zh, p_en in PAGE_PAIRS:
        out.append((zh_rel, p_zh, zh_rel, en_rel))
        out.append((en_rel, p_en, zh_rel, en_rel))
    return out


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


def fix_hreflang(html: str, base: str, zh_rel: str, en_rel: str) -> str:
    """逐条按语言替换 hreflang 目标地址；中英页的三条书写顺序可能不同。"""
    mapping = {
        "zh-CN": base + zh_rel,
        "en": base + en_rel,
        "x-default": base + zh_rel,
    }
    def rep(m):
        return '<link rel="alternate" hreflang="%s" href="%s">' % (m.group(1), mapping.get(m.group(1), m.group(2)))
    return re.sub(r'<link rel="alternate" hreflang="([^"]+)" href="[^"]+">', rep, html)


def apply_base(base: str, today: str) -> list[str]:
    base = norm(base)
    changed = []

    for rel, _, zh_rel, en_rel in entries():
        path = file_of(rel)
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

        new = fix_hreflang(new, base, zh_rel, en_rel)

        if new != html:
            write(path, new)
            changed.append(rel or "index.html")

    # sitemap：六页整体重建，避免压成两条的老坑
    sm = ('<?xml version="1.0" encoding="UTF-8"?>\n'
          '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" '
          'xmlns:xhtml="http://www.w3.org/1999/xhtml">\n')
    for rel, priority, zh_rel, en_rel in entries():
        sm += ('  <url>\n'
               '    <loc>%s%s</loc>\n'
               '    <lastmod>%s</lastmod>\n'
               '    <changefreq>monthly</changefreq>\n'
               '    <priority>%s</priority>\n'
               '    <xhtml:link rel="alternate" hreflang="zh-CN" href="%s%s"/>\n'
               '    <xhtml:link rel="alternate" hreflang="en" href="%s%s"/>\n'
               '    <xhtml:link rel="alternate" hreflang="x-default" href="%s%s"/>\n'
               '  </url>\n' % (base, rel, today, priority, base, zh_rel, base, en_rel, base, zh_rel))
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
    checked = 0

    for rel, _, zh_rel, en_rel in entries():
        path = file_of(rel)
        if not os.path.isfile(path):
            problems.append("%s 不存在" % (rel or "index.html"))
            continue
        checked += 1
        html = read(path)
        if base is None:
            base = current_base(html)
        want = base + rel
        page_name = rel or "index.html"

        m = re.search(r'<link rel="canonical" href="([^"]+)"', html)
        if not m or m.group(1) != want:
            problems.append("%s canonical 应为 %s" % (page_name, want))
        m = re.search(r'<meta property="og:url" content="([^"]+)"', html)
        if not m or m.group(1) != want:
            problems.append("%s og:url 与 canonical 不一致" % page_name)
        for prop in ("og:image", "twitter:image"):
            m = re.search(r'<meta (?:property|name)="%s" content="([^"]+)"' % prop, html)
            if not m or m.group(1) != base + "assets/og-cover.png":
                problems.append("%s %s 不在权威地址下" % (page_name, prop))
        for lang, href in (("zh-CN", base + zh_rel), ("en", base + en_rel), ("x-default", base + zh_rel)):
            pat = r'<link rel="alternate" hreflang="%s" href="([^"]+)"' % lang
            m = re.search(pat, html)
            if not m or m.group(1) != href:
                problems.append("%s hreflang=%s 应为 %s" % (page_name, lang, href))

    if base is None:
        base = DEFAULT_BASE
    want_locs = [base + rel for rel, _, _, _ in entries()]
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
    print("  ✓ %d 页 canonical / og / hreflang、sitemap（%d 条）、robots 全部一致" % (checked, len(want_locs)))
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
