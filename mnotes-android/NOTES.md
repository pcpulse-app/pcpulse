# M Notes - Android, v1.0.2
# v1.0.2: adds the Design material section (his request 05:56): its own link section with folders he names,
#         kept separate from Links, included in search and backup. LinksScreen takes a `design` flag.
# v1.0.1: adds the PC and Games sections (his request 05:51, corrected 05:52: no pre-made fields, he writes
#         everything himself). Every writing section takes optional folders, empty states carry a + button,
#         nothing is required anywhere. Seven sections in all.
# v1.0.0: offline notes app. Links (folders), Important data (password + fingerprint, AES-256-GCM), Posts,
#         Captions, Job messages, one search, backup export/import, light and dark mode.
# Colours: Palette.java (red notebook + warm gold, both modes fully specified). Icons: Icon.java, 24x24 grid.
# Build: KPW=<keystore pw> OUT=M-Notes-1.0.2.apk ./build.sh (a javac failure now stops the build).
# Signed with ~/build/mnotes.jks, alias mnotes, certificate SHA-256
#   907d672f59bb6047010d14c39196f6da48853c17a87c7f9b655525e0c2614465
# Keystore password: vault "M Notes APK keystore"; private Drive copy of the keystore in the user's Drive.
# Off-device checks: test/robo/Shots.java renders every screen on the real Android graphics stack,
# test/robo/Flow.java walks the lock, folders, share, search, PC/Games, Design material and the backup
# round trip (9 tests).
Designed by Mohamed Ibrahim (c) 2027. Offline, no ads, no tracking.

## Sections
- Links and Design material: two separate link sections, each with its own folders (create, rename, delete);
  links move between folders; tap opens the phone browser.
- Important data: AES-256-GCM under a PBKDF2-SHA256 key (120k rounds) from his password; nothing readable
  before unlock; fingerprint unlock uses a keystore key that needs a fingerprint for every use.
- Posts, Captions, Job messages, PC, Games: a title and free text, optional folders, copy and share.
- Search: one box over every section; locked entries never appear and an unlocked entry shows only field names.
- Backup: one JSON file (important data stays encrypted inside it), restored through the file picker.
