# The player car sits in the vertical middle of the play area, so his thumb
# never covers it while steering. Everything that spawns ahead still appears
# above the car and drives down past it.
# Executed inside build_html.py after patch_coins.py.

sub("""    if (!player.initialized) {
        player.x = roadLeft + roadWidth / 2 - player.width / 2;
        player.y = viewHeight - player.height - 135;
        player.initialized = true;""",
"""    if (!player.initialized) {
        player.x = roadLeft + roadWidth / 2 - player.width / 2;
        player.y = playerAnchorY();
        player.initialized = true;""", 'player anchor on resize')

sub("""    player.x = roadLeft + roadWidth / 2 - player.width / 2;
    player.y = viewHeight - player.height - 135;
    player.vx = 0;
    player.tilt = 0;""",
"""    player.x = roadLeft + roadWidth / 2 - player.width / 2;
    player.y = playerAnchorY();
    player.vx = 0;
    player.tilt = 0;""", 'player anchor on start')

sub("""    // حركة اللاعب الرأسية
    let targetY = viewHeight - player.height - 135;""",
"""    // حركة اللاعب الرأسية: العربية في نص الشاشة عشان صباعه ما يغطيهاش
    let targetY = playerAnchorY();""", 'player anchor in update')

sub("""// --- حالة اللعبة والمتغيرات ---""",
"""// العربية في نص مساحة اللعب رأسياً
function playerAnchorY() {
    return viewHeight * 0.5 - player.height / 2;
}

// --- حالة اللعبة والمتغيرات ---""", 'player anchor helper')

assert html.count('playerAnchorY()') >= 4
