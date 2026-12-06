"""Renders the M Blocker animation timeline to an MP4 (a render, not a device capture)."""
import os, subprocess, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import render as R

FPS = 30
DUR = 6.0
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'mblocker_anim.mp4')

def lerp(a, b, f):
    return a + (b - a) * max(0.0, min(1.0, f))

def state(t):
    intro = min(1.0, t / 0.5)
    on = False
    fill = 0.0
    count = 0
    flash = 0.0
    ripple = None
    status = None
    label = None

    # press 1 at 0.62
    if 0.62 <= t < 1.16:
        ripple = ((t - 0.62) / 0.54, R.W / 2, R.H - R.dp(205))
    if t >= 0.70:
        fill = lerp(0, 1, (t - 0.70) / 0.34)
        on = t >= 0.84
    if t >= 0.86:
        count = int(lerp(0, 137, min(1.0, (t - 0.86) / 1.1)))
        # a block flash every so often
        for bt in (1.05, 1.35, 1.62, 1.95, 2.30, 2.75):
            if bt <= t < bt + 0.5:
                flash = max(flash, 1.0 - (t - bt) / 0.5)
    if t >= 3.45:
        # press 2, turning off
        if 3.45 <= t < 4.0:
            ripple = ((t - 3.45) / 0.55, R.W / 2, R.H - R.dp(205))
        fill = lerp(1, 0, (t - 3.5) / 0.34)
        on = t < 3.64
        if t >= 3.64:
            status = 'Off'
            label = 'TURN ON'
    phase = (t * 0.45) % 1.0
    return dict(on=on, count=count, phase=phase, flash=flash, fill=fill, label=label,
                intro=intro, ripple=ripple, t=t, status_text=status)

def main():
    n = int(FPS * DUR)
    p = subprocess.Popen(['ffmpeg', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24',
                          '-s', '%dx%d' % (R.W, R.H), '-r', str(FPS), '-i', '-',
                          '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '20',
                          '-movflags', '+faststart', OUT],
                         stdin=subprocess.PIPE, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    for i in range(n):
        t = i / float(FPS)
        img = R.draw_state(**state(t))
        p.stdin.write(img.convert('RGB').tobytes())
    p.stdin.close()
    p.wait()
    print(OUT, os.path.getsize(OUT), 'bytes')

if __name__ == '__main__':
    main()
