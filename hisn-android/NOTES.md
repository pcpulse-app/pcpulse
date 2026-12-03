# حصن المسلم - Android, v1.0.1
# v1.0.1: launcher icon replaced with the user-provided design (mosque, crescent, حصن المسلم). Adaptive bg #195336.

## 1.0.0
- Text: the complete Hisn al-Muslim from the publisher's own API (hisnmuslim.com): `husn_ar.json` index (132 chapters) plus one JSON per chapter. 267 adhkar, 50,626 characters, diacritics kept verbatim. `tools/fetch_husn.py` re-fetches it, `tools/gen_data.py` regenerates `Data.java`, and `tools/husn_ar_merged.json` is the exact text that shipped.
- The only change made to the feed text: NFKC on Arabic presentation forms (U+FE70..U+FEFF). Three chapter titles arrive in presentation forms ("اﻟﻤﺠلس") which no Arabic UI font renders; base letters and diacritics are unchanged.
- Fonts: `sans_ar.ttf` (Noto Sans Arabic Regular) for the adhkar body, `kufi.ttf` (Noto Kufi Arabic Bold) for headings and numbers, `amiri_bold.ttf` (Amiri Bold) for the app title, the credit line and for characters the body face lacks - ( ) [ ] * - — × and Latin.
  Reason: Java2D, which the preview shim uses, does not apply Amiri's GPOS mark attachment, so Amiri body text previews with detached harakat even though it is correct on a device. Noto Sans Arabic renders marks correctly in both, so previews stay honest. Amiri is only used for strings with no harakat (title, Latin credit) and for the punctuation fallback, which has none.
- `Px.drawMix` draws a string as runs: the main face for everything it covers, the fallback face for the rest, right-to-left in logical order, with bidi mirroring for ( ) [ ]. The `*` that separates ayahs in the feed is drawn as a small four-point star, not an asterisk.
- Icon: prayer beads (سبحة), `tools/icon.py` - adaptive foreground plus legacy rounded PNGs. Cream background, teal beads with two gold ones, gold imam bead and tassel.
- Layout: fixed 360x640 design space scaled to the device. Home = header plate with arch + lattice pattern + chapter list (badge, title, dhikr count); read screen = one card per dhikr with the counter, repeat chip, gold frame and corner stars when complete. Portrait only, immersive, LTR layout direction with hand-made RTL placement.
- Update check: GitHub releases with prefix `hisn-android-v`, `VERSION = 1.0.0`, installer through `content://com.mdibrahim.hisn.apk/update.apk`.
- The PNGs in `shots/` are rendered by a Java Canvas shim, not by a device. Nothing in this app has been run on a real phone.
- Release: tag `hisn-android-v1.0.0`, asset `Hisn-1.0.0.apk`, 726689 bytes, sha256 d065f9f1bd77ae7156d1757cc9de3e74b92e1c9435c5e34040c538435e5ad709, sources at 685a3b27fdff2cc35adc4f600fc489a7fa4cf938 (the tag commit), repo latest still v1.4.
