from PIL import Image, ImageDraw, ImageFont, ImageFilter

SS = 2
S = 432 * SS
BG = (31, 92, 122)
CREAM = (255, 244, 222)
CREAM_D = (198, 162, 116)
INK = (58, 36, 21)
GOLD = (232, 168, 62)

def brain_mask():
    m = Image.new("L", (S, S), 0)
    d = ImageDraw.Draw(m)
    c = S // 2
    u = S / 432.0
    def circle(cx, cy, r):
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=255)
    k = 0.74
    for sx in (-1, 1):
        circle(c + sx * 92 * u * k, 150 * u * k + 60 * u, 74 * u * k)
        circle(c + sx * 120 * u * k, 210 * u * k + 60 * u, 86 * u * k)
        circle(c + sx * 128 * u * k, 290 * u * k + 60 * u, 84 * u * k)
        circle(c + sx * 100 * u * k, 360 * u * k + 60 * u, 70 * u * k)
        circle(c + sx * 40 * u * k, 390 * u * k + 60 * u, 52 * u * k)
    circle(c, 250 * u * k + 60 * u, 96 * u * k)
    return m

def art():
    u = S / 432.0
    c = S // 2
    m = brain_mask()
    eroded = m.filter(ImageFilter.MinFilter(9))
    outline = Image.new("L", (S, S), 0)
    outline.paste(255, (0, 0), Image.composite(m, Image.new("L", (S, S), 0), Image.eval(eroded, lambda v: 255 - v)))
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    im.paste(Image.new("RGBA", (S, S), CREAM + (255,)), (0, 0), m)
    im.paste(Image.new("RGBA", (S, S), INK + (255,)), (0, 0), outline)

    gy = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(gy)
    def arc(cx, cy, r, a0, a1, col, w):
        d.arc([cx - r, cy - r, cx + r, cy + r], a0, a1, fill=col, width=int(w * u))
    for sx in (-1, 1):
        k = 0.74
        arc(c + sx * 60 * u * k, 200 * u * k + 60 * u, 46 * u * k, 190, 350, CREAM_D, 8)
        arc(c + sx * 96 * u * k, 285 * u * k + 60 * u, 42 * u * k, 160, 330, CREAM_D, 8)
        arc(c + sx * 66 * u * k, 330 * u * k + 60 * u, 38 * u * k, 200, 20, CREAM_D, 8)
        arc(c + sx * 130 * u * k, 220 * u * k + 60 * u, 34 * u * k, 210, 340, CREAM_D, 7)
        arc(c + sx * 26 * u * k, 250 * u * k + 60 * u, 34 * u * k, 200, 340, CREAM_D, 7)
    gy.putalpha(Image.composite(gy.split()[3], Image.new("L", (S, S), 0), m))
    im = Image.alpha_composite(im, gy)

    cr = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(cr).line([c, 150 * u, c, 370 * u], fill=INK + (255,), width=int(6 * u))
    cr.putalpha(Image.composite(cr.split()[3], Image.new("L", (S, S), 0), m))
    im = Image.alpha_composite(im, cr)

    num = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(num)
    f = ImageFont.truetype("assets/pixel.ttf", int(250 * u))
    bb = d.textbbox((0, 0), "1", font=f)
    x = c - (bb[2] - bb[0]) // 2 - bb[0]
    y = 272 * u - (bb[3] - bb[1]) // 2 - bb[1]
    o = int(9 * u)
    for dx in (-o, 0, o):
        for dy in (-o, 0, o):
            d.text((x + dx, y + dy), "1", font=f, fill=INK)
    d.text((x, y), "1", font=f, fill=GOLD)
    return Image.alpha_composite(im, num)

fg = art()
fg.resize((432, 432), Image.LANCZOS).save("shots/icon_fg_432.png")
for k, px in {"mdpi": 108, "hdpi": 162, "xhdpi": 216, "xxhdpi": 324, "xxxhdpi": 432}.items():
    fg.resize((px, px), Image.LANCZOS).save(f"res/mipmap-{k}/ic_launcher_foreground.png")

big = Image.new("RGBA", (432, 432), BG + (255,))
big.alpha_composite(fg.resize((432, 432), Image.LANCZOS))
mask = Image.new("L", (432, 432), 0)
ImageDraw.Draw(mask).rounded_rectangle([0, 0, 431, 431], radius=92, fill=255)
big.putalpha(mask)
for k, px in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
    big.resize((px, px), Image.LANCZOS).save(f"res/mipmap-{k}/ic_launcher.png")
big.resize((512, 512), Image.LANCZOS).save("shots/icon_512.png")
print("ok")
