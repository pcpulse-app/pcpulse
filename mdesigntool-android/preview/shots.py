import os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render as R
OUT = os.path.dirname(os.path.abspath(__file__))

PSD = '/tmp/psd/decoded_poster_psd.png'      # real output of DesignCore on poster.psd
AI = '/tmp/psd/ai_page-1.png'                # page 1 of poster.ai (stands in for PdfRenderer)

empty = {'vis': {'recentRow': 'gone', 'recentEmpty': 'visible', 'preview': 'gone', 'emptyHint': 'visible'},
         'text': {'kindText': 'no file', 'infoText': 'Ready.'}}

psd = {'vis': {'recentRow': 'visible', 'recentEmpty': 'gone', 'preview': 'visible', 'emptyHint': 'gone'},
       'image': {'preview': PSD},
       'text': {'kindText': 'PSD',
                'infoText': 'poster.psd  ·  1200 x 1600  ·  RGB, 8-bit, RLE  ·  275 KB'},
       'recent': ['poster.psd', 'brand-01.psd', 'cover.ai']}

ai = {'vis': {'recentRow': 'visible', 'recentEmpty': 'gone', 'preview': 'visible', 'emptyHint': 'gone'},
      'image': {'preview': AI},
      'text': {'kindText': 'AI',
               'infoText': 'poster.ai  ·  PDF-compatible Illustrator file  ·  1 page  ·  page 1  ·  44 KB'},
      'recent': ['poster.ai', 'poster.psd', 'brand-01.psd']}

outs = []
outs.append(R.render(empty, os.path.join(OUT, 'shot_empty.png')))
outs.append(R.render(psd, os.path.join(OUT, 'shot_psd.png')))
outs.append(R.render(ai, os.path.join(OUT, 'shot_ai.png')))
print('\n'.join(outs))
