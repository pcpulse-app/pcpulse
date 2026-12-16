# القرآن الكريم - Android, v1.0.7
# v1.0.7: the word gap is the font's own space again and nothing is stretched, at the user's request
#         (1.0.6 had justified the text to both margins and the gaps came out wide). Every word gap is
#         now 0.21 em (min = max), where 1.0.6 ran 0.10-1.17 em with a mean of 0.47 em. A line that
#         cannot be filled at that gap ends where the text ends and stays right aligned, so the left
#         edge is ragged: lines average 91% of the column (1.0.6: 99%). Text, font, palette, dark mode
#         and the scroll feel are unchanged.
# v1.0.6
# v1.0.6: the reader text is justified to both margins, at the user's request, so every line ends on the
#         same left edge (only the last line of a surah stops where the text stops). Line breaks are chosen
#         with a shortest-path search that keeps the word space even (cost = (gap - 0.40 em)^2, a word
#         cannot sit alone on a line, and no line is left with a gap over 1 em). Measured over surahs 1-20:
#         every non-final line is flush (324 units), word gaps run 0.10-1.17 em, mean 0.47 em. The gap is
#         wider than a ragged page can be (0.29 em) because with 4-8 words to a line the space has to
#         carry the whole slack; the text size is what sets that.
# v1.0.5
# v1.0.5: normal word spacing, at the user's request. The gap between words is now the font's own
#         space (0.26 em) with at most a 35% stretch, so over surahs 1-20 the gaps run 0.22-0.30 em
#         (mean 0.29) instead of 0.24-1.01 em (mean 0.48). A line that cannot be filled at that gap
#         ends short and stays right aligned, instead of being stretched or centred.
# v1.0.4
# v1.0.4: the Quran text is drawn in Noto Naskh Arabic Bold (same family, weight 700) at the user's request.
#         Only the typeface instance changed; the text, layout rules and palette are the same.
# v1.0.3
# v1.0.3: touch and scroll behave like a normal Android list. The finger velocity is read over the last
#         90 ms (was: one raw move divided by a 1 ms floor, which reported 3x the real speed), capped at
#         2200 units/s and coasted with a 0.30 s decay, so a hard flick travels 672 units (~0.8 screen,
#         ~13 lines) in 1.4 s instead of 1466 units in 1.9 s. A tap that stops a fling no longer opens a
#         surah. Screen changes use a smooth in-and-out curve over 0.34 s and the draw loop is paced to
#         60 frames a second instead of free-running.
# v1.0.2
# v1.0.2: Quran text drawn in a plain, comfortable reading font (Noto Naskh Arabic Regular) instead of
#         Amiri Quran, which the user said hurt his eyes; the text itself is untouched.
#         Light and dark mode, switched by the sun/moon control on the home screen and in the reader
#         top bar, saved and applied everywhere (bars, cards, markers, integrity screen).
# v1.0.1: launcher icon replaced with the user-provided design (green rounded square, gold border, Quran on rehal). Adaptive bg #17452C.
Designed by Mohamed Ibrahim © 2027. Offline, no ads, no tracking.

## Text
- Tanzil Project, Uthmani script, Hafs, with pause marks, sajdah and rub el-hizb signs (tools/tanzil_uthmani.txt = assets/quran.txt, byte for byte, notice kept in its header). Source: https://tanzil.net, terms https://tanzil.net/docs/text_license. Shown on the home screen with a link.
- Names, ayah counts and juz starts: Tanzil's own metadata (tools/quran-data.js -> Meta.java via tools/gen_data.py).
- Tanzil puts the basmala in front of ayah 1 of surahs 2-114 except 9. The app splits those first 4 words off and shows them as the header; nothing else is touched. (In Tanzil's data the basmala prefix of surahs 95 and 97 has an extra shadda; it is not displayed.)
- Font of the Quran text: Noto Naskh Arabic Bold, weight 700 (SIL OFL), assets/QuranText.ttf. It carries every code point used in the text. (Amiri Quran was used up to v1.0.1 and was replaced at the user's request.) Other faces: Noto Sans Arabic (body), Noto Kufi Arabic (headings), Amiri Bold (display).

## Integrity
- tools/verify_text.py: 6236 ayahs, 114 surahs, counts == Tanzil metadata, letters-skeleton equals quran.com's text_uthmani for 6236/6236 ayahs and alquran.cloud for 6234/6236 (12:39 and 12:41 differ by an extra letter in alquran.cloud, quran.com agrees with Tanzil). Not a human proofreading.
- In app: Quran.check() compares the bundled file's SHA-256 with the build-time hash, the 6236 total, 114 surahs, per-surah counts, and proves the surah boundaries (the lines starting with the basmala are exactly the first lines of surahs 2-8, 10-114).
- test/robo/Shot.java: on the real Android graphics stack it re-checks that file, then lays out all 114 surahs at three text sizes and fails if a single word or ayah marker is missing or out of order (mismatches=0 for v1.0.2), and renders the screens to PNG.

## Layout
Edge to edge: transparent status and nav bars, display cutout short edges, insets from WindowInsets. Drawing space is 360 units wide and as tall as the screen.

## Colours
Art.apply(dark) sets the whole palette; Art.WHITE is the page, PAPER the cards/odd rows, CREAM the header bars, CARD_FILL/ON_CARD the filled accent blocks, INK the text. Nothing else in the drawing code holds a colour.

## Build
./build.sh with KPW set to the keystore password (vault login «M Clipboard APK keystore»), JAVA_HOME=~/build/jdk17,
build-tools 34 (~/build/android-14) and platform 34 (~/build/android-34). Signed with ~/build/mclip.jks,
alias mclip: certificate SHA-256 51ea0b3016c20820dabdcb3ef0c6008c208d07c44f4d0bb6dd7cfa25f86d11a6, the same key as v1.0.0/1.0.1,
so it installs over them. test/robo/run-shot.sh renders the screens and runs the layout check.
