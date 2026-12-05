"""把 docs/releases/v<版本>.md 的正文同步到 GitHub 与 Gitee 的既有 Release。

只做 PATCH，不删除重建，避免平台把旧版当成最新。
用法：python tools/patch_release.py 1.1.5.0 [1.1.6.0 ...]
"""
import io
import json
import os
import ssl
import sys
import time
import urllib.error
import urllib.request

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GH_REPO = "neurotracee/auto-swipe"
GITEE_REPO = "bio234/auto-swipe"
GITEE_TOKEN = "042484ad19ac2aa2cf511a95cc178c1b"
GH_README = "https://github.com/neurotracee/auto-swipe/blob/main/README.md"
IMG_GH = "https://raw.githubusercontent.com/neurotracee/auto-swipe/main/docs/img"
GITEE_README = "https://gitee.com/bio234/auto-swipe/blob/main/README.md"
IMG_GITEE = "https://gitee.com/bio234/auto-swipe/raw/main/docs/img"

ctx = ssl.create_default_context()
ctx.check_hostname = False
ctx.verify_mode = ssl.CERT_NONE


def req(url, method="GET", payload=None, headers=None, tries=4):
    data = json.dumps(payload).encode() if payload is not None else None
    h = {"User-Agent": "autoswipe-release-sync"}
    h.update(headers or {})
    if data:
        h["Content-Type"] = "application/json"
    for i in range(tries):
        try:
            r = urllib.request.Request(url, data=data, headers=h, method=method)
            with urllib.request.urlopen(r, context=ctx, timeout=60) as resp:
                return json.loads(resp.read().decode() or "{}")
        except Exception as e:  # noqa: BLE001
            if i == tries - 1:
                raise
            print(f"  retry {i + 1}: {e}")
            time.sleep(3 * (i + 1))


def gh_token():
    with io.open(r"C:\Users\YB\.github_token", encoding="utf-8") as f:
        return f.read().strip()


def patch_github(ver, body):
    tok = gh_token()
    hdr = {"Authorization": f"token {tok}"}
    rels = req(f"https://api.github.com/repos/{GH_REPO}/releases?per_page=100", headers=hdr)
    rel = next((r for r in rels if r["tag_name"] == f"v{ver}"), None)
    if not rel:
        print(f"  GitHub: v{ver} not found")
        return False
    out = req(f"https://api.github.com/repos/{GH_REPO}/releases/{rel['id']}",
              method="PATCH", payload={"body": body}, headers=hdr)
    print(f"  GitHub ok id={out['id']} 长度={len(out['body'])}")
    return True


def patch_gitee(ver, body, title):
    hdr = {}
    rels = req(f"https://gitee.com/api/v5/repos/{GITEE_REPO}/releases"
               f"?access_token={GITEE_TOKEN}&per_page=100", headers=hdr)
    rel = next((r for r in rels if r["tag_name"] == f"v{ver}"), None)
    if not rel:
        print(f"  Gitee: v{ver} not found")
        return False
    payload = {
        "access_token": GITEE_TOKEN,
        "tag_name": rel["tag_name"],
        "name": rel.get("name") or title,
        "target_commitish": rel.get("target_commitish") or "main",
        "body": body,
    }
    out = req(f"https://gitee.com/api/v5/repos/{GITEE_REPO}/releases/{rel['id']}",
              method="PATCH", payload=payload)
    print(f"  Gitee ok id={out['id']} 长度={len(out['body'])}")
    return True


def main():
    vers = sys.argv[1:]
    if not vers:
        print(__doc__)
        return 1
    for ver in vers:
        path = os.path.join(BASE, "docs", "releases", f"v{ver}.md")
        with io.open(path, encoding="utf-8") as f:
            body = f.read().strip() + "\n"
        print(f"== {ver} ({len(body)} 字符)")
        patch_github(ver, body.replace("{{README}}", GH_README).replace("{{IMG}}", IMG_GH))
        patch_gitee(ver, body.replace("{{README}}", GITEE_README).replace("{{IMG}}", IMG_GITEE), f"AutoSwipe {ver}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
