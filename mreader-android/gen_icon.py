from PIL import Image, ImageDraw
import os
RED=(148,0,0,255)
def art(S, ss=4):
    N=S*ss
    img=Image.new('RGBA',(N,N),(255,255,255,255)); d=ImageDraw.Draw(img)
    # page
    d.rounded_rectangle([N*0.16,N*0.14,N*0.84,N*0.86],radius=N*0.10,fill=RED)
    # text lines
    for i,(y,w) in enumerate([(0.28,0.46),(0.40,0.40),(0.52,0.46)]):
        d.rounded_rectangle([N*0.27,N*y,N*(0.27+w),N*(y+0.055)],radius=N*0.03,fill=(255,255,255,255))
    # play triangle
    d.polygon([(N*0.44,N*0.62),(N*0.44,N*0.80),(N*0.62,N*0.71)],fill=(255,255,255,255))
    return img.resize((S,S),Image.LANCZOS)
for dens,size in [('mdpi',48),('hdpi',72),('xhdpi',96),('xxhdpi',144),('xxxhdpi',192)]:
    os.makedirs('res/mipmap-%s'%dens,exist_ok=True)
    art(size).save('res/mipmap-%s/ic_launcher.png'%dens)
art(512).save('/tmp/mreader_icon.png')
print('icons ok')
