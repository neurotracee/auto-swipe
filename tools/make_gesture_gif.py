# -*- coding: utf-8 -*-
"""渲染 README 里那张「一次上滑」的循环 GIF。

轨迹与官网动画同一条两段三次贝塞尔：M130,398 C120,355 143,320 132,275
C123,235 139,200 128,178（逻辑坐标 260×540）。

相比官网版，这里为了在手机小窗里更顺滑做了三件事：
  1. 帧率 25 fps（40 ms/帧），官网是 16.7 fps；
  2. 4× 超采样 + 1 px 步长描线，边缘不锯齿、拐弯处不出现折线；
  3. 绘制用缓入缓出，收尾留一点余速，不会突然刹停。

用法：
    python tools/make_gesture_gif.py [输出路径]
"""
from PIL import Image, ImageDraw
import math
import os
import sys

W, H = 260, 540           # 逻辑尺寸，与 SVG viewBox 一致
SS = 4                    # 超采样倍数
OUTW = 400                # 成品宽度
FRAME_MS = 40             # 25 fps

DRAW, HOLD, FADE, PAUSE = 960, 620, 240, 760
CYCLE = DRAW + HOLD + FADE + PAUSE

BEZ = [
    ((130, 398), (120, 355), (143, 320), (132, 275)),
    ((132, 275), (123, 235), (139, 200), (128, 178)),
]

PURPLE = (124, 58, 237)
BLUE = (59, 130, 246)
DOT_C = (232, 103, 62)
DOT_HI = (244, 150, 110)


def bez(p0, p1, p2, p3, t):
    u = 1 - t
    return (u * u * u * p0[0] + 3 * u * u * t * p1[0] + 3 * u * t * t * p2[0] + t * t * t * p3[0],
            u * u * u * p0[1] + 3 * u * u * t * p1[1] + 3 * u * t * t * p2[1] + t * t * t * p3[1])


def build_path(n=480):
    pts = []
    per = n // 2
    for (p0, p1, p2, p3) in BEZ:
        for i in range(per + 1):
            pts.append(bez(p0, p1, p2, p3, i / per))
    cum = [0.0]
    for i in range(1, len(pts)):
        cum.append(cum[-1] + math.dist(pts[i - 1], pts[i]))
    return pts, cum


PTS, CUM = build_path()
TOTAL = CUM[-1]


def pt_at_len(s):
    s = max(0.0, min(TOTAL, s))
    lo, hi = 0, len(CUM) - 1
    while lo < hi:
        mid = (lo + hi) // 2
        if CUM[mid] < s:
            lo = mid + 1
        else:
            hi = mid
    if lo == 0:
        return PTS[0]
    x0, y0 = PTS[lo - 1]
    x1, y1 = PTS[lo]
    seg = CUM[lo] - CUM[lo - 1] or 1e-6
    k = (s - CUM[lo - 1]) / seg
    return (x0 + (x1 - x0) * k, y0 + (y1 - y0) * k)


def ease(t):
    """缓入缓出，末尾保留一点速度，收尾更自然。"""
    t = max(0.0, min(1.0, t))
    return 0.62 * (4 * t * t * t if t < .5 else 1 - ((-2 * t + 2) ** 3) / 2) + 0.38 * (t * t * (3 - 2 * t))


def mix(c1, c2, k):
    return tuple(int(round(c1[i] + (c2[i] - c1[i]) * k)) for i in range(3))


LABEL_BARS = [(44, 210), (44, 250), (44, 290), (44, 330), (70, 366)]


def base_frame():
    im = Image.new("RGB", (W * SS, H * SS), (255, 255, 255))
    d = ImageDraw.Draw(im)
    S = lambda v: int(round(v * SS))
    d.rounded_rectangle([S(8), S(8), S(252), S(532)], radius=S(30), fill=(21, 23, 43))
    d.rounded_rectangle([S(30), S(30), S(230), S(510)], radius=S(14), fill=(247, 248, 255))
    d.rounded_rectangle([S(100), S(16), S(160), S(24)], radius=S(4), fill=(74, 68, 58))
    zone = mix((247, 248, 255), (79, 70, 229), .15)
    d.rounded_rectangle([S(110), S(382), S(150), S(414)], radius=S(6), fill=zone)
    d.rounded_rectangle([S(110), S(162), S(150), S(196)], radius=S(6), fill=zone)
    for x, y in LABEL_BARS:
        d.rounded_rectangle([S(x), S(y), S(x + 86), S(y + 9)], radius=S(4), fill=(236, 239, 247))
    return im


def draw_frame(p, path_a, dot_a):
    im = base_frame().convert("RGBA")
    ov = Image.new("RGBA", im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(ov)
    S = lambda v: int(round(v * SS))

    if path_a > 0 and p > 0:
        n = TOTAL * p
        step = 1.0
        s = 0.0
        while s < n:
            s2 = min(n, s + step)
            x0, y0 = pt_at_len(s)
            x1, y1 = pt_at_len(s2)
            k = 1 - (y0 - 178) / (398 - 178)
            col = mix(PURPLE, BLUE, max(0.0, min(1.0, k)))
            a = int(255 * path_a)
            d.line([S(x0), S(y0), S(x1), S(y1)], fill=col + (a,), width=S(3.6))
            s += step
        for (ex, ey) in (pt_at_len(0), pt_at_len(n)):
            r = S(1.9)
            k = 1 - (ey - 178) / (398 - 178)
            col = mix(PURPLE, BLUE, max(0.0, min(1.0, k)))
            d.ellipse([S(ex) - r, S(ey) - r, S(ex) + r, S(ey) + r], fill=col + (int(255 * path_a),))

    if dot_a > 0:
        dx, dy = pt_at_len(TOTAL * p)
        r = 8.6
        a = int(255 * dot_a)
        d.ellipse([S(dx - r * .95), S(dy - r * .35), S(dx + r * .95), S(dy + r * 1.6)],
                  fill=(0, 0, 0, int(22 * dot_a)))
        d.ellipse([S(dx - r), S(dy - r), S(dx + r), S(dy + r)], fill=DOT_C + (a,))
        d.ellipse([S(dx - r * .45), S(dy - r * .55), S(dx + r * .1), S(dy - r * .05)],
                  fill=DOT_HI + (int(180 * dot_a),))

    im = Image.alpha_composite(im, ov)
    return im.convert("RGB").resize((OUTW, int(round(H * OUTW / W))), Image.LANCZOS)


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else os.path.join(
        os.path.dirname(os.path.dirname(os.path.abspath(__file__))), "docs", "img", "gesture-loop.gif")
    frames = []
    t = 0
    while t < CYCLE:
        if t < DRAW:
            p = ease(t / DRAW)
            a, da = 1.0, (1.0 if p > .008 else 0.0)
        elif t < DRAW + HOLD:
            p, a, da = 1.0, 1.0, 1.0
        elif t < DRAW + HOLD + FADE:
            k = (t - DRAW - HOLD) / FADE
            p, a, da = 1.0, 1 - k, 1 - k
        else:
            p, a, da = 1.0, 0.0, 0.0
        frames.append(draw_frame(p, a, da))
        t += FRAME_MS

    frames[0].save(out, save_all=True, append_images=frames[1:], duration=FRAME_MS,
                   loop=0, optimize=True, disposal=2)
    kb = os.path.getsize(out) / 1024
    print("frames=%d  %dx%d  %.0f KB  fps=%.1f  -> %s" % (
        len(frames), frames[0].width, frames[0].height, kb, 1000 / FRAME_MS, out))


if __name__ == "__main__":
    main()
