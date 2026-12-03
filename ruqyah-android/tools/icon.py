import math
from PIL import Image, ImageDraw
SS=2; S=432*SS; U=S/432.0; C=S//2
BG=(255,253,247); TEAL=(14,90,79); TEAL_D=(9,62,55); GOLD=(200,162,74); CREAM=(248,243,230)
def star(d,cx,cy,R,r,col,n=8,rot=-math.pi/2):
    pts=[]
    for i in range(n*2):
        a=rot+math.pi*i/n; rr=R if i%2==0 else r
        pts.append((cx+math.cos(a)*rr,cy+math.sin(a)*rr))
    d.polygon(pts,fill=col)
def shield(d,cx,cy,w,h,col):
    pts=[]
    top=cy-h/2
    pts+= [(cx-w/2,top+h*0.08),(cx,top),(cx+w/2,top+h*0.08)]
    for i in range(0,21):
        t=i/20.0
        x=cx+w/2*(1-t**1.8)*1.0; y=top+h*0.08+(h*0.92)*t
        pts.append((x,y))
    pts=pts[:3]
    right=[(cx+w/2*math.cos(t*math.pi/2),top+h*0.08+h*0.92*math.sin(t*math.pi/2)) for t in [i/24 for i in range(25)]]
    left=[(2*cx-x,y) for x,y in reversed(right)]
    d.polygon([(cx-w/2,top+h*0.08),(cx,top),(cx+w/2,top+h*0.08)]+right+left,fill=col)
def art(d,cx,cy,k):
    w,h=200*U*k,230*U*k
    shield(d,cx,cy,w,h,TEAL_D)
    shield(d,cx,cy,w*0.92,h*0.93,TEAL)
    star(d,cx,cy,70*U*k,40*U*k,GOLD)
    star(d,cx,cy,70*U*k,40*U*k,GOLD,rot=-math.pi/2+math.pi/8)
    d.ellipse([cx-26*U*k,cy-26*U*k,cx+26*U*k,cy+26*U*k],fill=TEAL)
    star(d,cx,cy,20*U*k,10*U*k,CREAM,n=8)
fg=Image.new("RGBA",(S,S),(0,0,0,0)); art(ImageDraw.Draw(fg),C,C,0.78)
fg.resize((432,432),Image.LANCZOS).save("shots/icon_fg_432.png")
for k,px in {"mdpi":108,"hdpi":162,"xhdpi":216,"xxhdpi":324,"xxxhdpi":432}.items():
    import os; os.makedirs("res/mipmap-"+k,exist_ok=True)
    fg.resize((px,px),Image.LANCZOS).save("res/mipmap-%s/ic_launcher_foreground.png"%k)
big=Image.new("RGBA",(S,S),BG+(255,)); art(ImageDraw.Draw(big),C,C,1.0)
big=big.resize((432,432),Image.LANCZOS)
m=Image.new("L",(432,432),0); ImageDraw.Draw(m).rounded_rectangle([0,0,431,431],radius=92,fill=255); big.putalpha(m)
for k,px in {"mdpi":48,"hdpi":72,"xhdpi":96,"xxhdpi":144,"xxxhdpi":192}.items():
    big.resize((px,px),Image.LANCZOS).save("res/mipmap-%s/ic_launcher.png"%k)
big.resize((512,512),Image.LANCZOS).save("shots/icon_512.png")
print("ok")
