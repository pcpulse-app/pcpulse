# M Notes - Android, v1.0.0
# Offline notes app. Five sections: Links (folders he names himself), Important data (password +
# fingerprint, AES-256-GCM, entries with his own fields), Posts, Captions, Job messages (share to any app).
# One search over every section, backup export/import through the system file picker, light and dark mode.
# English UI, no account, no ads, no tracking. Network is used only when he taps Check for updates.
#
# Colours live in Palette.java (red notebook + warm gold, both modes fully specified).
# Icons are drawn on a 24x24 grid in Icon.java. Build: KPW=<keystore pw> ./build.sh
# Signed with ~/build/mnotes.jks, alias mnotes, certificate SHA-256
#   907d672f59bb6047010d14c39196f6da48853c17a87c7f9b655525e0c2614465
# Keystore password: vault "M Notes APK keystore", and a private Drive copy of the keystore itself.
# Screens and flows are checked off-device: test/robo/Shots.java renders every screen on the real
# Android graphics stack, test/robo/Flow.java walks the password lock, folders, share, search and the
# backup round trip (7 tests, all green).
Designed by Mohamed Ibrahim (c) 2027. Offline, no ads, no tracking.

## Sections
- Links: folders (create, rename, delete), links move between them, tap opens the phone browser.
- Important data: AES-256-GCM under a PBKDF2-SHA256 key (120k rounds) from his password; nothing is
  readable before unlock; fingerprint unlock uses a keystore key that needs a fingerprint for every use.
  Entries are title + any fields he adds + notes.
- Posts / Captions / Job messages: title + long text, copy and share.
- Search: one box over every section; locked entries never appear, and an unlocked entry shows only its
  field names, never the stored values.
- Backup: one JSON file (important data stays encrypted inside it), restored through the file picker.
