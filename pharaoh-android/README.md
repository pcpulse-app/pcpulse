# لعنة الفراعنة (Curse of the Pharaohs) - Android

2D pixel-art side-scrolling platformer. Custom Android View game, no engine, no third-party
libraries. All art is drawn in code with the Canvas API. The only bundled asset is the Arabic
pixel font (Handjet, instanced at weight 800, with Arabic joining tables).

- Package com.mdibrahim.pharaoh, minSdk 26, targetSdk 34, landscape only.
- 10 levels inside a pyramid plus a boss arena outside it. Levels unlock one by one.
- 15 monster types (scarab, mummy, scorpion, cobra, jackal, vulture, Anubis guard, cursed jar,
  sand worm, ghost pharaoh, waking statue, fire spirit, bat, crocodile, cursed priest).
- Boss: Anubis, two phases (sandstorm, shockwave, summons, dash).
- Intro cutscene, 10 papyri carrying the story, ending and "انتظر الجزء الثاني قريباً".
- Khopesh melee with a 3-hit combo, 3 hearts plus hearts found in levels, coins, jewels.
- Controls: left thumb = attack + jump, right thumb = left/right movement.
- Procedural chiptune music and sound effects synthesised at runtime (no audio files),
  with separate sound and music toggles in settings.
- Saved progress: coins, jewels, unlocked levels, collected papyri, toggles.
- Auto-update: checks this repo for the newest pharaoh-android-v* release.

Build: ./build.sh with KPW set to the keystore password (build-tools 34 needed).
