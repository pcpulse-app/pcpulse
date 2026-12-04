# Remove the "police patrol is chasing you" alert: executed inside build_html.py last.

sub('<div id="chase-alert">🚨 دورية شرطة تطاردك!</div>\n', '', 'chase alert markup')

sub("""        #chase-alert {
            background: rgba(15, 23, 42, 0.9);
            border: 2px solid #ef4444;
            color: #fca5a5;
            padding: 5px 14px;
            border-radius: 20px;
            font-size: 0.82rem;
            font-weight: 800;
            display: none;
            align-items: center;
            gap: 6px;
            animation: sirenFlash 0.5s infinite alternate;
        }

        @keyframes sirenFlash {
            0% { border-color: #ef4444; box-shadow: 0 0 12px rgba(239, 68, 68, 0.6); color: #fca5a5; }
            100% { border-color: #3b82f6; box-shadow: 0 0 12px rgba(59, 130, 246, 0.6); color: #93c5fd; }
        }
""", """        /* زر الصوت لوحده بعد ما شلنا تنبيه المطاردة */
        #sub-hud { justify-content: flex-end; }
""", 'chase alert css')

sub("const chaseAlertEl = document.getElementById('chase-alert');\n", '', 'chase alert ref')
sub("    chaseAlertEl.style.display = 'none';\n", '', 'chase alert gameover')
sub("    chaseAlertEl.style.display = activeChase ? 'flex' : 'none';\n", '', 'chase alert loop')

assert 'chase-alert' not in html and 'chaseAlertEl' not in html, 'alert leftovers'
