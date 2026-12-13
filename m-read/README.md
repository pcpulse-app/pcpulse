# M Read (v1.0.1)

Android app built for MD Ibrahim. It lists every app on the phone, lets him tick which
apps' notifications get read out loud, and reads them with the phone's Arabic voice,
exactly as the text was written, so Egyptian colloquial messages sound Egyptian.

- Male / Female voice choice by pitch, with a line in the app saying when a voice is
  approximated by pitch.
- Offline Arabic voice is the only default. Voices that need the internet are listed
  separately and need an explicit yes before use, because the speech engine then sends
  the notification text to its servers.
- One-time codes (OTP) are skipped by default; a switch turns that off.
- No internet permission in the app itself. Only QUERY_ALL_PACKAGES, to list apps.
- Red and black, English UI, credit block: Designed by Mohamed Ibrahim, (c) 2027.

## Layout

- `AndroidManifest.xml` - app and the NotificationListenerService
- `src/com/md/mread/` - MainActivity, ReadNotifService, SpeechEngine, Prefs, adapters,
  ToggleView (custom switch)
- `res/` - layouts, drawables, values, launcher icons
- `test/` - Robolectric tests: 8 notification-pipeline, 3 voice-choice, 2 screenshot renders
- `build.sh` - builds a signed APK with aapt2 + javac + d8 + apksigner, no Gradle

## Build

Needs JDK 17, Android build-tools 33.0.2 and platform android-33.

```
KS_PASS=<keystore password> bash build.sh
```

The signing keystore (`mread.jks`, alias `mread`) is NOT in this repository. It is kept
in MD Ibrahim's Drive and its password is in his Instinct vault, so future versions can
be signed with the same key and install over the current one.
