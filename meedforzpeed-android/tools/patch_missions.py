# Daily missions: three a day, seeded from the local date, paying coins the moment they
# complete, with progress kept in the same save blob as coins and cars so it survives
# closing the app. Shown as one slim line in the HUD and a full list behind a pill on
# the start screen.
# Executed inside build_html.py after patch_engine.py.

MISSIONS_CSS = """        /* ===== مهام اليوم ===== */
        #mission-hud {
            position: fixed;
            left: 0;
            right: 0;
            bottom: 6px;
            z-index: 11;
            display: none;
            text-align: center;
            pointer-events: none;
        }
        #mission-hud-text {
            display: inline-block;
            max-width: 100%;
            background: rgba(15, 23, 42, 0.55);
            border: 1px solid rgba(255, 255, 255, 0.12);
            border-radius: 10px;
            padding: 2px 9px;
            font-size: 0.58rem;
            font-weight: 800;
            color: #cbd5e1;
            white-space: nowrap;
            overflow: hidden;
            text-overflow: ellipsis;
        }
        #mission-hud-text.done { color: #86efac; border-color: rgba(74, 222, 128, 0.5); }

        .missions-pill {
            width: 100%;
            margin-top: 8px;
            padding: 8px 12px;
            border-radius: 14px;
            border: 1px solid rgba(148, 163, 184, 0.45);
            background: rgba(15, 23, 42, 0.82);
            color: #e2e8f0;
            font-family: inherit;
            font-weight: 900;
            font-size: 0.8rem;
            display: flex;
            align-items: center;
            justify-content: center;
            gap: 8px;
            cursor: pointer;
            -webkit-tap-highlight-color: transparent;
        }
        .missions-pill:active { transform: translateY(2px); }
        .missions-pill b { color: #38bdf8; }
        .missions-pill.all { border-color: rgba(74, 222, 128, 0.6); color: #86efac; }
        .missions-pill.all b { color: #4ade80; }

        .missions-card { max-height: 82vh; overflow-y: auto; }
        .missions-sub { color: #94a3b8; font-size: 0.74rem; font-weight: 700; margin: -2px 0 14px; }
        .mission-row {
            display: flex;
            align-items: center;
            gap: 10px;
            background: rgba(15, 23, 42, 0.75);
            border: 1px solid rgba(148, 163, 184, 0.28);
            border-radius: 14px;
            padding: 10px 12px;
            margin-bottom: 9px;
        }
        .mission-row.done { border-color: rgba(74, 222, 128, 0.55); background: rgba(22, 101, 52, 0.22); }
        .mission-main { flex: 1; min-width: 0; }
        .mission-text { font-size: 0.82rem; font-weight: 800; color: #f1f5f9; line-height: 1.35; }
        .mission-row.done .mission-text { color: #86efac; }
        .mission-bar { height: 6px; border-radius: 3px; background: #1e293b; margin-top: 7px; overflow: hidden; }
        .mission-bar i { display: block; height: 100%; background: linear-gradient(90deg, #38bdf8, #22d3ee); width: 0%; transition: width 0.25s ease; }
        .mission-row.done .mission-bar i { background: linear-gradient(90deg, #22c55e, #4ade80); }
        .mission-num { font-size: 0.68rem; color: #94a3b8; font-weight: 800; margin-top: 4px; }
        .mission-reward { flex: 0 0 auto; font-size: 0.8rem; font-weight: 900; color: #fbbf24; text-align: center; }
        .mission-reward small { display: block; font-size: 0.6rem; color: #94a3b8; font-weight: 700; }
        .mission-tick { flex: 0 0 auto; color: #4ade80; font-weight: 900; font-size: 1.1rem; }

        #mission-toast {
            position: fixed;
            left: 50%;
            top: 118px;
            transform: translate(-50%, -8px);
            background: linear-gradient(90deg, #16a34a, #22c55e);
            color: #06210f;
            font-weight: 900;
            font-size: 0.8rem;
            padding: 8px 14px;
            border-radius: 14px;
            box-shadow: 0 10px 24px rgba(0, 0, 0, 0.5);
            opacity: 0;
            pointer-events: none;
            transition: opacity 0.25s ease, transform 0.25s ease;
            z-index: 30;
            max-width: 92vw;
            text-align: center;
        }
        #mission-toast.show { opacity: 1; transform: translate(-50%, 0); }
"""

MISSIONS_MARKUP = """    <!-- شاشة مهام اليوم -->
    <div id="missions-screen" class="overlay-screen hidden">
        <div class="modal-card missions-card">
            <h2 class="game-title" style="font-size:1.5rem;">مهام اليوم</h2>
            <p class="missions-sub">تلات مهام كل يوم · المكافأة بتتاخد أول ما المهمة تخلص</p>
            <div id="missions-list"></div>
            <button id="missions-close" class="btn-primary">رجوع</button>
        </div>
    </div>
    <div id="mission-toast"></div>

"""

MISSIONS_JS = r"""
// ===== مهام اليوم =====
// تلات مهام، بتتولد من تاريخ اليوم نفسه، فكل يوم ليه مهامه ونفس المهام طول اليوم.
const MISSION_DEFS = [
    { id: 'coins_run', kind: 'run', unit: 'عملة',  text: function (n) { return 'اجمع ' + n + ' عملة في جولة واحدة'; }, targets: [25, 30, 35], reward: 40 },
    { id: 'cops_run',  kind: 'run', unit: 'دورية', text: function (n) { return 'كسّر ' + n + ' دورية شرطة في جولة واحدة'; }, targets: [2, 3], reward: 50 },
    { id: 'score_run', kind: 'run', unit: 'نقطة',  text: function (n) { return 'اعمل ' + n + ' نقطة في جولة واحدة'; }, targets: [1000, 1500, 2000], reward: 50 },
    { id: 'time_run',  kind: 'run', unit: 'ثانية', text: function (n) { return 'اعيش ' + n + ' ثانية في جولة واحدة'; }, targets: [60, 75, 90], reward: 40 },
    { id: 'dist_day',  kind: 'day', unit: 'كم',    text: function (n) { return 'سوق ' + (n / 1000) + ' كم النهاردة'; }, targets: [3000, 5000, 8000], reward: 45 },
    { id: 'coins_day', kind: 'day', unit: 'عملة',  text: function (n) { return 'اجمع ' + n + ' عملة النهاردة'; }, targets: [80, 120, 160], reward: 60 }
];

let missions = [];
let missionsDay = '';
let missionSaveTick = 0;
let runDist = 0;
let missionToastTimer = 0;
let missionHudOn = false;

function todayKey() {
    const d = new Date();
    const m = d.getMonth() + 1, day = d.getDate();
    return d.getFullYear() + '-' + (m < 10 ? '0' + m : m) + '-' + (day < 10 ? '0' + day : day);
}
function seedFrom(s) {
    let h = 2166136261;
    for (let i = 0; i < s.length; i++) { h ^= s.charCodeAt(i); h = Math.imul(h, 16777619); }
    return h >>> 0;
}
function makeRng(seed) {
    let s = seed >>> 0;
    return function () { s = (Math.imul(s, 1664525) + 1013904223) >>> 0; return s / 4294967296; };
}
function missionDef(id) { return MISSION_DEFS.find(function (d) { return d.id === id; }) || null; }
function missionText(m) { const d = missionDef(m.id); return d ? d.text(m.target) : ''; }

function buildMissions(day) {
    const rng = makeRng(seedFrom('meed-missions-' + day));
    const runs = MISSION_DEFS.filter(function (d) { return d.kind === 'run'; });
    const days = MISSION_DEFS.filter(function (d) { return d.kind === 'day'; });
    const pick = function (arr) { return arr[Math.floor(rng() * arr.length)]; };
    const a = pick(runs);
    let b = pick(runs), guard = 0;
    while (b.id === a.id && guard++ < 20) b = pick(runs);
    const c = pick(days);
    return [a, b, c].map(function (d) {
        const ti = Math.floor(rng() * d.targets.length);
        const t = d.targets[ti];
        // هدف أصعب = مكافأة أكبر
        return { id: d.id, kind: d.kind, target: t, progress: 0, done: false, reward: d.reward + ti * 15 };
    });
}

function cleanMission(x) {
    if (!x || typeof x.id !== 'string' || !missionDef(x.id)) return null;
    const t = Math.max(1, Math.floor(Number(x.target) || 1));
    return {
        id: x.id,
        kind: missionDef(x.id).kind,
        target: t,
        progress: Math.max(0, Math.floor(Number(x.progress) || 0)),
        done: !!x.done,
        reward: Math.max(0, Math.floor(Number(x.reward) || missionDef(x.id).reward))
    };
}

function ensureMissions(force) {
    const day = todayKey();
    if (!force && missionsDay === day && missions.length === 3) return;
    if (!force && save.missions && save.missions.day === day && Array.isArray(save.missions.list) && save.missions.list.length === 3) {
        const list = save.missions.list.map(cleanMission);
        if (list.every(function (x) { return !!x; })) {
            missions = list;
            missionsDay = day;
            renderMissions();
            updateMissionsPill();
            updateMissionHud();
            return;
        }
    }
    missions = buildMissions(day);
    missionsDay = day;
    saveMissions();
    renderMissions();
    updateMissionsPill();
    updateMissionHud();
}

function saveMissions() {
    save.missions = { day: missionsDay, list: missions };
    persist();
}

function missionComplete(m) {
    if (m.done) return;
    m.done = true;
    m.progress = m.target;
    save.coins += m.reward;
    updateCoinsHUD();
    saveMissions();
    showMissionToast('✅ مهمة تمت: ' + missionText(m) + ' — +' + m.reward + ' عملة');
    try { sound.init(); sound.playPickup(760, 1500); } catch (e) {}
    renderMissions();
    updateMissionsPill();
    updateMissionHud();
}

function missionAddCoins(n) {
    for (let i = 0; i < missions.length; i++) {
        const m = missions[i];
        if (m.done || m.id !== 'coins_day') continue;
        m.progress += n;
        if (m.progress >= m.target) missionComplete(m);
        else updateMissionHud();
    }
}

// كل فريم أثناء اللعب: مسافة + تقدّم المهام اللي بتتقاس في الجولة
function missionsFrame(dMeters) {
    if (!missions.length) return;
    runDist += dMeters;
    const vals = {
        coins_run: coinsCollected,
        cops_run: copsDestroyed,
        score_run: Math.floor(score),
        time_run: Math.floor(frameCount / 60)
    };
    for (let i = 0; i < missions.length; i++) {
        const m = missions[i];
        if (m.done) continue;
        if (m.kind === 'run') {
            const v = vals[m.id];
            if (v !== undefined && v > m.progress) {
                m.progress = v;
                if (m.progress >= m.target) missionComplete(m);
            }
        } else if (m.id === 'dist_day') {
            m.progress += dMeters;
            if (m.progress >= m.target) missionComplete(m);
        }
    }
    showMissionHud(true);
    missionSaveTick++;
    if (missionSaveTick >= 600) {
        missionSaveTick = 0;
        saveMissions();
        if (missionsDay !== todayKey()) ensureMissions();
    }
    updateMissionHud();
}

function fmtMissionProgress(m) {
    if (m.id === 'dist_day') {
        const km = Math.min(m.progress, m.target) / 1000;
        return (Math.round(km * 10) / 10) + ' من ' + (m.target / 1000) + ' كم';
    }
    const d = missionDef(m.id);
    const p = Math.min(m.progress, m.target);
    return p + ' من ' + m.target + (d && d.unit ? ' ' + d.unit : '');
}

function showMissionHud(on) {
    if (missionHudOn === on) return;
    missionHudOn = on;
    const wrap = document.getElementById('mission-hud');
    if (wrap) wrap.style.display = on ? 'block' : 'none';
}

function updateMissionHud() {
    const el = document.getElementById('mission-hud-text');
    if (!el || !missions.length) return;
    const open = missions.filter(function (m) { return !m.done; });
    let txt, doneCls = false;
    if (!open.length) {
        txt = '✅ مهام اليوم خلصت — كل التلاتة تمت';
        doneCls = true;
    } else {
        let best = open[0], br = -1;
        for (let i = 0; i < open.length; i++) {
            const r = open[i].progress / open[i].target;
            if (r > br) { br = r; best = open[i]; }
        }
        txt = '🎯 ' + missionText(best) + ' — ' + fmtMissionProgress(best);
    }
    if (el.textContent !== txt) el.textContent = txt;
    el.classList.toggle('done', doneCls);
}

function updateMissionsPill() {
    const btn = document.getElementById('missions-btn');
    const cnt = document.getElementById('missions-count');
    if (!cnt) return;
    const done = missions.filter(function (m) { return m.done; }).length;
    cnt.textContent = done + '/' + missions.length;
    if (btn) btn.classList.toggle('all', missions.length > 0 && done === missions.length);
}

function showMissionToast(text) {
    const el = document.getElementById('mission-toast');
    if (!el) return;
    el.textContent = text;
    el.classList.add('show');
    clearTimeout(missionToastTimer);
    missionToastTimer = setTimeout(function () { el.classList.remove('show'); }, 2400);
}

function renderMissions() {
    const list = document.getElementById('missions-list');
    if (!list) return;
    list.innerHTML = '';
    for (let i = 0; i < missions.length; i++) {
        const m = missions[i];
        const row = document.createElement('div');
        row.className = 'mission-row' + (m.done ? ' done' : '');
        const main = document.createElement('div');
        main.className = 'mission-main';
        const tx = document.createElement('div');
        tx.className = 'mission-text';
        tx.textContent = missionText(m);
        const bar = document.createElement('div');
        bar.className = 'mission-bar';
        const fill = document.createElement('i');
        const pct = Math.max(0, Math.min(100, Math.round(100 * m.progress / m.target)));
        fill.style.width = pct + '%';
        bar.appendChild(fill);
        const num = document.createElement('div');
        num.className = 'mission-num';
        num.textContent = m.done ? 'خلصت' : fmtMissionProgress(m);
        main.appendChild(tx); main.appendChild(bar); main.appendChild(num);
        row.appendChild(main);
        if (m.done) {
            const tick = document.createElement('div');
            tick.className = 'mission-tick';
            tick.textContent = '✓';
            row.appendChild(tick);
        } else {
            const rew = document.createElement('div');
            rew.className = 'mission-reward';
            rew.innerHTML = '🪙 ' + m.reward + '<small>مكافأة</small>';
            row.appendChild(rew);
        }
        list.appendChild(row);
    }
}

const missionsScreen = document.getElementById('missions-screen');
function openMissions() {
    renderMissions();
    missionsScreen.classList.remove('hidden');
    startScreen.classList.add('behind-garage');
    const hudEl = document.getElementById('hud');
    if (hudEl) hudEl.style.visibility = 'hidden';
}
function closeMissions() {
    missionsScreen.classList.add('hidden');
    startScreen.classList.remove('behind-garage');
    const hudEl = document.getElementById('hud');
    if (hudEl) hudEl.style.visibility = '';
}
const missionsBtn = document.getElementById('missions-btn');
if (missionsBtn) missionsBtn.addEventListener('click', function () { try { sound.init(); } catch (e) {} openMissions(); });
const missionsClose = document.getElementById('missions-close');
if (missionsClose) missionsClose.addEventListener('click', closeMissions);

ensureMissions();
"""

sub("        #coins-val { color: #fbbf24; }", MISSIONS_CSS + "\n        #coins-val { color: #fbbf24; }", 'missions css')

sub("""        </div>
    </div>


    <!-- شاشة البداية -->""",
    """        </div>
    </div>

    <div id="mission-hud"><span id="mission-hud-text"></span></div>


    <!-- شاشة البداية -->""", 'mission hud line')

sub("""                <button class="road-btn art-btn" data-road="day" aria-label="طريق نهار"><img src="btn_road_day.png" alt="طريق نهار"></button>
            </div>
        </div>
    </div>""",
    """                <button class="road-btn art-btn" data-road="day" aria-label="طريق نهار"><img src="btn_road_day.png" alt="طريق نهار"></button>
            </div>
            <button id="missions-btn" class="missions-pill" aria-label="مهام اليوم">🎯 مهام اليوم <b id="missions-count">0/3</b></button>
        </div>
    </div>""", 'missions pill')

sub("    <!-- شاشة الجراج -->", MISSIONS_MARKUP + "    <!-- شاشة الجراج -->", 'missions screen')

sub("loadSave();", "loadSave();\n" + MISSIONS_JS, 'missions module')

sub("""        if (o && typeof o.car === 'string' && save.cars.indexOf(o.car) >= 0) save.car = o.car;""",
    """        if (o && typeof o.car === 'string' && save.cars.indexOf(o.car) >= 0) save.car = o.car;
        if (o && o.missions && typeof o.missions.day === 'string' && Array.isArray(o.missions.list)) save.missions = o.missions;""", 'restore missions')

# تقدّم العملة النهاردة
sub("""                runCoins += coinValue();
                updateCoinsHUD();""",
    """                runCoins += coinValue();
                updateCoinsHUD();
                missionAddCoins(1);""", 'coin counts for missions')

# كل فريم في اللعب: مسافة ومهام
sub("    sound.updateEngine(true);",
    """    sound.updateEngine(true);
    missionsFrame(currentSpeed * 0.074);""", 'missions frame')

sub("""function updateHUD() {
    scoreEl.textContent = Math.floor(score);
    updateCoinsHUD();""",
    """function updateHUD() {
    scoreEl.textContent = Math.floor(score);
    updateCoinsHUD();
    updateMissionHud();""", 'mission hud update')

sub("    sound.resetEngine();",
    """    sound.resetEngine();
    runDist = 0;
    ensureMissions();""", 'missions on new run')

sub("    newRecordBadge.style.display = isNewRecord ? 'inline-block' : 'none';",
    """    newRecordBadge.style.display = isNewRecord ? 'inline-block' : 'none';
    saveMissions();
    showMissionHud(false);""", 'save missions at game over')

sub("return !el.closest('button, #start-screen, #gameover-screen, #garage-screen, #hud');",
    "return !el.closest('button, #start-screen, #gameover-screen, #garage-screen, #missions-screen, #hud');",
    'missions screen does not steer')

assert 'MISSION_DEFS' in html and 'missionsFrame(' in html and 'id="mission-hud-text"' in html
assert 'id="missions-btn"' in html and 'id="missions-screen"' in html
