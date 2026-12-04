# Police vehicle tiers: executed inside build_html.py (uses its html/n globals and sub()).
import io, json, os, sys

# ---------------------------------------------------------------- sprites + helpers
sub("""const SPR = { police: new Image() };
SPR.police.src = 'police.png';""",
"""const POLICE = __POLICE__;
const POLICE_POOLS = __POOLS__;
const SPR = {};
for (const pc of POLICE) { const im = new Image(); im.src = pc.src; SPR['p' + pc.tier] = im; }
function policeSpec(t) { return POLICE[Math.min(POLICE.length, Math.max(1, t || 1)) - 1]; }
function policeImg(t) { return SPR['p' + policeSpec(t).tier]; }
function pickPoliceTier() {
    const pool = POLICE_POOLS[Math.min(POLICE_POOLS.length, Math.max(1, wantedLevel)) - 1] || [1];
    return pool[Math.floor(Math.random() * pool.length)];
}""", 'police sprites')

sub("""    if (isPolice && spriteReady(SPR.police)) {
        drawSpriteCar(SPR.police, width, height, true);""",
"""    if (isPolice && spriteReady(policeImg(tier))) {
        drawSpriteCar(policeImg(tier), width, height, true);""", 'police sprite draw')

sub("    const { isPlayer = false, isPolice = false, isTaxi = false, tilt = 0, sirenTimer = 0 } = options;",
    "    const { isPlayer = false, isPolice = false, isTaxi = false, tilt = 0, sirenTimer = 0, tier = 1 } = options;",
    'drawCar tier option')

# ---------------------------------------------------------------- spawn by wanted level
sub("""function spawnPoliceCar() {
    const w = Math.min(44, laneWidth * 0.64);
    const h = w * 1.92;
    let spawnX = player.x;""",
"""function spawnPoliceCar() {
    const tier = pickPoliceTier();
    const spec = policeSpec(tier);
    const w = Math.min(44, laneWidth * 0.64) * spec.wf;
    const h = w / spec.aspect;
    let spawnX = player.x;""", 'spawn size by tier')

sub("""        sirenTimer: Math.random() * 15,
        state: 'CHASING',
        ramCooldown: 210 + Math.random() * 100
    });""",
"""        sirenTimer: Math.random() * 15,
        state: 'CHASING',
        ramCooldown: 210 + Math.random() * 100,
        tier: tier,
        hp: spec.hp,
        speed: spec.speed
    });""", 'spawn entity tier')

sub("""            sirenTimer: 0,
            state: 'CHASING',
            ramCooldown: 120
        }
    ];""",
"""            sirenTimer: 0,
            state: 'CHASING',
            ramCooldown: 120,
            tier: 1,
            hp: policeSpec(1).hp,
            speed: policeSpec(1).speed
        }
    ];""", 'first cop tier')

# ---------------------------------------------------------------- speed by tier
sub("        const trackAgility = 0.02 + wantedLevel * 0.0035;",
    "        const trackAgility = (0.02 + wantedLevel * 0.0035) * (cop.speed || 1);", 'tier agility')
sub("        const verticalSpeed = cop.state === 'RAMMING' ? 0.032 : 0.022;",
    "        const verticalSpeed = (cop.state === 'RAMMING' ? 0.032 : 0.022) * (cop.speed || 1);", 'tier vertical speed')

# ---------------------------------------------------------------- armour: more than one hit
sub("""                createExplosion(cop.x + cop.width / 2, cop.y + cop.height / 2, '#ef4444', 28);
                createExplosion(cop.x + cop.width / 2, cop.y + cop.height / 2, '#3b82f6', 22);
                addFloatingText(cop.x + cop.width / 2, cop.y, 'تحطيم شرطة +100!', '#38bdf8');
                sound.playPoliceCrash();
                screenShake = 10;

                score += 100;
                copsDestroyed++;
                enemies.splice(j, 1);
                policeCars.splice(i, 1);
                policeCooldown = 140;
                copCrashed = true;
                break;""",
"""                createExplosion(cop.x + cop.width / 2, cop.y + cop.height / 2, '#ef4444', 28);
                createExplosion(cop.x + cop.width / 2, cop.y + cop.height / 2, '#3b82f6', 22);
                sound.playPoliceCrash();
                enemies.splice(j, 1);
                cop.hp = (cop.hp || 1) - 1;
                if (cop.hp > 0) {
                    // عربية الشرطة مدرعة: محتاجة أكتر من ضربة
                    addFloatingText(cop.x + cop.width / 2, cop.y, 'درع الشرطة ' + cop.hp, '#fbbf24');
                    score += 40;
                    screenShake = 6;
                    cop.ramCooldown = 90;
                } else {
                    addFloatingText(cop.x + cop.width / 2, cop.y, 'تحطيم شرطة +100!', '#38bdf8');
                    score += 100;
                    copsDestroyed++;
                    policeCars.splice(i, 1);
                    policeCooldown = 140;
                    screenShake = 10;
                }
                copCrashed = true;
                break;""", 'police armour')

# ---------------------------------------------------------------- draw with the right vehicle
sub("""        drawCar(cop.x, cop.y, cop.width, cop.height, '#0f172a', {
            isPolice: true,
            tilt: cop.tilt,
            sirenTimer: cop.sirenTimer
        });""",
"""        drawCar(cop.x, cop.y, cop.width, cop.height, '#0f172a', {
            isPolice: true,
            tilt: cop.tilt,
            sirenTimer: cop.sirenTimer,
            tier: cop.tier || 1
        });""", 'police draw tier')

# ---------------------------------------------------------------- inject police.json
ROOT = os.path.expanduser('~/build/mchase')
_pol = json.load(io.open(os.path.join(ROOT, 'police.json'), encoding='utf-8'))
POLICE = _pol['vehicles']
POLICE.sort(key=lambda x: x['tier'])
for pc in POLICE:
    if not os.path.exists(os.path.join(ROOT, 'assets', pc['file'])):
        print('MISSING POLICE SPRITE:', pc['file']); sys.exit(1)
police_js = '[\n' + ''.join(
    "    { tier: %d, src: '%s', hp: %d, speed: %s, wf: %s, aspect: %s },\n" % (
        pc['tier'], pc['file'], pc['hp'], pc['speed'], pc['wf'], pc['aspect'])
    for pc in POLICE) + ']'
police_js = police_js.replace("},\n]", "}\n]")
pools_js = '[' + ', '.join('[' + ','.join(str(t) for t in pool) + ']'
                           for pool in _pol['pools']) + ']'
assert html.count('__POLICE__') == 1 and html.count('__POOLS__') == 1, 'police markers'
html = html.replace('__POLICE__', police_js).replace('__POOLS__', pools_js)
print('police tiers:', [(p['tier'], p['hp'], p['speed']) for p in POLICE])
