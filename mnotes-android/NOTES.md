# M Notes - Android, v1.0.11
# v1.0.11: bulk link import (Bulk.java). Settings > "Add many links at once", or the upload icon in the
#          Links / Design material headers. Paste one link per line, then pick a section and a folder;
#          a locked section asks for the password on the pad first. Each line becomes its own entry titled
#          with its domain (www dropped). Writing sections keep the link as a note (title = domain, body = URL);
#          Important data keeps it as an entry with a Link field. Lines that are not links and repeats are dropped.
# v1.0.10: two fixes. (1) In 18+ a note card opened the link sheet because the card's tap called edit() for
#          every non-link; it now calls noteEditor(item), so a note opens as a note and a link opens in the
#          browser. A test taps both cards and checks which editor opens and that the kind survives a save.
#          (2) The backspace glyph was pinned to the top left of its round key (FrameLayout default gravity);
#          it is now added with Gravity.CENTER in a 22dp box, same optical size as the digits.
# v1.0.9: the pad keys are a fixed 58dp square each, laid out with explicit params at add time, and every
#         ripple in the app is now bounded by its own rounded shape (UI.ripple mask). Without the mask the
#         press ripple on a key was unbounded and painted a big circle across the pad and the key above it.
#         A test at the phone's own size checks all twelve keys are equal, aligned and inside the screen.
# v1.0.8: every password is typed on an in-app number pad (Pad.java) instead of the phone keyboard:
#         round keys 1-9, then ABC / 0 / backspace. ABC brings the phone keyboard back for a password that
#         holds letters (needed for a password set before this version). Two-field screens (password + repeat)
#         take the digits in whichever field was tapped last. Tall centre panels now scroll instead of clipping.
# v1.0.7: the 18+ card is hidden on the home screen until three quick taps on the empty space at the bottom
#         left of the About card (left of Close, no visible control, no hint). Three more taps hide it again.
#         The section itself is unchanged: still password-locked, encrypted, out of search. MainActivity.adultTap().
# v1.0.6: adds the Music section (his request 06:57): plain free-text notes with folders, in search and backup,
#         both modes. Same code path as Posts/Captions/Job messages (TextsScreen type MUSIC, Store.music).
# v1.0.5: 18+ section, links and notes in one list, always locked, encrypted, out of search, ciphertext in backup.
# v1.0.4: Medicines & treatment section, plain notes with an optional password lock (off by default).
# v1.0.3: overlays rewritten (opaque panels on a solid scrim, row-anchored menu, bidi-safe delete dialogs,
#         deletes by item id, 190-220 ms decelerating motion).
# v1.0.2: Design material section (separate link section with its own folders), in search and backup.
# v1.0.1: PC and Games sections, plain writing with no required fields; optional folders in every writing
#         section; empty states carry a + button.
# v1.0.0: offline notes app. Links, Important data (AES-256-GCM + fingerprint), Posts, Captions, Job messages,
#         one search, backup export/import, light and dark mode.
# Colours: Palette.java. Icons: Icon.java, 24x24 grid. Build: KPW=<keystore pw> OUT=M-Notes-1.0.6.apk ./build.sh
# Signed with ~/build/mnotes.jks, alias mnotes, certificate SHA-256
#   907d672f59bb6047010d14c39196f6da48853c17a87c7f9b655525e0c2614465
# Keystore password: vault "M Notes APK keystore"; private Drive copy of the keystore in the user's Drive.
# Off-device checks: test/robo/Shots.java renders every screen; test/robo/Flow.java runs 13 tests.
Designed by Mohamed Ibrahim (c) 2027. Offline, no ads, no tracking.

## Sections (11 cards on home)
Links, Design material (both with folders, tap opens the browser), Important data (locked), Posts, Captions,
Job messages, PC, Games, Medicines & treatment (optional lock), Music, 18+ (always locked).
