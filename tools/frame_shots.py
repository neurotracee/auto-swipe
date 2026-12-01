"""带壳截屏生成器（AutoSwipe README 用）。

把手机截图套进一个浅石墨色机身外壳：细边框、圆角、右侧音量键与电源键、
下方一点柔和阴影。输出透明底 PNG，放进 README 里不会出现白块。

设计基线（2026-12 调整）：机身比早期版本更浅、边框更细，整体 3 倍超采样后再
缩小，避免圆角与侧键出现锯齿毛边。

用法：
    python tools/frame_shots.py out_dir shot1.png shot2.png ...

每张输出 <name>.png，屏幕宽 640。
"""
import os
import sys
from PIL import Image, ImageDraw, ImageFilter

SCREEN_W = 640       # 导出图里屏幕的宽度
BEZEL = 10           # 边框厚度（导出坐标，按屏幕宽计约 1.6%）
SIDE_BTN_W = 4
SHADOW = 44
SS = 3               # 超采样倍数

BODY_TOP = (74, 76, 82)      # 机身上缘（浅石墨）
BODY_BOTTOM = (46, 48, 53)   # 机身下缘（略深，做出极淡的体积感）
RIM = (168, 170, 178, 110)   # body 外缘细高光
INNER = (12, 12, 14, 150)    # 屏幕与机身之间的暗缝
BTN = (66, 68, 74)


def rounded_mask(size, radius):
    m = Image.new("L", size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, size[0] - 1, size[1] - 1), radius, fill=255)
    return m


def body_gradient(size, radius, top, bottom):
    """机身底色：竖直方向极淡渐变 + 圆角遮罩。"""
    grad = Image.new("RGBA", size, (0, 0, 0, 0))
    d = ImageDraw.Draw(grad)
    for y in range(size[1]):
        t = y / max(1, size[1] - 1)
        c = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3)) + (255,)
        d.line([(0, y), (size[0], y)], fill=c)
    grad.putalpha(rounded_mask(size, radius))
    return grad


def frame_one(src_path):
    shot = Image.open(src_path).convert("RGB")
    w, h = shot.size
    sh = int(h * SCREEN_W / w)
    shot = shot.resize((SCREEN_W, sh), Image.LANCZOS)

    # 全部几何量放大 SS 倍后再绘制，最后整体缩回，边缘才顺滑
    s = SS
    screen_w, screen_h = SCREEN_W * s, sh * s
    bezel = BEZEL * s
    btn_w = SIDE_BTN_W * s
    shadow_pad = SHADOW * s
    screen_r = int(SCREEN_W * 0.112) * s
    body_w = screen_w + bezel * 2
    body_h = screen_h + bezel * 2
    body_r = screen_r + bezel

    canvas = Image.new("RGBA", (body_w + btn_w + shadow_pad * 2, body_h + shadow_pad * 2), (0, 0, 0, 0))
    ox, oy = shadow_pad + btn_w, shadow_pad

    # 阴影：机身形状模糊后压低透明度，轻一点、散一点
    shadow = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        (ox, oy + 6 * s, ox + body_w, oy + body_h + 10 * s),
        body_r, fill=(0, 0, 0, 78),
    )
    shadow = shadow.filter(ImageFilter.GaussianBlur(14 * s))
    canvas.alpha_composite(shadow)

    # 机身（带极淡渐变）
    body = body_gradient((body_w, body_h), body_r, BODY_TOP, BODY_BOTTOM)
    canvas.alpha_composite(body, (ox, oy))

    d = ImageDraw.Draw(canvas)
    # 外缘细高光，只在 1px 视觉宽度上，避免"厚描边"的粗糙感
    d.rounded_rectangle((ox, oy, ox + body_w, oy + body_h), body_r,
                        outline=RIM, width=max(1, s // 2))

    # 侧键：贴着机身边缘，低调一些
    btn_x = ox + body_w - s
    for a, b in ((0.20, 0.30), (0.34, 0.44), (0.52, 0.61)):
        d.rounded_rectangle(
            (btn_x, oy + int(body_h * a), btn_x + btn_w, oy + int(body_h * b)),
            radius=2 * s, fill=BTN + (255,),
        )

    # 屏幕与机身之间的暗缝（1px 视觉宽度），让屏幕"嵌"进去
    d.rounded_rectangle(
        (ox + bezel - s, oy + bezel - s, ox + bezel + screen_w + s, oy + bezel + screen_h + s),
        screen_r + s, outline=INNER, width=s,
    )

    screen = shot.resize((screen_w, screen_h), Image.LANCZOS)
    canvas.paste(screen, (ox + bezel, oy + bezel), rounded_mask((screen_w, screen_h), screen_r))

    return canvas.resize((canvas.size[0] // s, canvas.size[1] // s), Image.LANCZOS)


def main():
    if len(sys.argv) < 3:
        print(__doc__)
        return 1
    out_dir = sys.argv[1]
    os.makedirs(out_dir, exist_ok=True)
    for p in sys.argv[2:]:
        img = frame_one(p)
        name = os.path.splitext(os.path.basename(p))[0] + "-framed.png"
        out = os.path.join(out_dir, name)
        img.save(out)
        print(out, img.size)
    return 0


if __name__ == "__main__":
    sys.exit(main())
