import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render as R
OUT = os.path.dirname(os.path.abspath(__file__))

raw = open('/tmp/art/gnu.txt', encoding='utf-8').read()
title, body = raw.split('\n----\n', 1)
body = ' '.join(body.split())
# take a readable slice ending at a sentence
cut = body[:640]
cut = cut[:cut.rfind('. ') + 1]

empty = {'vis': {'savedRow': 'gone', 'savedEmpty': 'visible'}}

loaded = {'vis': {'savedRow': 'gone', 'savedEmpty': 'visible'},
          'text': {'artTitle': title, 'artBody': cut, 'wordsText': '3,120 words',
                   'statusText': 'Ready. gnu.org, about 17 min of listening.',
                   'urlInput': 'https://www.gnu.org/philosophy/free-sw.en.html'}}

playing = {'vis': {'savedRow': 'visible', 'savedEmpty': 'gone'},
           'text': {'artTitle': title, 'artBody': cut, 'wordsText': '3,120 words',
                    'statusText': 'Reading 12 of 116.',
                    'urlInput': 'https://www.gnu.org/philosophy/free-sw.en.html',
                    'playBtn': 'Pause', 'speedBtn': '1.25x'},
           'highlight': {'artBody': 3},
           'saved': ['What is Free Sof...', 'Cairo - Wikipedia']}

outs = []
outs.append(R.render(empty, os.path.join(OUT, 'shot_empty.png')))
outs.append(R.render(loaded, os.path.join(OUT, 'shot_loaded.png')))
outs.append(R.render(playing, os.path.join(OUT, 'shot_playing.png')))
print('\n'.join(outs))
