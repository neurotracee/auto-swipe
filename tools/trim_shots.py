"""裁掉截图顶部状态栏与底部手势条（AutoSwipe README 用）。

状态栏里有时间、电量、网速、通知图标，截图发到 README 里显得杂乱；
底部手势条也没必要。这里按像素找出内容边界再裁。

用法：
    python tools/trim_shots.py out_dir shot1.png shot2.png ...
输出 out_dir/<原名>-trim.png。
"""
import os
import sys
from PIL import Image


def trim(im):
    w, h = im.size
    px = im.load()
    # 顶部：状态栏图标为深色像素，取最下面一行有深色像素的位置
    top = 0
    limit = min(170, int(h * 0.06))   # 状态栏只在这条带子里
    for y in range(0, limit):
        dark = 0
        for x in range(0, w, 6):
            p = px[x, y]
            if p[0] + p[1] + p[2] < 330:
                dark += 1
        if dark > 3:
            top = y
    top = min(top + 30, limit)

    # 底部：手势条与背景有色差，从下往上找第一条明显差异行
    bg = px[w // 2, h - 60]
    bottom = h
    for y in range(h - 1, h - int(h * 0.06), -1):
        diff = 0
        for x in range(0, w, 6):
            p = px[x, y]
            if abs(p[0] - bg[0]) + abs(p[1] - bg[1]) + abs(p[2] - bg[2]) > 24:
                diff += 1
        if diff > 3:
            bottom = y
            break
    bottom -= 26
    return im.crop((0, top, w, bottom)), (top, h - bottom)


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        return 1
    out_dir = sys.argv[1]
    os.makedirs(out_dir, exist_ok=True)
    for p in sys.argv[2:]:
        im = Image.open(p).convert("RGB")
        out, (t, b) = trim(im)
        name = os.path.splitext(os.path.basename(p))[0] + "-trim.png"
        dst = os.path.join(out_dir, name)
        out.save(dst)
        print(dst, out.size, "crop top", t, "bottom", b)
    return 0


if __name__ == "__main__":
    sys.exit(main())
