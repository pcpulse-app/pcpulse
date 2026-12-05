from PIL import Image, ImageDraw
import os
RED=(148,0,0,255)
W=(255,255,255,255)
def art(S, ss=4):
    N=S*ss
    img=Image.new('RGBA',(N,N),(255,255,255,255)); d=ImageDraw.Draw(img)
    d.rounded_rectangle([N*0.14,N*0.10,N*0.86,N*0.90],radius=N*0.10,fill=RED)
    # white picture frame inside
    d.rounded_rectangle([N*0.26,N*0.26,N*0.74,N*0.62],radius=N*0.05,outline=W,width=int(N*0.045))
    # mountain + sun
    d.polygon([(N*0.31,N*0.57),(N*0.44,N*0.40),(N*0.55,N*0.57)],fill=W)
    d.polygon([(N*0.46,N*0.57),(N*0.57,N*0.45),(N*0.69,N*0.57)],fill=W)
    d.ellipse([N*0.58,N*0.31,N*0.65,N*0.38],fill=W)
    # file type bar under the frame
    d.rounded_rectangle([N*0.34,N*0.70,N*0.66,N*0.77],radius=N*0.03,fill=W)
    return img.resize((S,S),Image.LANCZOS)
for dens,size in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    os.makedirs('res/mipmap-%s'%dens,exist_ok=True)
    art(size).save('res/mipmap-%s/ic_launcher.png'%dens)
art(512).save('/tmp/mdesign_icon.png')
print('icons ok')
