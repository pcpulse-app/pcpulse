# الرقية الشرعية - Android, v1.0.1
# v1.0.1: launcher icon replaced with the user-provided design (hands over Quran on rehal, الرقية الشرعية). Adaptive bg #194830.

Designed by Mohamed Ibrahim © 2027. Offline, no ads, no tracking.

Screens: Home (2 cards) -> Reading (20 passages) / Listening (player).

## Text
- Quran: Tanzil Project "simple" Hafs text, verbatim, notice kept (tools/TANZIL_NOTICE.txt, https://tanzil.net/docs/text_license). Attribution + link on the home screen.
- Adhkar: verbatim from the Hisn al-Muslim publisher feed (hisnmuslim.com) as used in the Hisn app.
- The on-screen text is NOT verified against the recording (no speech recognition available, track list not provided).

## Audio
- User-supplied recitation (Sheikh Mishary Alafasy), 73:39, AAC 128 kbps. The 6 parts were joined with `ffmpeg -c copy` (no re-encode) into assets/audio/ruqyah.m4a.
- assets/audio/env.bin: loudness per 100 ms (44,195 bytes) computed from the same file; drives the visualizer.
- The audio file is NOT in git (71 MB, user-supplied). Put ruqyah.m4a in assets/audio/ before building.
- aapt2 link needs `-0 .m4a` so MediaPlayer can openFd.

## Player
Play/pause, restart, -15 s / +15 s, repeat (loops the whole track), draggable seek bar (mm:ss / 73:39). Foreground service + partial wake lock to keep playing with the screen off (untested).
