# M Notes - Android, v1.0.5
# v1.0.5: adds the 18+ section (his request 06:53): one list holding links and notes together, always
#         locked, private. It has no plain file at all: the data lives only in adult-locked.json, AES-256-GCM
#         under a PBKDF2-SHA256 key (120k rounds) from the app password (the same one Important data uses).
#         First open asks for the password and creates it; there is no unlocked mode. Leaving the app relocks
#         it (MainActivity.onStop), the section is not in the search, and the backup carries the ciphertext
#         only. The home card shows "Locked - private to you" with no counts and no preview. Store.Item.kind
#         ("link"/"note") keeps the two entry types in one list.
#         test/robo/Flow.adultSectionIsAlwaysLockedAndEncrypted proves: nothing readable on disk, backup is
#         ciphertext, locked section returns no items, unlocking restores both kinds, both render.
# v1.0.4: Medicines & treatment section, plain notes with an optional password lock (off by default).
# v1.0.3: overlays rewritten (opaque panels on a solid scrim, row-anchored menu, bidi-safe delete dialogs,
#         deletes by item id, 190-220 ms decelerating motion).
# v1.0.2: Design material section (separate link section with its own folders), in search and backup.
# v1.0.1: PC and Games sections, plain writing with no required fields; optional folders in every writing
#         section; empty states carry a + button.
# v1.0.0: offline notes app. Links, Important data (AES-256-GCM + fingerprint), Posts, Captions, Job messages,
#         one search, backup export/import, light and dark mode.
# Colours: Palette.java. Icons: Icon.java, 24x24 grid. Build: KPW=<keystore pw> OUT=M-Notes-1.0.5.apk ./build.sh
# Signed with ~/build/mnotes.jks, alias mnotes, certificate SHA-256
#   907d672f59bb6047010d14c39196f6da48853c17a87c7f9b655525e0c2614465
# Keystore password: vault "M Notes APK keystore"; private Drive copy of the keystore in the user's Drive.
# Off-device checks: test/robo/Shots.java renders every screen (including the 18+ setup, locked and open
# states and the row menu / delete dialog in both modes); test/robo/Flow.java runs 12 tests.
Designed by Mohamed Ibrahim (c) 2027. Offline, no ads, no tracking.
