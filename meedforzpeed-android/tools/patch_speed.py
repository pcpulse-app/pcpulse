# Speed counter layout: label, number and unit each get their own room.
# Executed inside build_html.py after patch_hud.py.

sub("""        <div class="stat-box">
            <span class="stat-label">السرعة</span>
            <span class="stat-value" id="speed-val">90 كم/س</span>
        </div>""",
"""        <div class="stat-box stat-box-speed">
            <span class="stat-label">السرعة</span>
            <span class="stat-value" id="speed-val"><span id="speed-num">90</span><span class="stat-unit">كم/س</span></span>
        </div>""", 'speed box markup')

sub("        #speed-val { color: #4ade80; }",
"""        #speed-val {
            color: #4ade80;
            display: flex;
            align-items: baseline;
            justify-content: center;
            gap: 3px;
            white-space: nowrap;
        }

        #speed-num {
            font-size: 1.02rem;
            font-weight: 900;
            line-height: 1.15;
        }

        .stat-unit {
            font-size: 0.56rem;
            font-weight: 700;
            color: #86efac;
            opacity: 0.85;
            white-space: nowrap;
        }

        /* خانة السرعة أعرض شوية عشان الرقم والوحدة يقعدوا في سطر واحد */
        .stat-box-speed { flex: 1.5; }

        .stat-box { min-width: 0; }""", 'speed box css')

sub("const speedEl = document.getElementById('speed-val');",
    "const speedEl = document.getElementById('speed-val');\nconst speedNumEl = document.getElementById('speed-num');",
    'speed num element')

sub("""    const kmh = Math.round(currentSpeed * 16);
    speedEl.textContent = `${kmh} كم/س`;""",
"""    const kmh = Math.max(0, Math.round(currentSpeed * 16));
    if (speedNumEl) speedNumEl.textContent = kmh;""", 'speed value js')

assert 'speed-num' in html and 'stat-box-speed' in html, 'speed box leftovers'
assert 'كم/س`;' not in html, 'old speed assignment left'

# --- HUD fit: keep the five stars and the counters inside their pills on narrow screens
sub("""        <div class="stat-box">
            <span class="stat-label">المطاردة</span>
            <span class="stat-value" id="wanted-val">★☆☆☆☆</span>
        </div>""",
"""        <div class="stat-box stat-box-wanted">
            <span class="stat-label">المطاردة</span>
            <span class="stat-value" id="wanted-val">★☆☆☆☆</span>
        </div>""", 'wanted box class')

sub("        .stat-box { min-width: 0; }",
"""        .stat-box { min-width: 0; }

        /* النجوم الخمسة تفضل جوه خانتها */
        #wanted-val { font-size: 0.92rem; letter-spacing: -0.2px; }
        .stat-box-wanted { flex: 1.12; }

        /* على شاشات الموبايل الضيقة نصغّر الخط شوية عشان كل حاجة تفضل جوه خانتها */
        @media (max-width: 430px) {
            #hud { gap: 4px; padding: 10px 10px; }
            .stat-label { font-size: 0.6rem; }
            .stat-value { font-size: 0.9rem; }
            #speed-num { font-size: 0.94rem; }
            .stat-unit { font-size: 0.52rem; }
            #wanted-val { font-size: 0.78rem; letter-spacing: -0.4px; }
        }""", 'hud fit css')
