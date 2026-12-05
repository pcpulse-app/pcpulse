"""Renders the shipped layout XML to PNG (no device in this sandbox)."""
import os
import xml.etree.ElementTree as ET
from PIL import Image, ImageDraw, ImageFont

A = '{http://schemas.android.com/apk/res/android}'
APP = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FONT_PATH = '/tmp/roboto/roboto-var.ttf'
D = 3.0

COLORS = {e.get('name'): e.text for e in ET.parse(os.path.join(APP, 'res/values/colors.xml')).getroot()}
STRINGS = {e.get('name'): e.text for e in ET.parse(os.path.join(APP, 'res/values/strings.xml')).getroot()}
_fonts = {}


def px(v):
    if v is None:
        return None
    v = v.strip()
    for u in ('dp', 'dip', 'sp', 'px'):
        if v.endswith(u):
            return float(v[:-2]) * D
    return float(v)


def col(v, default=None):
    if v is None:
        return default
    if v.startswith('@color/'):
        return COLORS.get(v[7:], default)
    if v.startswith('#'):
        return v
    return default


def font(size_px, weight='Regular'):
    key = (int(size_px), weight)
    if key not in _fonts:
        f = ImageFont.truetype(FONT_PATH, int(size_px))
        try:
            f.set_variation_by_name(weight)
        except Exception:
            pass
        _fonts[key] = f
    return _fonts[key]


def shape_of(name):
    path = os.path.join(APP, 'res/drawable', name + '.xml')
    root = ET.parse(path).getroot()
    if root.tag == 'shape':
        node = root
    else:
        items = root.findall('item')
        node = items[-1].find('shape') if items else None
    fill = stroke = None
    sw = rad = 0
    if node is None:
        return None, None, 0, 0
    s = node.find('solid')
    if s is not None:
        fill = col(s.get(A + 'color'))
    st = node.find('stroke')
    if st is not None:
        stroke = col(st.get(A + 'color'))
        sw = px(st.get(A + 'width', '0dp'))
    c = node.find('corners')
    if c is not None:
        rad = px(c.get(A + 'radius', '0dp'))
    return fill, stroke, sw, rad


def pad(el):
    def g(n, alt=None):
        v = el.get(A + n) or (el.get(A + alt) if alt else None)
        return px(v) if v else 0
    l, r, t, b = g('paddingLeft', 'paddingStart'), g('paddingRight', 'paddingEnd'), g('paddingTop'), g('paddingBottom')
    p = el.get(A + 'padding')
    if p:
        l = r = t = b = px(p)
    return l, t, r, b


def marg(el):
    def g(n):
        v = el.get(A + n)
        return px(v) if v else 0
    ml = g('layout_marginLeft') or g('layout_marginStart')
    mr = g('layout_marginRight') or g('layout_marginEnd')
    mt, mb = g('layout_marginTop'), g('layout_marginBottom')
    m = el.get(A + 'layout_margin')
    if m:
        ml = mr = mt = mb = px(m)
    return ml, mt, mr, mb


def tsize(el, d=14):
    v = el.get(A + 'textSize')
    return px(v) if v else d * D


def bold(el):
    return (el.get(A + 'textStyle') or '').startswith('bold')


def text_of(el, st):
    vid = (el.get(A + 'id') or '').split('/')[-1]
    if vid in st.get('text', {}):
        return st['text'][vid]
    t = el.get(A + 'text')
    if t is None:
        return None
    return STRINGS.get(t[8:], '') if t.startswith('@string/') else t


def wrap(dr, txt, f, width):
    out, cur = [], ''
    for w in txt.split(' '):
        trial = (cur + ' ' + w).strip()
        if dr.textlength(trial, font=f) <= width or not cur:
            cur = trial
        else:
            out.append(cur)
            cur = w
    if cur:
        out.append(cur)
    return out


def text_h(el, w, st):
    txt = text_of(el, st)
    if not txt:
        return 0
    f = font(tsize(el), 'Bold' if bold(el) else 'Regular')
    tmp = ImageDraw.Draw(Image.new('RGBA', (4, 4)))
    lines = wrap(tmp, txt, f, max(1, w))
    asc, desc = f.getmetrics()
    return (asc + desc + (px(el.get(A + 'lineSpacingExtra') or '0dp') or 0)) * len(lines)


def measure(el, w, st):
    lh = el.get(A + 'layout_height', 'wrap_content')
    if lh not in ('wrap_content', 'match_parent'):
        return px(lh)
    mh = el.get(A + 'minHeight')
    if lh == 'wrap_content' and mh:
        return max(px(mh), _measure_inner(el, w, st))
    pl, pt, pr, pb = pad(el)
    tag = el.tag
    if tag in ('TextView', 'Button', 'EditText'):
        return text_h(el, w - pl - pr, st) + pt + pb
    if tag in ('ImageView', 'ProgressBar'):
        v = el.get(A + 'layout_height')
        return px(v) if v and v not in ('wrap_content', 'match_parent') else 0
    if tag == 'FrameLayout':
        best = 0
        for ch in el:
            if vis(ch, st) == 'gone':
                continue
            ml, mt, mr, mb = marg(ch)
            lh = ch.get(A + 'layout_height', 'match_parent')
            if lh not in ('wrap_content', 'match_parent'):
                hh = px(lh)
            else:
                hh = measure(ch, w - pl - pr - ml - mr, st)
            best = max(best, hh + mt + mb)
        return best + pt + pb
    total = 0
    if el.get(A + 'orientation', 'vertical') == 'vertical':
        for ch in el:
            if vis(ch, st) == 'gone':
                continue
            ml, mt, mr, mb = marg(ch)
            total += mt + measure(ch, w - pl - pr - ml - mr, st) + mb
    else:
        for ch in el:
            if vis(ch, st) == 'gone':
                continue
            ml, mt, mr, mb = marg(ch)
            total = max(total, mt + measure(ch, w, st) + mb)
    return total + pt + pb


def _measure_inner(el, w, st):
    pl, pt, pr, pb = pad(el)
    tag = el.tag
    if tag in ('TextView', 'Button', 'EditText'):
        return text_h(el, w - pl - pr, st) + pt + pb
    total = 0
    if el.get(A + 'orientation', 'vertical') == 'vertical':
        for ch in el:
            if vis(ch, st) == 'gone':
                continue
            ml, mt, mr, mb = marg(ch)
            total += mt + measure(ch, w - pl - pr - ml - mr, st) + mb
    else:
        for ch in el:
            if vis(ch, st) == 'gone':
                continue
            ml, mt, mr, mb = marg(ch)
            total = max(total, mt + measure(ch, w, st) + mb)
    return total + pt + pb


def vis(el, st):
    vid = (el.get(A + 'id') or '').split('/')[-1]
    if vid in st.get('vis', {}):
        return st['vis'][vid]
    return el.get(A + 'visibility') or 'visible'


def draw_bg(dr, el, x, y, w, h, st):
    vid = (el.get(A + 'id') or '').split('/')[-1]
    bg = st.get('bg', {}).get(vid) or el.get(A + 'background')
    if not bg:
        return
    if bg.startswith('@drawable/'):
        name = bg[10:]
        if name == 'bg_checker':
            cell = 12 * D / 2
            dr.rectangle([x, y, x + w, y + h], fill='#FFFFFF')
            iy = 0
            row = 0
            while iy < h:
                ix = 0
                col_i = 0
                while ix < w:
                    if (row + col_i) % 2 == 0:
                        dr.rectangle([x + ix, y + iy, x + min(ix + cell, w), y + min(iy + cell, h)], fill='#EDEDED')
                    ix += cell
                    col_i += 1
                iy += cell
                row += 1
            return
        fill, stroke, sw, rad = shape_of(name)
        fill = (fill or '#FFFFFF')[:7]
        dr.rounded_rectangle([x, y, x + w, y + h], radius=rad, fill=fill,
                             outline=(stroke or '#000000')[:7] if stroke else None,
                             width=max(1, int(sw)) if sw else 1)
    elif bg.startswith('@color/') or bg.startswith('#'):
        c = col(bg)
        dr.rectangle([x, y, x + w, y + h], fill=c[:7] if c else None)


def draw_text(dr, el, x, y, w, st, max_h=None):
    txt = text_of(el, st)
    if not txt:
        return
    f = font(tsize(el), 'Bold' if bold(el) else 'Regular')
    vid = (el.get(A + 'id') or '').split('/')[-1]
    c = col(st.get('textColor', {}).get(vid)) or col(el.get(A + 'textColor'), '#141414')
    c = c[:7]
    lines = wrap(dr, txt, f, w)
    asc, desc = f.getmetrics()
    extra = px(el.get(A + 'lineSpacingExtra') or '0dp') or 0
    grav = el.get(A + 'gravity') or ''
    hl = st.get('highlight', {}).get(vid)
    yy = y
    for i, ln in enumerate(lines):
        if max_h is not None and yy + asc + desc > y + max_h:
            break
        if hl is not None and i == hl:
            dr.rectangle([x - 4, yy - 2, x + w + 4, yy + asc + desc + 2], fill='#F3DCDC')
        xx = x
        if 'center' in grav:
            xx = x + (w - dr.textlength(ln, font=f)) / 2
        dr.text((xx, yy), ln, font=f, fill=c)
        yy += asc + desc + extra


def draw(el, img, dr, x, y, w, h, st):
    tag = el.tag
    _id = (el.get(A + 'id') or '').split('/')[-1]
    if _id:
        RECTS[_id] = (x, y, w, h)
    draw_bg(dr, el, x, y, w, h, st)
    pl, pt, pr, pb = pad(el)
    ix, iy, iw = x + pl, y + pt, w - pl - pr
    vid = (el.get(A + 'id') or '').split('/')[-1]

    if tag == 'Button':
        txt = text_of(el, st)
        if txt:
            f = font(tsize(el), 'Bold' if bold(el) else 'Regular')
            vid2 = (el.get(A + 'id') or '').split('/')[-1]
            c = col(st.get('textColor', {}).get(vid2)) or col(el.get(A + 'textColor'), '#FFFFFF')
            asc, desc = f.getmetrics()
            tw = dr.textlength(txt, font=f)
            dr.text((ix + (iw - tw) / 2, iy + (h - pt - pb - asc - desc) / 2), txt, font=f, fill=c[:7])
        return
    if tag in ('TextView', 'EditText'):
        draw_text(dr, el, ix, iy, iw, st, max_h=h - pt - pb)
        return
    if tag == 'ImageView':
        path = st.get('image', {}).get(vid)
        src = el.get(A + 'src') or ''
        if not path and src.startswith('@drawable/'):
            cand = os.path.join(APP, 'res/drawable-nodpi', src[10:] + '.png')
            if os.path.exists(cand):
                path = cand
        if not path and src.startswith('@mipmap/'):
            cand = os.path.join(APP, 'res/mipmap-xxhdpi', src[8:] + '.png')
            if os.path.exists(cand):
                path = cand
        if path and os.path.exists(path):
            src = Image.open(path).convert('RGBA')
            avail_h = h - pt - pb
            s = min(iw / src.width, avail_h / src.height)
            src = src.resize((max(1, int(src.width * s)), max(1, int(src.height * s))), Image.LANCZOS)
            px_x = int(ix + (iw - src.width) / 2)
            px_y = int(iy + (avail_h - src.height) / 2)
            layer = Image.new('RGBA', img.size, (0, 0, 0, 0))
            layer.paste(src, (px_x, px_y))
            clip = Image.new('L', img.size, 0)
            ImageDraw.Draw(clip).rectangle([ix, iy, ix + iw, iy + avail_h], fill=255)
            layer.putalpha(Image.composite(layer.getchannel('A'), Image.new('L', img.size, 0), clip))
            img.alpha_composite(layer)
        return
    if _id == 'savedRow' and st.get('saved'):
        cx = ix
        for title in st['saved']:
            f = font(11 * D, 'Regular')
            tw = dr.textlength(title, font=f)
            cw = tw + 20 * D
            dr.rounded_rectangle([cx, iy, cx + cw, iy + 34 * D], radius=20 * D, fill='#F4F4F4')
            dr.text((cx + 10 * D, iy + (34 * D - 11 * D) / 2 - 2), title, font=f, fill='#141414')
            cx += cw + 6 * D
        return
    if tag == 'ScrollView':
        sub = Image.new('RGBA', (max(1, int(w)), max(1, int(h))), (0, 0, 0, 0))
        sdr = ImageDraw.Draw(sub)
        child = list(el)[0]
        chh = measure(child, w, st)
        draw(child, sub, sdr, 0, 0, w, chh, st)
        img.alpha_composite(sub, (int(x), int(y)))
        return
    if tag == 'com.mdibrahim.mcpdf.CropView':
        return
    if tag == 'ProgressBar':
        cx, cy, r = x + w / 2, y + h / 2, min(w, h) / 2 - 2
        dr.arc([cx - r, cy - r, cx + r, cy + r], 0, 300, fill='#940000', width=int(3 * D))
        return

    # containers
    if tag == 'FrameLayout':
        for ch in el:
            if vis(ch, st) == 'gone':
                continue
            ml, mt, mr, mb = marg(ch)
            lw = ch.get(A + 'layout_width', 'match_parent')
            lh = ch.get(A + 'layout_height', 'match_parent')
            if lw == 'match_parent':
                cw = w - ml - mr
            elif lw == 'wrap_content':
                cw = min(w - ml - mr, wrap_width(dr, ch, st))
            else:
                cw = px(lw)
            chh = (h - mt - mb) if lh == 'match_parent' else measure(ch, cw, st)
            grav = ch.get(A + 'layout_gravity') or ''
            cx, cy = x + ml, y + mt
            if 'center' in grav:
                cx = x + (w - cw) / 2
            if 'right' in grav:
                cx = x + w - cw - mr
            if 'bottom' in grav:
                cy = y + h - chh - mb
            elif 'center_vertical' in grav:
                cy = y + (h - chh) / 2
            draw(ch, img, dr, cx, cy, cw, chh, st)
        return

    if el.get(A + 'orientation', 'vertical') == 'vertical':
        fixed = 0.0
        weight_sum = 0.0
        for ch in el:
            if vis(ch, st) == 'gone':
                continue
            ml, mt, mr, mb = marg(ch)
            wt = float(ch.get(A + 'layout_weight', '0') or 0)
            lh = ch.get(A + 'layout_height', 'wrap_content')
            if wt > 0 and lh in ('0dp', '0px', '0dip'):
                weight_sum += wt
                fixed += mt + mb
            else:
                fixed += mt + measure(ch, iw - ml - mr, st) + mb
        avail = max(0.0, (h - pt - pb) - fixed)
        cy = iy
        for ch in el:
            if vis(ch, st) == 'gone':
                continue
            ml, mt, mr, mb = marg(ch)
            lw = ch.get(A + 'layout_width', 'match_parent')
            cw = iw - ml - mr
            if lw not in ('match_parent', 'wrap_content'):
                cw = px(lw)
            wt = float(ch.get(A + 'layout_weight', '0') or 0)
            lh = ch.get(A + 'layout_height', 'wrap_content')
            if wt > 0 and lh in ('0dp', '0px', '0dip') and weight_sum > 0:
                chh = avail * wt / weight_sum
            else:
                chh = measure(ch, cw, st)
            draw(ch, img, dr, ix + ml, cy + mt, cw, chh, st)
            cy += mt + chh + mb
    else:
        weights = []
        used = 0
        for ch in el:
            if vis(ch, st) == 'gone':
                continue
            ml, mt, mr, mb = marg(ch)
            wt = float(ch.get(A + 'layout_weight', '0') or 0)
            if wt > 0:
                weights.append(ch)
                used += ml + mr
            else:
                lw = ch.get(A + 'layout_width', 'wrap_content')
                used += (px(lw) if lw not in ('match_parent', 'wrap_content') else wrap_width(dr, ch, st)) + ml + mr
        cx = ix
        for ch in el:
            if vis(ch, st) == 'gone':
                continue
            ml, mt, mr, mb = marg(ch)
            wt = float(ch.get(A + 'layout_weight', '0') or 0)
            if wt > 0:
                total_w = sum(float(c.get(A + 'layout_weight', '1')) for c in weights)
                cw = max(0, (iw - used) * wt / total_w)
            else:
                lw = ch.get(A + 'layout_width', 'wrap_content')
                cw = px(lw) if lw not in ('match_parent', 'wrap_content') else wrap_width(dr, ch, st)
            chh = measure(ch, cw, st)
            draw(ch, img, dr, cx + ml, y + mt, cw, chh, st)
            cx += cw + ml + mr


RECTS = {}


def render(state, out, w_dp=360, h_dp=800, layout='activity_main'):
    RECTS.clear()
    W, H = int(w_dp * D), int(h_dp * D)
    img = Image.new('RGBA', (W, H), COLORS['bg'][:7])
    dr = ImageDraw.Draw(img)
    root = ET.parse(os.path.join(APP, 'res/layout/%s.xml' % layout)).getroot()
    st = dict(state)
    if root.tag == 'ScrollView':
        child = list(root)[0]
        ch = measure(child, W, st)
        draw(child, img, dr, 0, 0, W, ch, st)
    else:
        draw(root, img, dr, 0, 0, W, H, st)

    if st.get('pages'):
        draw_pages(img, dr, st)
    if st.get('crop'):
        draw_crop(img, dr, st)
    if st.get('pack'):
        draw_pack(img, dr, st)
    img.convert('RGB').save(out, 'PNG')
    return out


def draw_pages(img, dr, st):
    x, y, w, h = RECTS['pageArea']
    pages = st['pages']
    cols = 3
    gap = 8 * D
    cw = (w - gap * (cols - 1)) / cols
    chh = min(118 * D, (h - 20 * D) if h > 40 * D else 118 * D)
    for i, path in enumerate(pages):
        r, c = divmod(i, cols)
        cx = x + c * (cw + gap)
        cy = y + r * (chh + 8 * D + 20 * D)
        fill, stroke, sw, rad = shape_of('bg_page')
        dr.rounded_rectangle([cx, cy, cx + cw, cy + chh], radius=rad, fill='#FAFAFA',
                             outline=stroke[:7], width=max(1, int(sw)))
        src = Image.open(path).convert('RGB')
        s = max(cw / src.width, chh / src.height)
        src2 = src.resize((int(src.width * s) + 1, int(src.height * s) + 1), Image.LANCZOS)
        left = (src2.width - cw) / 2
        top = (src2.height - chh) / 2
        src2 = src2.crop((int(left), int(top), int(left + cw), int(top + chh)))
        img.paste(src2, (int(cx), int(cy)))
        dr.rectangle([cx, cy, cx + cw, cy + chh], outline=stroke[:7])
        f = font(11 * D, 'Bold')
        tw = dr.textlength('Delete', font=f)
        dr.text((cx + cw - tw, cy + chh + 5 * D), 'Delete', font=f, fill='#940000')


def draw_pack(img, dr, st):
    x, y, w, h = RECTS['packRow']
    d = 3.0
    cell = 56 * d
    for i, path in enumerate(st['pack'][:5]):
        cx = x + i * (cell + 8 * d)
        dr.rounded_rectangle([cx, y, cx + cell, y + cell], radius=12, fill='#EDEDED', outline='#E6E6E6')
        src = Image.open(path).convert('RGBA')
        s2 = min(cell / src.width, cell / src.height)
        src = src.resize((max(1, int(src.width * s2)), max(1, int(src.height * s2))), Image.LANCZOS)
        layer = Image.new('RGBA', img.size, (0, 0, 0, 0))
        layer.paste(src, (int(cx + (cell - src.width) / 2), int(y + (cell - src.height) / 2)))
        img.alpha_composite(layer)


def draw_crop(img, dr, st):
    photo_path, quad = st['crop']
    x, y, w, h = RECTS['cropView']
    src = Image.open(photo_path).convert('RGB')
    s = min(w / src.width, h / src.height)
    dw, dh = int(src.width * s), int(src.height * s)
    dx, dy = int(x + (w - dw) / 2), int(y + (h - dh) / 2)
    img.paste(src.resize((dw, dh), Image.LANCZOS), (dx, dy))
    pts = [(dx + quad[i * 2] * s, dy + quad[i * 2 + 1] * s) for i in range(4)]
    overlay = Image.new('RGBA', img.size, (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)
    od.rectangle([x, y, x + w, y + h], fill=(0, 0, 0, 150))
    mask = Image.new('L', img.size, 0)
    ImageDraw.Draw(mask).polygon(pts, fill=255)
    overlay.putalpha(Image.composite(Image.new('L', img.size, 0), overlay.getchannel('A'), mask))
    img.alpha_composite(overlay)
    d2 = ImageDraw.Draw(img)
    d2.line(pts + [pts[0]], fill='#FFFFFF', width=int(2.2 * D))
    for p in pts:
        r = 13 * D
        d2.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill='#940000')
        r2 = r * 0.45
        d2.ellipse([p[0] - r2, p[1] - r2, p[0] + r2, p[1] + r2], fill='#FFFFFF')


def wrap_width(dr, el, st):
    tag = el.tag
    if tag in ('TextView', 'Button'):
        txt = text_of(el, st) or ''
        f = font(tsize(el), 'Bold' if bold(el) else 'Regular')
        pl, pt, pr, pb = pad(el)
        return dr.textlength(txt, font=f) + pl + pr + 2
    if tag == 'ImageView':
        v = el.get(A + 'layout_width')
        return px(v) if v and v not in ('match_parent', 'wrap_content') else 0
    total = 0
    for ch in el:
        if vis(ch, st) == 'gone':
            continue
        ml, mt, mr, mb = marg(ch)
        total += wrap_width(dr, ch, st) + ml + mr
    pl, pt, pr, pb = pad(el)
    return total + pl + pr
