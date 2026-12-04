# More coins on the road: exactly double the pickup cadence, and keep two
# consecutive pickups out of the same lane so they stay spread across the lanes.
# Coin value per pickup and the nitro ratio are unchanged.
# Executed inside build_html.py after patch_start.py.

sub("    if (frameCount % 68 === 0) spawnPickup();",
    "    if (frameCount % 34 === 0) spawnPickup();",
    'coin cadence')

sub("""function spawnPickup() {
    const lane = Math.floor(Math.random() * LANE_COUNT);""",
    """let lastPickupLane = -1;
function spawnPickup() {
    let lane = Math.floor(Math.random() * LANE_COUNT);
    if (LANE_COUNT > 1 && lane === lastPickupLane) {
        lane = (lane + 1 + Math.floor(Math.random() * (LANE_COUNT - 1))) % LANE_COUNT;
    }
    lastPickupLane = lane;""",
    'coin lane spread')

sub("    frameCount = 0;", "    frameCount = 0;\n    lastPickupLane = -1;", 'coin lane reset')

assert 'frameCount % 34 === 0' in html
