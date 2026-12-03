import os
from PIL import Image, ImageFilter, ImageDraw

SRC = '/downloads/image-84fa488f.jpg'
im = Image.open(SRC).convert('RGB')
# green square bounds (detected): x 435..972, y 116..651
sq = im.crop((435, 116, 973, 652)).resize((512, 512), Image.LANCZOS)

g = sq.convert('L')
mask = g.point(lambda v: 255 if v > 40 else 0, mode='L').filter(ImageFilter.GaussianBlur(1.2))
sq = sq.convert('RGBA'); sq.putalpha(mask)

px = sq.load()
def avg(pts):
    r = sum(px[x, y][0] for x, y in pts)//len(pts)
    gg = sum(px[x, y][1] for x, y in pts)//len(pts)
    b = sum(px[x, y][2] for x, y in pts)//len(pts)
    return (r, gg, b)
BG = avg([(256, 14), (256, 497), (14, 256), (497, 256)])
print('adaptive bg', '#%02X%02X%02X' % BG)

for k, p in {"mdpi":48,"hdpi":72,"xhdpi":96,"xxhdpi":144,"xxxhdpi":192}.items():
    os.makedirs("res/mipmap-"+k, exist_ok=True)
    sq.resize((p, p), Image.LANCZOS).save("res/mipmap-%s/ic_launcher.png" % k)

FG = 432; INNER = 292
fg = Image.new("RGBA", (FG, FG), (0, 0, 0, 0))
small = sq.resize((INNER, INNER), Image.LANCZOS)
fg.paste(small, ((FG-INNER)//2, (FG-INNER)//2), small)
for k, p in {"mdpi":108,"hdpi":162,"xhdpi":216,"xxhdpi":324,"xxxhdpi":432}.items():
    fg.resize((p, p), Image.LANCZOS).save("res/mipmap-%s/ic_launcher_foreground.png" % k)

sq.resize((512, 512), Image.LANCZOS).save("shots/icon_512.png")
W, H = 1080, 640
wall = Image.new("RGB", (W, H), (24, 26, 30))
m = Image.new("L", (512, 512), 0)
ImageDraw.Draw(m).ellipse([0, 0, 511, 511], fill=255)
circ = Image.new("RGBA", (512, 512), BG + (255,))
f = fg.resize((512, 512), Image.LANCZOS)
circ.paste(f, (0, 0), f)
circ.putalpha(m)
sq2 = sq.resize((400, 400), Image.LANCZOS)
ci = circ.resize((400, 400), Image.LANCZOS)
wall.paste(sq2, (90, 120), sq2)
wall.paste(ci, (590, 120), ci)
wall.save("shots/icon_preview.png")
print('done')
