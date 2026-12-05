import os
from PIL import Image
import render as R

out = os.path.dirname(os.path.abspath(__file__))
cut = os.path.join(out, 'cutout_person.png')
orig = os.path.join(out, 'original_person.jpg')

empty = {
    'vis': {'chips': 'gone', 'actions': 'gone', 'progress': 'gone', 'working': 'gone'},
    'text': {'versionText': 'Version 1.0.1'},
}
result = {
    'vis': {'emptyHint': 'gone', 'chips': 'visible', 'actions': 'visible', 'progress': 'gone', 'working': 'gone'},
    'image': {'preview': cut},
    'text': {'versionText': 'Version 1.0.1'},
}
before = {
    'vis': {'emptyHint': 'gone', 'chips': 'visible', 'actions': 'visible', 'progress': 'gone', 'working': 'gone'},
    'image': {'preview': orig},
    'bg': {'chipAfter': '@drawable/bg_chip', 'chipBefore': '@drawable/bg_chip_on'},
    'textColor': {'chipAfter': '@color/muted', 'chipBefore': '@color/red'},
    'text': {'versionText': 'Version 1.0.1'},
}
shots = []
shots.append(R.render(empty, os.path.join(out, 'shot_empty.png')))
shots.append(R.render(result, os.path.join(out, 'shot_result.png')))
shots.append(R.render(before, os.path.join(out, 'shot_before.png')))

imgs = [Image.open(p) for p in shots]
gap = 60
W = sum(i.width for i in imgs) + gap * (len(imgs) + 1)
H = max(i.height for i in imgs) + gap * 2
strip = Image.new('RGB', (W, H), '#F0F0F0')
x = gap
for i in imgs:
    strip.paste(i, (x, gap))
    x += i.width + gap
strip.save(os.path.join(out, 'screens.png'))
print('ok', strip.size)
