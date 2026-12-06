"""Renders the M Cheats screens to PNG (no device in this sandbox)."""
import json, os
from PIL import Image, ImageDraw, ImageFont

APP = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
D = 3.0
W, H = int(360 * D), int(720 * D)

ROBOTO = '/tmp/roboto/roboto-var.ttf'
ARABIC = '/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf'
ARABIC_B = '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf'
MONO = '/usr/share/fonts/truetype/dejavu/DejaVuSansMono.ttf'

BLACK = (0, 0, 0)
WHITE = (255, 255, 255)
MUTED = (154, 154, 154)
RED = (148, 0, 0)
ROW_BG = (20, 0, 0)
ROW_LINE = (74, 0, 0)
RED_SOFT = (26, 0, 0)
BOX_FILL = (13, 0, 0)

_f = {}
def font(path, size, bold=False):
    k = (path, int(size), bold)
    if k not in _f:
        f = ImageFont.truetype(path, int(size))
        if bold and 'roboto' in path:
            try: f.set_variation_by_name('Bold')
            except Exception: pass
        _f[k] = f
    return _f[k]

def dp(v): return v * D

def wrap(s, f, maxw, rtl=False):
    words = s.split(' ')
    lines, cur = [], ''
    for w in words:
        t = (cur + ' ' + w).strip()
        if f.getlength(t) <= maxw or not cur:
            cur = t
        else:
            lines.append(cur); cur = w
    if cur: lines.append(cur)
    # hard-break overlong tokens
    out = []
    for ln in lines:
        while f.getlength(ln) > maxw and len(ln) > 1:
            cut = len(ln)
            while cut > 1 and f.getlength(ln[:cut]) > maxw:
                cut -= 1
            out.append(ln[:cut]); ln = ln[cut:]
        out.append(ln)
    return out

def draw_text(d, x, y, s, f, color, rtl=False, anchor_left=True):
    if rtl:
        d.text((x, y), s, font=f, fill=color, anchor='ra', direction='rtl', language='ar')
    else:
        d.text((x, y), s, font=f, fill=color, anchor='la')

def round_box(d, box, radius, fill=None, outline=None, width=1):
    d.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=width)


def frame(home=True):
    """Returns image, draw, and y cursor after the fixed top part."""
    img = Image.new('RGB', (W, H), BLACK)
    d = ImageDraw.Draw(img)
    x0, x1 = dp(18), W - dp(18)
    y = dp(20)
    if home:
        logo = Image.open(os.path.join(APP, 'res/drawable/logo_white.png')).convert('RGBA')
        lw, lh = dp(150), dp(94)
        logo = logo.resize((int(lw), int(lh)), Image.LANCZOS)
        # fit width, keep ratio
        r = min(lw / logo.width, lh / logo.height)
        logo = logo.resize((int(logo.width * r), int(logo.height * r)), Image.LANCZOS)
        img.paste(logo, (int((W - logo.width) / 2), int(y + (lh - logo.height) / 2)), logo)
        y += lh + dp(10)
        f = font(ROBOTO, dp(26), True)
        d.text((W / 2, y), 'M Cheats', font=f, fill=WHITE, anchor='ma')
        y += dp(26 * 1.35) + dp(2)
        f = font(ROBOTO, dp(12))
        d.text((W / 2, y), 'Offline cheat sheets for classic PC games', font=f, fill=MUTED, anchor='ma')
        y += dp(12 * 1.4) + dp(18)
        # select box
        round_box(d, [x0, y, x1, y + dp(56)], dp(10), fill=BOX_FILL, outline=RED, width=int(dp(1.5)))
        f = font(ROBOTO, dp(16), True)
        d.text((x0 + dp(16), y + dp(56) / 2), 'Select Game', font=f, fill=WHITE, anchor='lm')
        cx, cy = x1 - dp(22), y + dp(28)
        d.polygon([(cx - dp(6), cy - dp(3)), (cx + dp(6), cy - dp(3)), (cx, cy + dp(4))], fill=RED)
        y += dp(56) + dp(14)
    else:
        # small header: back box + title
        round_box(d, [x0, y, x0 + dp(40), y + dp(40)], dp(10), fill=BOX_FILL, outline=RED, width=int(dp(1.5)))
        ax, ay = x0 + dp(20), y + dp(20)
        d.line([ax + dp(6), ay, ax - dp(5), ay], fill=WHITE, width=int(dp(2)))
        d.polygon([(ax - dp(5), ay - dp(4)), (ax - dp(5), ay + dp(4)), (ax - dp(10), ay)], fill=WHITE)
        y += dp(40) + dp(14)
    return img, d, y, x0, x1


def footer(img, d, x0, x1, update_label='Update'):
    yb = H - dp(12)
    f = font(ROBOTO, dp(11))
    # version
    yb -= dp(11 * 1.4)
    d.text((W / 2, yb), 'v1.0.0', font=font(ROBOTO, dp(11), True), fill=RED, anchor='ma')
    yb -= dp(2) + dp(11 * 1.4)
    d.text((W / 2, yb), '\u00a9 2027 All rights reserved', font=f, fill=MUTED, anchor='ma')
    yb -= dp(11 * 1.4) + dp(10)
    d.text((W / 2, yb), 'Designed by Mohamed Ibrahim', font=f, fill=MUTED, anchor='ma')
    yb -= dp(46) + dp(8)
    round_box(d, [x0, yb, x1, yb + dp(46)], dp(10), fill=BOX_FILL, outline=RED, width=int(dp(1.5)))
    d.text((W / 2, yb + dp(23)), update_label, font=font(ROBOTO, dp(14), True), fill=WHITE, anchor='mm')
    return yb


def screen_home(games, total):
    img, d, y, x0, x1 = frame(True)
    d.text((W / 2, y + dp(6)), '%d games  \u00b7  %d cheat codes' % (games, total),
           font=font(ROBOTO, dp(14), True), fill=WHITE, anchor='ma')
    y2 = y + dp(6) + dp(14 * 1.4) + dp(10)
    f = font(ROBOTO, dp(13))
    for ln in wrap('Tap Select Game to open a game\u2019s cheat sheet. Everything works offline.', f, x1 - x0 - dp(20)):
        d.text((W / 2, y2), ln, font=f, fill=MUTED, anchor='ma')
        y2 += dp(13 * 1.45)
    footer(img, d, x0, x1)
    return img


def screen_picker(names):
    img = screen_home(len(names), 480)
    ov = Image.new('RGBA', (W, H), (0, 0, 0, 170))
    img = Image.alpha_composite(img.convert('RGBA'), ov).convert('RGB')
    d = ImageDraw.Draw(img)
    dw = W - dp(40)
    x0 = (W - dw) / 2
    rowh = dp(48)
    hh = dp(56) + rowh * len(names) + dp(52)
    y0 = (H - hh) / 2
    round_box(d, [x0, y0, x0 + dw, y0 + hh], dp(14), fill=(32, 32, 32))
    d.text((x0 + dp(20), y0 + dp(26)), 'Select Game', font=font(ROBOTO, dp(17), True), fill=WHITE, anchor='lm')
    y = y0 + dp(56)
    for i, n in enumerate(names):
        if i == 0:
            d.rectangle([x0, y, x0 + dw, y + rowh], fill=(60, 60, 60))
        d.text((x0 + dp(20), y + rowh / 2), n, font=font(ROBOTO, dp(14)), fill=WHITE, anchor='lm')
        y += rowh
    y += dp(10)
    d.text((x0 + dw - dp(24), y + dp(20)), 'CANCEL', font=font(ROBOTO, dp(13), True), fill=(180, 180, 180), anchor='rm')
    return img


def screen_game(game, rows=14):
    img, d, y, x0, x1 = frame(False)
    # title (wraps to two lines, centred on the back button)
    ft = font(ROBOTO, dp(18), True)
    tl = wrap(game['name'], ft, x1 - x0 - dp(52))
    tl = tl[:2]
    ty = y - dp(14) - (len(tl) - 1) * dp(18 * 1.3) / 2
    for ln in tl:
        d.text((x0 + dp(52), ty), ln, font=ft, fill=WHITE, anchor='lm')
        ty += dp(18 * 1.3)
    # note card
    f_lab = font(ARABIC_B, dp(11), True)
    f_body = font(ARABIC, dp(13.5))
    body_lines = wrap(game['console'], f_body, x1 - x0 - dp(24), rtl=True)
    ch = dp(10) + dp(11 * 1.5) + dp(4) + len(body_lines) * dp(13.5 * 1.5) + dp(10)
    round_box(d, [x0, y, x1, y + ch], dp(8), fill=RED_SOFT, outline=RED, width=int(dp(1)))
    d.text((x1 - dp(12), y + dp(10)), '\u0637\u0631\u064a\u0642\u0629 \u0627\u0644\u0643\u062a\u0627\u0628\u0629', font=f_lab, fill=RED, anchor='ra', direction='rtl', language='ar')
    ty = y + dp(10) + dp(11 * 1.5) + dp(4)
    for ln in body_lines:
        d.text((x1 - dp(12), ty), ln, font=f_body, fill=WHITE, anchor='ra', direction='rtl', language='ar')
        ty += dp(13.5 * 1.5)
    y += ch + dp(10)
    # header row
    round_box(d, [x0, y, x1, y + dp(34)], dp(8), fill=RED)
    d.text((x0 + dp(10), y + dp(17)), 'CODE', font=font(ROBOTO, dp(11.5), True), fill=WHITE, anchor='lm')
    d.text((x1 - dp(10), y + dp(17)), 'FUNCTION', font=font(ROBOTO, dp(11.5), True), fill=WHITE, anchor='rm')
    y += dp(34)
    cw = (x1 - x0) * 0.44
    fw = (x1 - x0) * 0.56
    f_code = font(MONO, dp(12.5))
    f_fn = font(ARABIC, dp(13))
    limit = H - dp(12) - dp(11 * 1.4) * 3 - dp(12) - dp(46) - dp(8) - dp(8)
    for i, (code, fn) in enumerate(game['codes'][:rows]):
        cl = wrap(code, f_code, cw - dp(20))
        fl = wrap(fn, f_fn, fw - dp(20), rtl=True)
        rh = max(len(cl) * dp(12.5 * 1.15), len(fl) * dp(13 * 1.2)) + dp(20)
        if y > limit:
            break
        d.rectangle([x0, y, x1, y + rh], fill=ROW_BG if i % 2 == 0 else BLACK)
        ty = y + dp(10)
        for ln in cl:
            d.text((x0 + dp(10), ty), ln, font=f_code, fill=WHITE, anchor='la')
            ty += dp(12.5 * 1.15)
        ty = y + dp(10)
        for ln in fl:
            d.text((x1 - dp(10), ty), ln, font=f_fn, fill=WHITE, anchor='ra', direction='rtl', language='ar')
            ty += dp(13 * 1.2)
        d.line([x0, y + rh, x1, y + rh], fill=ROW_LINE, width=1)
        y += rh
    d.rectangle([0, limit, W, H], fill=BLACK)
    footer(img, d, x0, x1)
    return img
