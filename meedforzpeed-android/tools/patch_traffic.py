# Civilian traffic sprites: executed inside build_html.py after patch_police.py.
import io, json, os, sys

ROOT = os.path.expanduser('~/build/mchase')

sub("""function policeImg(t) { return SPR['p' + policeSpec(t).tier]; }""",
"""function policeImg(t) { return SPR['p' + policeSpec(t).tier]; }

// ===== عربيات المرور العادية =====
const TRAFFIC = __TRAFFIC__;
const TRAFFIC_IMG = {};
for (const tv of TRAFFIC) { const tim = new Image(); tim.src = tv.file; TRAFFIC_IMG[tv.type] = tim; }
function trafficImg(t) { return TRAFFIC_IMG[t] || TRAFFIC_IMG.sedan; }""", 'traffic images')

sub("function drawSpriteCar(img, w, h, isPolice) {",
    "function drawSpriteCar(img, w, h, isPolice, glow) {", 'sprite glow param')
sub("    if (!isPolice) {\n        // هالة خفيفة تحت سيارة اللاعب",
    "    if (!isPolice && glow) {\n        // هالة خفيفة تحت سيارة اللاعب", 'glow only for player')

sub("""    if (isPlayer && spriteReady(playerImg())) {
        drawSpriteCar(playerImg(), width, height, false);""",
"""    if (isPlayer && spriteReady(playerImg())) {
        drawSpriteCar(playerImg(), width, height, false, true);""", 'player glow on')

sub("""    if (isPolice && spriteReady(policeImg(tier))) {
        drawSpriteCar(policeImg(tier), width, height, true);
        ctx.restore();
        return;
    }""",
"""    if (isPolice && spriteReady(policeImg(tier))) {
        drawSpriteCar(policeImg(tier), width, height, true);
        ctx.restore();
        return;
    }
    if (!isPlayer && spriteReady(trafficImg(type))) {
        drawSpriteCar(trafficImg(type), width, height, false, false);
        ctx.restore();
        return;
    }""", 'traffic draw')

sub("const { isPlayer = false, isPolice = false, isTaxi = false, tilt = 0, sirenTimer = 0, tier = 1 } = options;",
    "const { isPlayer = false, isPolice = false, isTaxi = false, tilt = 0, sirenTimer = 0, tier = 1, type = '' } = options;",
    'drawCar type option')

sub("""    for (let enemy of enemies) {
        drawCar(enemy.x, enemy.y, enemy.width, enemy.height, enemy.color, {
            isTaxi: enemy.type === 'taxi'
        });
    }""",
"""    for (let enemy of enemies) {
        drawCar(enemy.x, enemy.y, enemy.width, enemy.height, enemy.color, {
            isTaxi: enemy.type === 'taxi',
            type: enemy.type
        });
    }""", 'traffic draw call')

TRAFFIC = json.load(io.open(os.path.join(ROOT, 'traffic.json'), encoding='utf-8'))
for tv in TRAFFIC:
    if not os.path.exists(os.path.join(ROOT, 'assets', tv['file'])):
        print('MISSING TRAFFIC SPRITE:', tv['file']); sys.exit(1)
traffic_js = '[\n' + ''.join(
    "    { type: '%s', file: '%s' },\n" % (tv['type'], tv['file']) for tv in TRAFFIC) + ']'
traffic_js = traffic_js.replace("},\n]", "}\n]")
assert html.count('__TRAFFIC__') == 1, 'traffic marker'
html = html.replace('__TRAFFIC__', traffic_js)
print('traffic types:', [tv['type'] for tv in TRAFFIC])
