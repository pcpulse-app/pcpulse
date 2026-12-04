# Background music: three hype tracks, crossfaded so the music never stops dead,
# driven by the same sound button as the effects and paused/continued with the game.
# Executed inside build_html.py after patch_pause.py.

MUSIC_JS = r"""
// ===== الموسيقى الخلفية =====
const MUSIC_TRACKS = ['music1.mp3', 'music2.mp3', 'music3.mp3'];
const music = (function () {
    const VOL = 0.26;        // الموسيقى تحت المؤثرات عشان السارينة والانفجارات تتسمع
    const CROSS_AT = 2.6;    // التبديل يبدأ قبل نهاية المقطع بثانيتين ونص
    const FADE_OUT = 1500;   // تلاشي المقطع القديم
    const FADE_IN = 1700;    // ظهور المقطع الجديد
    const el = [new Audio(), new Audio()];
    for (let i = 0; i < el.length; i++) { el[i].preload = 'auto'; el[i].volume = 0; el[i].loop = false; }
    const fades = [null, null];
    let active = 0, track = 0, started = false, muted = false, held = false, switching = false;

    function cur() { return el[active]; }
    function other() { return el[1 - active]; }
    function shouldPlay() { return !muted && !held && !document.hidden; }
    function playEl(a) { try { const p = a.play(); if (p && p.catch) p.catch(function () {}); } catch (e) {} }

    function fadeTo(a, target, ms, done) {
        const k = el.indexOf(a);
        if (fades[k]) { clearInterval(fades[k]); fades[k] = null; }
        const from = a.volume, steps = Math.max(1, Math.round(ms / 60));
        let i = 0;
        fades[k] = setInterval(function () {
            i++;
            a.volume = Math.max(0, Math.min(1, from + (target - from) * (i / steps)));
            if (i >= steps) { clearInterval(fades[k]); fades[k] = null; if (done) done(); }
        }, 60);
    }

    function load(a, i) {
        try { a.pause(); } catch (e) {}
        a.src = MUSIC_TRACKS[i];
        try { a.currentTime = 0; } catch (e) {}
        a.volume = 0;
    }

    function start() {
        if (started) return;
        started = true;
        load(cur(), track);
        if (shouldPlay()) { playEl(cur()); fadeTo(cur(), VOL, 900); }
    }

    // المقطع الجديد يطلع والمقطع القديم يختفي، فالموسيقى ما بتقفش أبداً
    function advance() {
        if (switching) return;
        switching = true;
        const old = cur();
        const nx = other();
        track = (track + 1) % MUSIC_TRACKS.length;
        load(nx, track);
        active = 1 - active;
        if (shouldPlay()) { playEl(nx); fadeTo(nx, VOL, FADE_IN); }
        fadeTo(old, 0, FADE_OUT, function () { try { old.pause(); old.currentTime = 0; } catch (e) {} });
        setTimeout(function () { switching = false; }, 500);
    }

    function tick() {
        if (!started || !shouldPlay()) return;
        const a = cur();
        if (!a.duration || !isFinite(a.duration)) return;
        if (a.paused) playEl(a);
        if (a.duration - a.currentTime <= CROSS_AT) advance();
    }
    setInterval(tick, 400);

    function resume() {
        if (!started) { start(); return; }
        if (shouldPlay() && cur().paused) { playEl(cur()); fadeTo(cur(), VOL, 500); }
    }

    // لو المتصفح منع التشغيل التلقائي، أول لمسة تشغّل الموسيقى
    ['pointerdown', 'touchstart', 'click', 'keydown'].forEach(function (ev) {
        window.addEventListener(ev, resume, { passive: true });
    });
    document.addEventListener('visibilitychange', function () {
        if (document.hidden) { try { cur().pause(); } catch (e) {} }
        else resume();
    });
    setTimeout(start, 250);

    return {
        start: start,
        syncMute: function () {
            muted = !!sound.muted;
            if (muted) fadeTo(cur(), 0, 220, function () { try { cur().pause(); } catch (e) {} });
            else resume();
        },
        setPaused: function (on) {
            held = !!on;
            if (held) fadeTo(cur(), 0, 220, function () { try { cur().pause(); } catch (e) {} });
            else resume();
        },
        state: function () {
            const a = cur();
            return {
                track: track, active: active, started: started, muted: muted, held: held,
                playing: !a.paused, t: Math.round(a.currentTime * 100) / 100,
                d: Math.round((a.duration || 0) * 100) / 100, vol: Math.round(a.volume * 100) / 100,
                src: (a.currentSrc || a.src || '').split('/').pop(),
                otherPaused: other().paused, otherSrc: (other().currentSrc || other().src || '').split('/').pop()
            };
        },
        tracks: function () { return MUSIC_TRACKS.slice(); },
        skip: function () { advance(); },
        both: function () {
            return el.map(function (a) {
                return { src: (a.currentSrc || a.src || '').split('/').pop(), v: Math.round(a.volume * 100) / 100,
                         t: Math.round(a.currentTime * 10) / 10, paused: a.paused };
            });
        }
    };
})();
"""

sub("// ===== الطرق (الخلفيات) =====", MUSIC_JS + "\n// ===== الطرق (الخلفيات) =====", 'music manager')

# زر الصوت يتحكم في الموسيقى كمان
sub("muteBtn.addEventListener('click', () => sound.toggleMute());",
    "muteBtn.addEventListener('click', () => { sound.toggleMute(); music.syncMute(); });", 'mute controls music')

# الإيقاف يوقف الموسيقى، والاستكمال يكمل من نفس المكان
sub("""    if (paused) {
        try { sound.updateSiren(false); } catch (e) {}
    }
    syncPauseUI();""",
    """    if (paused) {
        try { sound.updateSiren(false); } catch (e) {}
    }
    try { music.setPaused(paused); } catch (e) {}
    syncPauseUI();""", 'pause holds music')

# السارينة أعلى شوية عشان تسمع فوق الموسيقى
sub("this.sirenGain.gain.setValueAtTime(0.04, this.ctx.currentTime);",
    "this.sirenGain.gain.setValueAtTime(0.07, this.ctx.currentTime);", 'siren over music')

assert "music1.mp3" in html and "music.syncMute" in html and "music.setPaused" in html
