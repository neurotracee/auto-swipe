"""从真机抓一张截图并裁掉状态栏，输出可直接套壳的原图。

用法：
    python tools/shoot.py 输出.png [--top 150] [--width 1440]

状态栏高度按 1440×3168 / 480dpi 的 OPPO Find X6 Pro 取值，默认裁掉顶部 150px。
"""
import os
import subprocess
import sys

import PIL.Image

ADB = r"C:\Users\YB\.workbuddy\toolchains\android\sdk\platform-tools\adb.exe"
SERIAL = "192.168.31.12:38127"
REMOTE = "/sdcard/_shoot.png"


def shot(out, top=150, width=1440):
    subprocess.run([ADB, "-s", SERIAL, "shell", "screencap", "-p", REMOTE], check=True)
    tmp = os.path.join(os.environ.get("TEMP", "."), "_shoot_raw.png")
    subprocess.run([ADB, "-s", SERIAL, "pull", REMOTE, tmp], check=True,
                   stdout=subprocess.DEVNULL)
    im = PIL.Image.open(tmp).convert("RGB")
    w, h = im.size
    im = im.crop((0, top, w, h))
    if width and w != width:
        im = im.resize((width, int(im.size[1] * width / w)), PIL.Image.LANCZOS)
    os.makedirs(os.path.dirname(os.path.abspath(out)), exist_ok=True)
    im.save(out, optimize=True)
    print(out, im.size)


if __name__ == "__main__":
    args = sys.argv[1:]
    if not args:
        print(__doc__)
        sys.exit(1)
    shot(args[0], int(args[1]) if len(args) > 1 else 150,
         int(args[2]) if len(args) > 2 else 1440)
