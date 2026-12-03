import numpy as np
from PIL import Image
from collections import deque
import sys, os

SRC = '/downloads/image-6dfdcb37.png'
OUT = os.path.expanduser('~/build/pharaoh/assets')
TARGET_H = int(sys.argv[1]) if len(sys.argv) > 1 else 20
PALETTE = int(sys.argv[2]) if len(sys.argv) > 2 else 16
OUTLINE = (0x12, 0x0C, 0x10)

im = Image.open(SRC).convert('RGBA')
W, H = im.size
a = np.asarray(im).astype(np.float32)
cells = {
    'idle':   (0, 0, W // 2, H // 2),
    'run':    (W // 2, 0, W, H // 2),
    'attack': (0, H // 2, W // 2, H),
    'jump':   (W // 2, H // 2, W, H),
}
luma = lambda p: 0.299 * p[..., 0] + 0.587 * p[..., 1] + 0.114 * p[..., 2]

def largest_component(mask):
    h, w = mask.shape
    seen = np.zeros_like(mask, dtype=bool)
    best, bestn = None, 0
    for sy in range(h):
        for sx in range(w):
            if mask[sy, sx] and not seen[sy, sx]:
                q = deque([(sy, sx)]); seen[sy, sx] = True; comp = []
                while q:
                    y, x = q.popleft(); comp.append((y, x))
                    for dy in (-1, 0, 1):
                        for dx in (-1, 0, 1):
                            ny, nx = y + dy, x + dx
                            if 0 <= ny < h and 0 <= nx < w and mask[ny, nx] and not seen[ny, nx]:
                                seen[ny, nx] = True; q.append((ny, nx))
                if len(comp) > bestn:
                    bestn, best = len(comp), comp
    out = np.zeros_like(mask, dtype=bool)
    for y, x in best:
        out[y, x] = True
    return out

poses = {}
for name, (x0, y0, x1, y1) in cells.items():
    sub = a[y0:y1, x0:x1].copy()
    mask = sub[..., 3] > 16
    L = luma(sub)
    ys, xs = np.where(mask)
    bx0, by0, bx1, by1 = xs.min(), ys.min(), xs.max(), ys.max()
    bw = bx1 - bx0 + 1
    line_rows = []
    for y in range(by1, by0 - 1, -1):
        seg = mask[y, bx0:bx1 + 1] & (L[y, bx0:bx1 + 1] < 118)
        run = best = 0
        for v in seg:
            run = run + 1 if v else 0
            best = max(best, run)
        if best >= 0.45 * bw:
            line_rows.append(y)
        elif line_rows:
            break
    for y in line_rows:
        mask[y, :] = False
    mask = largest_component(mask)
    ys, xs = np.where(mask)
    bb = (xs.min(), ys.min(), xs.max() + 1, ys.max() + 1)
    hgt = bb[3] - bb[1]
    feet_rows = ys >= bb[3] - max(2, int(hgt * 0.06))
    feet_cx = (xs[feet_rows].min() + xs[feet_rows].max() + 1) / 2.0 - bb[0]
    sub[~mask, 3] = 0
    poses[name] = dict(img=sub[bb[1]:bb[3], bb[0]:bb[2]], feet=feet_cx, h=hgt)
    print(name, 'h', hgt, 'w', bb[2] - bb[0], 'line rows', len(line_rows), 'feet', round(feet_cx, 1))

f = TARGET_H / float(poses['idle']['h'])
scaled = {}
for name, p in poses.items():
    img = p['img']
    pm = img.copy(); pm[..., :3] *= (pm[..., 3:4] / 255.0)
    pi = Image.fromarray(np.clip(pm, 0, 255).astype(np.uint8), 'RGBA')
    nw = max(1, int(round(img.shape[1] * f))); nh = max(1, int(round(img.shape[0] * f)))
    arr = np.asarray(pi.resize((nw, nh), Image.LANCZOS)).astype(np.float32)
    al = arr[..., 3:4]
    arr[..., :3] = np.where(al > 0, arr[..., :3] * 255.0 / np.maximum(al, 1e-6), 0)
    arr[..., 3] = np.where(arr[..., 3] >= 70, 255, 0)
    arr = np.clip(arr, 0, 255)
    # snap to a small palette: the game draws the sprite 2x, so flat colours read better than gradients
    rgb = Image.fromarray(arr[..., :3].astype(np.uint8), 'RGB')
    q = rgb.quantize(colors=PALETTE, method=Image.MEDIANCUT, dither=Image.NONE).convert('RGB')
    qa = np.asarray(q).astype(np.float32)
    out = np.dstack([qa, arr[..., 3]]).astype(np.uint8)
    out[out[..., 3] == 0] = 0
    scaled[name] = dict(img=out, feet=p['feet'] * f)

cw = max(s['img'].shape[1] for s in scaled.values()) + 4
ch = max(s['img'].shape[0] for s in scaled.values()) + 4
final = {}
for name, s in scaled.items():
    canvas = np.zeros((ch, cw, 4), dtype=np.uint8)
    h, w = s['img'].shape[:2]
    ox = int(round(cw / 2.0 - s['feet'])); ox = max(2, min(cw - w - 2, ox))
    oy = ch - 2 - h
    canvas[oy:oy + h, ox:ox + w] = s['img']
    solid = canvas[..., 3] > 0
    nb = np.zeros_like(solid)
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            if dx == 0 and dy == 0:
                continue
            nb |= np.roll(np.roll(solid, dy, axis=0), dx, axis=1)
    canvas[nb & ~solid] = (OUTLINE[0], OUTLINE[1], OUTLINE[2], 255)
    final[name] = canvas
    Image.fromarray(canvas, 'RGBA').save(os.path.join(OUT, 'hero_%s.png' % name))
    print('wrote hero_%s.png' % name, cw, 'x', ch, 'ox', ox, 'oy', oy)

def sheet(scale, bg, path):
    img = Image.new('RGB', (cw * scale * 4 + 40, ch * scale + 12), bg)
    for k, name in enumerate(['idle', 'run', 'attack', 'jump']):
        spr = Image.fromarray(final[name], 'RGBA').resize((cw * scale, ch * scale), Image.NEAREST)
        img.paste(spr, (k * (cw * scale + 10) + 5, 6), spr)
    img.save(path)

sheet(8, (24, 18, 22), '/downloads/hero_8x.png')
sheet(3, (196, 154, 88), '/downloads/hero_3x.png')
print('canvas', cw, ch)
