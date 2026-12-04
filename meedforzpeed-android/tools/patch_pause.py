# Pause / resume button next to the sound button in the in-game HUD.
# Freezes the whole run (road, traffic, police, timers, score) and resumes from
# exactly the same state. Touch steering is dead while paused, including a finger
# already down at the moment of pausing.
# Executed inside build_html.py after patch_position.py.

# ---------------------------------------------------------------- markup
sub("""                <line x1="17" y1="9" x2="23" y2="15"></line>
            </svg>
        </button>
        </div>""",
"""                <line x1="17" y1="9" x2="23" y2="15"></line>
            </svg>
        </button>
<button id="pause-btn" title="إيقاف مؤقت" aria-label="إيقاف مؤقت" aria-pressed="false">
            <svg id="pause-icon" width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round">
                <line x1="9" y1="6" x2="9" y2="18"></line>
                <line x1="15" y1="6" x2="15" y2="18"></line>
            </svg>
            <svg id="play-icon" style="display:none;" width="20" height="20" viewBox="0 0 24 24" fill="currentColor" stroke="none">
                <path d="M8.5 5.6v12.8L19 12z"></path>
            </svg>
        </button>
        </div>""", 'pause button markup')

sub('    <div id="hud">', '    <div id="pause-veil"></div>\n    <div id="hud">', 'pause veil markup')

# ---------------------------------------------------------------- css
sub("""        #hud-mute {
            flex: 0 0 auto;
            display: flex;
            align-items: center;
            pointer-events: auto;
        }""",
"""        #hud-mute {
            flex: 0 0 auto;
            display: flex;
            align-items: center;
            gap: 6px;
            pointer-events: auto;
        }

        #pause-btn {
            pointer-events: auto;
            background: rgba(15, 23, 42, 0.85);
            border: 1px solid rgba(255, 255, 255, 0.2);
            color: #f8fafc;
            width: 40px;
            height: 40px;
            border-radius: 50%;
            display: flex;
            align-items: center;
            justify-content: center;
            cursor: pointer;
            box-shadow: 0 4px 12px rgba(0, 0, 0, 0.4);
            -webkit-tap-highlight-color: transparent;
            transition: background 0.12s ease, box-shadow 0.12s ease, transform 0.09s ease;
        }

        #pause-btn:active { transform: scale(0.94); }

        #pause-btn.paused {
            background: #f59e0b;
            border-color: #fde68a;
            color: #1f2937;
            box-shadow: 0 0 0 3px rgba(245, 158, 11, 0.35), 0 4px 14px rgba(0, 0, 0, 0.45);
        }

        @media (max-width: 400px) {
            #hud-mute #mute-btn, #hud-mute #pause-btn { width: 36px; height: 36px; }
            #hud-mute { gap: 5px; }
        }

        #pause-veil {
            position: fixed;
            inset: 0;
            z-index: 5;
            background: rgba(8, 12, 20, 0.38);
            pointer-events: none;
            display: none;
        }

        #pause-veil.on { display: block; }""", 'pause css')

# ---------------------------------------------------------------- state + toggle
sub("""function gameLoop() {
    update();
    draw();
    requestAnimationFrame(gameLoop);
}""",
"""// ===== إيقاف مؤقت: اللعبة كلها بتتجمد مكانها =====
let paused = false;

function syncPauseUI() {
    const btn = document.getElementById('pause-btn');
    if (btn) {
        btn.classList.toggle('paused', paused);
        btn.setAttribute('aria-pressed', paused ? 'true' : 'false');
        btn.setAttribute('title', paused ? 'استكمال' : 'إيقاف مؤقت');
    }
    const pi = document.getElementById('pause-icon');
    const pl = document.getElementById('play-icon');
    if (pi && pl) {
        pi.style.display = paused ? 'none' : 'block';
        pl.style.display = paused ? 'block' : 'none';
    }
    const veil = document.getElementById('pause-veil');
    if (veil) veil.classList.toggle('on', paused);
}

function setPaused(on) {
    on = !!on;
    if (on && gameState !== 'PLAYING') return;
    if (on === paused) return;
    paused = on;
    // أي صباع كان نازل وقت الإيقاف يتلغي، والتحكم يرجع من لمسة جديدة
    touchDrag = null;
    touchBoost = false;
    touchBrake = false;
    keys.left = false;
    keys.right = false;
    keys.up = false;
    keys.down = false;
    player.vx = 0;
    if (paused) {
        try { sound.updateSiren(false); } catch (e) {}
    }
    syncPauseUI();
}

function gameLoop() {
    if (!paused) {
        update();
    }
    draw();
    requestAnimationFrame(gameLoop);
}""", 'pause loop')

sub("const startBtn = document.getElementById('start-btn');",
"""const startBtn = document.getElementById('start-btn');

const pauseBtn = document.getElementById('pause-btn');
if (pauseBtn) pauseBtn.addEventListener('click', function () { setPaused(!paused); });""",
    'pause button binding')

# starting a new run always clears the pause
sub("""    startScreen.classList.add('hidden');
    gameOverScreen.classList.add('hidden');""",
"""    startScreen.classList.add('hidden');
    gameOverScreen.classList.add('hidden');
    paused = false;
    syncPauseUI();""", 'pause reset on start')

# ---------------------------------------------------------------- touch while paused
sub("""function touchStart(e) {
    if (gameState !== 'PLAYING' || touchDrag) return;""",
"""function touchStart(e) {
    if (paused || gameState !== 'PLAYING' || touchDrag) return;""", 'touch start paused')

sub("""function touchMove(e) {
    if (!touchDrag || e.pointerId !== touchDrag.id) return;""",
"""function touchMove(e) {
    if (paused) return;
    if (!touchDrag || e.pointerId !== touchDrag.id) return;""", 'touch move paused')

# police light blink freezes with the rest of the frame
sub("        const on = Math.floor(Date.now() / 110) % 2 === 0;",
    "        const on = Math.floor((paused ? 0 : Date.now()) / 110) % 2 === 0;", 'pause blink freeze')

assert 'setPaused' in html and 'pause-btn' in html
