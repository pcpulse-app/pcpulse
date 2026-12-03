import os
from PIL import Image, ImageDraw

RED = (228, 38, 24, 255)
WHITE = (255, 255, 255, 255)

def page_glyph(size):
    """white sheet with folded corner and three red lines"""
    S = size
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    w, h = int(S * 0.56), int(S * 0.70)
    x0, y0 = (S - w) // 2, (S - h) // 2
    fold = int(w * 0.30)
    d.rounded_rectangle([x0, y0, x0 + w, y0 + h], radius=int(S * 0.05), fill=WHITE)
    # fold: cut the top-right corner triangle and draw a darker shade
    d.polygon([(x0 + w - fold, y0), (x0 + w, y0 + fold), (x0 + w - fold, y0 + fold)], fill=(240, 214, 210, 255))
    lh = max(2, int(S * 0.045))
    lx0, lx1 = x0 + int(w * 0.16), x0 + int(w * 0.84)
    ys = [y0 + int(h * 0.34), y0 + int(h * 0.50), y0 + int(h * 0.66)]
    for i, y in enumerate(ys):
        x_end = lx1 if i < 2 else lx0 + int((lx1 - lx0) * 0.62)
        d.rounded_rectangle([lx0, y, x_end, y + lh], radius=lh // 2, fill=RED)
    return im

def legacy(px):
    im = Image.new("RGBA", (px, px), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([0, 0, px - 1, px - 1], radius=int(px * 0.22), fill=RED)
    g = page_glyph(int(px * 0.62))
    off = (px - g.size[0]) // 2
    im.paste(g, (off, off), g)
    return im

def foreground(px):
    im = Image.new("RGBA", (px, px), (0, 0, 0, 0))
    g = page_glyph(int(px * 0.56))
    off = (px - g.size[0]) // 2
    im.paste(g, (off, off), g)
    return im

for k, p in {"mdpi":48,"hdpi":72,"xhdpi":96,"xxhdpi":144,"xxxhdpi":192}.items():
    os.makedirs("../res/mipmap-" + k, exist_ok=True)
    legacy(p).save("../res/mipmap-%s/ic_launcher.png" % k)
for k, p in {"mdpi":108,"hdpi":162,"xhdpi":216,"xxhdpi":324,"xxxhdpi":432}.items():
    os.makedirs("../res/mipmap-" + k, exist_ok=True)
    foreground(p).save("../res/mipmap-%s/ic_launcher_foreground.png" % k)
legacy(512).save("../shots/icon_preview.png")
print("icons written")
