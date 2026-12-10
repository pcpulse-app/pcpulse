# ملف القضية — Mystery Case (Android)

لعبة تحقيق عربي في عشر قضايا متسلسلة داخل إطار قصة: المحامي «محمد إبراهيم» ومكتبه في وسط البلد، وكل قضية بتوصله بموكل. WebView app: كل المحتوى في `assets/`، والقشرة الأصلية في `src/`.

- **Package:** `com.mdibrahim.mysterycase`
- **minSdk / targetSdk:** 26 / 34
- **Tag prefix (updater):** `mysterycase-android-v` — releases live in `pcpulse-app/pcpulse`
- **Asset name:** `MysteryCase-<version>.apk`
- **Signing alias:** `mystery` (keystore **not** in this repo; store + key password = the vault login «M Clipboard APK keystore»)

## Version constant
- **Single source:** `src/MainActivity.java` -> `VERSION`. The About screen and the version chip read it through the JS bridge (`Android.version()`), so the UI can never disagree with the APK.
- `build.sh` derives the output filename and the manifest `versionName` from that constant.
- `AndroidManifest.xml` -> `android:versionCode` still has to be incremented by hand per release.
- The updater compares the GitHub tag against `VERSION` and only offers a strictly newer version, so it can never re-offer the installed one.

## Build
```bash
export JAVA_HOME=~/tools/jdk            # JDK 17
export ANDROID_SDK=~/android-sdk        # build-tools 34.0.0 + platforms/android-34
KPW=$(cat ~/.vault/m-clipboard-apk-keystore-cad638/password) ./build.sh
```
Manual pipeline (no Gradle): aapt2 compile/link -> javac -> d8 -> zip dex -> zipalign -> apksigner.

## Layout
- `assets/index.html`, `app.css` — screens and look (navy / amber / cream, RTL Arabic).
- `assets/case.js`, `cases2.js`, `cases3.js`, `cases4.js`, `cases5.js` — the ten cases as data. Each case: `id, num, title, place, when, client, story{intake,closing}, brief{lead,facts,how}, suspects[], evidence[], timeline[], links{}, hints[], solution{}, wrong{}`.
- `assets/game.js` — the case engine (evidence viewer, hotspots, lie pinning, hints, accusation, verdict). Exposes `window.Engine.open(caseObj, slot, hooks)`.
- `assets/story.js` — the frame: intro, shelf of case files, unlock order, ranks (متدرب -> محامي -> محامي أول -> شريك), save format `mysterycase.v2`, About/update/reset.
- `assets/*.jpg` — case scene photos (generated art), `assets/cairo.ttf` — UI font.
- `src/MainActivity.java` — WebView host, JS bridge (save/load/vibrate/version/checkUpdate), updater (GitHub releases API -> download -> system installer).
- `src/ApkProvider.java` — content provider that hands the downloaded APK to the installer.

## Rules for adding a case
- Every lie needs one `links` entry pointing at the evidence that disproves it, and `solution.proof` must be one of those evidence ids.
- `solution.culprit` must be a suspect id, and `wrong{}` needs a line for every suspect.
- Evidence 10–14 items, suspects 4–5, hints 3 per case.
- The culprit is never the loudest suspect; every innocent lie is explained in `solution.whyNot`.
- Save state is per case (`store.cases[num]`), so a new case never disturbs progress on another.

## Gotchas
- **Digits:** the bundled Cairo font mirrors Arabic-Indic digits in RTL runs (١٠:٠٢ renders as ٢٠:١). `game.js` wraps every digit run in `<span class="num">` which uses the system Arabic font. Dynamic numbers go through `Engine.ar()` so they get the same treatment.
- Numeric JS fields (`age`, `versionCode`) must use Western digits; Arabic-Indic digits are display-only.
- `supportsRtl="true"`, Arabic UI is `dir="rtl"`; all screens are `.screen` sections toggled by `go()` with a canonical back stack.
- File codes use `ملف ٢٠٢٦ · ٤٧` (middle dot) on purpose: a slash reverses inside RTL text.

## v1.2.0 — art update

- كل الأصول البصرية اللي المستخدم بعتها بقت جوه اللعبة: مجلدات القضايا على الرف، غلاف الملف،
  أوراق رسمية (تقرير طب شرعي، محضر معاينة، سجل مكالمات، سجل حريق، بيانات موكل، ورق فاضي)،
  ظرف أدلة، ختم «تم الحل»، أيقونات (عدسة، دبوس، قلم)، وورقة دفتر مسطر.
- رسالة التهديد بقت صورة على واتساب جوه موبايل الموكل (قضية ١) — الورقة مكتوبة بخط اليد
  ومنزّلة جوه المحادثة كصورة، وتحت الصورة نسخة مكبّرة تفضل مقروءة على الموبايل.
- الصور الأصلية كانت WebP وحوّلناها PNG جوه assets (u_*.png) وبعضها مقصوص من صفوف
  (أربع ورقات هوية + تلات أيقونات).
- نسخة 1.2.0، versionCode 4، نفس الحزمة ونفس مفتاح التوقيع — بتتثبت فوق 1.1.0.
