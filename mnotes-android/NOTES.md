# M Notes - Android, v1.0.3
# v1.0.3: overlays rewritten (his report 06:12). Menus, sheets and dialogs were translucent and the list
#         showed through them; the action menu floated at the bottom of the screen instead of at the row.
#         Now every overlay is an opaque panel on a solid scrim, drawn inside the activity (MainActivity
#         .showOverlay / CENTER|SHEET|MENU): the row menu is anchored under the dots it came from and flips
#         above near the bottom edge, sheets slide up 220 ms, menus scale in 190 ms, dialogs scale in 200 ms,
#         all decelerate, no bounce. Delete confirmations name the item on its own line with its URL and no
#         quote marks (UI.titleLine sets TEXT_DIRECTION_FIRST_STRONG, UI.ltrLine keeps URLs LTR), and every
#         delete removes by item id. test/robo/Flow.menuAndDeleteTargetTheRowYouTapped proves it: with three
#         links (two Arabic titles) it taps row 2's menu and checks the menu names row 2 only, the panel
#         background is alpha 255, the confirmation names row 2 and its URL, and only row 2 is deleted.
# v1.0.2: Design material section (separate link section with its own folders), in search and backup.
# v1.0.1: PC and Games sections, plain writing with no required fields; optional folders in every writing
#         section; empty states carry a + button.
# v1.0.0: offline notes app. Links, Important data (AES-256-GCM + fingerprint), Posts, Captions, Job messages,
#         one search, backup export/import, light and dark mode.
# Colours: Palette.java. Icons: Icon.java, 24x24 grid. Build: KPW=<keystore pw> OUT=M-Notes-1.0.3.apk ./build.sh
# Signed with ~/build/mnotes.jks, alias mnotes, certificate SHA-256
#   907d672f59bb6047010d14c39196f6da48853c17a87c7f9b655525e0c2614465
# Keystore password: vault "M Notes APK keystore"; private Drive copy of the keystore in the user's Drive.
# Off-device checks: test/robo/Shots.java renders every screen (including the row menu and the delete dialog
# in both modes); test/robo/Flow.java runs 10 tests.
Designed by Mohamed Ibrahim (c) 2027. Offline, no ads, no tracking.
