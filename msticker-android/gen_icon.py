from PIL import Image, ImageDraw
import os
RED=(148,0,0,255)
def art(S, ss=4):
    N=S*ss
    img=Image.new('RGBA',(N,N),(255,255,255,255)); d=ImageDraw.Draw(img)
    # speech bubble sticker shape with a peeled corner
    d.rounded_rectangle([N*0.18,N*0.20,N*0.82,N*0.72],radius=N*0.10,fill=RED)
    d.polygon([(N*0.34,N*0.70),(N*0.34,N*0.84),(N*0.50,N*0.70)],fill=RED)
    # white smiley inside
    d.ellipse([N*0.33,N*0.33,N*0.67,N*0.61],outline=(255,255,255,255),width=int(N*0.035))
    d.ellipse([N*0.42,N*0.42,N*0.45,N*0.45],fill=(255,255,255,255))
    d.ellipse([N*0.55,N*0.42,N*0.58,N*0.45],fill=(255,255,255,255))
    d.arc([N*0.41,N*0.42,N*0.59,N*0.56],start=20,end=160,fill=(255,255,255,255),width=int(N*0.030))
    return img.resize((S,S),Image.LANCZOS)
for dens,size in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    os.makedirs('res/mipmap-%s'%dens,exist_ok=True)
    art(size).save('res/mipmap-%s/ic_launcher.png'%dens)
art(512).save('/tmp/msticker_icon.png')
print('icons ok')
