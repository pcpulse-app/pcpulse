# Move the sound button into the top HUD row: executed inside build_html.py last,
# right after patch_alert.py. The sub-hud row that used to hold the chase alert
# and the button sat on top of the stat boxes, so the button now rides in the
# HUD row itself and can never overlap a counter.

import re

btn = re.search(r'<button id="mute-btn".*?</button>', html, re.S)
assert btn, 'mute button not found'
btn = btn.group(0)

block_start = html.index('    <!-- شريط تنبيه الشرطة وزر الصوت -->\n    <div id="sub-hud">\n')
block_end = html.index(btn, block_start) + len(btn)
tail = '\n    </div>\n'
assert html[block_end:block_end + len(tail)] == tail, 'sub-hud tail mismatch'
html = html[:block_start] + html[block_end + len(tail):]

hud_close = """            <span class="stat-value" id="coins-val">0</span>
        </div>
    </div>
"""
assert hud_close in html, 'hud close anchor missing'
html = html.replace(hud_close, """            <span class="stat-value" id="coins-val">0</span>
        </div>
        <div id="hud-mute">
""" + btn + """
        </div>
    </div>
""", 1)

sub("""        /* شريط الأدوات الفرعي (تنبيه الشرطة + الصوت + النيترو) */
        #sub-hud {
            position: fixed;
            top: 68px;
            left: 50%;
            transform: translateX(-50%);
            width: 100%;
            max-width: 540px;
            z-index: 10;
            display: flex;
            justify-content: space-between;
            align-items: center;
            padding: 0 14px;
            pointer-events: none;
        }
""", """        /* زر الصوت جوه صف العدادات */
        #hud-mute {
            flex: 0 0 auto;
            display: flex;
            align-items: center;
            pointer-events: auto;
        }
""", 'sub-hud css -> hud-mute')

sub("""        /* زر الصوت لوحده بعد ما شلنا تنبيه المطاردة */
        #sub-hud { justify-content: flex-end; }
""", '', 'sub-hud override css')

assert 'sub-hud' not in html, 'sub-hud leftovers'
assert html.count('id="mute-btn"') == 1, 'mute button count'
