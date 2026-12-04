# Keep every car strictly inside the drivable road surface (between the curbs).
# Executed inside build_html.py after patch_speed.py.

sub("""// --- توليد دورية شرطة ---""",
"""// ===== حدود الطريق: كل عربية تفضل جوه الأسفلت بين الرصيفين =====
// الرصيف والجراس والمناظر بره الطريق ديكور بس، مفيش عربية تدخلها.
const ROAD_PAD = 4;
function clampCarToRoad(car) {
    const min = roadLeft + ROAD_PAD;
    const max = roadLeft + roadWidth - car.width - ROAD_PAD;
    if (max <= min) {
        car.x = roadLeft + (roadWidth - car.width) / 2;
        if (car.vx) car.vx = 0;
        return car;
    }
    if (car.x < min) { car.x = min; if (car.vx) car.vx = 0; }
    else if (car.x > max) { car.x = max; if (car.vx) car.vx = 0; }
    return car;
}

// --- توليد دورية شرطة ---""", 'road clamp helper')

# player bounds
sub("""    const minX = roadLeft + 4;
    const maxX = roadLeft + roadWidth - player.width - 4;
    if (player.x < minX) { player.x = minX; player.vx = 0; }
    if (player.x > maxX) { player.x = maxX; player.vx = 0; }""",
"""    clampCarToRoad(player);""", 'player bounds')

# police bounds (was using the player's width)
sub("""        if (cop.x < minX) { cop.x = minX; cop.vx = 0; }
        if (cop.x > maxX) { cop.x = maxX; cop.vx = 0; }""",
"""        clampCarToRoad(cop);""", 'police bounds')

# police separation nudge must not push a car off the road
sub("""        // اصطدام الشرطة بالسيارات المدنية -> انفجار ومكافأة للاعب!""",
"""        clampCarToRoad(cop);

        // اصطدام الشرطة بالسيارات المدنية -> انفجار ومكافأة للاعب!""", 'police nudge bounds')

# police spawn: centre the car in the chosen lane
sub("""        spawnX = existing.x > roadLeft + roadWidth / 2
            ? roadLeft + laneWidth * 0.5
            : roadLeft + roadWidth - laneWidth * 0.5 - w;""",
"""        spawnX = existing.x > roadLeft + roadWidth / 2
            ? roadLeft + (laneWidth - w) / 2
            : roadLeft + roadWidth - laneWidth + (laneWidth - w) / 2;""", 'police spawn lane centre')

sub("""        speed: spec.speed
    });
}""",
"""        speed: spec.speed
    });
    clampCarToRoad(policeCars[policeCars.length - 1]);
}""", 'police spawn bounds')

sub("""        speedFactor: template.speedFactor
    });
}""",
"""        speedFactor: template.speedFactor
    });
    clampCarToRoad(enemies[enemies.length - 1]);
}""", 'traffic spawn bounds')

# the attract loop behind the start screen moves cars too
sub("""        player.x = roadLeft + roadWidth / 2 - player.width / 2 + Math.sin(Date.now() * 0.002) * (roadWidth * 0.22);
        player.tilt = Math.cos(Date.now() * 0.002) * 0.08;""",
"""        player.x = roadLeft + roadWidth / 2 - player.width / 2 + Math.sin(Date.now() * 0.002) * (roadWidth * 0.22);
        player.tilt = Math.cos(Date.now() * 0.002) * 0.08;
        clampCarToRoad(player);""", 'attract player bounds')

sub("""            cop.x += (player.x - cop.x) * 0.08;""",
"""            cop.x += (player.x - cop.x) * 0.08;
            clampCarToRoad(cop);""", 'attract police bounds')

assert 'clampCarToRoad' in html
