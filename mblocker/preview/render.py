"""Renders M Blocker's states to PNG/MP4 (no device in this sandbox)."""
import json, math, os
from PIL import Image, ImageDraw, ImageFont

APP = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
D = 2.0
W, H = int(360 * D), int(640 * D)
ROBOTO = '/tmp/roboto/roboto-var.ttf'
RED = (148, 0, 0)
WHITE = (255, 255, 255)
MUTED = (154, 154, 154)
BOX = (13, 0, 0)
ROW_LINE = (74, 0, 0)

_f = {}
def font(size, bold=False):
    k = (int(size), bold)
    if k not in _f:
        f = ImageFont.truetype(ROBOTO, int(size))
        if bold:
            try: f.set_variation_by_name('Bold')
            except Exception:
                try: f.set_variation_by_name('Black')
                except Exception: pass
        _f[k] = f
    return _f[k]

def dp(v): return v * D

def base_canvas(t=0.0):
    img = Image.new('RGB', (W, H), (0, 0, 0))
    d = ImageDraw.Draw(img, 'RGBA')
    for i in range(16):
        sx = (i * 37 % 100) / 100.0
        sy = (i * 61 % 100) / 100.0
        speed = 0.4 + (i % 5) * 0.28
        y = (sy + t * speed) % 1.0
        x = sx + math.sin((t * 6.283 + i) * 0.8) * 0.02
        r = dp(1.6 + (i % 3) * 0.7)
        d.ellipse([x * W - r, y * H - r, x * W + r, y * H + r], fill=(148, 0, 0, 30))
    return img, d

def shield(d, cx, cy, s, fill, check=None, check_color=WHITE, w=3.0):
    pts = []
    pts.append((cx, cy - s * 0.78))
    pts.append((cx + s * 0.62, cy - s * 0.46))
    pts.append((cx + s * 0.62, cy + s * 0.10))
    for k in range(1, 9):
        u = k / 8.0
        px = cx + s * 0.62 * (1 - u)
        py = cy + s * 0.10 + (s * 0.82) * math.sin(u * math.pi / 2)
        pts.append((px, py))
    for k in range(1, 9):
        u = k / 8.0
        px = cx - s * 0.62 * u
        py = cy + s * 0.92 - (s * 0.82) * (1 - math.cos(u * math.pi / 2))
        pts.append((px, py))
    pts.append((cx - s * 0.62, cy - s * 0.46))
    d.polygon(pts, fill=fill)
    if check:
        d.line([(cx - s * 0.30, cy + s * 0.02), (cx - s * 0.06, cy + s * 0.28)], fill=check_color, width=int(dp(w)))
        d.line([(cx - s * 0.06, cy + s * 0.28), (cx + s * 0.36, cy - s * 0.30)], fill=check_color, width=int(dp(w)))

def draw_pulse(d, cx, cy, radius, on, phase, flash):
    if on:
        for i in range(3):
            p = (phase + i / 3.0) % 1.0
            r = radius * (1 + p * 0.85)
            a = int(78 * (1 - p))
            d.ellipse([cx - r, cy - r, cx + r, cy + r], outline=(148, 0, 0, max(0, a)), width=int(dp(1.6)))
    d.ellipse([cx - radius, cy - radius, cx + radius, cy + radius],
              fill=(24, 0, 0) if on else (13, 13, 13))
    if flash > 0:
        d.ellipse([cx - radius, cy - radius, cx + radius, cy + radius], fill=(148, 0, 0, int(90 * flash)))
    d.ellipse([cx - radius, cy - radius, cx + radius, cy + radius],
              outline=RED if on else (84, 84, 84), width=int(dp(2.4)))
    shield(d, cx, cy, radius * 0.72, RED if on else (46, 46, 46), check=on, w=3.2)

def draw_state(on=False, count=0, phase=0.0, flash=0.0, fill=None, label=None,
               dialog=None, intro=1.0, ripple=None, t=0.0, status_text=None, list_text=None):
    img, d = base_canvas(t)
    if fill is None:
        fill = 1.0 if on else 0.0
    if label is None:
        label = 'TURN OFF' if on else 'TURN ON'
    if status_text is None:
        status_text = 'On \u00b7 protecting' if on else 'Off'
    if list_text is None:
        list_text = '57,392 domains in the list \u00b7 2026-12-06'

    x0, x1 = dp(18), W - dp(18)
    y = dp(18)
    def faded(alpha):
        return int(255 * max(0.0, min(1.0, alpha)) * intro)

    logo = Image.open(os.path.join(APP, 'res/drawable/logo_white.png')).convert('RGBA')
    lw = dp(64)
    logo = logo.resize((int(lw), int(lw)), Image.LANCZOS)
    if intro < 1.0:
        a = logo.split()[3].point(lambda v: int(v * intro))
        logo.putalpha(a)
    img.paste(logo, (int((W - logo.width) / 2), int(y)), logo)
    y += lw + dp(2)

    d.text((W / 2, y), 'M Blocker', font=font(dp(26), True), fill=(255, 255, 255, faded(1)), anchor='ma')
    y += dp(34)
    d.text((W / 2, y), 'Blocks ad and tracker domains on this device. No root.',
           font=font(dp(12)), fill=(154, 154, 154, faded(1)), anchor='ma')
    y += dp(20)

    cx = W / 2
    cy = y + dp(92)
    draw_pulse(d, cx, cy, dp(60), on, phase, flash)
    y = cy + dp(76)

    d.text((W / 2, y), status_text, font=font(dp(17), True), fill=(255, 255, 255, faded(1)), anchor='ma')
    y += dp(24)
    d.text((W / 2, y), '{:,}'.format(int(count)), font=font(dp(42), True), fill=(255, 255, 255, faded(1)), anchor='ma')
    y += dp(50)
    d.text((W / 2, y), 'requests blocked', font=font(dp(12)), fill=(154, 154, 154, faded(1)), anchor='ma')
    y += dp(18)
    d.text((W / 2, y), list_text, font=font(dp(11.5)), fill=(154, 154, 154, faded(0.9)), anchor='ma')
    y += dp(22)

    ph = dp(58)
    r = ph / 2
    cr = int(18 + (148 - 18) * fill)
    d.rounded_rectangle([x0, y, x1, y + ph], radius=r, fill=(cr, 0, 0))
    d.rounded_rectangle([x0, y, x1, y + ph], radius=r, outline=RED, width=int(dp(1.6)))
    if ripple is not None:
        rr, rx, ry = ripple
        maxr = math.hypot(W, ph) * 0.6
        layer = Image.new('RGBA', (W, H), (0, 0, 0, 0))
        ld = ImageDraw.Draw(layer)
        ld.ellipse([rx - maxr * rr, ry - maxr * rr, rx + maxr * rr, ry + maxr * rr],
                   fill=(255, 255, 255, int(70 * (1 - rr))))
        mask = Image.new('L', (W, H), 0)
        ImageDraw.Draw(mask).rounded_rectangle([x0, y, x1, y + ph], radius=r, fill=255)
        img.paste(Image.alpha_composite(img.convert('RGBA'), layer).convert('RGB'), (0, 0), mask)
        d = ImageDraw.Draw(img, 'RGBA')
    d.text((W / 2, y + ph / 2), label, font=font(dp(15), True), fill=(255, 255, 255, faded(1)), anchor='mm')
    y += ph + dp(12)

    d.rounded_rectangle([x0, y, x1, y + dp(48)], radius=dp(10), fill=(13, 0, 0), outline=RED, width=int(dp(1.5)))
    d.text((W / 2, y + dp(24)), 'Update', font=font(dp(14), True), fill=(255, 255, 255, faded(1)), anchor='mm')
    y += dp(48) + dp(20)

    for i, line in enumerate(['Designed by Mohamed Ibrahim', '\u00a9 2027 All rights reserved', 'Version 1.0.1']):
        d.text((W / 2, y), line, font=font(dp(11)), fill=(255, 255, 255, faded(1)), anchor='ma')
        y += dp(15)

    if dialog:
        ov = Image.new('RGBA', (W, H), (0, 0, 0, 150))
        img = Image.alpha_composite(img.convert('RGBA'), ov).convert('RGB')
        d = ImageDraw.Draw(img, 'RGBA')
        bw = W - dp(44)
        bh = dp(168)
        bx, by = (W - bw) / 2, (H - bh) / 2
        d.rounded_rectangle([bx, by, bx + bw, by + bh], radius=dp(12), fill=(32, 32, 32))
        d.text((bx + dp(20), by + dp(24)), 'Update Now', font=font(dp(17), True), fill=WHITE, anchor='lm')
        d.text((bx + dp(20), by + dp(52)), 'A newer domain list is available', font=font(dp(13)), fill=MUTED, anchor='lm')
        d.text((bx + dp(20), by + dp(72)), '(2026-12-06).', font=font(dp(13)), fill=MUTED, anchor='lm')
        d.text((bx + bw - dp(20), by + bh - dp(22)), 'CANCEL', font=font(dp(13), True), fill=(180, 180, 180), anchor='rm')
        d.text((bx + bw - dp(120), by + bh - dp(22)), 'UPDATE NOW', font=font(dp(13), True), fill=RED, anchor='rm')
    return img

if __name__ == '__main__':
    out = os.path.dirname(os.path.abspath(__file__))
    draw_state(on=False, count=0).save(os.path.join(out, 'shot_off.png'))
    draw_state(on=True, count=0, phase=0.35).save(os.path.join(out, 'shot_on.png'))
    draw_state(on=True, count=137, phase=0.6, flash=0.55).save(os.path.join(out, 'shot_block.png'))
    draw_state(on=True, count=137, phase=0.2, dialog=True).save(os.path.join(out, 'shot_update.png'))
    print('shots written')
