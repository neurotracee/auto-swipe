"""IndexNow 提交脚本：内容更新后跑一次，让 Bing / Yandex / Seznam 立刻来抓。

用法（在本目录运行）：
    python indexnow.py            # 提交中英文首页、FAQ 与 limits 共六页
    python indexnow.py --dry      # 只打印将要提交的内容，不发请求

说明：
- 校验文件放在**本站目录**（/auto-swipe/）而不是主机根，所以每次提交都必须带 keyLocation
  指向它。IndexNow 官方「Option 2」允许这样做，但限制是：key 文件放在哪个目录，
  就只能为该目录下的 URL 作担保——我们把 key 放在 /auto-swipe/，正好覆盖本目录全部页面。
  若哪天要在 github.io 根上担保别的路径，就得把 key 放到主机根去。
- 百度、搜狗、360 都不支持 IndexNow，各自要登录站长平台后台提交，没有免账号路径。
- 200 = 已提交；202 = 已收到但 key 校验待定；403/422 = key 或 URL 不合法。
  200 只代表「已收到」，不代表「已收录」；收录状态用 `site:` 自查。
"""

import json
import pathlib
import sys

ROOT = pathlib.Path(__file__).parent
HOST = 'neurotracee.github.io'
BASE = 'https://%s/auto-swipe/' % HOST
PAGES = [
    BASE,
    BASE + 'en/',
    BASE + 'faq.html',
    BASE + 'en/faq.html',
    BASE + 'limits.html',
    BASE + 'en/limits.html',
]
ENDPOINTS = ['https://api.indexnow.org/indexnow', 'https://www.bing.com/indexnow']


def find_key():
    for f in ROOT.glob('*.txt'):
        if len(f.stem) == 32 and all(c in '0123456789abcdef' for c in f.stem):
            return f.stem
    return None


def main():
    dry = '--dry' in sys.argv
    key = find_key()
    if not key:
        print('没找到 32 位十六进制的 key 文件；按 IndexNow 规则在站点根目录放一个 <key>.txt，内容写 key 本身')
        return 1

    key_file = ROOT / ('%s.txt' % key)
    if key_file.read_text(encoding='utf-8').strip() != key:
        print('key 文件内容与文件名不一致：%s' % key_file.name)
        return 1

    payload = {
        'host': HOST,
        'key': key,
        'keyLocation': BASE + key + '.txt',
        'urlList': PAGES,
    }
    body = json.dumps(payload, ensure_ascii=False, indent=1)

    if dry:
        print('[dry] 不会发请求。将提交：')
        print(body)
        return 0

    data = json.dumps(payload).encode('utf-8')
    for ep in ENDPOINTS:
        import urllib.request
        req = urllib.request.Request(
            ep, data=data, method='POST',
            headers={'Content-Type': 'application/json; charset=utf-8'})
        try:
            with urllib.request.urlopen(req, timeout=20) as r:
                print('%s -> HTTP %s' % (ep, r.status))
        except urllib.error.HTTPError as e:
            print('%s -> HTTP %s' % (ep, e.code))
        except Exception as e:
            print('%s -> 失败：%s' % (ep, e))

    print('已提交 %d 条 URL，key=%s' % (len(PAGES), key))
    return 0


if __name__ == '__main__':
    sys.exit(main())
