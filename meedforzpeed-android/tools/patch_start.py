# New start screen, rebuilt from his mockup: his logo art at the top, his
# description wording in a translucent orange box, the coins/level line, then
# his three button images (start, garage, and the two road buttons side by side).
# The art is used as real images with their own proportions, not a screenshot.
# Executed inside build_html.py after patch_stars.py.

START_CSS = """
        /* ===== شاشة البداية الجديدة: شعاره وأزراره كصور حقيقية ===== */
        #start-screen.start-v2 {
            background: rgba(6, 10, 18, 0.32);
            backdrop-filter: blur(3px);
            padding: 40px 10px 12px;
            justify-content: flex-start;
            gap: 0;
            overflow-y: auto;
        }

        #start-screen .start-panel {
            position: relative;
            width: 100%;
            max-width: 380px;
            margin: auto;
            padding: 0 12px 14px;
            border-radius: 28px;
            background: linear-gradient(180deg,
                rgba(178, 33, 33, 0.48) 0%,
                rgba(152, 24, 28, 0.60) 42%,
                rgba(118, 16, 20, 0.70) 100%);
            box-shadow: 0 20px 44px rgba(0, 0, 0, 0.45), inset 0 0 0 1px rgba(255, 255, 255, 0.10);
            display: flex;
            flex-direction: column;
            align-items: center;
        }

        #start-screen .start-logo {
            --lw: min(96%, 344px);
            width: var(--lw);
            height: auto;
            margin-top: calc(var(--lw) * -0.083);
            display: block;
            filter: drop-shadow(0 10px 22px rgba(0, 0, 0, 0.55));
        }

        #start-screen .start-desc {
            margin: 8px 2px 0;
            padding: 9px 12px;
            border-radius: 12px;
            background: rgba(214, 124, 26, 0.55);
            box-shadow: inset 0 0 0 1px rgba(255, 255, 255, 0.16);
            color: #fff8ee;
            font-size: clamp(11.5px, 3.3vw, 13.5px);
            font-weight: 700;
            line-height: 1.55;
            text-align: center;
            text-shadow: 0 1px 2px rgba(0, 0, 0, 0.45);
        }

        #start-screen .garage-coins {
            margin: 10px 0 0;
            font-size: clamp(11px, 3.1vw, 13px);
            color: #ffe0b2;
        }

        #start-screen .art-btn {
            display: block;
            width: 100%;
            padding: 0;
            border: 0;
            background: none;
            line-height: 0;
            cursor: pointer;
            -webkit-tap-highlight-color: transparent;
            transition: transform 0.09s ease, filter 0.09s ease;
        }

        #start-screen .art-btn img {
            display: block;
            width: 100%;
            height: auto;
        }

        #start-screen .art-btn:active { transform: translateY(2px) scale(0.985); filter: brightness(0.94); }
        #start-screen .art-start { margin-top: 12px; }
        #start-screen .art-garage { margin-top: 9px; }

        #start-screen .road-pick {
            display: flex;
            direction: ltr;
            gap: 8px;
            width: 100%;
            margin-top: 9px;
            align-items: stretch;
        }

        #start-screen .road-pick .road-btn {
            flex: 1 1 0;
            min-width: 0;
            border: 0;
            background: none;
            padding: 0;
        }

        #start-screen .road-pick .road-btn img {
            transition: filter 0.18s ease, transform 0.18s ease;
        }

        #start-screen .road-pick .road-btn:not(.active) img {
            filter: saturate(0.42) brightness(0.70);
        }

        #start-screen .road-pick .road-btn.active img {
            filter: saturate(1.08) brightness(1.06) drop-shadow(0 0 8px rgba(255, 255, 255, 0.55));
            transform: scale(1.03);
        }
"""

START_MARKUP = """    <!-- شاشة البداية -->
    <div id="start-screen" class="overlay-screen start-v2">
        <div class="start-panel">
            <img src="logo_meed.png" alt="Meed for Zpeed" class="start-logo">
            <div class="start-desc">قد سيارتك بأقصى سرعة للهروب من الشرطة و أحرص من ان تصطدم بالسيارات الاخري و اجمع العملات و النيترو</div>
            <div class="garage-coins">🪙 <strong id="start-coins">0</strong> عملة <small>· مستوى السيارة</small> <strong id="start-level">0</strong></div>
            <button id="start-btn" class="art-btn art-start" aria-label="ابدأ المطاردة الآن"><img src="btn_start.png" alt="ابدأ المطاردة الآن"></button>
            <button id="garage-btn" class="art-btn art-garage" aria-label="ورشة الجراج والتطويرات"><img src="btn_garage.png" alt="ورشة الجراج والتطويرات"></button>
            <div class="road-pick" id="road-pick">
                <button class="road-btn art-btn" data-road="night" aria-label="طريق ليل"><img src="btn_road_night.png" alt="طريق ليل"></button>
                <button class="road-btn art-btn" data-road="day" aria-label="طريق نهار"><img src="btn_road_day.png" alt="طريق نهار"></button>
            </div>
        </div>
    </div>

"""

resub(r'    <!-- شاشة البداية -->.*?(?=    <!-- شاشة نهاية اللعبة -->)', START_MARKUP, 'start screen markup')

sub('    </style>\n</head>', START_CSS + '    </style>\n</head>', 'start screen css')

assert 'logo_meed.png' in html and 'btn_road_night.png' in html
assert 'start-btn' in html and 'garage-btn' in html and 'id="road-pick"' in html

sub("const startBtn = document.getElementById('start-btn');",
"""const startBtn = document.getElementById('start-btn');

// شاشة البداية بتغطي الشاشة، فشريط العدادات يختفي وهي ظاهرة
(function () {
    const hudEl = document.getElementById('hud');
    const ssEl = document.getElementById('start-screen');
    if (!hudEl || !ssEl) return;
    const syncHud = function () {
        hudEl.style.visibility = ssEl.classList.contains('hidden') ? '' : 'hidden';
    };
    new MutationObserver(syncHud).observe(ssEl, { attributes: true, attributeFilter: ['class'] });
    syncHud();
})();""", 'hud hidden behind start screen')
