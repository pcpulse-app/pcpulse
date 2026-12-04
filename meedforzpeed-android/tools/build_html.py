import io, os, re, sys

SRC = '/downloads/file-e61314fe.html'
OUT = os.path.expanduser('~/build/mchase/assets/index.html')

html = io.open(SRC, encoding='utf-8').read()
n = 0

def sub(old, new, why):
    global html, n
    if old not in html:
        print('MISSING ANCHOR:', why)
        sys.exit(1)
    html = html.replace(old, new, 1)
    n += 1

def resub(pattern, new, why):
    global html, n
    newhtml, k = re.subn(pattern, new, html, count=1, flags=re.S)
    if k != 1:
        print('MISSING REGEX:', why)
        sys.exit(1)
    html = newhtml
    n += 1

# ---------------------------------------------------------------- font
sub('<link href="https://fonts.googleapis.com/css2?family=Cairo:wght@600;800;900&display=swap" rel="stylesheet">',
    """<style>
        @font-face {
            font-family: 'Cairo';
            src: url('cairo.ttf') format('truetype');
            font-weight: 200 1000;
            font-style: normal;
            font-display: block;
        }
    </style>""", 'font link')

# ---------------------------------------------------------------- extra css
sub('    </style>\n</head>', """        #coins-val { color: #fbbf24; }

        .btn-secondary {
            width: 100%;
            margin-top: 10px;
            padding: 13px 18px;
            border-radius: 16px;
            border: 1px solid rgba(148, 163, 184, 0.45);
            background: rgba(30, 41, 59, 0.9);
            color: #e2e8f0;
            font-family: inherit;
            font-weight: 800;
            font-size: 0.95rem;
            cursor: pointer;
            -webkit-tap-highlight-color: transparent;
        }

        .btn-secondary:active { transform: translateY(2px); background: #334155; }

        .garage-card { max-height: 88vh; overflow-y: auto; }
        .garage-coins {
            text-align: center;
            font-weight: 800;
            color: #fbbf24;
            font-size: 1.05rem;
            margin: 4px 0 14px;
        }
        .garage-coins small { color: #94a3b8; font-weight: 700; }

        .title-car { display: block; margin: 0 auto 4px; height: 84px; width: auto; padding: 6px 16px 12px; border-radius: 20px; background: radial-gradient(ellipse 62% 58% at 50% 60%, rgba(56, 189, 248, 0.30), rgba(56, 189, 248, 0.05) 62%, rgba(56, 189, 248, 0) 78%); filter: drop-shadow(0 6px 14px rgba(56, 189, 248, 0.30)); }
        .game-tagline { color: #94a3b8; font-weight: 800; font-size: 0.95rem; margin: -8px 0 12px; }

        #garage-screen { background: #090d16; backdrop-filter: none; -webkit-backdrop-filter: none; }
        .overlay-screen.behind-garage { opacity: 0; visibility: hidden; pointer-events: none; }
        .section-title {
            font-weight: 800;
            font-size: 0.9rem;
            color: #cbd5e1;
            margin: 6px 2px 8px;
        }

        #car-grid {
            display: flex;
            flex-wrap: wrap;
            justify-content: center;
            gap: 8px;
            margin-bottom: 14px;
        }
        #car-grid .car-card { flex: 0 0 calc((100% - 8px) / 2); }

        .car-card {
            background: rgba(30, 41, 59, 0.9);
            border: 1px solid rgba(148, 163, 184, 0.25);
            border-radius: 14px;
            padding: 8px 3px 6px;
            text-align: center;
            cursor: pointer;
            -webkit-tap-highlight-color: transparent;
        }

        .car-card.selected {
            border-color: #38bdf8;
            background: rgba(56, 189, 248, 0.14);
            box-shadow: 0 6px 16px rgba(56, 189, 248, 0.22);
        }

        .car-card:active { transform: translateY(2px); }

        .car-card img {
            height: 104px;
            width: auto;
            max-width: 100%;
            display: block;
            margin: 0 auto 6px;
        }

        .car-name {
            font-size: 0.68rem;
            font-weight: 800;
            color: #cbd5e1;
            line-height: 1.25;
            min-height: 2.4em;
        }

        .car-state { font-size: 0.66rem; font-weight: 800; margin-top: 2px; }
        .car-state.sel { color: #38bdf8; }
        .car-state.own { color: #4ade80; }
        .car-state.price { color: #fbbf24; }

        #garage-msg { min-height: 16px; text-align: center; font-size: 0.76rem; font-weight: 800; color: #fca5a5; margin: 0 0 6px; }
        #garage-close { position: sticky; bottom: 0; margin-top: 12px; box-shadow: 0 -14px 22px rgba(15, 23, 42, 0.95); }
        #garage-screen .garage-card { background: #0f172a; }

        .up-row {
            display: flex;
            align-items: center;
            gap: 10px;
            background: rgba(15, 23, 42, 0.75);
            border: 1px solid rgba(148, 163, 184, 0.28);
            border-radius: 16px;
            padding: 10px 12px;
            margin-bottom: 9px;
        }
        .up-main { flex: 1; min-width: 0; }
        .up-name { font-weight: 900; font-size: 0.98rem; color: #f1f5f9; }
        .up-desc { font-size: 0.72rem; color: #94a3b8; font-weight: 600; margin-top: 2px; }
        .up-level { font-size: 0.8rem; color: #38bdf8; letter-spacing: 2px; margin-top: 4px; }
        .up-buy {
            flex: 0 0 auto;
            min-width: 82px;
            padding: 10px 8px;
            border-radius: 13px;
            border: none;
            background: #fbbf24;
            color: #1e293b;
            font-family: inherit;
            font-weight: 900;
            font-size: 0.86rem;
            cursor: pointer;
            -webkit-tap-highlight-color: transparent;
        }
        .up-buy:active { transform: translateY(2px); }
        .up-buy.off { background: #334155; color: #94a3b8; }
    </style>
</head>""", 'css block')

# ---------------------------------------------------------------- hud coins
sub("""        <div class="stat-box">
            <span class="stat-label">أعلى نتيجة</span>
            <span class="stat-value" id="highscore-val">0</span>
        </div>
    </div>""", """        <div class="stat-box">
            <span class="stat-label">أعلى نتيجة</span>
            <span class="stat-value" id="highscore-val">0</span>
        </div>
        <div class="stat-box">
            <span class="stat-label">العملات</span>
            <span class="stat-value" id="coins-val">0</span>
        </div>
    </div>""", 'hud coins')

# ---------------------------------------------------------------- start screen
sub('<button id="start-btn" class="btn-primary">ابدأ المطاردة الآن</button>',
    """<div class="garage-coins">🪙 <strong id="start-coins">0</strong> عملة <small>· مستوى السيارة</small> <strong id="start-level">0</strong></div>
            <button id="start-btn" class="btn-primary">ابدأ المطاردة الآن</button>
            <button id="garage-btn" class="btn-secondary">🛠️ الجراج والتطويرات</button>""", 'start button')

# ---------------------------------------------------------------- game over screen
sub("""                <div class="result-item">
                    <span style="color:#94a3b8;">العملات المجمعة:</span>
                    <strong id="final-coins" style="color:#fbbf24;">0</strong>
                </div>""", """                <div class="result-item">
                    <span style="color:#94a3b8;">العملات المجمعة:</span>
                    <strong id="final-coins" style="color:#fbbf24;">0</strong>
                </div>
                <div class="result-item">
                    <span style="color:#94a3b8;">رصيدك الآن:</span>
                    <strong id="final-wallet" style="color:#fbbf24;">0</strong>
                </div>""", 'final coins row')

sub('<button id="restart-btn" class="btn-primary">العب مرة أخرى</button>',
    """<button id="restart-btn" class="btn-primary">العب مرة أخرى</button>
            <button id="garage-btn2" class="btn-secondary">🛠️ الجراج والتطويرات</button>""", 'restart button')

# ---------------------------------------------------------------- garage markup
sub('    <!-- أزرار التحكم باللمس للهواتف والماوس -->', """    <!-- شاشة الجراج -->
    <div id="garage-screen" class="overlay-screen hidden">
        <div class="modal-card garage-card">
            <h2 class="game-title" style="font-size:1.5rem;">الجراج</h2>
            <div class="garage-coins">🪙 <strong id="garage-coins">0</strong> عملة <small>· مستوى السيارة</small> <strong id="garage-level">0</strong></div>
            <div class="section-title">السيارات</div>
            <div id="car-grid"></div>
            <div class="section-title">التطويرات</div>
            <div id="garage-msg"></div>
            <div id="garage-list"></div>
            <button id="garage-close" class="btn-primary">رجوع</button>
        </div>
    </div>

    <!-- أزرار التحكم باللمس للهواتف والماوس -->""", 'garage markup')

# ---------------------------------------------------------------- save + upgrades js
sub('const sound = new SoundManager();', """const sound = new SoundManager();

// ===== الحفظ والعملات والتطويرات =====
const SAVE_KEY = 'chaseSaveV1';
const UPGRADES = [
    { id: 'speed',    name: 'السرعة القصوى',    desc: '+5% سرعة لكل مستوى',            costs: [30, 70, 140, 260, 450], max: 5 },
    { id: 'handling', name: 'التحكم والمراوغة', desc: '+8% استجابة للتوجيه',            costs: [25, 60, 120, 220, 380], max: 5 },
    { id: 'nitro',    name: 'النيترو',          desc: '+0.6 ثانية نيترو لكل مستوى',     costs: [40, 90, 180, 320],      max: 4 },
    { id: 'magnet',   name: 'مغناطيس العملات',  desc: 'يجذب العملات من مسافة أكبر',      costs: [35, 80, 160, 300],      max: 4 },
    { id: 'value',    name: 'قيمة العملة',      desc: '+1 عملة لكل عملة تلتقطها',       costs: [50, 120, 250, 480],     max: 4 }
];
let save = { coins: 0, up: { speed: 0, handling: 0, nitro: 0, magnet: 0, value: 0 }, cars: ['black'], car: 'black' };
let runCoins = 0;

function loadSave() {
    try {
        const raw = localStorage.getItem(SAVE_KEY);
        if (!raw) return;
        const o = JSON.parse(raw);
        if (o && typeof o.coins === 'number' && isFinite(o.coins)) save.coins = Math.max(0, Math.floor(o.coins));
        if (o && o.up) for (const u of UPGRADES) {
            const v = Math.floor(Number(o.up[u.id]) || 0);
            save.up[u.id] = Math.min(u.max, Math.max(0, v));
        }
        if (o && Array.isArray(o.cars)) {
            const owned = ['black'];
            for (const id of o.cars) if (CARS.some(c => c.id === id) && owned.indexOf(id) < 0) owned.push(id);
            save.cars = owned;
        }
        if (o && typeof o.car === 'string' && save.cars.indexOf(o.car) >= 0) save.car = o.car;
    } catch (e) {}
}
function persist() {
    try { localStorage.setItem(SAVE_KEY, JSON.stringify(save)); } catch (e) {}
}
function upLevel(id) { return save.up[id] || 0; }
function upCost(u) { const l = upLevel(u.id); return l >= u.max ? -1 : u.costs[l]; }
function totalUpgrades() { let t = 0; for (const u of UPGRADES) t += upLevel(u.id); return t; }
function speedMul() { return 1 + 0.05 * upLevel('speed'); }
function handleMul() { return 1 + 0.08 * upLevel('handling'); }
function nitroFrames() { return 150 + 35 * upLevel('nitro'); }
function magnetPad() { return 12 * upLevel('magnet'); }
function coinValue() { return 1 + upLevel('value'); }

// ===== السيارات =====
const CARS = __CARS__;
const CAR_IMG = {};
for (const c of CARS) { const im = new Image(); im.src = c.src; CAR_IMG[c.id] = im; }

function playerImg() { return CAR_IMG[save.car] || CAR_IMG.black; }

function syncTitleCar() {
    const el = document.getElementById('title-car');
    if (el) {
        const c = CARS.find(x => x.id === save.car) || CARS[0];
        if (el.getAttribute('src') !== c.src) el.setAttribute('src', c.src);
    }
}

let garageMsgTimer = 0;
function garageMsg(text) {
    const el = document.getElementById('garage-msg');
    if (!el) return;
    el.textContent = text;
    clearTimeout(garageMsgTimer);
    garageMsgTimer = setTimeout(function () { el.textContent = ''; }, 1800);
}

function pickCar(id) {
    const c = CARS.find(x => x.id === id);
    if (!c) return;
    if (save.cars.indexOf(id) >= 0) {
        save.car = id;
        persist();
        renderCars();
        updateCoinsHUD();
        return;
    }
    if (save.coins < c.price) {
        garageMsg('محتاج ' + (c.price - save.coins) + ' عملة كمان');
        return;
    }
    save.coins -= c.price;
    save.cars.push(id);
    save.car = id;
    persist();
    renderCars();
    updateCoinsHUD();
}

function renderCars() {
    const grid = document.getElementById('car-grid');
    if (!grid) return;
    grid.innerHTML = '';
    for (const c of CARS) {
        const owned = save.cars.indexOf(c.id) >= 0;
        const sel = save.car === c.id;
        const el = document.createElement('div');
        el.className = 'car-card' + (sel ? ' selected' : '');
        const img = document.createElement('img');
        img.src = c.src;
        img.alt = '';
        const nm = document.createElement('div');
        nm.className = 'car-name';
        nm.textContent = c.name;
        const st = document.createElement('div');
        st.className = 'car-state ' + (sel ? 'sel' : owned ? 'own' : 'price');
        st.textContent = sel ? 'مُختارة' : owned ? 'اختيار' : '🪙 ' + c.price;
        el.appendChild(img);
        el.appendChild(nm);
        el.appendChild(st);
        el.addEventListener('click', function () { pickCar(c.id); });
        grid.appendChild(el);
    }
}

function updateCoinsHUD() {
    const total = save.coins + runCoins;
    const set = (id, v) => { const el = document.getElementById(id); if (el) el.textContent = v; };
    set('coins-val', total);
    set('garage-coins', save.coins);
    set('start-coins', save.coins);
    set('garage-level', totalUpgrades());
    set('start-level', totalUpgrades());
    syncTitleCar();
}

loadSave();""", 'save block')

# ---------------------------------------------------------------- startGame wiring
sub("""    baseSpeed = 6;
    currentSpeed = baseSpeed;""", """    baseSpeed = 6 * speedMul();
    currentSpeed = baseSpeed;
    runCoins = 0;
    updateCoinsHUD();""", 'startGame speed')

# ---------------------------------------------------------------- speed curve
sub('    baseSpeed = 6 + Math.min(8.5, score / 420);',
    '    baseSpeed = (6 + Math.min(8.5, score / 420)) * speedMul();', 'speed curve')

# ---------------------------------------------------------------- handling
sub('    const moveAccel = 0.9;', '    const moveAccel = 0.9 * handleMul();', 'handling')

# ---------------------------------------------------------------- nitro duration
sub('                nitroTimer = 150;', '                nitroTimer = nitroFrames();', 'nitro frames')

# ---------------------------------------------------------------- coin pickup
sub("""                score += 25;
                coinsCollected++;""", """                score += 25;
                coinsCollected++;
                runCoins += coinValue();
                updateCoinsHUD();""", 'coin pickup')

# ---------------------------------------------------------------- magnet
sub('        if (Math.hypot(distX, distY) < p.radius + player.width * 0.58) {',
    '        if (Math.hypot(distX, distY) < p.radius + player.width * 0.58 + magnetPad()) {', 'magnet')

# ---------------------------------------------------------------- bank at game over
sub('    finalCoinsEl.textContent = coinsCollected;', """    finalCoinsEl.textContent = coinsCollected;
    save.coins += runCoins;
    runCoins = 0;
    persist();
    updateCoinsHUD();
    const walletEl = document.getElementById('final-wallet');
    if (walletEl) walletEl.textContent = save.coins;""", 'bank coins')

# ---------------------------------------------------------------- keep hud coins live
sub('function updateHUD() {\n    scoreEl.textContent = Math.floor(score);',
    'function updateHUD() {\n    scoreEl.textContent = Math.floor(score);\n    updateCoinsHUD();', 'hud update')

# ---------------------------------------------------------------- underglow for upgrades
sub("""    if (gameState !== 'GAMEOVER') {
        drawCar(player.x, player.y, player.width, player.height, player.color, {
            isPlayer: true,
            tilt: player.tilt
        });
    }""", """    if (gameState !== 'GAMEOVER') {
        drawPlayerGlow();
        drawCar(player.x, player.y, player.width, player.height, player.color, {
            isPlayer: true,
            tilt: player.tilt
        });
    }""", 'player glow call')

# ---------------------------------------------------------------- garage + glow functions
sub('// --- حلقة التشغيل الرئيسية ---', """// --- إضاءة أسفل السيارة تكبر مع التطويرات ---
function drawPlayerGlow() {
    const lvl = totalUpgrades();
    if (lvl <= 0) return;
    const cx = player.x + player.width / 2;
    const cy = player.y + player.height / 2;
    const colors = ['#38bdf8', '#22d3ee', '#a78bfa', '#f472b6'];
    const col = colors[Math.min(colors.length - 1, Math.floor(lvl / 5))];
    const r = player.width * (0.9 + Math.min(0.6, lvl * 0.04));
    ctx.save();
    ctx.globalAlpha = 0.42;
    const grad = ctx.createRadialGradient(cx, cy, 2, cx, cy, r);
    grad.addColorStop(0, col);
    grad.addColorStop(1, 'rgba(0,0,0,0)');
    ctx.fillStyle = grad;
    ctx.beginPath();
    ctx.arc(cx, cy, r, 0, Math.PI * 2);
    ctx.fill();
    ctx.restore();
}

// --- الجراج والتطويرات ---
const garageScreen = document.getElementById('garage-screen');

function behindGarage(on) {
    const ids = ['start-screen', 'gameover-screen', 'hud', 'touch-controls'];
    for (const id of ids) {
        const el = document.getElementById(id);
        if (!el) continue;
        if (on) { el.classList.add('behind-garage'); el.style.display = 'none'; }
        else { el.classList.remove('behind-garage'); el.style.display = ''; }
    }
}

function openGarage() {
    renderGarage();
    behindGarage(true);
    garageScreen.classList.remove('hidden');
}

function closeGarage() {
    garageScreen.classList.add('hidden');
    behindGarage(false);
}

function levelPips(level, max) {
    let s = '';
    for (let i = 0; i < max; i++) s += i < level ? '●' : '○';
    return s;
}

function renderGarage() {
    const list = document.getElementById('garage-list');
    if (!list) return;
    list.innerHTML = '';
    for (const u of UPGRADES) {
        const lvl = upLevel(u.id);
        const cost = upCost(u);
        const can = cost > 0 && save.coins >= cost;
        const row = document.createElement('div');
        row.className = 'up-row';
        const main = document.createElement('div');
        main.className = 'up-main';
        const nm = document.createElement('div');
        nm.className = 'up-name';
        nm.textContent = u.name;
        const ds = document.createElement('div');
        ds.className = 'up-desc';
        ds.textContent = u.desc;
        const lv = document.createElement('div');
        lv.className = 'up-level';
        lv.textContent = levelPips(lvl, u.max);
        main.appendChild(nm);
        main.appendChild(ds);
        main.appendChild(lv);
        const btn = document.createElement('button');
        btn.className = 'up-buy' + (can ? '' : ' off');
        btn.textContent = cost < 0 ? 'أقصى مستوى' : '🪙 ' + cost;
        btn.disabled = !can;
        btn.addEventListener('click', () => buyUpgrade(u.id));
        row.appendChild(main);
        row.appendChild(btn);
        list.appendChild(row);
    }
    renderCars();
    updateCoinsHUD();
}

function buyUpgrade(id) {
    const u = UPGRADES.find(x => x.id === id);
    if (!u) return;
    const cost = upCost(u);
    if (cost < 0 || save.coins < cost) return;
    save.coins -= cost;
    save.up[id] = upLevel(id) + 1;
    persist();
    if (window.AndroidBridge && window.AndroidBridge.vibrate) {
        try { window.AndroidBridge.vibrate(18); } catch (e) {}
    }
    sound.init();
    sound.playPickup(700, 1250);
    renderGarage();
}

const garageBtn = document.getElementById('garage-btn');
if (garageBtn) garageBtn.addEventListener('click', () => { sound.init(); openGarage(); });
const garageBtn2 = document.getElementById('garage-btn2');
if (garageBtn2) garageBtn2.addEventListener('click', () => { sound.init(); openGarage(); });
const garageClose = document.getElementById('garage-close');
if (garageClose) garageClose.addEventListener('click', closeGarage);

// زر الرجوع في الأندرويد يقفل الجراج أولاً
window.onAndroidBack = function () {
    if (!garageScreen.classList.contains('hidden')) { closeGarage(); return true; }
    return false;
};

// أدوات للاختبار الآلي
window.__test = {
    state: function () {
        return {
            gameState: gameState,
            coins: save.coins,
            runCoins: runCoins,
            up: JSON.parse(JSON.stringify(save.up)),
            score: Math.floor(score),
            speed: currentSpeed,
            pickups: pickups.length,
            enemies: enemies.length,
            level: totalUpgrades()
        };
    },
    grant: function (n) { save.coins += n; persist(); updateCoinsHUD(); return save.coins; },
    buy: function (id) { buyUpgrade(id); return upLevel(id); },
    start: function () { startGame(); },
    over: function (why) { triggerGameOver(why || 'test'); },
    garage: function () { openGarage(); },
    closeGarage: function () { closeGarage(); },
    dropPickup: function (type) {
        pickups.push({ x: player.x + player.width / 2, y: player.y + player.height / 2, radius: 14, angle: 0, type: type || 'coin' });
    },
    step: function (n) { for (let i = 0; i < (n || 1); i++) update(); },
    costs: function () { return UPGRADES.map(u => ({ id: u.id, cost: upCost(u), level: upLevel(u.id), max: u.max })); },
    mul: function () { return { speed: speedMul(), handle: handleMul(), nitro: nitroFrames(), magnet: magnetPad(), value: coinValue() }; },
    cars: function () { return { owned: save.cars.slice(), car: save.car, list: CARS.map(c => ({ id: c.id, price: c.price, name: c.name })) }; },
    pickCar: function (id) { pickCar(id); return save.car; }
};

updateCoinsHUD();

// --- حلقة التشغيل الرئيسية ---""", 'garage functions')

# ---------------------------------------------------------------- sprites
sub("""updateCoinsHUD();

// --- حلقة التشغيل الرئيسية ---""", """updateCoinsHUD();

// ===== صور السيارات =====
const SPR = { police: new Image() };
SPR.police.src = 'police.png';

function spriteReady(img) { return !!img && img.complete && img.naturalWidth > 0; }

function drawSpriteCar(img, w, h, isPolice) {
    const iw = img.naturalWidth, ih = img.naturalHeight;
    const dh = h * 1.05;
    const dw = dh * (iw / ih);
    if (!isPolice) {
        // هالة خفيفة تحت سيارة اللاعب عشان تبان على الطريق الليلي
        const gr = Math.max(dw, dh) * 0.66;
        const gg = ctx.createRadialGradient(0, 0, 2, 0, 0, gr);
        gg.addColorStop(0, 'rgba(186, 214, 255, 0.22)');
        gg.addColorStop(1, 'rgba(186, 214, 255, 0)');
        ctx.save();
        ctx.fillStyle = gg;
        ctx.beginPath();
        ctx.arc(0, 0, gr, 0, Math.PI * 2);
        ctx.fill();
        ctx.restore();
    }
    ctx.drawImage(img, -dw / 2, -dh / 2, dw, dh);
    if (isPolice) {
        const on = Math.floor(Date.now() / 110) % 2 === 0;
        const rx = dw * 0.20, ry = -dh * 0.05;
        const cx = on ? -rx : rx;
        ctx.save();
        ctx.globalAlpha = 0.9;
        ctx.fillStyle = on ? '#ef4444' : '#3b82f6';
        ctx.beginPath();
        ctx.arc(cx, ry, Math.max(2.2, dw * 0.05), 0, Math.PI * 2);
        ctx.fill();
        ctx.globalAlpha = 0.28;
        ctx.beginPath();
        ctx.arc(cx, ry, Math.max(5, dw * 0.15), 0, Math.PI * 2);
        ctx.fill();
        ctx.restore();
    }
}

// --- حلقة التشغيل الرئيسية ---""", 'sprite loader')

sub("""    if (isPlayer) {
        // --- تصميم سيارة اللاعب الرياضية""", """    if (isPlayer && spriteReady(playerImg())) {
        drawSpriteCar(playerImg(), width, height, false);
        ctx.restore();
        return;
    }
    if (isPolice && spriteReady(SPR.police)) {
        drawSpriteCar(SPR.police, width, height, true);
        ctx.restore();
        return;
    }

    if (isPlayer) {
        // --- تصميم سيارة اللاعب الرياضية""", 'sprite draw')

# ---------------------------------------------------------------- name
resub(r'            <svg width="72" height="72" viewBox="0 0 72 72".*?</svg>\n            <h1 class="game-title">هروب من الشرطة</h1>',
      '''            <img src="car_black.png" alt="" class="title-car" id="title-car">
            <h1 class="game-title" style="direction:ltr;">Meed for Zpeed</h1>
            <div class="game-tagline">هروب من الشرطة</div>''', 'start title')

sub('<title>هروب من الشرطة - لعبة مطاردة سيارات بمنظور علوي</title>', '<title>Meed for Zpeed</title>', 'doc title')

# ---------------------------------------------------------------- android bridge
sub("""    try {
        const raw = localStorage.getItem(SAVE_KEY);
        if (!raw) return;""",
    """    try {
        let raw = null;
        try { raw = localStorage.getItem(SAVE_KEY); } catch (e2) {}
        if (!raw && window.Android && Android.loadData) { try { raw = Android.loadData(); } catch (e3) {} }
        if (!raw) return;""", 'loadSave bridge')

sub("    try { localStorage.setItem(SAVE_KEY, JSON.stringify(save)); } catch (e) {}",
    """    const raw = JSON.stringify(save);
    try { localStorage.setItem(SAVE_KEY, raw); } catch (e) {}
    try { if (window.Android && Android.saveData) Android.saveData(raw); } catch (e) {}""", 'persist bridge')

sub("""window.onAndroidBack = function () {
    if (!garageScreen.classList.contains('hidden')) { closeGarage(); return true; }
    return false;
};""",
    """window.onAndroidBack = function () {
    if (!garageScreen.classList.contains('hidden')) { closeGarage(); return 'handled'; }
    if (gameState === 'PLAYING') { return 'playing'; }
    return 'menu';
};""", 'android back')

sub("""function triggerGameOver(reason) {
    gameState = 'GAMEOVER';
    sound.playCrash();""",
    """function triggerGameOver(reason) {
    gameState = 'GAMEOVER';
    sound.playCrash();
    try { if (window.Android && Android.vibrate) Android.vibrate(120); } catch (e) {}""", 'vibrate on crash')

exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_police.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_traffic.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_roads.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_alert.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_hud.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_speed.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_bounds.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_scroll.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_traffic_density.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_touch.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_stars.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_start.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_coins.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_position.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_pause.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_music.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_siren.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_engine.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_missions.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_end.py'), encoding='utf-8').read())
exec(io.open(os.path.expanduser('~/build/mchase/tools/patch_cars.py'), encoding='utf-8').read())

import json
CARS = json.load(io.open(os.path.expanduser('~/build/mchase/cars.json'), encoding='utf-8'))
assert CARS[0]['price'] == 0 and len(CARS) >= 2, 'cars.json must start with the free starter'
assert [c['price'] for c in CARS] == sorted(c['price'] for c in CARS), 'prices must rise'
for c in CARS:
    if not os.path.exists(os.path.expanduser('~/build/mchase/assets/' + c['file'])):
        print('MISSING SPRITE:', c['file']); sys.exit(1)
cars_js = '[\n' + ''.join(
    "    { id: '%s', name: '%s', src: '%s', price: %d, spd: %s, grip: %s },\n" % (c['id'], c['name'], c['file'], c['price'], c.get('spd', 1), c.get('grip', 1))
    for c in CARS) + ']'
cars_js = cars_js.replace("},\n]", "}\n]")
assert html.count('__CARS__') == 1
html = html.replace('__CARS__', cars_js)
io.open(OUT, 'w', encoding='utf-8').write(html)
print('patched', n, 'anchors ->', OUT, len(html), 'bytes')
