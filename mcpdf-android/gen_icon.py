from PIL import Image, ImageDraw
import os
RED = (148, 0, 0, 255)
PAGE = (255, 255, 255, 255)
BG = (255, 255, 255, 255)
def art(S, ss=4, transparent=False):
    N = S * ss
    img = Image.new('RGBA', (N, N), (0, 0, 0, 0) if transparent else BG)
    d = ImageDraw.Draw(img)
    x0, y0, x1, y1 = N*0.30, N*0.20, N*0.70, N*0.80
    d.rounded_rectangle([x0, y0, x1, y1], radius=N*0.02, fill=PAGE, outline=RED, width=int(N*0.012))
    for i in range(4):
        yy = y0 + N*0.09 + i*N*0.085
        d.rounded_rectangle([x0+N*0.05, yy, x1-N*(0.20 if i == 3 else 0.05), yy+N*0.018], radius=N*0.009, fill=(205,205,205,255))
    sy = y0 + N*0.40
    d.rectangle([x0-N*0.02, sy, x1+N*0.02, sy+N*0.026], fill=RED)
    m = N*0.13; L = N*0.11; w = int(N*0.035)
    for cx, cy, dx, dy in [(m,m,1,1),(N-m,m,-1,1),(N-m,N-m,-1,-1),(m,N-m,1,-1)]:
        d.rectangle([min(cx,cx+dx*L), cy-w//2, max(cx,cx+dx*L), cy+w//2], fill=RED)
        d.rectangle([cx-w//2, min(cy,cy+dy*L), cx+w//2, max(cy,cy+dy*L)], fill=RED)
    return img.resize((S, S), Image.LANCZOS)
for dens, size in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    os.makedirs('res/mipmap-%s' % dens, exist_ok=True)
    art(size).save('res/mipmap-%s/ic_launcher.png' % dens)
art(512).save('/tmp/mcpdf_icon_512.png')
print('icons done')
