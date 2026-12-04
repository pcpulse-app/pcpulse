# Road backgrounds + road picker: executed inside build_html.py after patch_traffic.py.
import io, json, os, sys

ROOT = os.path.expanduser('~/build/mchase')

# ---------------------------------------------------------------- data + helpers
sub("const sound = new SoundManager();", """// ===== الطرق (الخلفيات) =====
const ROADS = __ROADS__;
const ROAD_IMG = {};
for (const rd of ROADS) { const rim = new Image(); rim.src = rd.file; ROAD_IMG[rd.id] = rim; }
let bgOffset = 0;
let roadImgScale = 1;
let roadImgX = 0;
function currentRoad() { return ROADS.find(r => r.id === save.road) || ROADS[0]; }

function renderRoadPick() {
    const wrap = document.getElementById('road-pick');
    if (!wrap) return;
    const btns = wrap.querySelectorAll('.road-btn');
    for (let i = 0; i < btns.length; i++) {
        btns[i].classList.toggle('active', btns[i].getAttribute('data-road') === save.road);
    }
}

function applyRoad(id, redraw) {
    const rd = ROADS.find(r => r.id === id) || ROADS[0];
    save.road = rd.id;
    LANE_COUNT = rd.lanes;
    renderRoadPick();
    if (redraw !== false) {
        try { updateViewportDimensions(); } catch (e) {}
        if (typeof setupDemoScene === 'function' && gameState === 'START') setupDemoScene();
    }
    persist();
}

function drawRoadTiles() {
    const rd = currentRoad();
    const img = ROAD_IMG[rd.id];
    if (!img || !img.complete || !img.naturalWidth) return false;
    const drawW = img.naturalWidth * roadImgScale;
    const tileH = img.naturalHeight * roadImgScale;
    const period = tileH * 2;
    const off = ((bgOffset % period) + period) % period;
    let k = -1;
    while (k * tileH - off < viewHeight) {
        const y = k * tileH - off;
        const flip = (((k % 2) + 2) % 2) === 1;
        if (flip) {
            ctx.save();
            ctx.translate(roadImgX, y + tileH);
            ctx.scale(1, -1);
            ctx.drawImage(img, 0, 0, drawW, tileH);
            ctx.restore();
        } else {
            ctx.drawImage(img, roadImgX, y, drawW, tileH);
        }
        k++;
    }
    return true;
}

const sound = new SoundManager();""", 'roads block')

# ---------------------------------------------------------------- lanes follow the art
sub("const LANE_COUNT = 4;", "let LANE_COUNT = 4;", 'lane count let')

sub("""    const maxRoadWidth = Math.min(viewWidth - 36, 460);
    roadWidth = Math.max(240, maxRoadWidth);
    roadLeft = (viewWidth - roadWidth) / 2;
    laneWidth = roadWidth / LANE_COUNT;""",
"""    // أبعاد الطريق مأخوذة من رسم الخلفية نفسه عشان خطوط الحارات تنطبق على العربيات
    const rd = currentRoad();
    const painted = rd.roadX1 - rd.roadX0;
    let rscale = viewWidth / rd.imgW;
    if (painted * rscale > 460) rscale = 460 / painted;   // على الشاشات العريضة منكبّرش الرسم مش الطريق
    roadImgScale = rscale;
    roadWidth = painted * rscale;
    roadLeft = (viewWidth - roadWidth) / 2;
    roadImgX = roadLeft - rd.roadX0 * rscale;
    laneWidth = roadWidth / LANE_COUNT;""", 'lane geometry from art')

# ---------------------------------------------------------------- draw the tiled art
sub("""function drawRoad() {
    // الخلفية المحيطة بالطريق (منطقة صحراوية/ليلية متدرجة)
    ctx.fillStyle = '#0b1120';
    ctx.fillRect(0, 0, viewWidth, viewHeight);""",
"""function drawRoad() {
    // الخلفية المحيطة بالطريق (منطقة صحراوية/ليلية متدرجة)
    ctx.fillStyle = '#0b1120';
    ctx.fillRect(0, 0, viewWidth, viewHeight);

    // خلفية الطريق المرسومة (مدينة ليل / طريق نهاري) متكررة رأسياً ومتحركة مع السرعة
    if (drawRoadTiles()) return;""", 'draw road tiles')

# ---------------------------------------------------------------- scroll with the game
sub("        roadOffset = (roadOffset + 4.5) % 60;",
    "        roadOffset = (roadOffset + 4.5) % 60;\n        bgOffset += 4.5;", 'menu scroll')
sub("    roadOffset = (roadOffset + currentSpeed) % 60;",
    "    roadOffset = (roadOffset + currentSpeed) % 60;\n    bgOffset = (bgOffset + currentSpeed) % 100000;", 'game scroll')

# ---------------------------------------------------------------- picker markup + css
sub("""            <button id="garage-btn" class="btn-secondary">🛠️ الجراج والتطويرات</button>""",
"""            <button id="garage-btn" class="btn-secondary">🛠️ الجراج والتطويرات</button>
            <div class="road-pick" id="road-pick">
                <span class="road-label">الطريق</span>
                <button class="road-btn" data-road="night">🌃 مدينة ليل</button>
                <button class="road-btn" data-road="day">☀️ طريق نهاري</button>
            </div>""", 'road picker markup')

sub("        #garage-screen .garage-card { background: #0f172a; }",
"""        #garage-screen .garage-card { background: #0f172a; }

        .road-pick { display: flex; gap: 7px; align-items: center; justify-content: center; margin-top: 10px; }
        .road-label { color: #94a3b8; font-weight: 800; font-size: 0.76rem; white-space: nowrap; }
        .road-btn {
            flex: 1 1 0;
            padding: 9px 6px;
            border-radius: 13px;
            border: 1px solid rgba(148, 163, 184, 0.35);
            background: rgba(30, 41, 59, 0.75);
            color: #cbd5e1;
            font-family: inherit;
            font-weight: 800;
            font-size: 0.78rem;
            cursor: pointer;
            -webkit-tap-highlight-color: transparent;
        }
        .road-btn.active { border-color: #38bdf8; background: rgba(56, 189, 248, 0.16); color: #e0f2fe; }
        .road-btn:active { transform: translateY(2px); }""", 'road picker css')

# ---------------------------------------------------------------- saved choice
sub("cars: ['black'], car: 'black' };", "cars: ['black'], car: 'black', road: 'night' };", 'save road default')
sub("        if (o && typeof o.car === 'string' && save.cars.indexOf(o.car) >= 0) save.car = o.car;",
"""        if (o && typeof o.car === 'string' && save.cars.indexOf(o.car) >= 0) save.car = o.car;
        if (o && typeof o.road === 'string' && ROADS.some(r => r.id === o.road)) save.road = o.road;""",
    'load road')

sub("""
loadSave();""", """
loadSave();
setTimeout(function () { applyRoad(save.road, true); }, 0);
document.addEventListener('click', function (ev) {
    const b = ev.target && ev.target.closest ? ev.target.closest('.road-btn') : null;
    if (b) applyRoad(b.getAttribute('data-road'), true);
});""", 'apply saved road')

# ---------------------------------------------------------------- inject roads.json
ROADS = json.load(io.open(os.path.join(ROOT, 'roads.json'), encoding='utf-8'))
for rd in ROADS:
    if not os.path.exists(os.path.join(ROOT, 'assets', rd['file'])):
        print('MISSING ROAD IMAGE:', rd['file']); sys.exit(1)
    if rd['lanes'] != 4:
        print('NOTE: road', rd['id'], 'has', rd['lanes'], 'lanes')
roads_js = '[\n' + ''.join(
    "    { id: '%s', name: '%s', file: '%s', imgW: %d, imgH: %d, roadX0: %d, roadX1: %d, lanes: %d },\n" % (
        rd['id'], rd['name'], rd['file'], rd['imgW'], rd['imgH'], rd['roadX0'], rd['roadX1'], rd['lanes'])
    for rd in ROADS) + ']'
roads_js = roads_js.replace("},\n]", "}\n]")
assert html.count('__ROADS__') == 1, 'roads marker'
html = html.replace('__ROADS__', roads_js)
print('roads:', [(r['id'], r['lanes']) for r in ROADS])
