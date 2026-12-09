# ملف القضية — Mystery Case (Android)

لعبة تحقيق عربي (detective mystery) في قضية واحدة. WebView app: كل المحتوى في `assets/`، والقشرة الأصلية في `src/`.

- **Package:** `com.mdibrahim.mysterycase`
- **minSdk / targetSdk:** 26 / 34
- **Tag prefix (updater):** `mysterycase-android-v` — releases live in `pcpulse-app/pcpulse`
- **Asset name:** `MysteryCase-<version>.apk`
- **Signing alias:** `mystery` (keystore **not** in this repo; store + key password = the vault login «M Clipboard APK keystore», read with `tools vault write-file --name "M Clipboard APK keystore" --key password`)

## Version constant — must move together
1. `src/MainActivity.java` → `VERSION` (also what the footer prints, via the JS bridge)
2. `AndroidManifest.xml` → `android:versionName` + `android:versionCode` (increment the code)
3. `assets/index.html` → the `<span class="ver">` chip on the About screen
4. `build.sh` → the output APK filename

The updater compares the GitHub tag against `VERSION` and only offers a strictly newer version, so it can never re-offer the installed one.

## Build
```bash
export JAVA_HOME=~/tools/jdk            # JDK 17
export ANDROID_SDK=~/android-sdk        # build-tools 34.0.0 + platforms/android-34
KPW=$(cat ~/.vault/m-clipboard-apk-keystore-cad638/password) ./build.sh
```
Manual pipeline (no Gradle): aapt2 compile/link → javac → d8 → zip dex → zipalign → apksigner.

## Layout
- `assets/index.html`, `app.css`, `case.js`, `game.js` — the game. `case.js` holds the whole case (suspects, statements, evidence, contradiction links, hints, solution) as data.
- `assets/*.jpg` — case photos (generated art), `assets/cairo.ttf` — UI font.
- `src/MainActivity.java` — WebView host, JS bridge (save/load/vibrate/version/checkUpdate), updater (GitHub releases API → download → system installer).
- `src/ApkProvider.java` — content provider that hands the downloaded APK to the installer.

## Gotchas
- **Digits:** the bundled Cairo font mirrors Arabic-Indic digits in RTL runs (١٠:٠٢ renders as ٢٠:١). `game.js` wraps every digit run in `<span class="num">` which uses the system Arabic font. Keep that when adding text with numbers.
- `supportsRtl="true"`, Arabic UI is `dir="rtl"`; all screens are `.screen` sections toggled by `go()` with a canonical back stack.
- The case must stay solvable from the file alone: every lie in `CASE.links` needs one evidence id, and `CASE.solution.proof` must be an evidence item marked `decisive`.
