import numpy as np
from PIL import Image, ImageFilter
from scipy import ndimage as ndi

SRC = '/downloads/image-df4661b9.png'
OUT = '/home/sandbox/build/mchase/assets/'

im = Image.open(SRC).convert('RGBA')
a = np.array(im)
rgb = a[..., :3].astype(np.int16)
alpha = a[..., 3]
print('size', im.size, 'alpha min/max', alpha.min(), alpha.max(), 'frac transparent', round(float((alpha < 8).mean()), 3))
lum = rgb.mean(axis=2)
print('lum mean', round(float(lum.mean()), 1), 'frac lum<25', round(float((lum < 25).mean()), 3))

# background = very dark pixels (the sheet is cars on black)
dark = lum < 32
if (alpha < 8).mean() > 0.2:
    # already cut out
    solid = alpha >= 8
else:
    solid = ~dark

# remove speckle: keep large bright blobs only
lbl, n = ndi.label(solid)
sizes = ndi.sum(solid, lbl, range(1, n + 1))
print('components', n, 'largest', sorted(sizes)[-6:])
order = np.argsort(sizes)[::-1]
keep = [i + 1 for i in order[:2] if sizes[i] > 40000]
print('keeping', keep, [int(sizes[i - 1]) for i in keep])

mask = np.isin(lbl, keep)
mask = ndi.binary_fill_holes(mask)
# grow two pixels so dark tyres and edges just outside the bright body come along,
# but only where the pixel is not pure background black
grown = ndi.binary_dilation(mask, iterations=2)
not_bg = lum > 14
mask = mask | (grown & not_bg)
mask = ndi.binary_closing(mask, structure=np.ones((3, 3)))
mask = ndi.binary_fill_holes(mask)

lbl2, n2 = ndi.label(mask)
sizes2 = ndi.sum(mask, lbl2, range(1, n2 + 1))
order2 = np.argsort(sizes2)[::-1][:2]
print('final blobs', [int(sizes2[i]) for i in order2])

cars = []
for idx in order2:
    m = lbl2 == (idx + 1)
    ys, xs = np.where(m)
    box = (xs.min(), ys.min(), xs.max() + 1, ys.max() + 1)
    cars.append((box[0], box, m))
cars.sort(key=lambda t: t[0])
print('boxes', [c[1] for c in cars])

names = ['player', 'police']
for (_, box, m), name in zip(cars, names):
    x0, y0, x1, y1 = box
    sub = a[y0:y1, x0:x1].copy()
    msub = m[y0:y1, x0:x1]
    # soft edge: blur the mask a touch so the cut does not look like scissors
    soft = Image.fromarray((msub * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(0.8))
    sub[..., 3] = np.minimum(sub[..., 3], np.array(soft))
    out = Image.fromarray(sub)
    # trim again to what is actually visible
    bbox = out.split()[-1].getbbox()
    out = out.crop(bbox)
    # cap the size for the apk
    w, h = out.size
    scale = min(1.0, 420.0 / max(w, h))
    if scale < 1.0:
        out = out.resize((max(1, int(w * scale)), max(1, int(h * scale))), Image.LANCZOS)
    out.save(OUT + name + '.png')
    print(name, 'saved', out.size)

    # preview on the road colour and on white, side by side
    for bg, tag in [((11, 17, 32, 255), 'dark'), ((255, 255, 255, 255), 'white')]:
        canvas = Image.new('RGBA', out.size, bg)
        canvas.alpha_composite(out)
        canvas.convert('RGB').save('/home/sandbox/build/mchase/shots/sprite_%s_%s.png' % (name, tag))
print('done')
