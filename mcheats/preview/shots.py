import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render as R

APP = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
data = json.load(open(os.path.join(APP, 'assets/cheats.json'), encoding='utf-8'))
import re
def natkey(n):
    return [int(t) if t.isdigit() else t.lower() for t in re.split(r'(\d+)', n)]

games = sorted(data['games'], key=lambda g: natkey(g['name']))
total = sum(len(g['codes']) for g in games)
by = {g['id']: g for g in games}

out = os.path.dirname(os.path.abspath(__file__))
paths = []
paths.append((R.screen_home(len(games), total), 'shot_home.png'))
names = [g['name'] for g in games]
counts = [len(g['codes']) for g in games]
paths.append((R.screen_list_open(names, counts, total), 'shot_list_open.png'))
paths.append((R.screen_game(by['gtasa']), 'shot_gta_sa.png'))
paths.append((R.screen_game(by['cod4']), 'shot_cod4.png'))
paths.append((R.screen_game(by['gta4']), 'shot_gta4.png'))
paths.append((R.screen_game(by['rtcw']), 'shot_rtcw.png'))
paths.append((R.screen_game(by['maxpayne1']), 'shot_maxpayne1.png'))
paths.append((R.screen_game_bottom(by['maxpayne1']), 'shot_maxpayne1_end.png'))
paths.append((R.screen_game_bottom(by['gtasa']), 'shot_gtasa_end.png'))
for img, name in paths:
    p = os.path.join(out, name)
    img.save(p)
    print(p)
