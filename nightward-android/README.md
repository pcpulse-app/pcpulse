# الوردية — Nightward (Android)

لعبة رعب نفسي عربية في سبع ليالٍ. ممرض ليلي في جناح قديم بمستشفى، المرضى بيموتوا واحد ورا التاني، والحقيقة إنه هو اللي بيعمل ده — والقصة بتكشفها بالتدريج. WebView app: كل المحتوى في `assets/`، والقشرة الأصلية في `src/`.

- **Package:** `com.mdibrahim.nightward`
- **minSdk / targetSdk:** 26 / 34
- **Tag prefix (updater):** `nightward-android-v` — releases live in `pcpulse-app/pcpulse`
- **Asset name:** `Nightward-<version>.apk`
- **Signing alias:** `nightward` (keystore **not** in this repo; password = the vault login «Nightward APK keystore»)

## Version constant
- **Single source:** `src/MainActivity.java` -> `VERSION`. The About screen reads it through the JS bridge (`Android.version()`), so the footer, the About chip and the updater can never disagree.
- `build.sh` derives the output filename and the manifest `versionName` from that constant.
- `AndroidManifest.xml` -> `android:versionCode` still has to be incremented by hand per release.
- The updater compares the GitHub tag against `VERSION` and only offers a strictly newer version, so it can never re-offer the installed one.

## Build
```bash
export JAVA_HOME=~/tools/jdk            # JDK 17
export ANDROID_SDK=~/android-sdk        # build-tools 34.0.0 + platforms/android-34
KPW="$(cat ~/.vault/nightward-apk-keystore-*/password)" ./build.sh
```
Manual pipeline (no Gradle): aapt2 compile/link -> javac -> d8 -> zip dex -> zipalign -> apksigner.

## Layout
- `assets/index.html`, `app.css` — الشاشات واللوك (near-black green-grey #0A0F0D → #121A16، clinical #6E8B7A، pale #C9D2CB، rust #A8563C)، RTL، خط Cairo.
- `assets/story.js` — المحتوى كله: المقدمة، الليالي السبع (مشاهد، نقط التفاعل، الألغاز، سجل كل ليلة، المشاهد بين الليالي)، والنهايات التلاتة.
- `assets/game.js` — المحرك: التنقل، الحفظ، الدفتر، شيت المهمة (code / word / seq / order)، ورسم المشاهد SVG.
- `assets/cairo.ttf` — خط الواجهة.
- `src/MainActivity.java` — WebView host، جسر JS (save/load/vibrate/version/checkUpdate)، المُحدِّث.
- `src/ApkProvider.java` — content provider بيسلّم الـAPK المنزّل للمُثبِّت.

## Rules for adding a night
- كل ليلة لغز واحد بس، وينحل من حاجة ظاهرة في المشهد — ممنوع التخمين. الحل والملاحظات لازم يبقوا في الدفتر.
- كل ليلة بتقفل بسطر في سجل الوردية، وأغلب الليالي فيها سطر تاني بحبر مختلف (مش بخط يوسف) — ده الخيط الأساسي للرعب.
- التفاصيل الغلط أهم من الـjumpscare: عدد سراير بيتغير، مريض في أوضتين، ملف بتاريخ بكرة، لافتة مشرحة باسمه.
- ترتيب فتح الليالي في `state.unlocked`، والمحفوظ `nightward.v1` في SharedPreferences.

## Gotchas
- **Digits:** خط Cairo بيرمي الأرقام العربية-الهندية في الـRTL (١٠:٠٢ تظهر ٢٠:١). كل رقم في الواجهة بيمر على `ar()` في `game.js` اللي بيلفّه في `<span class="num">` بخط النظام.
- أرقام JS (طول الكود، الإجابات) لاتينية دايمًا؛ العرض بس هو اللي بيتحوّل.
- `supportsRtl="true"`، والواجهة `dir="rtl"`، والشاشات `.screen` بتتقلب بـ`go()`.
- `[hidden]{display:none!important}` في `app.css` ضرورية: من غيرها `display:flex` بيغطي على `hidden` والـsheet بيحجب الشاشة.
- المشاهد SVG مرسومة بالكود (مش صور)، فحجم الـAPK صغير (~400KB).
