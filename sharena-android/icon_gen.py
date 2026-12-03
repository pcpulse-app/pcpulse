from PIL import Image, ImageDraw
import math, os
def star(d, cx, cy, r, pts=5, inner=0.45, fill=None, outline=None, w=0):
    p=[]
    for i in range(pts*2):
        a=-math.pi/2 + i*math.pi/pts
        rr = r if i%2==0 else r*inner
        p.append((cx+rr*math.cos(a), cy+rr*math.sin(a)))
    d.polygon(p, fill=fill, outline=outline, width=w)
def fg(size):
    S=size*4
    im=Image.new('RGBA',(S,S),(0,0,0,0)); d=ImageDraw.Draw(im)
    d.ellipse([S*0.30,S*0.24,S*0.70,S*0.64], fill=(255,122,31,255))
    d.ellipse([S*0.355,S*0.295,S*0.645,S*0.585], fill=(255,196,70,255))
    d.polygon([(S*0.30,S*0.66),(S*0.70,S*0.66),(S*0.80,S*0.86),(S*0.20,S*0.86)], fill=(40,34,44,255))
    for i in range(4):
        y=S*0.68+i*S*0.05
        d.polygon([(S*0.42-S*0.02*i,y),(S*0.58+S*0.02*i,y),(S*0.585+S*0.02*i,y+S*0.022),(S*0.415-S*0.02*i,y+S*0.022)], fill=(255,255,255,255))
    star(d, S*0.5, S*0.40, S*0.135, fill=(255,255,255,255), outline=(150,20,40,255), w=int(S*0.012))
    star(d, S*0.5, S*0.40, S*0.085, fill=(255,201,40,255))
    return im.resize((size,size), Image.LANCZOS)
def legacy(size):
    S=size*4
    im=Image.new('RGBA',(S,S),(0,0,0,0)); d=ImageDraw.Draw(im)
    d.ellipse([0,0,S-1,S-1], fill=(255,122,31,255))
    f=fg(size).resize((int(S*0.78),int(S*0.78)), Image.LANCZOS)
    im.alpha_composite(f,(int(S*0.11),int(S*0.11)))
    mask=Image.new('L',(S,S),0); ImageDraw.Draw(mask).ellipse([0,0,S-1,S-1],fill=255)
    im.putalpha(mask)
    return im.resize((size,size), Image.LANCZOS)
os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)),'res'))
for dens,s in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    os.makedirs('mipmap-'+dens, exist_ok=True)
    legacy(s).save('mipmap-%s/ic_launcher.png'%dens)
    fg(s*108//48).save('mipmap-%s/ic_launcher_foreground.png'%dens)
print('icons written')
