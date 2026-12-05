from PIL import Image, ImageDraw
import os
RED=(148,0,0,255); WHITE=(255,255,255,255); BG=(255,255,255,255)
def art(S, ss=4):
    N=S*ss
    img=Image.new('RGBA',(N,N),BG); d=ImageDraw.Draw(img)
    # film frame
    x0,y0,x1,y1=N*0.20,N*0.30,N*0.80,N*0.70
    d.rounded_rectangle([x0,y0,x1,y1],radius=N*0.05,outline=RED,width=int(N*0.035))
    # sprocket holes
    for i in range(3):
        cx=x0+N*0.10+i*N*0.20
        d.rounded_rectangle([cx-N*0.03,y0+N*0.06,cx+N*0.03,y0+N*0.13],radius=N*0.01,fill=RED)
        d.rounded_rectangle([cx-N*0.03,y1-N*0.13,cx+N*0.03,y1-N*0.06],radius=N*0.01,fill=RED)
    # down arrow inside
    ax,ay=N*0.50,N*0.40
    d.polygon([(ax-N*0.10,ay),(ax+N*0.10,ay),(ax,ay+N*0.13)],fill=RED)
    d.rectangle([ax-N*0.035,ay-N*0.14,ax+N*0.035,ay+N*0.01],fill=RED)
    return img.resize((S,S),Image.LANCZOS)
for dens,size in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    os.makedirs('res/mipmap-%s'%dens,exist_ok=True)
    art(size).save('res/mipmap-%s/ic_launcher.png'%dens)
art(512).save('/tmp/mvidsmall_icon.png')
print('icons ok')
