from PIL import Image, ImageDraw, ImageFont
import os

D = 3  # xxhdpi
W, H = 1080, 2400
RED=(148,0,0); RED_L=(178,18,18); RED_D=(110,0,0)
BG=(0,0,0); CARD=(20,20,20); DIM=(154,154,154); WHITE=(255,255,255); REDTXT=(178,18,18)
AR = "/usr/share/fonts/truetype/noto/NotoSansArabic-Regular.ttf"
ARB = "/usr/share/fonts/truetype/noto/NotoSansArabic-Bold.ttf"
LAT = "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
for p in (AR, ARB, LAT):
    assert os.path.exists(p), p

def dp(v): return int(round(v*D))
def font(path, sp): return ImageFont.truetype(path, int(sp*D))
def rr(d, box, r, fill, outline=None, width=0):
    d.rounded_rectangle(box, radius=r, fill=fill, outline=outline, width=width)

def ar_text(d, xy, s, f, fill, anchor="rm"):
    d.text(xy, s, font=f, fill=fill, anchor=anchor, direction="rtl")

def mixed(d, xr, y, artxt, latintxt, fa, fl, fill):
    """RTL Arabic label right-aligned, latin/number part to its left (what Android does)"""
    d.text((xr, y), latintxt, font=fl, fill=fill, anchor="rm")
    lw = d.textlength(latintxt, font=fl)
    d.text((xr - lw - dp(2), y), artxt, font=fa, fill=fill, anchor="rm", direction="rtl")

def toggle(d, x, y, on, w=52, h=30):
    w, h = dp(w), dp(h)
    rr(d, (x, y, x+w, y+h), h//2, RED if on else (42,42,42))
    kr = h//2 - dp(3)
    cx = x + dp(3) + kr + (0 if not on else (w - 2*(kr+dp(3))))
    d.ellipse((cx-kr, y+h//2-kr, cx+kr, y+h//2+kr), fill=WHITE if on else (138,138,138))

def slider(d, x, y, w, val):
    h = dp(34); cy = y + h//2; pad = dp(12); th = dp(3)
    d.rounded_rectangle((x+pad, cy-th//2, x+w-pad, cy+th//2), radius=th, fill=(42,42,42))
    kx = x + pad + (w - 2*pad) * val/100
    d.rounded_rectangle((x+pad, cy-th//2, max(x+pad+th, kx), cy+th//2), radius=th, fill=RED)
    kr = dp(9)
    d.ellipse((kx-kr-dp(3), cy-kr-dp(3), kx+kr+dp(3), cy+kr+dp(3)), fill=(60,60,60))
    d.ellipse((kx-kr, cy-kr, kx+kr, cy+kr), fill=WHITE)
    d.ellipse((kx-kr*0.45, cy-kr*0.45, kx+kr*0.45, cy+kr*0.45), fill=RED)

def card(d, x, y, w, h):
    rr(d, (x, y, x+w, y+h), dp(22), CARD)

def option_card(d, x, y, w, title, on, val, artxt, num):
    h = dp(14)+dp(30)+dp(10)+dp(19)+dp(2)+dp(34)+dp(16)
    card(d, x, y, w, h)
    px = x+dp(18); py = y+dp(14)
    ar_text(d, (x+w-dp(18), py+dp(15)), title, font(ARB,16), WHITE)
    toggle(d, px, py, on)
    ty = py+dp(30)+dp(10)
    mixed(d, x+w-dp(18), ty+dp(9), artxt, num, font(AR,13), font(LAT,13), DIM if on else (90,90,90))
    slider(d, px, ty+dp(19)+dp(2), w-dp(36), val)
    return h

def toggle_card(d, x, y, w, title, on):
    h = dp(16)+dp(30)+dp(16)
    card(d, x, y, w, h)
    ar_text(d, (x+w-dp(18), y+h//2), title, font(ARB,16), WHITE, anchor="rm")
    toggle(d, x+dp(18), y+h//2-dp(15), on)
    return h

def screen(state):
    im = Image.new("RGB", (W, H), BG)
    d = ImageDraw.Draw(im)
    x = dp(20); w = W - 2*dp(20); y = dp(26)

    logo = Image.open(os.path.expanduser("~/build/mrec-android/res/drawable-nodpi/logo.png")).convert("RGBA")
    lw = dp(176); lh = int(logo.size[1] * lw / logo.size[0])
    logo = logo.resize((lw, lh), Image.LANCZOS)
    im.paste(logo, ((W-lw)//2, y), logo)
    y += lh + dp(10)

    ar_text(d, (W//2, y+dp(14)), "مسجّل الشاشة", font(ARB,23), WHITE, anchor="mm")
    y += dp(30) + dp(22)

    bh = dp(74)
    btn = Image.new("RGBA", (w, bh), (0,0,0,0))
    bd = ImageDraw.Draw(btn)
    for i in range(bh):
        t = i/(bh-1)
        if t < 0.5:
            k = t/0.5; c = tuple(int(RED_L[j] + (RED[j]-RED_L[j])*k) for j in range(3))
        else:
            k = (t-0.5)/0.5; c = tuple(int(RED[j] + (RED_D[j]-RED[j])*k) for j in range(3))
        bd.line((0,i,w,i), fill=c+(255,))
    mask = Image.new("L", (w, bh), 0)
    ImageDraw.Draw(mask).rounded_rectangle((0,0,w-1,bh-1), radius=dp(38), fill=255)
    im.paste(btn, (x, y), mask)

    label = "إيقاف التسجيل" if state != "idle" else "ابدأ التسجيل"
    f = font(ARB,18)
    tw = d.textlength(label, font=f, direction="rtl")
    total = dp(16) + dp(12) + tw
    sx = W//2 - total/2
    cy = y + bh//2
    # the dot is the first child of the button row, so in RTL it sits on the right
    cx = sx + total - dp(8)
    text_right = sx + total - dp(28)
    if state == "idle":
        d.ellipse((cx-dp(4.4), cy-dp(4.4), cx+dp(4.4), cy+dp(4.4)), outline=WHITE, width=dp(1.8))
    else:
        d.ellipse((cx-dp(11), cy-dp(11), cx+dp(11), cy+dp(11)), outline=(170,140,140), width=dp(1.6))
        d.ellipse((cx-dp(6.7), cy-dp(6.7), cx+dp(6.7), cy+dp(6.7)), fill=WHITE)
    ar_text(d, (text_right, cy), label, f, WHITE, anchor="rm")
    y += bh + dp(12)

    if state == "idle":
        ar_text(d, (W//2, y+dp(7)), "جاهز", font(AR,14), DIM, anchor="mm")
    elif state == "countdown":
        ar_text(d, (W//2, y+dp(7)), "جاري التحضير…", font(AR,14), DIM, anchor="mm")
    else:
        tf = font(LAT, 14)
        tw2 = d.textlength("00:12", font=tf)
        sw = d.textlength("يسجّل", font=font(AR,14), direction="rtl")
        total = sw + dp(8) + tw2
        sx2 = W//2 - total/2
        ar_text(d, (sx2 + sw, y+dp(7)), "يسجّل", font(AR,14), REDTXT, anchor="rm")
        d.text((sx2+sw+dp(8), y+dp(7)), "00:12", font=tf, fill=REDTXT, anchor="lm")
    y += dp(14) + dp(14)

    y += option_card(d, x, y, w, "تسجيل المايك", True, 100, "صوت المايك:", "100%") + dp(14)
    y += option_card(d, x, y, w, "تسجيل صوت الجهاز", True, 100, "صوت الجهاز:", "100%") + dp(14)
    y += toggle_card(d, x, y, w, "عدّاد ٣ ثواني قبل البدء", True) + dp(14)

    rows = [("M Recorder 2026-12-05 02-14-33", "18.4 MB"),
            ("M Recorder 2026-12-04 21-07-02", "42.1 MB"),
            ("M Recorder 2026-12-04 19-55-48", "7.8 MB")]
    rh = dp(14) + dp(19) + dp(8) + (dp(9)+dp(17)+dp(4)+dp(22)+dp(9)) * len(rows)
    card(d, x, y, w, rh)
    ar_text(d, (x+w-dp(18), y+dp(14)+dp(10)), "آخر التسجيلات", font(ARB,15), WHITE)
    ry = y + dp(14) + dp(19) + dp(8)
    for name, size in rows:
        d.text((x+w-dp(18), ry+dp(9)), name, font=font(LAT,14), fill=WHITE, anchor="rm")
        d.text((x+dp(18), ry+dp(30)), size, font=font(LAT,12), fill=(106,106,106), anchor="lm")
        ax = x + w - dp(18)
        f2 = font(AR,12)
        for lbl in ("حذف", "مشاركة", "تشغيل"):
            tw3 = d.textlength(lbl, font=f2, direction="rtl")
            bw = int(tw3 + dp(20))
            ax -= bw
            rr(d, (ax, ry+dp(26), ax+bw, ry+dp(48)), dp(14), (35,35,35))
            ar_text(d, (ax+bw-dp(10), ry+dp(37)), lbl, f2, WHITE)
            ax -= dp(6)
        ry += dp(9)+dp(17)+dp(4)+dp(22)+dp(9)
    y += rh + dp(26)

    d.text((W//2, y+dp(8)), "Designed by Mohamed Ibrahim", font=font(LAT,12), fill=DIM, anchor="mm")
    d.text((W//2, y+dp(8)+dp(15)), "© 2027", font=font(LAT,12), fill=DIM, anchor="mm")
    mixed(d, W//2 + dp(22), y+dp(8)+dp(30), "الإصدار", "1.0.0", font(AR,11), font(LAT,11), (106,106,106))

    if state == "countdown":
        ov = Image.new("RGBA", (W, H), (0,0,0,232))
        im = Image.alpha_composite(im.convert("RGBA"), ov).convert("RGB")
        d = ImageDraw.Draw(im)
        d.text((W//2, H//2), "3", font=font(LAT,110), fill=WHITE, anchor="mm")
    return im

idle = screen("idle"); rec = screen("recording"); cd = screen("countdown")
pad = 30
out = Image.new("RGB", (W*3 + pad*4, H + pad*2), (24,24,24))
for i, s in enumerate((idle, rec, cd)):
    out.paste(s, (pad + i*(W+pad), pad))
out.resize((out.width//3, out.height//3), Image.LANCZOS).save("/home/sandbox/build/mrec-android/preview/screens.png")
idle.crop((0,0,1080,1180)).save("/home/sandbox/build/mrec-android/preview/top_idle.png")
rec.crop((0,1120,1080,2400)).save("/home/sandbox/build/mrec-android/preview/bottom_rec.png")
print("ok")
