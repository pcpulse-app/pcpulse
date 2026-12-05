import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render as R
OUT = os.path.dirname(os.path.abspath(__file__))

empty = {'vis': {'fileName': 'gone', 'fileDetails': 'gone', 'runBtn': 'gone',
                 'shareBtn': 'gone', 'progress': 'gone', 'resultText': 'gone'},
         'text': {'versionText': 'Version 1.0.0'}}
chosen = {'vis': {'fileName': 'visible', 'fileDetails': 'visible', 'runBtn': 'visible',
                  'emptyHint': 'gone', 'shareBtn': 'gone', 'progress': 'gone', 'resultText': 'gone'},
          'text': {'fileName': 'VID_20261204_181233.mp4',
                   'fileDetails': '248.6 MB · 4:12 · 3840x2160',
                   'versionText': 'Version 1.0.0'}}
done = {'vis': {'fileName': 'visible', 'fileDetails': 'visible', 'runBtn': 'visible',
                'emptyHint': 'gone', 'shareBtn': 'visible', 'progress': 'gone', 'resultText': 'visible'},
        'text': {'fileName': 'VID_20261204_181233.mp4',
                 'fileDetails': '248.6 MB · 4:12 · 3840x2160',
                 'resultText': '248.6 MB to 14.8 MB',
                 'versionText': 'Version 1.0.0'},
        'bg': {'chip15': '#940000'}, 'textColor': {'chip15': '#FFFFFF'}}
outs = []
outs.append(R.render(empty, os.path.join(OUT, 'shot_empty.png'), layout='activity_main'))
outs.append(R.render(chosen, os.path.join(OUT, 'shot_chosen.png'), layout='activity_main'))
outs.append(R.render(done, os.path.join(OUT, 'shot_done.png'), layout='activity_main'))
print('\n'.join(outs))
