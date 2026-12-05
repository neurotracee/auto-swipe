"""把官网上被换成裸截图的几张重新套上机身外壳，文件名与扩展名保持原样。

- hero-*.webp：透明底 webp（页面本身就是透明的，能看出机身阴影）
- shot-*.jpg：JPEG 不支持透明，套壳后压到接近白的底色上，和原来白底观感一致
用法：python tools/reframe_site.py <site_worktree_dir>
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from frame_shots import frame_one  # noqa: E402

WEBP = ["hero-phone-main-zh", "hero-phone-main-en", "hero-phone-set-zh", "hero-phone-set-en"]
JPG = ["shot-home", "shot-home-en", "shot-seq", "shot-speed",
       "shot-settings", "shot-settings-en", "shot-path", "shot-path-en", "shot-swipe-en"]

BG = (252, 253, 255)


def find(web, name):
    for ext in (".webp", ".jpg", ".png"):
        p = os.path.join(web, name + ext)
        if os.path.exists(p):
            return p
    return None


def flatten(img):
    bg = Image.new("RGB", img.size, BG)
    bg.paste(img, (0, 0), img)
    return bg


def main():
    site = sys.argv[1]
    web = os.path.join(site, "assets", "web")
    for name in WEBP:
        src = find(web, name)
        if not src:
            print("缺源", name)
            continue
        framed = frame_one(src)
        out = os.path.join(web, name + ".webp")
        framed.save(out, "WEBP", quality=92, method=6)
        print(f"{name}.webp  {framed.size}  {os.path.getsize(out) // 1024} KB")
    for name in JPG:
        src = find(web, name)
        if not src:
            print("缺源", name)
            continue
        framed = flatten(frame_one(src))
        out = os.path.join(web, name + ".jpg")
        framed.save(out, "JPEG", quality=90, subsampling=1, optimize=True)
        print(f"{name}.jpg   {framed.size}  {os.path.getsize(out) // 1024} KB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
