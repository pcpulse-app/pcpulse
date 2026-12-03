import math
from PIL import Image, ImageDraw

SS = 2
S = 432 * SS
U = S / 432.0
C = S // 2
BG = (255, 253, 247)
TEAL = (14, 90, 79)
TEAL_D = (9, 62, 55)
GOLD = (200, 162, 74)
GOLD_D = (154, 122, 46)
CREAM = (248, 243, 230)

def tasbih(d, cx, cy, R, r, cord=5.0):
    """closed loop of beads with a tassel hanging from the bottom bead"""
    d.ellipse([cx - R, cy - R, cx + R, cy + R], outline=TEAL_D, width=int(cord * U))
    n = 10
    for i in range(1, n):                       # bead 0 is the bottom one, replaced by the tassel join
        a = math.pi / 2 + 2 * math.pi * i / n
        x, y = cx + math.cos(a) * R, cy + math.sin(a) * R
        col = GOLD if i in (3, 8) else TEAL
        d.ellipse([x - r, y - r, x + r, y + r], fill=col)
        d.ellipse([x - r * 0.38, y - r * 0.58, x + r * 0.08, y - r * 0.10], fill=CREAM)
    # bottom bead and the cord down to the imam bead
    by = cy + R
    d.ellipse([cx - r, by - r, cx + r, by + r], fill=TEAL)
    d.ellipse([cx - r * 0.38, by - r * 0.58, cx + r * 0.08, by - r * 0.10], fill=CREAM)
    knot_y = by + r + r * 0.95
    d.line([(cx, by + r * 0.8), (cx, knot_y)], fill=TEAL_D, width=int(cord * U))
    ir = r * 0.86
    d.ellipse([cx - ir, knot_y - ir, cx + ir, knot_y + ir], fill=GOLD)
    # three tassel strands
    for k in (-1, 0, 1):
        x0 = cx + k * ir * 0.55
        y0 = knot_y + ir * 0.85
        y1 = y0 + r * 1.75
        x1 = cx + k * ir * 0.95
        d.line([(x0, y0), (x1, y1)], fill=GOLD_D, width=int(3.6 * U))
        tr = r * 0.30
        d.ellipse([x1 - tr, y1 - tr, x1 + tr, y1 + tr], fill=GOLD)

def foreground():
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    tasbih(d, C, C - 34 * U, 84 * U, 19.5 * U, 4.6)
    return im

def legacy():
    im = Image.new("RGBA", (S, S), BG + (255,))
    d = ImageDraw.Draw(im)
    tasbih(d, C, C - 44 * U, 108 * U, 25 * U, 6.0)
    return im

fg = foreground()
fg.resize((432, 432), Image.LANCZOS).save("shots/icon_fg_432.png")
for k, px in {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}.items():
    fg.resize((px, px), Image.LANCZOS).save("res/mipmap-%s/ic_launcher_foreground.png" % k)

big = legacy().resize((432, 432), Image.LANCZOS)
mask = Image.new("L", (432, 432), 0)
ImageDraw.Draw(mask).rounded_rectangle([0, 0, 431, 431], radius=92, fill=255)
big.putalpha(mask)
for k, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
    big.resize((px, px), Image.LANCZOS).save("res/mipmap-%s/ic_launcher.png" % k)
big.resize((512, 512), Image.LANCZOS).save("shots/icon_512.png")
print("ok")
