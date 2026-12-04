# His own sound files: the police siren replaces the synthesised one, and his chime
# replaces the synth coin blip.
# siren.mp3 is his file trimmed to whole sweep cycles and seam-blended, so it loops
# without a gap; it plays while the chase is on, stops when the wanted level is gone,
# and follows the sound button and the pause button like everything else.
# coin.mp3 is his chime with the leading silence cut and the tail faded, 0.45 s, played
# from a small pool of voices so quick pickups retrigger instead of piling up.
# Executed inside build_html.py after patch_music.py.

SIREN_JS = r"""
// --- سارينة الشرطة (ملف الصوت بتاعه) ---
const SIREN_VOL = 0.70;
const SIREN_EL = new Audio('siren.mp3');
SIREN_EL.loop = true;
SIREN_EL.preload = 'auto';
SIREN_EL.volume = SIREN_VOL;

// --- صوت العملة (ملفه، 0.45 ثانية، 3 أصوات بتتبادل) ---
const COIN_VOL = 0.50;
const COIN_EL = [];
for (let ci = 0; ci < 3; ci++) {
    const ca = new Audio('coin.mp3');
    ca.preload = 'auto';
    ca.volume = COIN_VOL;
    COIN_EL.push(ca);
}
let coinVoice = 0, coinLast = 0;

"""

COIN_JS = r"""    // عملة: ياخد صوت فاضي من التلاتة ويبدأ من الأول، فالصوت الجديد بيقطع القديم
    // بدل ما يتراكبوا فوق بعض، وفيه فاصل بسيط لو أكتر من عملة في نفس اللحظة
    playCoin() {
        if (this.muted) return;
        const now = (window.performance && performance.now) ? performance.now() : Date.now();
        if (now - coinLast < 55) return;
        coinLast = now;
        const el = COIN_EL[coinVoice];
        coinVoice = (coinVoice + 1) % COIN_EL.length;
        try {
            el.currentTime = 0;
            const p = el.play();
            if (p && p.catch) p.catch(function () {});
        } catch (e) {}
    }

"""

sub("// --- نظام المؤثرات الصوتية وسارينة الشرطة ---",
    SIREN_JS + "// --- نظام المؤثرات الصوتية وسارينة الشرطة ---", 'siren element')

sub("""        this.sirenOsc = null;
        this.sirenGain = null;
        this.sirenActive = false;
        this.sirenPhase = 0;""",
    """        this.sirenEl = SIREN_EL;
        this.sirenFade = null;
        this.sirenActive = false;""", 'siren fields')

# السارينة: تشغيل متكرر من غير فواصل، ووقف بتلاشي قصير بدل القطع
sub("""    updateSiren(isChasing) {
        if (this.muted || !this.ctx || !isChasing || gameState !== 'PLAYING') {
            this.stopSiren();
            return;
        }
        try {
            if (!this.sirenActive) {
                this.sirenOsc = this.ctx.createOscillator();
                this.sirenGain = this.ctx.createGain();
                this.sirenOsc.type = 'triangle';
                this.sirenGain.gain.setValueAtTime(0.04, this.ctx.currentTime);
                this.sirenOsc.connect(this.sirenGain);
                this.sirenGain.connect(this.ctx.destination);
                this.sirenOsc.start();
                this.sirenActive = true;
            }
            this.sirenPhase += 0.09;
            const freq = 660 + Math.sin(this.sirenPhase) * 200;
            this.sirenOsc.frequency.setTargetAtTime(freq, this.ctx.currentTime, 0.03);
        } catch (e) {}
    }

    stopSiren() {
        if (this.sirenActive && this.sirenOsc) {
            try {
                this.sirenOsc.stop();
                this.sirenOsc.disconnect();
                this.sirenGain.disconnect();
            } catch (e) {}
            this.sirenOsc = null;
            this.sirenGain = null;
            this.sirenActive = false;
        }
    }""",
    """    updateSiren(isChasing) {
        if (this.muted || !isChasing || gameState !== 'PLAYING') {
            this.stopSiren();
            return;
        }
        if (this.sirenFade) { clearInterval(this.sirenFade); this.sirenFade = null; }
        this.sirenEl.volume = SIREN_VOL;
        if (!this.sirenActive) {
            this.sirenActive = true;
            try {
                const p = this.sirenEl.play();
                if (p && p.catch) p.catch(function () {});
            } catch (e) {}
        }
    }

    stopSiren() {
        if (!this.sirenActive || !this.sirenEl) return;
        this.sirenActive = false;
        const el = this.sirenEl;
        if (this.sirenFade) { clearInterval(this.sirenFade); this.sirenFade = null; }
        this.sirenFade = setInterval(() => {
            el.volume = Math.max(0, el.volume - SIREN_VOL / 6);
            if (el.volume <= 0.001) {
                clearInterval(this.sirenFade);
                this.sirenFade = null;
                try { el.pause(); el.currentTime = 0; } catch (e) {}
            }
        }, 30);
    }""", 'siren loop')

# المطاردة شغالة طول ما فيه نجوم مطلوبة، مش مربوط بعربية شرطة موجودة في اللحظة دي
sub("""    const activeChase = policeCars.length > 0;
    sound.updateSiren(activeChase);""",
    """    sound.updateSiren(wantedLevel > 0);""", 'siren follows wanted level')

# صوت العملة بتاعه بدل النغمة
sub("    playPickup(freq1 = 880, freq2 = 1320) {",
    COIN_JS + "    playPickup(freq1 = 880, freq2 = 1320) {", 'coin voice pool')

sub("sound.playPickup(880, 1320);", "sound.playCoin();", 'coin sound')

# المؤثرات الباقية أعلى شوية عشان تتسمع فوق الموسيقى والسارينة
sub("gain.gain.setValueAtTime(0.14, this.ctx.currentTime);",
    "gain.gain.setValueAtTime(0.24, this.ctx.currentTime);", 'nitro pickup level')
sub("gain.gain.setValueAtTime(0.18, this.ctx.currentTime);",
    "gain.gain.setValueAtTime(0.32, this.ctx.currentTime);", 'police crash level')
sub("gain.gain.setValueAtTime(0.28, this.ctx.currentTime);",
    "gain.gain.setValueAtTime(0.45, this.ctx.currentTime);", 'crash level')

assert "SIREN_EL" in html and "siren.mp3" in html and "sirenOsc" not in html
assert "COIN_EL" in html and "sound.playCoin()" in html and "coin.mp3" in html
