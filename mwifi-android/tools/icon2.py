import os
from PIL import Image, ImageDraw

src = Image.open("shots/user_icon.jpg").convert("RGB")
S = src.size[0]
# dominant red = median of strongly red pixels
px = src.load()
reds = []
for y in range(0, S, 8):
    for x in range(0, S, 8):
        r, g, b = px[x, y]
        if r > 150 and g < 90 and b < 90:
            reds.append((r, g, b))
reds.sort()
bg = reds[len(reds)//2]
print("bg", bg)

# foreground: white glyph with alpha from brightness, ignoring the rounded-square border
from PIL import ImageDraw as _ID
inside = Image.new("L", (S, S), 0)
_ID.Draw(inside).rounded_rectangle([int(S*0.06), int(S*0.06), S-1-int(S*0.06), S-1-int(S*0.06)], radius=int(S*0.2), fill=255)
ip = inside.load()
fg = Image.new("RGBA", (S, S), (0, 0, 0, 0))
fp = fg.load()
for y in range(S):
    for x in range(S):
        if ip[x, y] == 0:
            continue
        r, g, b = px[x, y]
        m = min(r, g, b)
        a = int(max(0, min(255, (m - 60) * 255 // 195)))
        if a > 0:
            fp[x, y] = (255, 255, 255, a)

# crop glyph to its bounds, then place at 62% of the 108dp canvas (adaptive safe zone)
bbox = fg.getbbox()
glyph = fg.crop(bbox)
gw, gh = glyph.size
side = max(gw, gh)
pad = Image.new("RGBA", (side, side), (0, 0, 0, 0))
pad.paste(glyph, ((side - gw)//2, (side - gh)//2))

def fg_canvas(px_size):
    cv = Image.new("RGBA", (px_size, px_size), (0, 0, 0, 0))
    target = int(px_size * 0.62)
    g = pad.resize((target, target), Image.LANCZOS)
    off = (px_size - target)//2
    cv.paste(g, (off, off), g)
    return cv

for k, p in {"mdpi":108,"hdpi":162,"xhdpi":216,"xxhdpi":324,"xxxhdpi":432}.items():
    os.makedirs("res/mipmap-" + k, exist_ok=True)
    fg_canvas(p).save("res/mipmap-%s/ic_launcher_foreground.png" % k)

# legacy square icons: the user's image as-is
mask = Image.new("L", (S, S), 0)
ImageDraw.Draw(mask).rounded_rectangle([0, 0, S-1, S-1], radius=int(S*0.22), fill=255)
legacy = src.convert("RGBA"); legacy.putalpha(mask)
for k, p in {"mdpi":48,"hdpi":72,"xhdpi":96,"xxhdpi":144,"xxxhdpi":192}.items():
    legacy.resize((p, p), Image.LANCZOS).save("res/mipmap-%s/ic_launcher.png" % k)
legacy.resize((512, 512), Image.LANCZOS).save("shots/icon_512.png")

# preview of the adaptive composition (circle + squircle masks)
prev = Image.new("RGBA", (432*3, 432), (255, 255, 255, 255))
for i, mask_kind in enumerate(["circle", "squircle", "plain"]):
    tile = Image.new("RGBA", (432, 432), bg + (255,))
    tile.paste(fg_canvas(432), (0, 0), fg_canvas(432))
    if mask_kind != "plain":
        m = Image.new("L", (432, 432), 0)
        d = ImageDraw.Draw(m)
        if mask_kind == "circle":
            d.ellipse([0, 0, 431, 431], fill=255)
        else:
            d.rounded_rectangle([0, 0, 431, 431], radius=100, fill=255)
        tile.putalpha(m)
    prev.paste(tile, (i*432, 0), tile)
prev.save("shots/icon_adaptive_preview.png")
print("icons done")
