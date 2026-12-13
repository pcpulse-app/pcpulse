M Read Android app source (v1.0.1).
Build: build.sh with KS_PASS from keystore-password.txt (JDK 17 + build-tools 33.0.2 + platform 33).
Signing key: mread.jks, alias mread (same key as v1.0.0, installs over it). Password also in his vault as "M Read APK keystore (live v1.0.0)".
Tests: /downloads/mread-src/test (Robolectric: 8 notification-pipeline tests, 3 voice tests, 2 screenshot renders).
