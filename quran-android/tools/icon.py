import math, os
from PIL import Image, ImageDraw
SS=2; S=432*SS; U=S/432.0; C=S//2
BG=(255,253,247); TEAL=(14,90,79); TEAL_D=(9,62,55); GOLD=(200,162,74); CREAM=(248,243,230)
def star(d,cx,cy,R,r,col,n=8,rot=-math.pi/2):
    pts=[]
    for i in range(n*2):
        a=rot+math.pi*i/n; rr=R if i%2==0 else r
        pts.append((cx+math.cos(a)*rr,cy+math.sin(a)*rr))
    d.polygon(pts,fill=col)
def art(d,cx,cy,k):
    u=U*k
    # open book
    for side in (-1,1):
        x0=cx; x1=cx+side*92*u
        pts=[(x0,cy-34*u),(x0+side*46*u,cy-52*u),(x1,cy-40*u),(x1,cy+52*u),(x0+side*46*u,cy+64*u),(x0,cy+46*u)]
        d.polygon(pts,fill=TEAL)
        pts2=[(x0+side*6*u,cy-28*u),(x0+side*46*u,cy-45*u),(x1-side*7*u,cy-34*u),(x1-side*7*u,cy+44*u),(x0+side*46*u,cy+57*u),(x0+side*6*u,cy+40*u)]
        d.polygon(pts2,fill=CREAM)
        for i in range(4):
            yy=cy-16*u+i*17*u
            d.line([(x0+side*16*u,yy),(x0+side*38*u,yy+ (-5*u))],fill=TEAL,width=int(3*u))
            d.line([(x0+side*38*u,yy-5*u),(x1-side*18*u,yy-1*u)],fill=TEAL,width=int(3*u))
    d.rectangle([cx-2.5*u,cy-36*u,cx+2.5*u,cy+48*u],fill=TEAL_D)
    star(d,cx,cy-88*u,26*u,13*u,GOLD)
    star(d,cx,cy-88*u,12*u,6*u,CREAM)
fg=Image.new("RGBA",(S,S),(0,0,0,0)); art(ImageDraw.Draw(fg),C,C+14*U,0.9)
fg.resize((432,432),Image.LANCZOS).save("shots/icon_fg_432.png")
for k,px in {"mdpi":108,"hdpi":162,"xhdpi":216,"xxhdpi":324,"xxxhdpi":432}.items():
    os.makedirs("res/mipmap-"+k,exist_ok=True)
    fg.resize((px,px),Image.LANCZOS).save("res/mipmap-%s/ic_launcher_foreground.png"%k)
big=Image.new("RGBA",(S,S),BG+(255,)); art(ImageDraw.Draw(big),C,C+14*U,1.15)
big=big.resize((432,432),Image.LANCZOS)
m=Image.new("L",(432,432),0); ImageDraw.Draw(m).rounded_rectangle([0,0,431,431],radius=92,fill=255); big.putalpha(m)
for k,px in {"mdpi":48,"hdpi":72,"xhdpi":96,"xxhdpi":144,"xxxhdpi":192}.items():
    big.resize((px,px),Image.LANCZOS).save("res/mipmap-%s/ic_launcher.png"%k)
big.resize((512,512),Image.LANCZOS).save("shots/icon_512.png")
