# Proper game over screen: big score, the best score with a clear note when it is beaten,
# the coins from that run, and three ways out (play again / garage / start screen).
# Sized to fit 360x740 without scrolling.
# Executed inside build_html.py after patch_missions.py.

END_CSS = """        /* ===== شاشة نهاية اللعبة ===== */
        .end-card { padding: 16px 16px 18px; }
        .end-title {
            font-size: 1.4rem;
            margin: 0 0 2px;
            background: linear-gradient(135deg, #f87171, #ef4444);
            -webkit-background-clip: text;
            background-clip: text;
        }
        .end-reason { font-size: 0.76rem; margin: 0 0 8px; }
        .end-score { text-align: center; margin: 0 0 4px; }
        .end-score-value {
            font-size: 2.7rem;
            font-weight: 900;
            line-height: 1;
            color: #38bdf8;
            text-shadow: 0 0 18px rgba(56, 189, 248, 0.45);
        }
        .end-score-label { font-size: 0.66rem; font-weight: 800; color: #94a3b8; margin-top: 2px; }
        .end-best {
            display: flex;
            align-items: center;
            justify-content: center;
            gap: 6px;
            flex-wrap: wrap;
            text-align: center;
            font-size: 0.74rem;
            font-weight: 800;
            color: #4ade80;
            background: rgba(22, 101, 52, 0.28);
            border: 1px solid rgba(74, 222, 128, 0.45);
            border-radius: 12px;
            padding: 7px 10px;
            margin: 0 0 10px;
        }
        .end-best b { color: #f1f5f9; font-size: 0.92rem; }
        .end-best.plain {
            color: #cbd5e1;
            background: rgba(15, 23, 42, 0.75);
            border-color: rgba(148, 163, 184, 0.3);
        }
        .end-stats { display: flex; gap: 7px; margin: 0 0 12px; }
        .end-stat {
            flex: 1 1 0;
            min-width: 0;
            background: rgba(15, 23, 42, 0.78);
            border: 1px solid rgba(148, 163, 184, 0.26);
            border-radius: 12px;
            padding: 8px 4px;
            text-align: center;
        }
        .end-stat span {
            display: block;
            font-size: 0.58rem;
            font-weight: 800;
            color: #94a3b8;
            margin-bottom: 3px;
            white-space: nowrap;
            overflow: hidden;
            text-overflow: ellipsis;
        }
        .end-stat b { font-size: 0.98rem; font-weight: 900; color: #f1f5f9; }
        .end-play { margin-top: 0; }
        .end-row { display: flex; gap: 8px; margin-top: 9px; }
        .end-half { flex: 1 1 0; margin-top: 0; font-size: 0.86rem; padding-left: 6px; padding-right: 6px; }
"""

END_MARKUP = """    <!-- شاشة نهاية اللعبة -->
    <div id="gameover-screen" class="overlay-screen hidden">
        <div class="modal-card end-card">
            <div id="new-record-badge" style="display:none;">🏆 رقم قياسي جديد!</div>
            <h2 class="game-title end-title">انتهت المطاردة!</h2>
            <p class="game-subtitle end-reason" id="gameover-reason">لقد تمكنت الشرطة من إيقافك.</p>

            <div class="end-score">
                <div class="end-score-value" id="final-score">0</div>
                <div class="end-score-label">نقطتك في الجولة</div>
            </div>
            <div class="end-best plain" id="end-best-line"><span id="end-best-note">أعلى نتيجة:</span> <b id="final-highscore">0</b></div>

            <div class="end-stats">
                <div class="end-stat"><span>🪙 عملات الجولة</span><b id="final-coins">0</b></div>
                <div class="end-stat"><span>🚔 دوريات محطمة</span><b id="final-busted-cops">0</b></div>
                <div class="end-stat"><span>رصيدك</span><b id="final-wallet">0</b></div>
            </div>

            <button id="restart-btn" class="btn-primary end-play">العب مرة أخرى</button>
            <div class="end-row">
                <button id="garage-btn2" class="btn-secondary end-half">🛠️ الجراج</button>
                <button id="home-btn" class="btn-secondary end-half">🏠 الرئيسية</button>
            </div>
        </div>
    </div>
"""

END_JS = """
// ===== رجوع من شاشة النهاية للشاشة الرئيسية =====
function backToMenu() {
    try { sound.stopSiren(); sound.stopEngine(); } catch (e) {}
    gameOverScreen.classList.add('hidden');
    paused = false;
    syncPauseUI();
    startScreen.classList.remove('hidden');
    gameState = 'START';
    showMissionHud(false);
    setupDemoScene();
    updateCoinsHUD();
    ensureMissions();
}
const homeBtn = document.getElementById('home-btn');
if (homeBtn) homeBtn.addEventListener('click', function () { try { sound.init(); } catch (e) {} backToMenu(); });
"""

resub(r"    <!-- شاشة نهاية اللعبة -->\n    <div id=\"gameover-screen\" class=\"overlay-screen hidden\">.*?\n    </div>",
      END_MARKUP.rstrip('\n'), 'end screen markup')
assert 'id="missions-screen"' in html, 'missions screen must survive the end screen rewrite'
assert html.count('id="gameover-screen"') == 1

sub("        #coins-val { color: #fbbf24; }", END_CSS + "\n        #coins-val { color: #fbbf24; }", 'end screen css')

# أرقام النهاية: النقطة النهائية + أعلى نتيجة + ملاحظة الرقم القياسي
sub("""    const finalScoreInt = Math.floor(score);
    let isNewRecord = false;
    if (finalScoreInt > highScore) {""",
    """    const finalScoreInt = Math.floor(score);
    const prevBest = highScore;
    let isNewRecord = false;
    if (finalScoreInt > highScore) {""", 'capture previous best')

sub("""    finalHighScoreEl.textContent = highScore;
    newRecordBadge.style.display = isNewRecord ? 'inline-block' : 'none';""",
    """    finalHighScoreEl.textContent = highScore;
    const bestLine = document.getElementById('end-best-line');
    const bestNote = document.getElementById('end-best-note');
    if (bestLine && bestNote) {
        if (isNewRecord) {
            bestLine.classList.remove('plain');
            bestNote.textContent = prevBest > 0
                ? 'كان أحسن نتيجة ' + prevBest + ' نقطة — أعلى نتيجة:'
                : 'أول جولة ليك — أعلى نتيجة:';
        } else {
            bestLine.classList.add('plain');
            bestNote.textContent = 'أعلى نتيجة — باقي ' + (highScore - finalScoreInt) + ' نقطة:';
        }
    }
    newRecordBadge.style.display = isNewRecord ? 'inline-block' : 'none';""", 'best score note')

sub("restartBtn.addEventListener('click', startGame);",
    "restartBtn.addEventListener('click', startGame);\n" + END_JS, 'home button')

assert 'end-best-note' in html and 'function backToMenu' in html and 'id="home-btn"' in html
assert 'end-score-value' in html
