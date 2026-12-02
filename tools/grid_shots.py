"""把四张带壳截图拼成 2×2 的 README 展示图（AutoSwipe 1.1.5.0 底部菜单）。"""
import sys
from PIL import Image

GAP = 44
MARGIN = 40


def main():
    out = sys.argv[1]
    paths = sys.argv[2:]
    imgs = [Image.open(p).convert("RGBA") for p in paths]
    w = max(i.size[0] for i in imgs)
    h = max(i.size[1] for i in imgs)
    cols = 2
    rows = (len(imgs) + 1) // 2
    cw = w * cols + GAP * (cols - 1) + MARGIN * 2
    ch = h * rows + GAP * (rows - 1) + MARGIN * 2
    canvas = Image.new("RGBA", (cw, ch), (0, 0, 0, 0))
    for idx, im in enumerate(imgs):
        r, c = divmod(idx, cols)
        x = MARGIN + c * (w + GAP) + (w - im.size[0]) // 2
        y = MARGIN + r * (h + GAP)
        canvas.alpha_composite(im, (x, y))
    canvas.save(out, optimize=True)
    print(out, canvas.size)


if __name__ == "__main__":
    main()
