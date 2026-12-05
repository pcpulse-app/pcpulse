import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render as R
OUT = os.path.dirname(os.path.abspath(__file__))
STICK = '/tmp/stick/out/sticker_fit.png'
STICK2 = '/tmp/stick/out/sticker_fill.png'

empty = {'vis': {'preview': 'gone', 'modeRow': 'gone', 'addBtn': 'gone',
                 'secondRow': 'gone', 'hint': 'gone', 'packEmpty': 'visible', 'packRow': 'gone'},
         'text': {'countText': '0 of 30 stickers', 'versionText': 'Version 1.0.0'}}
ready = {'vis': {'emptyHint': 'gone', 'modeRow': 'visible', 'addBtn': 'visible',
                 'secondRow': 'visible', 'hint': 'gone', 'packEmpty': 'gone'},
         'image': {'preview': STICK},
         'bg': {'chipFit': '#940000'}, 'textColor': {'chipFit': '#FFFFFF'},
         'text': {'countText': '3 of 30 stickers', 'versionText': 'Version 1.0.0'},
         'pack': [STICK, STICK2, STICK]}
added = dict(ready)
added['vis'] = dict(ready['vis'])
added['vis']['hint'] = 'visible'
added['text'] = dict(ready['text'])
added['text']['countText'] = '4 of 30 stickers'
added['pack'] = [STICK, STICK2, STICK, STICK2]

outs = []
outs.append(R.render(empty, os.path.join(OUT, 'shot_empty.png'), layout='activity_main'))
outs.append(R.render(ready, os.path.join(OUT, 'shot_ready.png'), layout='activity_main'))
outs.append(R.render(added, os.path.join(OUT, 'shot_pack.png'), layout='activity_main'))
print('\n'.join(outs))
