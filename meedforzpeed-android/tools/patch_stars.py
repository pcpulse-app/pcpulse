# Wanted stars as a real piece of design: five identical SVG stars, even spacing,
# one baseline, filled clearly apart from empty, clean at 360px width.
# Executed inside build_html.py after patch_touch.py.

sub('            <span class="stat-value" id="wanted-val">★☆☆☆☆</span>', '            <span class="stat-value" id="wanted-val">\n                <svg id="wanted-svg" viewBox="0 0 105 20" preserveAspectRatio="xMidYMid meet" aria-hidden="true">\n                    <path class="wstar on" transform="translate(0,0)" d="M10.00 0.60 L12.29 6.84 L18.94 7.10 L13.71 11.21 L15.53 17.60 L10.00 13.90 L4.47 17.60 L6.29 11.21 L1.06 7.10 L7.71 6.84 Z"></path>\n                    <path class="wstar" transform="translate(21,0)" d="M10.00 0.60 L12.29 6.84 L18.94 7.10 L13.71 11.21 L15.53 17.60 L10.00 13.90 L4.47 17.60 L6.29 11.21 L1.06 7.10 L7.71 6.84 Z"></path>\n                    <path class="wstar" transform="translate(42,0)" d="M10.00 0.60 L12.29 6.84 L18.94 7.10 L13.71 11.21 L15.53 17.60 L10.00 13.90 L4.47 17.60 L6.29 11.21 L1.06 7.10 L7.71 6.84 Z"></path>\n                    <path class="wstar" transform="translate(63,0)" d="M10.00 0.60 L12.29 6.84 L18.94 7.10 L13.71 11.21 L15.53 17.60 L10.00 13.90 L4.47 17.60 L6.29 11.21 L1.06 7.10 L7.71 6.84 Z"></path>\n                    <path class="wstar" transform="translate(84,0)" d="M10.00 0.60 L12.29 6.84 L18.94 7.10 L13.71 11.21 L15.53 17.60 L10.00 13.90 L4.47 17.60 L6.29 11.21 L1.06 7.10 L7.71 6.84 Z"></path>\n                </svg>\n            </span>', "wanted stars markup")

sub("""        /* النجوم الخمسة تفضل جوه خانتها */
        #wanted-val { font-size: 0.92rem; letter-spacing: -0.2px; }
        .stat-box-wanted { flex: 1.12; }""",
"""        /* صف النجوم: نفس الحجم والمسافة والبيسلاين، الممتلئ واضح عن الفاضي */
        .stat-box-wanted { flex: 1.75; padding: 6px 5px; }""", "stars css 1")

sub("            #wanted-val { font-size: 0.78rem; letter-spacing: -0.4px; }\n", "", "stars css 2")

sub("""        #wanted-val {
            color: #f87171;
            font-size: 0.92rem;
            letter-spacing: 1px;
            text-shadow: 0 0 8px rgba(239, 68, 68, 0.7);
        }""",
"""        #wanted-val {
            display: flex;
            align-items: center;
            justify-content: center;
            min-height: 19px;
            padding: 0;
        }

        #wanted-svg {
            width: 100%;
            height: auto;
            display: block;
            overflow: visible;
        }

        #wanted-svg .wstar {
            fill: none;
            stroke: rgba(165, 180, 199, 0.78);
            stroke-width: 2.3;
            stroke-linejoin: round;
        }

        #wanted-svg .wstar.on {
            fill: #f87171;
            stroke: #f87171;
            stroke-width: 1;
            filter: drop-shadow(0 0 3px rgba(239, 68, 68, 0.5));
        }""", "stars css 3")

sub("const wantedEl = document.getElementById('wanted-val');",
"""const wantedEl = document.getElementById('wanted-val');
const wantedStars = document.querySelectorAll('#wanted-svg .wstar');
function updateWantedStars() {
    for (let i = 0; i < wantedStars.length; i++) {
        wantedStars[i].classList.toggle('on', i < wantedLevel);
    }
}""", "wanted stars js")

sub("    wantedEl.textContent = '★'.repeat(wantedLevel) + '☆'.repeat(5 - wantedLevel);", "    updateWantedStars();", "wanted stars hud call")

assert "wanted-svg" in html, "star svg missing"
assert "wantedEl.textContent" not in html, "old star text left"
