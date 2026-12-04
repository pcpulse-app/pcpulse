# Direct touch steering: the finger is the steering wheel. Removes the arrow button
# row and the code that bound it. Executed inside build_html.py last.
import re

# 1) the button row markup
html, n = re.subn(r'\n    <!-- أزرار التحكم باللمس للهواتف والماوس -->\n    <div id="touch-controls">.*?\n    </div>\n\n<script>',
                  '\n\n<script>', html, count=1, flags=re.S)
assert n == 1, 'touch controls markup not found'

# 2) their css
html, n = re.subn(r'\n        /\* أزرار التحكم باللمس في أسفل الشاشة \*/.*?\n        \.touch-btn\.brake-btn:active, \.touch-btn\.brake-btn\.active \{.*?\n        \}\n',
                  '\n', html, count=1, flags=re.S)
assert n == 1, 'touch controls css not found'

# 3) the button binding code
html, n = re.subn(r'function bindTouchButton\(btnId, keyName\) \{.*?\nbindTouchButton\(\'btn-down\', \'down\'\);\n',
                  '', html, count=1, flags=re.S)
assert n == 1, 'bindTouchButton not found'

# 4) the finger steering itself
sub("const keys = { left: false, right: false, up: false, down: false };",
"""const keys = { left: false, right: false, up: false, down: false };

// ===== التحكم باللمس: صباعك هو الدركسيون =====
let touchDrag = null;
let touchBoost = false;
let touchBrake = false;

function touchAllowed(el) {
    if (!el || !el.closest) return true;
    return !el.closest('button, #start-screen, #gameover-screen, #garage-screen, #hud');
}

function touchStart(e) {
    if (gameState !== 'PLAYING' || touchDrag) return;
    if (!touchAllowed(e.target)) return;
    touchDrag = { id: e.pointerId, x0: e.clientX, y0: e.clientY, carX0: player.x, lastX: e.clientX };
    player.vx = 0;
    keys.left = false;
    keys.right = false;
    touchBoost = false;
    touchBrake = false;
    e.preventDefault();
}

function touchMove(e) {
    if (!touchDrag || e.pointerId !== touchDrag.id) return;
    const dx = e.clientX - touchDrag.x0;
    const dy = e.clientY - touchDrag.y0;
    // العربية تحت الصباع بالظبط: نفس المسافة اللي صباعك اتحركها
    player.x = touchDrag.carX0 + dx;
    player.vx = 0;
    clampCarToRoad(player);
    const step = e.clientX - touchDrag.lastX;
    touchDrag.lastX = e.clientX;
    player.tilt = Math.max(-0.22, Math.min(0.22, player.tilt * 0.55 + step * 0.03));
    // سحب لفوق = تسريع، لتحت = فرملة، من غير ما العربية تتحرك عمودياً
    touchBoost = dy < -45;
    touchBrake = dy > 45;
    e.preventDefault();
}

function touchEnd(e) {
    if (!touchDrag || e.pointerId !== touchDrag.id) return;
    touchDrag = null;
    touchBoost = false;
    touchBrake = false;
}

window.addEventListener('pointerdown', touchStart, { passive: false });
window.addEventListener('pointermove', touchMove, { passive: false });
window.addEventListener('pointerup', touchEnd);
window.addEventListener('pointercancel', touchEnd);""", 'touch steering')

# 5) boost / brake now come from the finger too
sub("""    if (nitroTimer > 0) {
        targetSpeed = baseSpeed * 1.65;
    } else if (keys.up) {
        targetSpeed = baseSpeed * 1.4;
    } else if (keys.down) {
        targetSpeed = baseSpeed * 0.62;
    }""",
"""    if (nitroTimer > 0) {
        targetSpeed = baseSpeed * 1.65;
    } else if (keys.up || touchBoost) {
        targetSpeed = baseSpeed * 1.4;
    } else if (keys.down || touchBrake) {
        targetSpeed = baseSpeed * 0.62;
    }""", 'touch boost brake')

# 6) the start-screen hints
sub("""                <div class="guide-row">
                    <span>التوجيه يميناً ويساراً</span>
                    <span><span class="key-badge">◄</span> <span class="key-badge">►</span> أو <span class="key-badge">A</span> <span class="key-badge">D</span></span>
                </div>
                <div class="guide-row">
                    <span>السرعة والفرملة</span>
                    <span><span class="key-badge">▲</span> <span class="key-badge">▼</span> أو <span class="key-badge">W</span> <span class="key-badge">S</span></span>
                </div>""",
"""                <div class="guide-row">
                    <span>التوجيه</span>
                    <span>اسحب صباعك يمين وشمال</span>
                </div>
                <div class="guide-row">
                    <span>السرعة والفرملة</span>
                    <span>اسحب لفوق تسريع · لتحت فرملة</span>
                </div>""", 'start screen hints')


sub("const ids = ['start-screen', 'gameover-screen', 'hud', 'touch-controls'];",
    "const ids = ['start-screen', 'gameover-screen', 'hud'];", 'behindGarage ids')

assert 'touch-controls' not in html, 'controls markup left'
assert 'bindTouchButton' not in html, 'button binding left'
