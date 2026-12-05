"""画「小球自己缩成小点、点一下长回来」的演示动画——放大聚焦到球本身。

只保留球周围的画面，其余裁掉，所以每一像素都用在这颗球上：
  · 大球 58dp、小点 32dp，锚点钉在原中心（不位移）
  · 收起 220ms、展开 200ms，只用减速曲线（不过冲、不挤压）
  · 起手先显示暂停态的 ▶，一点即切到运行态的 ⏸（颜色与图标交叉淡入），
    同时从球心散一圈水波，再缩成小点——和 APP 里的表现一致

输出：docs/img/ball-collapse.gif（README 与 Release 共用）
"""
import os

from PIL import Image, ImageDraw, ImageFilter

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(BASE, "docs", "img", "ball-collapse.gif")

S = 3                  # 超采样，最后缩到 480 才够锐
W, H = 480, 480
FPS = 50

CX, CY = 240, 236
R_BIG = 96.0           # 58dp
R_DOT = 53.0           # 32dp

# 时间轴（秒）
T_START = 0.30       # 点「开始」：波纹 + 图标切 ⏸
D_COLOR = 0.14
T_SHRINK = 0.34
D_SHRINK = 0.22
T_DOT_TAP = 2.10     # 点小点
T_EXPAND = 2.12
D_EXPAND = 0.20
T_STOP = 3.40        # 再点一下停：图标回 ▶
D_END = 5.00

C_BG = (12, 15, 22)
C_LINE = (44, 51, 66)
C_LINE_SOFT = (33, 39, 51)
C_PAUSE_A = (91, 107, 128)
C_PAUSE_B = (57, 66, 79)
C_RUN_A = (79, 70, 229)
C_RUN_B = (59, 130, 246)


def ease_out(t):
    return 1 - (1 - t) ** 3


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_cols(c1, c2, t):
    return tuple(int(lerp(c1[i], c2[i], t)) for i in range(3))


_GRID = {}


def draw_ball(img, r, top_col, base_col):
    """逐像素画球：径向渐变 + 1.5 像素抗锯齿边，比叠同心圆干净得多。"""
    import numpy as np

    size = (W * S, H * S)
    if size not in _GRID:
        yy, xx = np.mgrid[0:size[1], 0:size[0]].astype(np.float32)
        _GRID[size] = (xx, yy)
    xx, yy = _GRID[size]

    rr = r * S
    dist = np.sqrt((xx - CX * S) ** 2 + (yy - CY * S) ** 2)
    t = np.clip(1 - dist / rr, 0, 1) ** 0.85            # 0 边缘 → 1 圆心
    cover = np.clip((rr - dist) / (1.6 * S), 0, 1)       # 抗锯齿遮罩

    arr = np.empty((size[1], size[0], 4), dtype=np.uint8)
    for ch in range(3):
        arr[..., ch] = (base_col[ch] + (top_col[ch] - base_col[ch]) * t).astype(np.uint8)
    arr[..., 3] = (cover * 255).astype(np.uint8)

    layer = Image.fromarray(arr, "RGBA")
    out = img.copy()
    out.alpha_composite(layer)
    return out


def frame_at(t):
    img = Image.new("RGBA", (W * S, H * S), C_BG + (255,))
    d = ImageDraw.Draw(img)

    # ---- 背景：几条正文的示意，只为给出「球压在内容上」的语境 ----
    for i, (y, w) in enumerate([(64, 300), (104, 360), (144, 330), (184, 372),
                                (300, 384), (340, 350), (380, 384), (420, 300)]):
        d.rounded_rectangle([48 * S, y * S, (48 + w) * S, (y + 14) * S],
                            radius=7 * S, fill=(C_LINE if i % 3 == 0 else C_LINE_SOFT) + (255,))

    # ---- 状态：run_t 0 = 暂停，1 = 运行 ----
    if t < T_START:
        run_t = 0.0
    elif t < T_START + D_COLOR:
        run_t = (t - T_START) / D_COLOR
    elif t < T_STOP:
        run_t = 1.0
    elif t < T_STOP + D_COLOR:
        run_t = 1 - (t - T_STOP) / D_COLOR
    else:
        run_t = 0.0

    # ---- 半径进度 ----
    if t < T_SHRINK:
        f = 1.0
    elif t < T_SHRINK + D_SHRINK:
        f = 1 - ease_out((t - T_SHRINK) / D_SHRINK)
    elif t < T_EXPAND:
        f = 0.0
    elif t < T_EXPAND + D_EXPAND:
        f = ease_out((t - T_EXPAND) / D_EXPAND)
    else:
        f = 1.0

    r = lerp(R_DOT, R_BIG, f)
    icon_alpha = max(0.0, min(1.0, (f - 0.55) / 0.45))

    # ---- 球下投影 ----
    sh = Image.new("RGBA", img.size, (0, 0, 0, 0))
    ImageDraw.Draw(sh).ellipse([(CX - r * 0.82) * S, (CY + r * 0.5) * S,
                                (CX + r * 0.82) * S, (CY + r * 1.02) * S],
                               fill=(0, 0, 0, 130))
    img.alpha_composite(sh.filter(ImageFilter.GaussianBlur(9 * S)))

    # ---- 球体：逐像素径向渐变，暂停色与运行色按 run_t 混合 ----
    a = lerp_cols(C_PAUSE_A, C_RUN_A, run_t)
    b = lerp_cols(C_PAUSE_B, C_RUN_B, run_t)
    img = draw_ball(img, r, a, b)
    d = ImageDraw.Draw(img)
    d.ellipse([(CX - r + 0.9) * S, (CY - r + 0.9) * S,
               (CX + r - 0.9) * S, (CY + r - 0.9) * S],
              outline=(255, 255, 255, 64), width=int(1.1 * S))

    # ---- 图标：▶ 与 ⏸ 交叉淡入 ----
    if icon_alpha > 0.02:
        k = 0.55 + 0.45 * icon_alpha
        if run_t < 0.99:
            alpha = int(icon_alpha * (1 - run_t) * 255)
            if alpha > 2:
                tw, th = 0.46 * r * k, 0.60 * r * k
                left = CX - tw / 2 + 0.06 * r
                d.polygon([(left * S, (CY - th / 2) * S), (left * S, (CY + th / 2) * S),
                           ((left + tw) * S, CY * S)], fill=(255, 255, 255, alpha))
        if run_t > 0.01:
            alpha = int(icon_alpha * run_t * 255)
            if alpha > 2:
                bw, bh, gap = 0.15 * r * k, 0.62 * r * k, 0.11 * r * k
                for sx in (-1, 1):
                    x0 = CX + sx * gap / 2 + (0 if sx > 0 else -bw)
                    d.rounded_rectangle([x0 * S, (CY - bh / 2) * S,
                                         (x0 + bw) * S, (CY + bh / 2) * S],
                                        radius=0.07 * r * k * S, fill=(255, 255, 255, alpha))
    else:
        d.ellipse([(CX - r * 0.30) * S, (CY - r * 0.30) * S,
                   (CX + r * 0.30) * S, (CY + r * 0.30) * S], fill=(255, 255, 255, 222))

    # ---- 水波：开始 / 点小点 / 停止各一次 ----
    for t0 in (T_START, T_DOT_TAP, T_STOP):
        rt = (t - t0) / 0.46
        if 0 <= rt <= 1:
            rad = lerp(r, 208, ease_out(rt))
            alpha = int(200 * (1 - rt) ** 2)
            if alpha > 2:
                d.ellipse([(CX - rad) * S, (CY - rad) * S, (CX + rad) * S, (CY + rad) * S],
                          outline=(255, 255, 255, alpha), width=int(1.7 * S))

    return img.resize((W, H), Image.LANCZOS).convert("RGB")


def main():
    n = int(D_END * FPS)
    raw = [frame_at(i / FPS) for i in range(n)]
    pal = raw[0].quantize(colors=256, method=Image.MEDIANCUT)
    frames = [f.quantize(palette=pal, dither=Image.NONE) for f in raw]
    frames[0].save(OUT, save_all=True, append_images=frames[1:],
                   duration=int(1000 / FPS), loop=0, optimize=False, disposal=1)
    size = os.path.getsize(OUT) / 1048576
    print(f"写出 {OUT}  {Image.open(OUT).n_frames} 帧  {size:.2f} MB")


if __name__ == "__main__":
    main()



