# M Notes - Android, v1.0.4
# v1.0.4: adds the Medicines & treatment section (his request 06:43), plain free-text notes with folders,
#         plus an optional lock he can turn on (off by default). Turning it on asks for the password: the
#         one Important data already uses, or a new one (which then also protects Important data). With the
#         lock on, the notes exist only in medicines-locked.json, AES-256-GCM under a PBKDF2-SHA256 key
#         (120k rounds); medicines.json is emptied, search skips the section, and the backup carries the
#         encrypted blob, never the text. Leaving the app relocks it. Settings > "Medicines and treatment"
#         turns it on or off; the section header has the same control (shield to lock, lock to relock).
#         test/robo/Flow.medicinesArePlainUntilLockedThenEncrypted proves: plain notes save and reload,
#         after locking neither file on disk contains the medicine text, the section is gated and out of
#         search, the backup carries the ciphertext, and unlocking restores the notes.
# v1.0.3: overlays rewritten (opaque panels on a solid scrim, row-anchored menu, bidi-safe delete dialogs,
#         deletes by item id, 190-220 ms decelerating motion).
# v1.0.2: Design material section (separate link section with its own folders), in search and backup.
# v1.0.1: PC and Games sections, plain writing with no required fields; optional folders in every writing
#         section; empty states carry a + button.
# v1.0.0: offline notes app. Links, Important data (AES-256-GCM + fingerprint), Posts, Captions, Job messages,
#         one search, backup export/import, light and dark mode.
# Colours: Palette.java. Icons: Icon.java, 24x24 grid. Build: KPW=<keystore pw> OUT=M-Notes-1.0.4.apk ./build.sh
# Signed with ~/build/mnotes.jks, alias mnotes, certificate SHA-256
#   907d672f59bb6047010d14c39196f6da48853c17a87c7f9b655525e0c2614465
# Keystore password: vault "M Notes APK keystore"; private Drive copy of the keystore in the user's Drive.
# Off-device checks: test/robo/Shots.java renders every screen (including the locked medicines screen and the
# row menu / delete dialog in both modes); test/robo/Flow.java runs 11 tests.
Designed by Mohamed Ibrahim (c) 2027. Offline, no ads, no tracking.
