# The user's own engine recording as the player car's engine.
# engine.mp3 is his file with the quiet idle take and the fades at both ends cut out,
# leaving 29.84 s of steady engine, and the loop point blended so there is no gap or click.
# Playback rate and level both follow the car's speed, so it revs instead of droning.
# Executed inside build_html.py after patch_siren.py.

ENGINE_JS = r"""
// --- صوت الموتور (ملفه، بيتلف، سرعته ونغمته على حسب سرعة العربية) ---
const ENGINE_VOL_LO = 0.20;   // واقف/بطيء: تحت الموسيقى بـ5.5 dB
const ENGINE_VOL_HI = 0.27;   // أقصى سرعة: تحت الموسيقى بـ3 dB
const ENGINE_RATE_LO = 0.82;  // أهدى وأعمق
const ENGINE_RATE_HI = 1.38;  // أعلى وأحد
const ENGINE_EL = new Audio('engine.mp3');
ENGINE_EL.loop = true;
ENGINE_EL.preload = 'auto';
ENGINE_EL.volume = 0;
try {
    ENGINE_EL.preservesPitch = false;
    ENGINE_EL.mozPreservesPitch = false;
    ENGINE_EL.webkitPreservesPitch = false;
} catch (e) {}
document.addEventListener('visibilitychange', function () {
    if (document.hidden) { try { ENGINE_EL.pause(); } catch (e) {} }
});

"""

ENGINE_METHODS = r"""    // الموتور: بيتلف على حسب السرعة، والنغمة تطلع مع الـ playbackRate
    updateEngine(isDriving) {
        if (this.muted || !isDriving || gameState !== 'PLAYING') { this.stopEngine(); return; }
        const el = this.engineEl;
        if (this.engineFade) { clearInterval(this.engineFade); this.engineFade = null; }
        let sp = (currentSpeed - 6) / 8.5;
        if (nitroTimer > 0) sp += 0.15;
        sp = Math.max(0, Math.min(1, sp));
        const rate = ENGINE_RATE_LO + sp * (ENGINE_RATE_HI - ENGINE_RATE_LO);
        const vol = ENGINE_VOL_LO + sp * (ENGINE_VOL_HI - ENGINE_VOL_LO);
        this.engineRate += (rate - this.engineRate) * 0.12;
        this.engineVol += (vol - this.engineVol) * 0.12;
        // بنغيّر القيم بس لما تتغير فعلاً، عشان ما نرهقش محرك الصوت كل فريم
        try {
            if (Math.abs(el.playbackRate - this.engineRate) > 0.002) el.playbackRate = this.engineRate;
            if (Math.abs(el.volume - this.engineVol) > 0.002) el.volume = this.engineVol;
        } catch (e) {}
        if (!this.engineActive || el.paused) {
            this.engineActive = true;
            try {
                const p = el.play();
                if (p && p.catch) p.catch(function () {});
            } catch (e) {}
        }
    }

    stopEngine() {
        if (!this.engineActive || !this.engineEl) return;
        this.engineActive = false;
        const el = this.engineEl;
        if (this.engineFade) { clearInterval(this.engineFade); this.engineFade = null; }
        this.engineFade = setInterval(() => {
            el.volume = Math.max(0, el.volume - 0.03);
            if (el.volume <= 0.001) {
                clearInterval(this.engineFade);
                this.engineFade = null;
                try { el.pause(); } catch (e) {}
            }
        }, 25);
    }

    // بداية الجولة: الموتور يرجع من أول الملف
    resetEngine() {
        if (this.engineFade) { clearInterval(this.engineFade); this.engineFade = null; }
        this.engineActive = false;
        this.engineRate = ENGINE_RATE_LO;
        this.engineVol = ENGINE_VOL_LO;
        try { this.engineEl.pause(); this.engineEl.currentTime = 0; this.engineEl.volume = 0; } catch (e) {}
    }

"""

sub("// --- نظام المؤثرات الصوتية وسارينة الشرطة ---",
    ENGINE_JS + "// --- نظام المؤثرات الصوتية وسارينة الشرطة ---", 'engine element')

sub("""        this.sirenEl = SIREN_EL;
        this.sirenFade = null;
        this.sirenActive = false;""",
    """        this.sirenEl = SIREN_EL;
        this.sirenFade = null;
        this.sirenActive = false;
        this.engineEl = ENGINE_EL;
        this.engineFade = null;
        this.engineActive = false;
        this.engineRate = ENGINE_RATE_LO;
        this.engineVol = ENGINE_VOL_LO;""", 'engine fields')

sub("    // عملة: ياخد صوت فاضي من التلاتة ويبدأ من الأول",
    ENGINE_METHODS + "    // عملة: ياخد صوت فاضي من التلاتة ويبدأ من الأول", 'engine methods')

sub("        if (this.muted) this.stopSiren();",
    "        if (this.muted) { this.stopSiren(); this.stopEngine(); }", 'mute stops engine')

sub("    sound.updateSiren(wantedLevel > 0);",
    "    sound.updateSiren(wantedLevel > 0);\n    sound.updateEngine(true);", 'engine runs while driving')

sub("""    if (paused) {
        try { sound.updateSiren(false); } catch (e) {}
    }""",
    """    if (paused) {
        try { sound.updateSiren(false); } catch (e) {}
        try { sound.stopEngine(); } catch (e) {}
    }""", 'pause stops engine')

sub("""    gameState = 'GAMEOVER';
    sound.playCrash();""",
    """    gameState = 'GAMEOVER';
    sound.playCrash();
    try { sound.stopEngine(); } catch (e) {}""", 'game over stops engine')

sub("""    baseSpeed = 6 * speedMul();
    currentSpeed = baseSpeed;
    runCoins = 0;
    updateCoinsHUD();""",
    """    baseSpeed = 6 * speedMul();
    currentSpeed = baseSpeed;
    runCoins = 0;
    updateCoinsHUD();
    sound.resetEngine();""", 'new run resets engine')

assert "ENGINE_EL" in html and "engine.mp3" in html
assert "updateEngine(true)" in html and "resetEngine()" in html
