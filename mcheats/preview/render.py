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


def frame(home=True, chevron_up=False):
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
        if chevron_up:
            d.polygon([(cx - dp(6), cy + dp(3)), (cx + dp(6), cy + dp(3)), (cx, cy - dp(4))], fill=RED)
        else:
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
    d.text((W / 2, yb), 'Version 1.0.6', font=font(ROBOTO, dp(11)), fill=WHITE, anchor='ma')
    yb -= dp(2) + dp(11 * 1.4)
    d.text((W / 2, yb), '\u00a9 2027 All rights reserved', font=f, fill=WHITE, anchor='ma')
    yb -= dp(11 * 1.4) + dp(10)
    d.text((W / 2, yb), 'Designed by Mohamed Ibrahim', font=f, fill=WHITE, anchor='ma')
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


def screen_list_open(names, counts, total):
    """Home screen with the game list expanded inline under the Select Game box."""
    img, d, y, x0, x1 = frame(True, chevron_up=True)
    footer_y = H - dp(12) - dp(11 * 1.4) * 3 - dp(12) - dp(46) - dp(8)
    f_name = font(ROBOTO, dp(15))
    f_cnt = font(ROBOTO, dp(12))
    rowh = dp(46)
    for i, n in enumerate(names):
        if y + rowh > footer_y - dp(10):
            break
        d.text((x0 + dp(12), y + rowh / 2), n, font=f_name, fill=WHITE, anchor='lm')
        d.text((x1 - dp(12), y + rowh / 2), '%d codes' % counts[i], font=f_cnt, fill=MUTED, anchor='rm')
        d.line([x0, y + rowh, x1, y + rowh], fill=ROW_LINE, width=1)
        y += rowh
    y += dp(6)
    if y + dp(20) < footer_y:
        d.text((W / 2, y), '%d games  \u00b7  %d cheat codes' % (len(names), total),
               font=font(ROBOTO, dp(14), True), fill=WHITE, anchor='ma')
    footer(img, d, x0, x1)
    return img


def screen_game(game, rows=40):
    img, d, y, x0, x1 = frame(False)
    ft = font(ROBOTO, dp(18), True)
    tl = wrap(game['name'], ft, x1 - x0 - dp(52))[:2]
    ty = y - dp(14) - (len(tl) - 1) * dp(18 * 1.3) / 2
    for ln in tl:
        d.text((x0 + dp(52), ty), ln, font=ft, fill=WHITE, anchor='lm')
        ty += dp(18 * 1.3)

    if game.get('console'):
        f_lab = font(ROBOTO, dp(11), True)
        f_body = font(ROBOTO, dp(13.5))
        body_lines = wrap(game['console'], f_body, x1 - x0 - dp(24))
        ch = dp(10) + dp(11 * 1.5) + dp(4) + len(body_lines) * dp(13.5 * 1.5) + dp(10)
        round_box(d, [x0, y, x1, y + ch], dp(8), fill=RED_SOFT, outline=RED, width=int(dp(1)))
        d.text((x0 + dp(12), y + dp(10)), 'HOW TO TYPE IT', font=f_lab, fill=RED, anchor='la')
        ty2 = y + dp(10) + dp(11 * 1.5) + dp(4)
        for ln in body_lines:
            d.text((x0 + dp(12), ty2), ln, font=f_body, fill=WHITE, anchor='la')
            ty2 += dp(13.5 * 1.5)
        y += ch + dp(10)

    inner = (x1 - x0) - dp(20)
    cw = inner * 0.44
    fw = inner * 0.56
    cx = x0 + dp(10)
    fx = cx + cw
    round_box(d, [x0, y, x1, y + dp(34)], dp(8), fill=RED)
    d.text((cx, y + dp(17)), 'CODE', font=font(ROBOTO, dp(11.5), True), fill=WHITE, anchor='lm')
    d.text((fx, y + dp(17)), 'FUNCTION', font=font(ROBOTO, dp(11.5), True), fill=WHITE, anchor='lm')
    y += dp(34)
    f_code = font(ROBOTO, dp(12.5))
    f_fn = font(ROBOTO, dp(13))
    limit = H - dp(12) - dp(11 * 1.4) * 3 - dp(12) - dp(46) - dp(8) - dp(8)
    for i, (code, fn) in enumerate(game['codes'][:rows]):
        cl = wrap(code, f_code, cw - dp(6))
        fl = wrap(fn, f_fn, fw - dp(10))
        rh = max(len(cl) * dp(12.5 * 1.15), len(fl) * dp(13 * 1.2)) + dp(20)
        if y > limit:
            break
        d.rectangle([x0, y, x1, y + rh], fill=ROW_BG if i % 2 == 0 else BLACK)
        tyy = y + dp(10)
        for ln in cl:
            d.text((cx, tyy), ln, font=f_code, fill=WHITE, anchor='la')
            tyy += dp(12.5 * 1.15)
        tyy = y + dp(10)
        for ln in fl:
            d.text((fx, tyy), ln, font=f_fn, fill=WHITE, anchor='la')
            tyy += dp(13 * 1.2)
        d.line([x0, y + rh, x1, y + rh], fill=ROW_LINE, width=1)
        y += rh
    d.rectangle([0, limit, W, H], fill=BLACK)
    footer(img, d, x0, x1)
    return img


def screen_game_bottom(game):
    """Same game, scrolled all the way down: proves the last row clears the Update button."""
    img, d, y, x0, x1 = frame(False)
    ft = font(ROBOTO, dp(18), True)
    tl = wrap(game['name'], ft, x1 - x0 - dp(52))[:2]
    ty = y - dp(14) - (len(tl) - 1) * dp(18 * 1.3) / 2
    for ln in tl:
        d.text((x0 + dp(52), ty), ln, font=ft, fill=WHITE, anchor='lm')
        ty += dp(18 * 1.3)
    inner = (x1 - x0) - dp(20)
    cw = inner * 0.44
    fw = inner * 0.56
    cx = x0 + dp(10)
    fx = cx + cw
    f_code = font(ROBOTO, dp(12.5))
    f_fn = font(ROBOTO, dp(13))
    limit = H - dp(12) - dp(11 * 1.4) * 3 - dp(12) - dp(46) - dp(8) - dp(8)
    rows = []
    for code, fn in game['codes']:
        cl = wrap(code, f_code, cw - dp(6))
        fl = wrap(fn, f_fn, fw - dp(10))
        rh = max(len(cl) * dp(12.5 * 1.15), len(fl) * dp(13 * 1.2)) + dp(20)
        rows.append((cl, fl, rh))
    avail = limit - y - dp(20)
    take = []
    total = 0
    for r in reversed(rows):
        if total + r[2] > avail:
            break
        take.insert(0, r)
        total += r[2]
    yy = limit - dp(20) - total
    for i, (cl, fl, rh) in enumerate(take):
        d.rectangle([x0, yy, x1, yy + rh], fill=ROW_BG if (len(rows) - len(take) + i) % 2 == 0 else BLACK)
        tyy = yy + dp(10)
        for ln in cl:
            d.text((cx, tyy), ln, font=f_code, fill=WHITE, anchor='la')
            tyy += dp(12.5 * 1.15)
        tyy = yy + dp(10)
        for ln in fl:
            d.text((fx, tyy), ln, font=f_fn, fill=WHITE, anchor='la')
            tyy += dp(13 * 1.2)
        d.line([x0, yy + rh, x1, yy + rh], fill=ROW_LINE, width=1)
        yy += rh
    d.rectangle([0, limit, W, H], fill=BLACK)
    footer(img, d, x0, x1)
    return img
