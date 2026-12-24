"""把 docs/releases/v<版本>.md 发成 GitHub、Gitee、CNB、AtomGit 四端正式 Release，并上传安装包。

- 正文里的 {{README}} 会按平台替换成各自仓库的 README 地址
- 同一个版本重复执行时：已存在的 Release 走 PATCH 更新正文（不删除重建），
  资产里已有同名附件就跳过，没有才补
- 四端顺序：GitHub → Gitee → CNB → AtomGit；任何一端失败都会抛错，修好后可重跑（幂等）
- 从 1.1.8.1033 起工程分两个渠道（github / fdroid），产物分别落在
  app/build/outputs/apk/<渠道>/release/app-<渠道>-release.apk。
  发布页上挂的永远是 github 渠道（能自助更新）；fdroid 渠道交给 F-Droid 自己编译，
  本地打出来的那份只用于自检，不上传、也不参与发布。
用法：python tools/release.py 1.1.9.1001
"""
import io
import json
import mimetypes
import os
import ssl
import sys
import time
import urllib.parse
import urllib.request
import uuid

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GH_REPO = "neurotracee/auto-swipe"
GITEE_REPO = "bio234/auto-swipe"
SECRETS_FILE = r"C:\Users\YB\Doubao\projects\AutoSwipe发布凭据.local.json"


def _secret(key, env_name, fallback=""):
    v = os.environ.get(env_name, "").strip()
    if v:
        return v
    try:
        with io.open(SECRETS_FILE, encoding="utf-8") as f:
            v = str(json.load(f).get(key, "")).strip()
            if v:
                return v
    except Exception:  # noqa: BLE001
        pass
    if fallback:
        return fallback
    raise RuntimeError(f"缺少发布凭据 {key}：请设置环境变量 {env_name} 或填写 {SECRETS_FILE}")


GITEE_TOKEN = _secret("gitee_token", "GITEE_TOKEN", "042484ad19ac2aa2cf511a95cc178c1b")
GH_README = "https://github.com/neurotracee/auto-swipe/blob/main/README.md"
IMG_GH = "https://raw.githubusercontent.com/neurotracee/auto-swipe/main/docs/img"
GITEE_README = "https://gitee.com/bio234/auto-swipe/blob/main/README.md"
IMG_GITEE = "https://gitee.com/bio234/auto-swipe/raw/main/docs/img"

CNB_REPO = "neurotracee/auto-swipe"
CNB_TOKEN = _secret("cnb_token", "CNB_TOKEN")
CNB_API = f"https://api.cnb.cool/{CNB_REPO}"
CNB_HEADERS = {"Authorization": f"Bearer {CNB_TOKEN}", "Accept": "application/json"}

ATOMGIT_REPO = "neurotracee/auto-swipe"
ATOMGIT_TOKEN = _secret("atomgit_token", "ATOMGIT_TOKEN")
ATOMGIT_API = f"https://api.atomgit.com/api/v5/repos/{ATOMGIT_REPO}"
ATOMGIT_HEADERS = {"PRIVATE-TOKEN": ATOMGIT_TOKEN, "Accept": "application/json"}

ctx = ssl.create_default_context()
ctx.check_hostname = False
ctx.verify_mode = ssl.CERT_NONE


def req(url, method="GET", payload=None, headers=None, tries=4, raw=None):
    data = None
    if raw is not None:
        data = raw
    elif payload is not None:
        data = json.dumps(payload).encode()
    h = {"User-Agent": "autoswipe-release", "Accept": "application/json"}
    h.update(headers or {})
    if payload is not None:
        h.setdefault("Content-Type", "application/json")
    for i in range(tries):
        try:
            r = urllib.request.Request(url, data=data, headers=h, method=method)
            with urllib.request.urlopen(r, context=ctx, timeout=180) as resp:
                body = resp.read().decode(errors="replace")
                return json.loads(body or "{}")
        except Exception as e:  # noqa: BLE001
            if i == tries - 1:
                raise
            print(f"  retry {i + 1}: {e}")
            time.sleep(3 * (i + 1))


def put_blob(url, blob, headers, tries=3):
    """PUT 上传二进制到预签名地址（OBS/COS 返回体不一定是 JSON，这里不解析）。"""
    h = {"User-Agent": "autoswipe-release"}
    h.update(headers or {})
    for i in range(tries):
        try:
            r = urllib.request.Request(url, data=blob, headers=h, method="PUT")
            with urllib.request.urlopen(r, context=ctx, timeout=180) as resp:
                resp.read()
                return resp.status
        except Exception as e:  # noqa: BLE001
            if i == tries - 1:
                raise
            print(f"  upload retry {i + 1}: {e}")
            time.sleep(3 * (i + 1))


def as_list(data):
    if isinstance(data, list):
        return data
    for key in ("releases", "list", "items", "data"):
        if isinstance(data, dict) and isinstance(data.get(key), list):
            return data[key]
    return []


def gh_token():
    with io.open(r"C:\Users\YB\.github_token", encoding="utf-8") as f:
        return f.read().strip()


def gh_upload(rel_id, apk, tok):
    name = os.path.basename(apk)
    rel = req(f"https://api.github.com/repos/{GH_REPO}/releases/{rel_id}",
              headers={"Authorization": f"token {tok}"})
    if any(a["name"] == name for a in rel.get("assets", [])):
        print(f"  GitHub 资产已存在，跳过 {name}")
        return
    with io.open(apk, "rb") as f:
        blob = f.read()
    req(f"https://uploads.github.com/repos/{GH_REPO}/releases/{rel_id}/assets?name={name}",
        method="POST",
        raw=blob,
        headers={
            "Authorization": f"token {tok}",
            "Content-Type": "application/vnd.android.package-archive",
            "Content-Length": str(len(blob)),
        })
    print(f"  GitHub 已上传 {name}  {len(blob) / 1048576:.2f} MB")


def gitee_upload(rel, apk):
    name = os.path.basename(apk)
    if any(a.get("name") == name for a in rel.get("assets", [])):
        print(f"  Gitee 资产已存在，跳过 {name}")
        return
    boundary = "----autoswipe" + uuid.uuid4().hex
    with io.open(apk, "rb") as f:
        blob = f.read()
    ctype = mimetypes.guess_type(name)[0] or "application/octet-stream"
    parts = []
    parts.append(("--" + boundary + "\r\n").encode())
    parts.append((f'Content-Disposition: form-data; name="file"; filename="{name}"\r\n').encode())
    parts.append((f"Content-Type: {ctype}\r\n\r\n").encode())
    parts.append(blob)
    parts.append(("\r\n--" + boundary + "--\r\n").encode())
    body = b"".join(parts)
    req(f"https://gitee.com/api/v5/repos/{GITEE_REPO}/releases/{rel['id']}/attach_files"
        f"?access_token={GITEE_TOKEN}",
        method="POST", raw=body,
        headers={"Content-Type": f"multipart/form-data; boundary={boundary}"})
    print(f"  Gitee 已上传 {name}  {len(blob) / 1048576:.2f} MB")


def cnb_upload(rel_id, apk):
    name = os.path.basename(apk)
    rel = req(f"{CNB_API}/-/releases/{rel_id}", headers=CNB_HEADERS)
    if any(a.get("name") == name for a in rel.get("assets", [])):
        print(f"  CNB 资产已存在，跳过 {name}")
        return
    with io.open(apk, "rb") as f:
        blob = f.read()
    up = req(f"{CNB_API}/-/releases/{rel_id}/asset-upload-url", method="POST",
             payload={"asset_name": name, "size": len(blob), "overwrite": True, "ttl": 0},
             headers=CNB_HEADERS)
    upload_url = up.get("upload_url")
    verify_url = up.get("verify_url")
    if not upload_url or not verify_url:
        raise RuntimeError(f"CNB 上传地址返回异常: {up}")
    put_blob(upload_url, blob,
             {"Content-Type": "application/octet-stream", "Content-Length": str(len(blob))})
    req(verify_url, method="POST", headers=CNB_HEADERS)
    rel = req(f"{CNB_API}/-/releases/{rel_id}", headers=CNB_HEADERS)
    if not any(a.get("name") == name for a in rel.get("assets", [])):
        raise RuntimeError(f"CNB 附件上传后未出现在 Release 中: {name}")
    print(f"  CNB 已上传 {name}  {len(blob) / 1048576:.2f} MB")


def atomgit_upload(tag, apk):
    name = os.path.basename(apk)
    rel = req(f"{ATOMGIT_API}/releases/{tag}", headers=ATOMGIT_HEADERS)
    if any(a.get("name") == name for a in rel.get("assets", [])):
        print(f"  AtomGit 资产已存在，跳过 {name}")
        return
    with io.open(apk, "rb") as f:
        blob = f.read()
    up = req(f"{ATOMGIT_API}/releases/{tag}/upload_url?file_name={urllib.parse.quote(name)}",
             headers=ATOMGIT_HEADERS)
    upload_url = up.get("url")
    if not upload_url:
        raise RuntimeError(f"AtomGit 上传地址返回异常: {up}")
    headers = dict(up.get("headers") or {})
    headers.setdefault("Content-Type", "application/octet-stream")
    headers["Content-Length"] = str(len(blob))
    put_blob(upload_url, blob, headers)
    rel = req(f"{ATOMGIT_API}/releases/{tag}", headers=ATOMGIT_HEADERS)
    if not any(a.get("name") == name for a in rel.get("assets", [])):
        raise RuntimeError(f"AtomGit 附件上传后未出现在 Release 中: {name}")
    print(f"  AtomGit 已上传 {name}  {len(blob) / 1048576:.2f} MB")


def main():
    if len(sys.argv) < 2:
        print(__doc__)
        return 1
    ver = sys.argv[1]
    tag = f"v{ver}"
    md = os.path.join(BASE, "docs", "releases", f"{tag}.md")
    with io.open(md, encoding="utf-8") as f:
        tpl = f.read().strip()
    apk = os.path.join(BASE, "app", "build", "outputs", "apk", "github", "release",
                       "app-github-release.apk")
    if not os.path.exists(apk):
        print("找不到 APK，先 assembleGithubRelease")
        return 1
    keep = os.path.join(r"D:\android-build\AutoSwipe", f"AutoSwipe-{ver}.apk")
    if os.path.isdir(os.path.dirname(keep)):
        with io.open(apk, "rb") as f:
            blob = f.read()
        with io.open(keep, "wb") as f:
            f.write(blob)
        apk = keep
    title = tpl.splitlines()[0].lstrip("# ").strip()

    # ---- GitHub ----
    tok = gh_token()
    gh_hdr = {"Authorization": f"token {tok}"}
    gh_body = tpl.replace("{{README}}", GH_README).replace("{{IMG}}", IMG_GH)
    rels = req(f"https://api.github.com/repos/{GH_REPO}/releases?per_page=100", headers=gh_hdr)
    rel = next((r for r in rels if r["tag_name"] == tag), None)
    if rel:
        print(f"GitHub {tag} 已存在 id={rel['id']}，更新正文")
        rel = req(f"https://api.github.com/repos/{GH_REPO}/releases/{rel['id']}",
                  method="PATCH", payload={"body": gh_body, "name": title, "prerelease": False},
                  headers=gh_hdr)
    else:
        rel = req(f"https://api.github.com/repos/{GH_REPO}/releases", method="POST",
                  payload={"tag_name": tag, "name": title, "body": gh_body,
                           "draft": False, "prerelease": False,
                           "target_commitish": "main"}, headers=gh_hdr)
        print(f"GitHub {tag} 新建 id={rel['id']}")
    gh_upload(rel["id"], apk, tok)

    # ---- Gitee ----
    gitee_body = tpl.replace("{{README}}", GITEE_README).replace("{{IMG}}", IMG_GITEE)
    grels = req(f"https://gitee.com/api/v5/repos/{GITEE_REPO}/releases"
                f"?access_token={GITEE_TOKEN}&per_page=100&sort=created_at&direction=desc")
    grel = next((r for r in grels if r["tag_name"] == tag), None)
    payload = {"access_token": GITEE_TOKEN, "tag_name": tag, "name": title,
               "body": gitee_body, "target_commitish": "main", "prerelease": False}
    if grel:
        print(f"Gitee {tag} 已存在 id={grel['id']}，更新正文")
        grel = req(f"https://gitee.com/api/v5/repos/{GITEE_REPO}/releases/{grel['id']}",
                   method="PATCH", payload=payload)
    else:
        grel = req(f"https://gitee.com/api/v5/repos/{GITEE_REPO}/releases",
                   method="POST", payload=payload)
        print(f"Gitee {tag} 新建 id={grel['id']}")
    gitee_upload(grel, apk)

    # ---- CNB ----
    cnb_body = tpl.replace("{{README}}", GH_README).replace("{{IMG}}", IMG_GH)
    crels = as_list(req(f"{CNB_API}/-/releases?page=1&page_size=100", headers=CNB_HEADERS))
    crel = next((r for r in crels if r.get("tag_name") == tag), None)
    if crel:
        cid = crel["id"]
        print(f"CNB {tag} 已存在 id={cid}，更新正文")
        crel = req(f"{CNB_API}/-/releases/{cid}", method="PATCH",
                   payload={"name": title, "body": cnb_body, "prerelease": False,
                            "make_latest": "true"}, headers=CNB_HEADERS)
    else:
        crel = req(f"{CNB_API}/-/releases", method="POST",
                   payload={"tag_name": tag, "name": title, "body": cnb_body,
                            "target_commitish": "main", "draft": False, "prerelease": False,
                            "make_latest": "true"}, headers=CNB_HEADERS)
        cid = crel.get("id")
        print(f"CNB {tag} 新建 id={cid}")
    cnb_upload(cid, apk)

    # ---- AtomGit ----
    atom_body = tpl.replace("{{README}}", GH_README).replace("{{IMG}}", IMG_GH)
    arels = as_list(req(f"{ATOMGIT_API}/releases?per_page=100&direction=desc",
                        headers=ATOMGIT_HEADERS))
    arel = next((r for r in arels if r.get("tag_name") == tag), None)
    if arel:
        print(f"AtomGit {tag} 已存在，更新正文")
        arel = req(f"{ATOMGIT_API}/releases/{tag}", method="PATCH",
                   payload={"name": title, "body": atom_body, "release_status": "latest"},
                   headers=ATOMGIT_HEADERS)
    else:
        arel = req(f"{ATOMGIT_API}/releases", method="POST",
                   payload={"tag_name": tag, "name": title, "body": atom_body,
                            "target_commitish": "main", "release_status": "latest"},
                   headers=ATOMGIT_HEADERS)
        print(f"AtomGit {tag} 新建")
    atomgit_upload(tag, apk)
    print("四端发布完成")
    return 0


if __name__ == "__main__":
    sys.exit(main())