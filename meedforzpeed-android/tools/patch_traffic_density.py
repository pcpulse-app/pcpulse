# Fewer civilian cars: longer spawn gap, lower double-spawn chance, hard cap.
# Executed inside build_html.py after patch_scroll.py.

sub("""    // توليد السيارات المدنية بكثافة عالية ومتزايدة مع التقدم
    const spawnInterval = Math.max(16, Math.floor(32 - score / 160));
    if (frameCount % spawnInterval === 0) {
        spawnEnemy();
        // فرصة لتوليد سيارة ثانية في حارة أخرى لزيادة زحام الطريق
        if (Math.random() < 0.48) {
            spawnEnemy();
        }
    }""",
"""    // زحمة معتدلة: عربيات مدنية أقل ومسافة أطول بينها
    const spawnInterval = Math.max(48, Math.floor(72 - score / 240));
    if (frameCount % spawnInterval === 0) {
        spawnEnemy();
        if (Math.random() < 0.2) {
            spawnEnemy();
        }
    }""", 'traffic density')

sub("""function spawnEnemy() {
    const lane = Math.floor(Math.random() * LANE_COUNT);""",
"""function spawnEnemy() {
    // سقف لعدد العربيات المدنية اللي على الطريق في نفس الوقت
    if (enemies.length >= 4 + Math.min(3, wantedLevel)) return;
    const lane = Math.floor(Math.random() * LANE_COUNT);""", 'traffic cap')
