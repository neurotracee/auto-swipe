"""准备 AutoSwipe 1.1.8.0 展示图：裁状态栏、套壳、拼 2×2。

输入全部来自 docs/img/shots-1.1.8.0 下的真机原图，输出 framed/ 与最终拼图。
"""
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import frame_shots
import grid_shots

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(BASE, "docs", "img", "shots-1.1.8.0")
FRAMED = os.path.join(SRC, "framed")


def trim(src, out, top=150):
    im = Image.open(src).convert("RGB")
    w, h = im.size
    im.crop((0, top, w, h)).save(out, optimize=True)
    return out


def main():
    os.makedirs(FRAMED, exist_ok=True)
    # 首页原图带了状态栏，先裁掉
    home = trim(os.path.join(SRC, "01-home.png"), os.path.join(SRC, "home-zh.png"))
    names = {
        "home-zh.png": "home-zh",
        "seq-zh.png": "seq-zh",
        "speed-zh.png": "speed-zh",
        "path-zh.png": "path-zh",
        "settings-zh.png": "settings-zh",
        "_chk14.png": "log-zh",
    }
    framed = {}
    for src, key in names.items():
        p = os.path.join(SRC, src)
        if not os.path.exists(p):
            print("missing", p)
            continue
        out = os.path.join(FRAMED, key + ".png")
        frame_shots.frame_one(p).save(out)
        framed[key] = out
        print("framed", out)

    grid = [framed[k] for k in ("home-zh", "seq-zh", "speed-zh", "path-zh") if k in framed]
    if len(grid) == 4:
        sys.argv = ["grid", os.path.join(SRC, "tabs-zh.png")] + grid
        grid_shots.main()
        print("grid", os.path.join(SRC, "tabs-zh.png"))


if __name__ == "__main__":
    main()
