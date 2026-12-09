"""画「小球自己缩成小点、点一下长回来」的演示动画——透明底，只有球和波纹。

不画背景、不画机身、不加投影，放哪儿都不会出现一块黑底：
  · 大球 58dp、小点 32dp，锚点钉在原中心（不位移）
  · 收起 220ms、展开 200ms，只用减速曲线（不过冲、不挤压）

顺序必须和 APP 一模一样，一步都不能颠倒：
  1. 待机：大球 + 灰色 ▶（「开始」）
  2. 点它：水波散开，图标切成蓝色 ⏸（「暂停/继续应用内」），颜色由灰转蓝
  3. 保持运行态 0.7s 后才开始缩——**缩小一定发生在 ⏸ 出现之后**，
     早一帧都会看成「先缩小、再冒出暂停键」
  4. 原地缩成小点，点小点再长回大球（仍是运行态 ⏸）
  5. 最后点一次才停：颜色回到灰、图标回到 ▶，接着循环

输出：docs/img/ball-collapse.png（README 与 Release 共用）
"""
import os

from PIL import Image, ImageDraw

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(BASE, "docs", "img", "ball-collapse.png")

S = 3                  # 超采样，最后缩到 420 才够锐
W = H = 360
FPS = 33

CX, CY = W / 2, H / 2
R_BIG = 72.0           # 58dp
R_DOT = 39.4           # 32dp
R_RIPPLE = 168.0

T_TAP1 = 0.80          # 待机态停留够久，看得清「▶ 开始」
D_COLOR = 0.14
T_SHRINK = 1.60        # 必须晚于 T_TAP1 + D_COLOR：先变 ⏸，再缩
D_SHRINK = 0.22
T_DOT_TAP = 2.75
D_EXPAND = 0.20
T_STOP = 3.85
D_END = 5.30

C_PAUSE_A = (91, 107, 128)
C_PAUSE_B = (57, 66, 79)
C_RUN_A = (79, 70, 229)
C_RUN_B = (59, 130, 246)

KEY = (255, 0, 255)    # 透明色键，球体配色里不会出现


def ease_out(t):
    return 1 - (1 - t) ** 3


def lerp(a, b, t):
    return a + (b - a) * t


def lerp_cols(c1, c2, t):
    return tuple(int(lerp(c1[i], c2[i], t)) for i in range(3))


_GRID = {}


def draw_ball(img, r, top_col, base_col):
    """逐像素画球：径向渐变 + 1.6 像素抗锯齿边。"""
    import numpy as np

    size = (W * S, H * S)
    if size not in _GRID:
        yy, xx = np.mgrid[0:size[1], 0:size[0]].astype(np.float32)
        _GRID[size] = (xx, yy)
    xx, yy = _GRID[size]

    rr = r * S
    dist = np.sqrt((xx - CX * S) ** 2 + (yy - CY * S) ** 2)
    t = np.clip(1 - dist / rr, 0, 1) ** 0.85
    cover = np.clip((rr - dist) / (1.6 * S), 0, 1)

    arr = np.empty((size[1], size[0], 4), dtype=np.uint8)
    for ch in range(3):
        arr[..., ch] = (base_col[ch] + (top_col[ch] - base_col[ch]) * t).astype(np.uint8)
    arr[..., 3] = (cover * 255).astype(np.uint8)

    layer = Image.fromarray(arr, "RGBA")
    out = img.copy()
    out.alpha_composite(layer)
    return out


def frame_at(t):
    img = Image.new("RGBA", (W * S, H * S), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)

    # ---- 状态：run_t 0 = 待机（▶），1 = 运行（⏸）----
    if t < T_TAP1:
        run_t = 0.0
    elif t < T_TAP1 + D_COLOR:
        run_t = (t - T_TAP1) / D_COLOR
    elif t < T_STOP:
        run_t = 1.0
    elif t < T_STOP + D_COLOR:
        run_t = 1 - (t - T_STOP) / D_COLOR
    else:
        run_t = 0.0

    # ---- 半径进度：缩放在 ⏸ 出现之后才开始，展开从点小点那一刻开始 ----
    T_EXPAND = T_DOT_TAP + 0.02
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

    img = draw_ball(img, r, lerp_cols(C_PAUSE_A, C_RUN_A, run_t),
                    lerp_cols(C_PAUSE_B, C_RUN_B, run_t))
    d = ImageDraw.Draw(img)

    # 高光边（球体贴着浅底时能看出边界）
    d.ellipse([(CX - r + 0.9) * S, (CY - r + 0.9) * S,
               (CX + r - 0.9) * S, (CY + r - 0.9) * S],
              outline=(255, 255, 255, 70), width=int(1.0 * S))

    # ---- 图标：状态过半即换，不做两张同时半透明的叠加（那样会糊成一个怪字符）----
    is_running = run_t >= 0.5
    if icon_alpha > 0.02:
        k = 0.55 + 0.45 * icon_alpha
        alpha = int(icon_alpha * 255)
        if not is_running:
            tw, th = 0.46 * r * k, 0.60 * r * k
            left = CX - tw / 2 + 0.06 * r
            d.polygon([(left * S, (CY - th / 2) * S), (left * S, (CY + th / 2) * S),
                       ((left + tw) * S, CY * S)], fill=(255, 255, 255, alpha))
        else:
            bw, bh, gap = 0.15 * r * k, 0.62 * r * k, 0.11 * r * k
            for sx in (-1, 1):
                x0 = CX + sx * gap / 2 + (0 if sx > 0 else -bw)
                d.rounded_rectangle([x0 * S, (CY - bh / 2) * S,
                                     (x0 + bw) * S, (CY + bh / 2) * S],
                                    radius=0.07 * r * k * S, fill=(255, 255, 255, alpha))
    else:
        d.ellipse([(CX - r * 0.30) * S, (CY - r * 0.30) * S,
                   (CX + r * 0.30) * S, (CY + r * 0.30) * S], fill=(255, 255, 255, 225))

    # ---- 水波 ----
    for t0 in (T_TAP1, T_DOT_TAP, T_STOP):
        rt = (t - t0) / 0.46
        if 0 <= rt <= 1:
            rad = lerp(r, R_RIPPLE, ease_out(rt))
            alpha = int(190 * (1 - rt) ** 2)
            if alpha > 2:
                d.ellipse([(CX - rad) * S, (CY - rad) * S, (CX + rad) * S, (CY + rad) * S],
                          outline=(255, 255, 255, alpha), width=int(1.6 * S))

    return img.resize((W, H), Image.LANCZOS)


def to_transparent_p(frames):
    """把 RGBA 帧转成带透明索引的 P 帧：边缘先做硬遮罩，避免灰边。"""
    import numpy as np

    mattes = []
    for f in frames:
        a = np.array(f.getchannel("A"))
        hard = (a >= 128)
        arr = np.array(f.convert("RGB"))
        arr[~hard] = KEY
        mattes.append(Image.fromarray(arr, "RGB"))

    pal = mattes[0].quantize(colors=255, method=Image.MEDIANCUT)
    out = []
    for m in mattes:
        q = m.quantize(palette=pal, dither=Image.NONE)
        idx = np.array(q, dtype=np.uint8)
        rgb = np.array(q.convert("RGB"))
        is_key = np.all(rgb == np.array(KEY, dtype=np.uint8), axis=-1)
        idx[is_key] = 0
        q2 = Image.fromarray((idx + 0).astype(np.uint8), "P")
        p = pal.getpalette()[:3 * 255]
        p = [0, 0, 0] + p[3:] + [0] * (768 - 3 - len(p[3:]))
        q2.putpalette(p[:768])
        out.append(q2)
    return out


def main():
    n = int(D_END * FPS)
    raw = [frame_at(i / FPS) for i in range(n)]
    # APNG：真 alpha，边缘与水波都保得住；GIF 的 1 位透明会把半透明波纹切成虚线
    raw[0].save(OUT, save_all=True, append_images=raw[1:],
                duration=int(1000 / FPS), loop=0, disposal=1, optimize=True)
    size = os.path.getsize(OUT) / 1048576
    print(f"写出 {OUT}  {Image.open(OUT).n_frames} 帧  {size:.2f} MB")


if __name__ == "__main__":
    main()


