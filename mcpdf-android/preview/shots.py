import os, re, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render as R

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'shots')
os.makedirs(OUT, exist_ok=True)

proc = lambda k: '/tmp/shots/out/doc%d_m0.png' % k
photos = lambda k: '/tmp/shots/src/doc%d.jpg' % k

quads = {}
for line in open('/tmp/shots/log.txt'):
    m = re.match(r'(doc\d)\.jpg.*quad=\((.*?)\) \((.*?)\) \((.*?)\) \((.*?)\)', line)
    if m:
        pts = [tuple(map(float, p.split(','))) for p in m.groups()[1:]]
        quads[m.group(1)] = [c for p in pts for c in p]

shots = []
shots.append(R.render({'text': {'pageCount': '', 'versionText': 'Version 1.0.1'},
                       'vis': {'pageArea': 'gone'}},
                      os.path.join(OUT, '1_main_empty.png'), layout='activity_main'))
shots.append(R.render({'vis': {'emptyHint': 'gone', 'pdfBtn': 'visible'},
                       'text': {'pageCount': '3 pages', 'versionText': 'Version 1.0.1'},
                       'pages': [proc(0), proc(1), proc(2)]},
                      os.path.join(OUT, '2_main_pages.png'), layout='activity_main'))
shots.append(R.render({'image': {'preview': proc(0)},
                       'bg': {'chipColour': '#940000'},
                       'textColor': {'chipColour': '#FFFFFF'}},
                      os.path.join(OUT, '3_crop_preview.png'), layout='activity_crop'))
shots.append(R.render({'vis': {'preview': 'gone', 'cropView': 'visible'},
                       'text': {'adjustBtn': 'Done'},
                       'bg': {'chipColour': '#940000'},
                       'textColor': {'chipColour': '#FFFFFF'},
                       'crop': (photos(0), quads['doc0'])},
                      os.path.join(OUT, '4_crop_adjust.png'), layout='activity_crop'))
shots.append(R.render({'image': {'preview': '/tmp/shots/out/doc2_m2.png'},
                       'bg': {'chipBw': '#940000'},
                       'textColor': {'chipBw': '#FFFFFF'}},
                      os.path.join(OUT, '5_crop_bw.png'), layout='activity_crop'))
print('\n'.join(shots))
