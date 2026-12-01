#!/usr/bin/env python3
"""官网版本号归一化：发版后跑一次，站点就不需要再手工改版本。

它做四件事（幂等，重复跑不会改出花）：
  1. 把 assets/js/version-sync.js 放进站点 assets/js/（运行时从发布页取版本号写进页面）
  2. 给各页 index.html 补上这份脚本的引用（只补一次）
  3. 把 HTML 里写死的 softwareVersion、页面版本注释改成当前版本
  4. 同步 llms.txt 的「当前版本」行

用法：
    python tools/patch_site.py <站点目录>
    python tools/patch_site.py <站点目录> --version 1.1.3.0
    python tools/patch_site.py <站点目录> --js-source tools/site_assets/version-sync.js

版本来源优先级：--version > GITHUB_TOKEN 查发布页 > 仓库 app/build.gradle.kts。
"""

from __future__ import annotations

import argparse
import json
import os
import re
import shutil
import sys
import urllib.request
from pathlib import Path

REPO = Path(__file__).resolve().parent.parent
PAGES = ["index.html"]  # 其余页面在站点目录下递归匹配 index.html


def latest_version_from_api(token: str | None) -> str | None:
    url = "https://api.github.com/repos/neurotracee/auto-swipe/releases/latest"
    req = urllib.request.Request(url, headers={"Accept": "application/vnd.github+json",
                                              "User-Agent": "AutoSwipe-patch-site/1.0"})
    if token:
        req.add_header("Authorization", f"token {token}")
    try:
        with urllib.request.urlopen(req, timeout=20) as resp:
            data = json.load(resp)
        tag = data.get("tag_name") or data.get("name") or ""
        return tag.lstrip("v") or None
    except Exception:
        return None


def version_from_gradle() -> str | None:
    f = REPO / "app" / "build.gradle.kts"
    if not f.is_file():
        return None
    m = re.search(r'appVersionName\s*=\s*"([^"]+)"', f.read_text(encoding="utf-8"))
    return m.group(1) if m else None


def ensure_script_tag(html: str, depth: int) -> tuple[str, bool]:
    if "version-sync.js" in html:
        return html, False
    prefix = "../" * depth
    tag = f'<script defer src="{prefix}assets/js/version-sync.js"></script>\n'
    if "</body>" not in html:
        return html, False
    return html.replace("</body>", tag + "</body>", 1), True


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("site")
    ap.add_argument("--version")
    ap.add_argument("--js-source")
    ap.add_argument("--token", default=os.environ.get("GITHUB_TOKEN"))
    args = ap.parse_args()

    site = Path(args.site).resolve()
    if not site.is_dir():
        print(f"[失败] 站点目录不存在：{site}")
        return 2

    version = args.version or latest_version_from_api(args.token) or version_from_gradle()
    if not version:
        print("[失败] 拿不到版本号：--version 没给，发布页与 appVersionName 都没读到")
        return 1
    version = version.lstrip("v")

    js_src = Path(args.js_source) if args.js_source else REPO / "tools" / "site_assets" / "version-sync.js"
    if not js_src.is_file():
        print(f"[失败] 找不到 version-sync.js：{js_src}")
        return 1
    js_dst = site / "assets" / "js" / "version-sync.js"
    js_dst.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(js_src, js_dst)
    print(f"[ok] 写入 {js_dst.relative_to(site)}")

    changed = 0
    for page in sorted(site.rglob("index.html")):
        if any(part in {"node_modules", ".git"} for part in page.parts):
            continue
        depth = len(page.relative_to(site).parts) - 1
        text = page.read_text(encoding="utf-8")
        orig = text

        text, added = ensure_script_tag(text, depth)
        if added:
            print(f"[ok] {page.relative_to(site)} 补 version-sync.js 引用")

        text = re.sub(r'"softwareVersion"\s*:\s*"[^"]*"', f'"softwareVersion": "{version}"', text)
        text = re.sub(r"<!--\s*页面版本[^>]*-->",
                      "<!-- 页面版本由 assets/js/version-sync.js 运行时注入，发版不必改本文件 -->", text)

        if text != orig:
            page.write_text(text, encoding="utf-8", newline="\n")
            changed += 1
            print(f"[ok] {page.relative_to(site)} 版本号 -> {version}")

    llms = site / "llms.txt"
    if llms.is_file():
        text = llms.read_text(encoding="utf-8")
        new = re.sub(r"(当前版本[：:]\s*)[0-9][0-9.]*", rf"\g<1>{version}", text)
        new = re.sub(r"(Current version[：:]\s*)[0-9][0-9.]*", rf"\g<1>{version}", new, flags=re.I)
        if new != text:
            llms.write_text(new, encoding="utf-8", newline="\n")
            print(f"[ok] llms.txt 当前版本 -> {version}")
            changed += 1

    print(f"[完成] 版本 {version}，改动文件 {changed} 个")
    return 0


if __name__ == "__main__":
    sys.exit(main())
