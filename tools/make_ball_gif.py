"""画「小球跑起来自己缩成小点、点一下原地长回来」的演示动画。

参数与 APP 里一致：
  · 大球 58dp、小点 32dp，缩放锚点钉在原中心（不位移）
  · 收起 220ms、展开 200ms，只用减速曲线（不过冲、不挤压）
  · 缩到小点时图标淡出，只留一颗白芯

场景是一块暗色阅读界面，纯代码绘制，不涉及任何真机截图。
输出：docs/img/ball-collapse.gif（README 与 Release 共用）
"""
import os

from PIL import Image, ImageDraw, ImageFilter

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(BASE, "docs", "img", "ball-collapse.gif")

S = 2                      # 超采样倍数，先画大图再缩，边缘才不毛
W, H = 540, 1140
FPS = 50
DUR = 6.0

T_TAP_START = 1.00
T_SHRINK = 1.10
D_SHRINK = 0.22
T_TAP_DOT = 3.55
T_EXPAND = 3.65
D_EXPAND = 0.20

PHONE = (30, 34, 510, 1106)
SCREEN = (40, 44, 500, 1096)
BALL_CX, BALL_CY = 421, 706
R_BIG = 29.6
R_DOT = 16.3

C_BG = (10, 12, 18)
C_LINE = (46, 53, 68)
C_LINE_SOFT = (34, 40, 52)
C_ACCENT = (79, 70, 229)
C_BLUE = (59, 130, 246)
C_BEZEL = (24, 27, 34)


def ease_out_cubic(t):
    return 1 - (1 - t) ** 3


def lerp(a, b, t):
    return a + (b - a) * t


def frame_at(t):
    canvas = Image.new("RGBA", (W * S, H * S), (242, 244, 248, 255))
    d = ImageDraw.Draw(canvas)

    # 手机外壳投影
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(shadow)
    sd.rounded_rectangle([c * S for c in PHONE], radius=36 * S, fill=(23, 32, 48, 60))
    shadow = shadow.filter(ImageFilter.GaussianBlur(14 * S))
    canvas.alpha_composite(shadow)

    # 外壳与屏幕
    d.rounded_rectangle([c * S for c in PHONE], radius=36 * S, fill=C_BEZEL)
    d.rounded_rectangle([c * S for c in SCREEN], radius=30 * S, fill=C_BG)

    # 屏幕内容（单独一层，套圆角遮罩，避免画到边框外）
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    ld = ImageDraw.Draw(layer)

    r = lambda box, rad, **kw: ld.rounded_rectangle(  # noqa: E731
        [c * S for c in box], radius=rad * S, **kw)

    # 顶栏
    ld.ellipse([c * S for c in (64, 74, 76, 86)], fill=C_LINE)
    r((92, 78, 236, 92), 7, fill=C_LINE)
    ld.ellipse([c * S for c in (466, 74, 480, 88)], fill=C_LINE_SOFT)

    # 封面块（三段叠加出层次，不用渐变也够干净）
    r((56, 116, 484, 380), 20, fill=(23, 29, 42))
    r((76, 136, 464, 360), 16, fill=(30, 40, 60))
    r((76, 136, 464, 268), 16, fill=(38, 52, 78))
    r((76, 136, 464, 198), 16, fill=(48, 66, 96))
    cx, cy = 270, 258
    ld.polygon([((cx - 12) * S, (cy - 18) * S), ((cx - 12) * S, (cy + 18) * S), ((cx + 18) * S, cy * S)],
               fill=(236, 240, 248))

    # 标题与正文
    r((56, 408, 352, 428), 10, fill=(228, 233, 243))
    r((56, 440, 296, 456), 8, fill=C_LINE)

    ys = 494
    for w in [428, 428, 396, 428, 410, 428, 372, 428, 428, 340, 428, 404]:
        r((56, ys, 56 + w, ys + 12), 6, fill=C_LINE_SOFT)
        ys += 30

    r((56, 1024, 176, 1036), 6, fill=(28, 34, 44))

    # 球与点按水波
    if t < T_SHRINK:
        f = 1.0
    elif t < T_SHRINK + D_SHRINK:
        f = 1 - ease_out_cubic((t - T_SHRINK) / D_SHRINK)
    elif t < T_EXPAND:
        f = 0.0
    elif t < T_EXPAND + D_EXPAND:
        f = ease_out_cubic((t - T_EXPAND) / D_EXPAND)
    else:
        f = 1.0

    rr = lerp(R_DOT, R_BIG, f)
    icon_alpha = max(0.0, min(1.0, (f - 0.55) / 0.45))

    # 球下投影
    bs = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    bd = ImageDraw.Draw(bs)
    bd.ellipse([(BALL_CX - rr * 0.85) * S, (BALL_CY + rr * 0.5) * S,
                (BALL_CX + rr * 0.85) * S, (BALL_CY + rr) * S], fill=(0, 0, 0, 120))
    bs = bs.filter(ImageFilter.GaussianBlur(5 * S))
    layer.alpha_composite(bs)

    # 球体：多层同心圆插值，做出柔和渐变
    steps = 22
    for i in range(steps, 0, -1):
        tt = i / steps
        col = (int(lerp(C_BLUE[0], C_ACCENT[0], tt)),
               int(lerp(C_BLUE[1], C_ACCENT[1], tt)),
               int(lerp(C_BLUE[2], C_ACCENT[2], tt)))
        ox = (1 - tt) * rr * 0.30
        oy = (1 - tt) * rr * 0.30
        ld.ellipse([(BALL_CX - rr * tt + ox) * S, (BALL_CY - rr * tt + oy) * S,
                    (BALL_CX + rr * tt + ox) * S, (BALL_CY + rr * tt + oy) * S], fill=col)
    ld.ellipse([(BALL_CX - rr + 0.7) * S, (BALL_CY - rr + 0.7) * S,
                (BALL_CX + rr - 0.7) * S, (BALL_CY + rr - 0.7) * S],
               outline=(255, 255, 255, 60), width=int(1.0 * S))

    if icon_alpha > 0.02:
        a = int(icon_alpha * 255)
        bar_w, bar_h, gap = rr * 0.15, rr * 0.62, rr * 0.11
        for sx in (-1, 1):
            x0 = BALL_CX + sx * gap / 2 + (0 if sx > 0 else -bar_w)
            ld.rounded_rectangle([x0 * S, (BALL_CY - bar_h / 2) * S,
                                  (x0 + bar_w) * S, (BALL_CY + bar_h / 2) * S],
                                 radius=rr * 0.07 * S, fill=(255, 255, 255, a))
    else:
        ld.ellipse([(BALL_CX - rr * 0.30) * S, (BALL_CY - rr * 0.30) * S,
                    (BALL_CX + rr * 0.30) * S, (BALL_CY + rr * 0.30) * S],
                   fill=(255, 255, 255, 220))

    for t0 in (T_TAP_START, T_TAP_DOT):
        rt = (t - t0) / 0.45
        if 0 <= rt <= 1:
            rad = lerp(9, 44, ease_out_cubic(rt))
            a = int(120 * (1 - rt) ** 2)
            ld.ellipse([(BALL_CX - rad) * S, (BALL_CY - rad) * S,
                        (BALL_CX + rad) * S, (BALL_CY + rad) * S],
                       outline=(255, 255, 255, a), width=int(1.5 * S))

    mask = Image.new("L", canvas.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([c * S for c in SCREEN], radius=30 * S, fill=255)
    canvas.paste(layer, (0, 0), mask)

    return canvas.resize((W, H), Image.LANCZOS).convert("RGB")


def main():
    n = int(DUR * FPS)
    raw = [frame_at(i / FPS) for i in range(n)]
    pal = raw[0].quantize(colors=160, method=Image.MEDIANCUT)
    frames = [f.quantize(palette=pal, dither=Image.NONE) for f in raw]
    frames[0].save(OUT, save_all=True, append_images=frames[1:],
                   duration=int(1000 / FPS), loop=0, optimize=False, disposal=1)
    size = os.path.getsize(OUT) / 1048576
    print(f"写出 {OUT}  {Image.open(OUT).n_frames} 帧  {size:.2f} MB")


if __name__ == "__main__":
    main()
