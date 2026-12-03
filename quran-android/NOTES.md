# القرآن الكريم - Android, v1.0.1
# v1.0.1: launcher icon replaced with the user-provided design (green rounded square, gold border, Quran on rehal). Adaptive bg #17452C.
Designed by Mohamed Ibrahim © 2027. Offline, no ads, no tracking.

## Text
- Tanzil Project, Uthmani script, Hafs, with pause marks, sajdah and rub el-hizb signs (tools/tanzil_uthmani.txt = assets/quran.txt, byte for byte, notice kept in its header). Source: https://tanzil.net, terms https://tanzil.net/docs/text_license. Shown on the home screen with a link.
- Names, ayah counts and juz starts: Tanzil's own metadata (tools/quran-data.js -> Meta.java via tools/gen_data.py).
- Tanzil puts the basmala in front of ayah 1 of surahs 2-114 except 9. The app splits those first 4 words off and shows them as the header; nothing else is touched. (In Tanzil's data the basmala prefix of surahs 95 and 97 has an extra shadda; it is not displayed.)
- Font: Amiri Quran (SIL OFL).

## Integrity
- tools/verify_text.py: 6236 ayahs, 114 surahs, counts == Tanzil metadata, letters-skeleton equals quran.com's text_uthmani for 6236/6236 ayahs and alquran.cloud for 6234/6236 (12:39 and 12:41 differ by an extra letter in alquran.cloud, quran.com agrees with Tanzil). Not a human proofreading.
- In app: Quran.check() compares the bundled file's SHA-256 with the build-time hash, the 6236 total, 114 surahs, per-surah counts, and proves the surah boundaries (the lines starting with the basmala are exactly the first lines of surahs 2-8, 10-114).
- harness T.java: layout keeps every word and every ayah marker (114 surahs x 3 sizes); tampering is detected.

## Layout
Edge to edge: transparent status and nav bars, display cutout short edges, insets from WindowInsets. Drawing space is 360 units wide and as tall as the screen.
