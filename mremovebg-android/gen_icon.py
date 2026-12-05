from PIL import Image, ImageDraw
import os

RED = (148, 0, 0, 255)
WHITE = (255, 255, 255, 255)
CHECK_A = (226, 226, 226, 255)
CHECK_B = (255, 255, 255, 255)


def checker(size, cell):
    img = Image.new('RGBA', (size, size), CHECK_B)
    d = ImageDraw.Draw(img)
    for y in range(0, size, cell):
        for x in range(0, size, cell):
            if ((x // cell) + (y // cell)) % 2 == 0:
                d.rectangle([x, y, x + cell - 1, y + cell - 1], fill=CHECK_A)
    return img


def art(S, pad=0.0, bg=True, ss=4):
    S4 = S * ss
    img = Image.new('RGBA', (S4, S4), (255, 255, 255, 255) if bg else (0, 0, 0, 0))
    inner = S4 * (1 - 2 * pad)
    o = S4 * pad

    def px(fx, fy):
        return (o + inner * fx, o + inner * fy)

    # photo body
    x0, y0 = px(0.10, 0.10)
    x1, y1 = px(0.90, 0.90)
    rad = inner * 0.13
    body = Image.new('RGBA', (S4, S4), (0, 0, 0, 0))
    bd = ImageDraw.Draw(body)
    bd.rounded_rectangle([x0, y0, x1, y1], radius=rad, fill=RED)

    # sun and hills, clipped to the photo body
    content = Image.new('RGBA', (S4, S4), (0, 0, 0, 0))
    cd = ImageDraw.Draw(content)
    cx, cy, rr = px(0.33, 0.33)[0], px(0.33, 0.33)[1], inner * 0.085
    cd.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=WHITE)
    cd.polygon([px(0.13, 0.86), px(0.40, 0.52), px(0.62, 0.86)], fill=WHITE)
    cd.polygon([px(0.50, 0.86), px(0.70, 0.62), px(0.88, 0.86)], fill=WHITE)
    mask_body = Image.new('L', (S4, S4), 0)
    ImageDraw.Draw(mask_body).rounded_rectangle([x0, y0, x1, y1], radius=rad, fill=255)
    img.paste(body, (0, 0), body)
    clipped = Image.new('RGBA', (S4, S4), (0, 0, 0, 0))
    clipped.paste(content, (0, 0), Image.composite(content.split()[3], Image.new('L', (S4, S4), 0), mask_body))

    # cut-away corner
    cut = Image.new('L', (S4, S4), 0)
    ImageDraw.Draw(cut).polygon([px(0.56, 0.10), px(0.90, 0.10), px(0.90, 0.44)], fill=255)
    from PIL import ImageChops
    cut = ImageChops.multiply(cut, mask_body)
    tile = checker(S4, max(2, int(inner * 0.08)))
    img.paste(clipped, (0, 0), clipped)
    img.paste(tile, (0, 0), cut)

    return img.resize((S, S), Image.LANCZOS)


def save(img, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path, 'PNG')


save(checker(24, 12), 'res/drawable-nodpi/checker_tile.png')
save(art(192), 'res/drawable-nodpi/logo.png')
dens = {'mdpi': 48, 'hdpi': 72, 'xhdpi': 96, 'xxhdpi': 144, 'xxxhdpi': 192}
for k, s in dens.items():
    save(art(s), 'res/mipmap-%s/ic_launcher.png' % k)
    save(art(s), 'res/mipmap-%s/ic_launcher_round.png' % k)
    save(art(int(s * 2.25), pad=0.17, bg=False), 'res/mipmap-%s/ic_launcher_foreground.png' % k)
print('icons ok')
