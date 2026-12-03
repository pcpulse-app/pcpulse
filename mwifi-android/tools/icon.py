import math, os
from PIL import Image, ImageDraw
SS=2; S=432*SS; U=S/432.0; C=S//2
BG=(255,253,247); TEAL=(14,90,79); TEAL_D=(9,62,55); GOLD=(200,162,74)
def arcs(d,cx,cy,u,col=TEAL,gold=GOLD):
    d.ellipse([cx-7*u,cy+14*u,cx+7*u,cy+28*u],fill=col)
    for i,w in ((1,TEAL),(2,TEAL),(3,gold)):
        r=(17+i*17)*u
        d.arc([cx-r,cy+22*u-r,cx+r,cy+22*u+r],-155,-25,fill=(gold if i==3 else col),width=int(7*u))
def art(d,cx,cy,k):
    u=U*k
    arcs(d,cx,cy,u)
fg=Image.new("RGBA",(S,S),(0,0,0,0)); art(ImageDraw.Draw(fg),C,C-10*U,1.0)
fg.resize((432,432),Image.LANCZOS).save("shots/icon_fg_432.png")
for k,px in {"mdpi":108,"hdpi":162,"xhdpi":216,"xxhdpi":324,"xxxhdpi":432}.items():
    os.makedirs("res/mipmap-"+k,exist_ok=True)
    fg.resize((px,px),Image.LANCZOS).save("res/mipmap-%s/ic_launcher_foreground.png"%k)
big=Image.new("RGBA",(S,S),BG+(255,)); art(ImageDraw.Draw(big),C,C-10*U,1.25)
big=big.resize((432,432),Image.LANCZOS)
m=Image.new("L",(432,432),0); ImageDraw.Draw(m).rounded_rectangle([0,0,431,431],radius=92,fill=255); big.putalpha(m)
for k,px in {"mdpi":48,"hdpi":72,"xhdpi":96,"xxhdpi":144,"xxxhdpi":192}.items():
    big.resize((px,px),Image.LANCZOS).save("res/mipmap-%s/ic_launcher.png"%k)
big.resize((512,512),Image.LANCZOS).save("shots/icon_512.png")
print("icon done")
