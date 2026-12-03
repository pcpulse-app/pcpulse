package com.mdibrahim.pharaoh;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.Random;

public class Game {
    // ---------------- interfaces ----------------
    public interface Store {
        int getInt(String k, int d);

        void putInt(String k, int v);
    }

    public interface Host {
        void vibrate(int ms);

        void sfx(int id);

        void music(boolean on);
    }

    // ---------------- states ----------------
    static final int MENU = 0, LEVELSEL = 1, INTRO = 2, PLAY = 3, PAUSE = 4, SETTINGS = 5,
            DEAD = 6, WIN = 7, ENDING = 8, PAPER = 9;

    public int W = 0, H = 0;
    final Px g = new Px();
    Typeface ar, lat;
    Store store;
    Host host;
    final Random rnd = new Random(11);
    float time = 0;

    // ---------------- save ----------------
    int coins = 0, jewels = 0, unlocked = 1, papMask = 0;
    boolean sfxOn = true, musOn = true;
    boolean introSeen = false;

    // ---------------- ui ----------------
    int state = MENU;
    int selLevel = 0;
    float flashWhite = 0;
    int fadeDir = 0;
    float fade = 0;

    // ---------------- player ----------------
    float px, py, pvx, pvy;
    boolean onGround, faceRight = true;
    int hearts = 5, maxHearts = 5;
    int pose = 0;
    float animT = 0;
    float atkCd = 0, atkT = 0, combo = 0, comboT = 0;
    boolean atkHitDone = false;
    boolean hasKhopesh = false;
    float hurtT = 0;
    float invuln = 0;
    int runCoins = 0, runJewels = 0;
    boolean levelHadPap = false;

    // ---------------- world ----------------
    Level lv;
    float camX = 0, camY = 0, safeX = 0, safeY = 0;
    final ArrayList<Ent> ents = new ArrayList<Ent>();
    final ArrayList<Pick> picks = new ArrayList<Pick>();
    final ArrayList<Part> parts = new ArrayList<Part>();
    final ArrayList<Text> texts = new ArrayList<Text>();
    final ArrayList<Shot> shots = new ArrayList<Shot>();
    Boss boss;
    boolean bossDead = false;
    Boss bossBody;
    float bossDieT = 0;
    float levelTime = 0;
    float winT = 0;
    float deadT = 0;

    // ---------------- cutscenes ----------------
    int cutScene = 0;
    float cutT = 0;
    int endPanel = 0;
    float endT = 0;
    String paperText = null;
    int paperFrom = PLAY;

    // ---------------- touch ----------------
    final boolean[] btn = new boolean[4];
    final int[] pointerBtn = new int[12];
    final boolean[] pointerUsed = new boolean[12];

    public Game(Store s, Host h) {
        store = s;
        host = h;
        load();
    }

    public void setFonts(Typeface a, Typeface l) {
        ar = a;
        lat = l;
    }

    // =================================================================
    // save / load
    // =================================================================
    void load() {
        coins = store.getInt("coins", 0);
        jewels = store.getInt("jewels", 0);
        unlocked = Math.max(1, store.getInt("unlocked", 1));
        papMask = store.getInt("pap", 0);
        sfxOn = store.getInt("sfx", 1) == 1;
        musOn = store.getInt("mus", 1) == 1;
        introSeen = store.getInt("intro", 0) == 1;
    }

    void save() {
        store.putInt("coins", coins);
        store.putInt("jewels", jewels);
        store.putInt("unlocked", unlocked);
        store.putInt("pap", papMask);
        store.putInt("sfx", sfxOn ? 1 : 0);
        store.putInt("mus", musOn ? 1 : 0);
        store.putInt("intro", introSeen ? 1 : 0);
    }

    void sfx(int id) {
        if (sfxOn && host != null) host.sfx(id);
    }

    void vib(int ms) {
        if (host != null) host.vibrate(ms);
    }

    public void startMusic() { musicState(); }

    void musicState() {
        // music removed in 1.0.1; sound effects only
        if (host != null) host.music(false);
    }

    public void resize(int w, int h) {
        W = w;
        H = h;
    }

    public void pause() {
        if (state == PLAY) {
            state = PAUSE;
            save();
        }
    }

    public void back() {
        if (state == PLAY) state = PAUSE;
        else if (state == PAUSE || state == LEVELSEL || state == SETTINGS) state = MENU;
        else if (state == PAPER) state = paperFrom;
        else if (state == INTRO) state = MENU;
        else if (state == WIN) state = LEVELSEL;
        else if (state == DEAD) state = LEVELSEL;
    }

    // =================================================================
    // level start
    // =================================================================
    void startLevel(int idx) {
        selLevel = idx;
        lv = Level.build(idx);
        ents.clear();
        picks.clear();
        parts.clear();
        texts.clear();
        shots.clear();
        boss = null;
        bossDead = false;
        bossBody = null;
        bossDieT = 0;
        runCoins = 0;
        runJewels = 0;
        levelHadPap = false;
        // level 10 is the arena: he goes in with ten hearts, so the fight can be learned
        maxHearts = idx == 9 ? 10 : 5;
        hearts = maxHearts;
        hasKhopesh = idx > 0;
        for (int[] e : lv.enemies) addEnt(e[0], e[1], e[2]);
        for (int[] it : lv.items) picks.add(new Pick(it[0], it[1], it[2]));
        // the arena's camera is pinned to the left wall, so he starts a little further in or the
        // on-screen jump button sits right on top of him
        px = (idx == 9 ? 6 : 3) * Level.TILE;
        py = 15 * Level.TILE;
        g.zoom = 2f;   // the camera math below must not depend on render() having run first
        // snap the camera exactly where updatePlay will hold it, so the level does not slide open
        float vh0 = Px.VH / g.zoom;
        float mxy0 = lv.heightPx() - vh0;
        camY = Math.max(0, Math.min(mxy0, py - vh0 * 0.60f));
        safeX = px;
        safeY = py;
        pvx = 0;
        pvy = 0;
        onGround = true;
        faceRight = true;
        camX = 0;
        levelTime = 0;
        state = PLAY;
        musicState();
    }

    // =================================================================
    // update
    // =================================================================
    // Fixed timestep. The physics used to run on whatever dt the device produced, so a 90 Hz or
    // jittery display integrated gravity a different number of times per second and the jump height,
    // landing snap and camera smoothing all drifted with the frame rate. Now the simulation always
    // advances in exact 1/120 s steps no matter what the display does.
    static final float STEP = 1f / 120f;
    float acc = 0;
    int stepsRun = 0;

    public void update(float realDt) {
        if (realDt < 0) realDt = 0;
        if (realDt > 0.20f) realDt = 0.20f;      // a long stall must not teleport the world
        acc += realDt;
        int guard = 0;
        while (acc >= STEP && guard++ < 12) {
            step(STEP);
            stepsRun++;
            acc -= STEP;
        }
        if (acc > STEP * 12) acc = 0;            // drop the backlog instead of spiralling
    }

    void step(float dt) {
        if (dt > 0.05f) dt = 0.05f;
        time += dt;
        if (g.shake > 0) g.shake = Math.max(0, g.shake - dt * 30);
        if (flashWhite > 0) flashWhite = Math.max(0, flashWhite - dt * 3);
        for (int i = 0; i < 4; i++) { /* button state persists until touch up */ }

        switch (state) {
            case MENU:
                cutT += dt;
                break;
            case LEVELSEL:
            case SETTINGS:
                break;
            case INTRO:
                cutT += dt;
                break;
            case PLAY:
                updatePlay(dt);
                break;
            case PAPER:
                break;
            case DEAD:
                deadT += dt;
                updateParts(dt);
                break;
            case WIN:
                winT += dt;
                updateParts(dt);
                break;
            case ENDING:
                endT += dt;
                break;
        }
        if (fade > 0) fade = Math.max(0, fade - dt * 2.2f);
    }

    void updatePlay(float dt) {
        levelTime += dt;
        updatePlayer(dt);
        updateEnts(dt);
        updateBoss(dt);
        if (bossDieT > 0) {
            bossDieT -= dt;
            invuln = Math.max(invuln, 0.5f);
            // his body stays on the floor of the arena: the ending now waits behind the gate
        }
        updateShots(dt);
        updatePicks(dt);
        updateParts(dt);
        // camera
        float viewW = Px.VW / g.zoom;
        float target = px - viewW * 0.38f;
        if (boss != null && !bossDead) target = Math.max(target, boss.x - viewW * 0.55f);
        float max = lv.widthPx() - viewW;
        if (target < 0) target = 0;
        if (target > max) target = max;
        camX = target;
        if (camX < 0) camX = 0;
        g.camX = camX;   // fractional camera: rounding it to world pixels made the whole world judder
        float viewH = Px.VH / g.zoom;
        float targetY = py - viewH * 0.60f;
        float maxY = lv.heightPx() - viewH;
        if (targetY < 0) targetY = 0;
        if (targetY > maxY) targetY = maxY;
        camY += (targetY - camY) * Math.min(1, dt * 6);
        g.camY = camY;
        // falling in a pit: pits are the empty rows below the ground and bottom out on the
        // invisible world-boundary floor, so catch him the instant his feet pass below the rim -
        // same life-lost + safe-footing respawn as any fall, never a landing at the bottom
        if (py > Level.ROWS * Level.TILE - 8) fallOut();
        // reached the exit
        if (lv.index < 9 && px + 8 > lv.exitX && px - 8 < lv.exitX + Level.TILE && py > lv.exitY - 8) winLevel();
        // boss arena
        if (lv.index == 9 && boss == null && !bossDead && px > lv.arenaX - 40) spawnBoss();
        // the arena door only opens on Anubis's death, and walking into it starts the ending
        if (lv.index == 9 && bossDead && Math.abs(px - (lv.exitX + 8)) < 9 && py > lv.exitY - 8) {
            state = ENDING;
            endPanel = 0;
            endT = 0;
            save();
        }
    }

    // ---------------- player ----------------
    /** jump feel: clears 3.5 tiles, and a jump is never lost to a single unlucky frame */
    static final float JUMP_V = -340f;
    /** world px per animation step: 14 px at his 104 px/s run is 7.4 steps a second */
    static final float STEP_PX = 14f;
    static final float COYOTE = 0.10f;
    static final float JUMP_BUF = 0.12f;
    float coyote = 0, jumpBuf = 0;

    void updatePlayer(float dt) {
        float speed = 104;
        boolean left = btn[0], right = btn[1];
        float ax = (right ? 1 : 0) - (left ? 1 : 0);
        if (atkT > 0) ax *= 0.55f;
        pvx = ax * speed;
        if (ax != 0) faceRight = ax > 0;

        if (btn[2]) jumpBuf = JUMP_BUF;
        else if (jumpBuf > 0) jumpBuf -= dt;
        if (onGround) coyote = COYOTE;
        else if (coyote > 0) coyote -= dt;
        if (jumpBuf > 0 && coyote > 0 && atkT <= 0.1f) {
            pvy = JUMP_V;
            onGround = false;
            coyote = 0;
            jumpBuf = 0;
            sfx(Sound.JUMP);
            for (int i = 0; i < 5; i++) puff(px, py, Art.SAND);
        }
        // attack
        if (atkCd > 0) atkCd -= dt;
        if (btn[3] && atkCd <= 0 && hasKhopesh) {
            atkT = 0.26f;
            atkCd = 0.30f;
            atkHitDone = false;
            combo = (comboT > 0) ? (combo + 1) % 3 : 0;
            comboT = 0.7f;
            sfx(Sound.SLASH);
        }
        if (atkT > 0) {
            atkT -= dt;
            if (!atkHitDone && atkT < 0.18f) {
                atkHitDone = true;
                doSlash();
            }
        }
        if (comboT > 0) comboT -= dt;
        if (invuln > 0) invuln -= dt;
        if (hurtT > 0) hurtT -= dt;

        // gravity
        pvy += 950 * dt;
        if (pvy > 520) pvy = 520;
        float dx = pvx * dt, dy = pvy * dt;
        float px0 = px;
        moveX(dx);
        moveY(dy);
        // distance he actually covered: pushing into a wall is not a step, so the run cycle is driven
        // by ground covered instead of the clock and his feet can never slide
        float movedX = Math.abs(px - px0);

        // animation pose
        if (hurtT > 0) pose = 5;
        else if (atkT > 0) pose = 4;
        else if (!onGround) pose = pvy < 0 ? 2 : 3;
        else if (movedX > 0.08f) pose = 1;
        else pose = 0;
        if (pose == 1) animT += movedX / STEP_PX;   // one sprite step every 14 px of ground

        // spikes
        if (lv.spikeAt(px - 5, py - 12, 10, 12)) hurt(1, false);
        // remember the last safe footing for pit falls
        if (onGround && py < Level.ROWS * Level.TILE && !lv.spikeAt(px - 5, py - 2, 10, 3)
                && lv.boxHits(px - 5, py + 1, 10, 4)) {
            safeX = px;
            safeY = py;
        }

        // pickups
    }

    void moveX(float dx) {
        float nx = px + dx;
        if (!lv.boxHits(nx - 5, py - 15, 10, 15)) px = nx;
        else {
            // try a small step up (stair assist)
            if (onGround && !lv.boxHits(nx - 5, py - 15 - 6, 10, 15)) {
                px = nx;
                py -= 6;
            } else {
                pvx = 0;
            }
        }
        if (px < 6) px = 6;
        if (px > lv.widthPx() - 6) px = lv.widthPx() - 6;
    }

    static boolean DBG = false;

    void moveY(float dy) {
        float ny = py + dy;
        if (DBG) System.out.println("   moveY in py=" + py + " dy=" + dy + " probe=" + lv.boxHits(px - 5, py, 10, 2)
                + " bodyHit=" + lv.boxHits(px - 5, ny - 15, 10, 15));
        // resting probe: the feet sit exactly on the surface, so gravity must not push the player
        // a fraction of a pixel into the floor and back every frame (that flipped onGround and made
        // the hero flicker between the idle and falling sprite, which is what looked like shaking)
        if (dy > 0) {
            int feetRow = (int) Math.floor(py / Level.TILE);
            int hit = lv.firstSolidRow(px - 5, 10, feetRow, feetRow + 1);
            // snap to the top of the tile that is actually there. Snapping to the top of the row the
            // feet happen to be in teleported the player 15px up off every floating platform, so he
            // bounced there forever instead of standing on it.
            if (hit >= 0 && hit * Level.TILE - py <= 2f) {
                py = hit * Level.TILE;
                pvy = 0;
                onGround = true;
                return;
            }
        }
        // floating platforms are fully solid: a jump from below bonks the underside and the
        // sides block like any wall. One-way pass-through let him embed inside the tile, where
        // the landing snap and the push-out fought every frame and the hero jittered in place.
        boolean blocked = lv.boxHits(px - 5, ny - 15, 10, 15);
        if (!blocked) {
            py = ny;
            if (dy > 0) onGround = false;
        } else {
            if (dy > 0) {
                if (!onGround) {
                    for (int i = 0; i < 4; i++) puff(px, py, Art.SAND_D);
                    sfx(Sound.LAND);
                }
                // snap to the top of the tile
                py = (float) (Math.floor((py + dy) / Level.TILE) * Level.TILE);
                onGround = true;
            } else {
                // head hit a ceiling while rising: just stop. The old code recomputed the feet from the
                // player's own row, which shoved him 31px DOWN, through the floor and into the earth below
                // it (he then fell out of the level). Standing under a floating platform was enough to do it.
                pvy = 0;
            }
            pvy = 0;
        }
        if (DBG) System.out.println("   moveY out py=" + py + " gnd=" + onGround);
        if (onGround && !lv.boxHits(px - 5, py + 1, 10, 2)) {
            // walked off a ledge
            onGround = false;
        }
    }

    void doSlash() {
        float reach = 15 + (combo == 2 ? 6 : 0);
        float hx = faceRight ? px + 2 : px - 2 - reach;
        float hy = py - 16;
        float hw = reach, hh = 16;
        int dmg = combo == 2 ? 4 : 2;
        boolean any = false;
        for (Ent e : ents) {
            if (e.dead || e.dying > 0) continue;
            if (hx < e.x + e.w / 2 && hx + hw > e.x - e.w / 2 && hy < e.y && hy + hh > e.y - e.h) {
                hurtEnt(e, dmg, faceRight ? 1 : -1);
                any = true;
            }
        }
        if (boss != null && !bossDead) {
            if (hx < boss.x + 18 && hx + hw > boss.x - 18 && hy < boss.y && hy + hh > boss.y - 44) {
                hurtBoss(dmg);
                any = true;
            }
        }
        if (any) {
            g.shake = Math.min(6, g.shake + 2.5f);
            vib(18);
        }
        for (int i = 0; i < 6; i++) {
            float a = (float) (rnd.nextFloat() * 1.2 - 0.6);
            parts.add(new Part(faceRight ? px + 12 : px - 12, py - 12, (faceRight ? 1 : -1) * 90 * (float) Math.cos(a), 60 * (float) Math.sin(a) - 20, 0.25f, Art.GOLD_L, 2));
        }
    }

    void fallOut() {
        hearts--;
        sfx(Sound.HURT);
        vib(70);
        g.shake = 6;
        if (hearts <= 0) { die(); return; }
        px = safeX;
        py = safeY;
        pvx = 0;
        pvy = 0;
        invuln = 1.4f;
        camX = Math.max(0, px - (Px.VW / g.zoom) * 0.38f);
    }

    void hurt(int dmg, boolean fall) {
        if (invuln > 0 && !fall) return;
        hearts -= dmg;
        invuln = 1.1f;
        hurtT = 0.35f;
        g.shake = 7;
        flashWhite = 0.25f;
        sfx(Sound.HURT);
        vib(45);
        for (int i = 0; i < 10; i++)
            parts.add(new Part(px, py - 10, (float) (rnd.nextDouble() * 160 - 80), (float) (-rnd.nextDouble() * 140), 0.5f, Art.BLOOD, 2));
        if (hearts <= 0) die();
    }

    void die() {
        state = DEAD;
        deadT = 0;
        sfx(Sound.DEATH);
        vib(200);
        for (int i = 0; i < 18; i++)
            parts.add(new Part(px, py - 10, (float) (rnd.nextDouble() * 200 - 100), (float) (-rnd.nextDouble() * 200), 0.8f, Art.BLOOD, 2));
    }

    void winLevel() {
        state = WIN;
        winT = 0;
        coins += runCoins;
        jewels += runJewels;
        if (lv.index < 9) unlocked = Math.max(unlocked, lv.index + 2);
        else unlocked = 10;
        save();
        sfx(Sound.HEART);
    }

    // ---------------- entities ----------------
    void addEnt(int type, float x, float y) {
        Ent e = new Ent();
        e.type = type;
        e.x = x;
        e.y = y;
        e.homeX = x;
        e.homeY = y;
        if (type == 0) e.homeY = y - 12;   // scarab hovers a tile above its spawn
        if (type == 5) e.homeY = y - 24;   // vulture cruises above the ground line
        e.dir = rnd.nextBoolean() ? 1 : -1;
        e.w = 14;
        e.h = 14;
        e.hp = 3;
        switch (type) {
            case 0: e.hp = 2; e.w = 12; e.h = 10; break;                 // scarab
            case 1: e.hp = 5; e.w = 13; e.h = 16; e.speed = 22; break;    // mummy
            case 2: e.hp = 3; e.w = 14; e.h = 12; break;                  // scorpion
            case 3: e.hp = 3; e.w = 12; e.h = 16; break;                  // cobra
            case 4: e.hp = 3; e.w = 14; e.h = 12; e.speed = 46; break;    // jackal
            case 5: e.hp = 2; e.w = 14; e.h = 12; e.fly = true; break;    // vulture
            case 6: e.hp = 6; e.w = 14; e.h = 18; e.speed = 18; break;    // guard
            case 7: e.hp = 4; e.w = 13; e.h = 16; break;                  // jar
            case 8: e.hp = 4; e.w = 14; e.h = 14; e.burrow = true; break; // worm
            case 9: e.hp = 4; e.w = 13; e.h = 16; e.fly = true; break;    // ghost
            case 10: e.hp = 5; e.w = 14; e.h = 18; break;                 // statue
            case 11: e.hp = 3; e.w = 12; e.h = 14; break;                 // fire spirit
            case 12: e.hp = 2; e.w = 14; e.h = 10; e.fly = true; break;   // bat
            case 13: e.hp = 5; e.w = 18; e.h = 12; break;                 // crocodile
            default: e.hp = 4; e.w = 13; e.h = 17; break;                 // priest
        }
        ents.add(e);
    }

    void hurtEnt(Ent e, int dmg, int knock) {
        if (e.type == 6 && ((knock > 0 && e.dir > 0) || (knock < 0 && e.dir < 0)) && e.awake > 0) {
            // guard blocks from the front
            sfx(Sound.HIT);
            for (int i = 0; i < 4; i++) parts.add(new Part(e.x, e.y - 10, knock * 60 * rnd.nextFloat(), -30, 0.25f, Art.GREY_L, 1));
            return;
        }
        e.hp -= dmg;
        e.flash = 0.14f;
        e.knock = knock * 70;
        e.awake = 3;
        sfx(Sound.HIT);
        if (e.hp <= 0) {
            // every type now renders from one of the user's sheets (Art.sheetType remaps the old
            // generated ones), so every non-jar monster gets a death pose; jars still shatter at once
            if (e.type != 7 && Art.MON != null && Art.sheetType(e.type) < Art.MON.length && Art.MON[Art.sheetType(e.type)] != null) { e.dying = 0.9f; } else e.dead = true;
            for (int i = 0; i < 10; i++)
                parts.add(new Part(e.x, e.y - 8, (float) (rnd.nextDouble() * 140 - 70), (float) (-rnd.nextDouble() * 120), 0.6f, Art.RED_D, 2));
            if (rnd.nextInt(100) < 55) picks.add(new Pick(0, e.x, e.y - 10));
            if (rnd.nextInt(100) < 12) picks.add(new Pick(1, e.x, e.y - 12));
            g.shake = Math.min(6, g.shake + 1.5f);
        }
    }

    /** turn to face the player, but only when he is clear of a dead zone and the last turn has
     *  finished. Without this a monster the player stands on top of mirrors every single frame. */
    void face(Ent e, float dt) {
        if (e.faceDwell > 0) { e.faceDwell -= dt; return; }
        float d = px - e.x;
        if (Math.abs(d) < 7) return;
        int want = d > 0 ? 1 : -1;
        if (want != e.dir) { e.dir = want; e.faceDwell = 0.28f; }
    }

    /** real ground (not a floating one-way ledge) under the tile one step ahead of the monster */
    boolean groundAhead(Ent e) {
        int c = (int) Math.floor((e.x + e.dir * 9) / Level.TILE);
        int r = (int) Math.floor((e.y + 2) / Level.TILE);
        byte b = lv.at(c, r);
        return b == Level.SOLID || b == Level.STONE2;
    }

    /** standing on something solid or on a ledge: anything but empty air */
    boolean supported(Ent e) {
        int c = (int) Math.floor(e.x / Level.TILE);
        int r = (int) Math.floor((e.y + 2) / Level.TILE);
        byte b = lv.at(c, r);
        return b == Level.SOLID || b == Level.STONE2 || b == Level.PLAT;
    }

    /** put a monster down on the surface it just landed on: the first solid row its feet touch.
     *  The old line snapped to the row the feet were inside, which during a fast fall is the row
     *  ABOVE the surface, so a leaping monster came to rest a whole tile up in the air. */
    void land(Ent e) {
        int r0 = (int) Math.floor(e.y / Level.TILE);
        int r = lv.firstSolidRow(e.x - 1, 2, r0, r0 + 1);   // the column under its centre, nothing else
        if (r < 0) return;
        e.y = r * Level.TILE;
        e.onGround = true;
        e.vy = 0;
    }

    /** gravity for every monster that does not fly, run whether or not it is awake: an enemy that
     *  is off screen must still finish its fall instead of freezing in the air where it jumped */
    void settle(Ent e, float dt) {
        if (e.type == 0 || e.type == 5 || e.type == 8 || e.type == 9 || e.type == 12) return;
        if (!supported(e)) e.onGround = false;
        if (e.onGround) return;
        e.vy += 900 * dt;
        e.y += e.vy * dt;
        if (lv.boxHits(e.x - 6, e.y, 12, 2)) land(e);
    }

    void updateEnts(float dt) {
        for (int i = ents.size() - 1; i >= 0; i--) {
            Ent e = ents.get(i);
            if (e.dead) { ents.remove(i); continue; }
            if (e.dying > 0) {
                e.dying -= dt;
                e.t += dt;
                if (e.dying <= 0) ents.remove(i);
                continue;
            }
            if (e.flash > 0) e.flash -= dt;
            if (e.awake > 0) e.awake -= dt;
            float distX = px - e.x, distY = (py - 8) - (e.y - e.h / 2);
            float adx = Math.abs(distX);
            boolean active = adx < 190;
            e.t += dt;
            if (!active) {
                // out of range: still finish the fall, so no enemy can hang in mid-air off screen
                settle(e, dt);
                continue;
            }
            float ex0 = e.x;

            switch (e.type) {
                case 0: // scarab: flying patrol, hovers over its spawn point
                    e.x += e.dir * 34 * dt;
                    if (e.dir > 0 && lv.boxHits(e.x + 7, e.y - e.h, 2, e.h - 2)) e.dir = -1;
                    if (e.dir < 0 && lv.boxHits(e.x - 9, e.y - e.h, 2, e.h - 2)) e.dir = 1;
                    e.y = e.homeY + (float) Math.sin(e.t * 3) * 4;
                    break;
                case 1: // mummy: slow chase, swings when he is in reach and holds the swing
                    if (adx < 150) face(e, dt);
                    if (groundAhead(e)) e.x += e.dir * 34 * dt; else e.dir = -e.dir;
                    if (lv.boxHits(e.x + e.dir * 8, e.y - e.h, 2, e.h - 2)) e.dir = -e.dir;
                    if (adx < 24) e.atkWin = 0.45f;
                    break;
                case 2: { // scorpion: charge
                    if (adx < 110 && Math.abs(distY) < 30) e.state = 1;
                    if (e.state == 1) {
                        if (Math.abs(distX) > 7) e.dir = distX > 0 ? 1 : -1;
                        if (groundAhead(e)) e.x += e.dir * 96 * dt; else e.state = 0;   // stop at a ledge
                    } else if (groundAhead(e)) e.x += e.dir * 26 * dt;
                    else e.dir = -e.dir;
                    if (lv.boxHits(e.x + 8, e.y - e.h, 2, e.h)) e.state = 0;
                    break;
                }
                case 3: { // cobra: spits venom
                    face(e, dt);
                    e.timer -= dt;
                    if (e.timer <= 0 && adx < 150) {
                        e.timer = 2.1f;
                        shots.add(new Shot(e.x + e.dir * 6, e.y - 12, e.dir * 105, -18, 0, 1));
                        sfx(Sound.SHOT);
                    }
                    break;
                }
                case 4: { // jackal: leap
                    face(e, dt);
                    if (e.onGround) {
                        e.timer -= dt;
                        if (e.timer <= 0 && adx < 130) {
                            e.timer = 1.8f;
                            e.vy = -230;
                            e.vx = e.dir * 110;
                            e.onGround = false;
                        } else if (groundAhead(e)) {
                            e.x += e.dir * 42 * dt;
                        } else e.dir = -e.dir;
                    } else {
                        e.x += e.vx * dt;              // the fall itself is settle()'s job
                    }
                    break;
                }
                case 5: // vulture: sine flight
                    face(e, dt);
                    e.x += e.dir * 38 * dt;
                    e.y = e.homeY + (float) Math.sin(e.t * 2.4) * 16;
                    break;
                case 6: // guard: patrol toward player
                    if (adx < 150) face(e, dt);
                    if (groundAhead(e)) e.x += e.dir * 30 * dt; else e.dir = -e.dir;
                    if (lv.boxHits(e.x + e.dir * 8, e.y - e.h, 2, e.h - 2)) e.dir = -e.dir;
                    break;
                case 7: { // jar: 3-way orbs
                    e.timer -= dt;
                    if (e.timer <= 0 && adx < 170) {
                        e.timer = 2.4f;
                        for (int k = -1; k <= 1; k++)
                            shots.add(new Shot(e.x, e.y - 12, (distX > 0 ? 1 : -1) * 80, k * 34, 1, 1));
                        sfx(Sound.SHOT);
                    }
                    break;
                }
                case 8: { // worm: burrow and bite
                    e.timer -= dt;
                    if (e.state == 0) {
                        if (e.timer <= 0 && adx < 90) { e.state = 1; e.timer = 1.1f; e.x = px + (distX > 0 ? -10 : 10); }
                    } else {
                        if (e.timer <= 0) { e.state = 0; e.timer = 1.8f; }
                    }
                    break;
                }
                case 9: // ghost: drift through walls
                    face(e, dt);
                    e.x += e.dir * 26 * dt;
                    e.y += ((py - 10) - e.y) * 0.6f * dt;
                    break;
                case 10: // statue: wake and slam
                    if (e.state == 0 && adx < 46) { e.state = 1; e.timer = 0.6f; e.awake = 2; g.shake = 4; sfx(Sound.BOSS_HIT); }
                    else if (e.state == 1) {
                        e.timer -= dt;
                        if (e.timer <= 0) { e.state = 0; e.timer = 2.2f; }
                        if (groundAhead(e)) e.x += (distX > 0 ? 1 : -1) * 30 * dt;
                    }
                    break;
                case 11: { // fire spirit: hops and leaves fire
                    if (e.onGround) {
                        e.timer -= dt;
                        if (e.timer <= 0) {
                            e.timer = 1.3f;
                            e.vy = -200;
                            e.vx = (distX > 0 ? 1 : -1) * 60;
                            e.onGround = false;
                            shots.add(new Shot(e.x, e.y - 2, 0, 0, 2, 0));
                        }
                    } else {
                        e.x += e.vx * dt;              // the fall itself is settle()'s job
                    }
                    break;
                }
                case 12: // bat: a smooth swoop. The old line added a 9 Hz sine to its speed and drifted
                         // its height on another sine, which read as random jitter rather than flight
                    face(e, dt);
                    e.x += e.dir * 58 * dt;
                    e.y = e.homeY + (float) Math.sin(e.t * 2.2f) * 12;
                    break;
                case 13: { // crocodile: lunges up
                    if (adx < 60 && e.timer <= 0) {
                        e.timer = 2.4f;
                        e.vy = -300;
                        e.onGround = false;
                    }
                    e.timer -= dt;
                    if (!e.onGround) {
                        e.x += (distX > 0 ? 1 : -1) * 40 * dt;   // the fall itself is settle()'s job
                        if (e.y > Level.ROWS * Level.TILE) { e.onGround = true; e.vy = 0; }
                    }
                    break;
                }
                default: { // priest: teleport and homing bolt
                    e.timer -= dt;
                    if (e.timer <= 0 && adx < 170) {
                        e.timer = 2.8f;
                        if (rnd.nextBoolean()) {
                            e.x = px + (distX > 0 ? -50 : 50);
                            e.y = py;
                            for (int k = 0; k < 8; k++)
                                parts.add(new Part(e.x, e.y - 10, (float) (rnd.nextDouble() * 80 - 40), (float) (-rnd.nextDouble() * 80), 0.4f, Art.CYAN, 2));
                        }
                        shots.add(new Shot(e.x, e.y - 14, (distX > 0 ? 1 : -1) * 90, -20, 3, 1));
                        sfx(Sound.SHOT);
                    }
                    break;
                }
            }
            // 1.0.10: one gravity for every monster that does not fly, run here for awake monsters
            // and for out-of-range ones above. A monster only counts as standing if the column under
            // its centre is solid, so it can no longer rest on the tile next door and hang in the air.
            settle(e, dt);
            // step clock: the walk cycle advances with ground covered, so a blocked or crawling
            // monster does not windmill its legs in place
            e.gait += Math.abs(e.x - ex0) / 10f;
            if (e.atkWin > 0) e.atkWin -= dt;
            // knockback
            if (e.knock != 0) {
                e.x += e.knock * dt;
                e.knock *= 0.82f;
                if (Math.abs(e.knock) < 3) e.knock = 0;
            }
            // contact damage
            if (invuln <= 0 && Math.abs(e.x - px) < (e.w / 2 + 5) && Math.abs((e.y - e.h / 2) - (py - 7)) < (e.h / 2 + 7)) {
                if (!(e.type == 8 && e.state == 0) && !(e.type == 10 && e.state == 0))
                    hurt(1, false);
            }
        }
    }

    void updateShots(float dt) {
        for (int i = shots.size() - 1; i >= 0; i--) {
            Shot s = shots.get(i);
            s.t += dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            if (s.kind == 1) s.vy += 40 * dt;      // orb falls slightly
            if (s.kind == 2) { if (s.t > 2.5f) shots.remove(i); continue; } // fire patch stays
            if (s.kind == 3) { // homing
                float a = (float) Math.atan2((py - 8) - s.y, px - s.x);
                s.vx += (float) Math.cos(a) * 90 * dt;
                s.vy += (float) Math.sin(a) * 90 * dt;
                float sp = (float) Math.sqrt(s.vx * s.vx + s.vy * s.vy);
                if (sp > 130) { s.vx *= 130 / sp; s.vy *= 130 / sp; }
            }
            if (s.t > 4) { shots.remove(i); continue; }
            if (s.kind == 1 || s.kind == 3) {
                if (Math.abs(s.x - px) < 9 && Math.abs(s.y - (py - 8)) < 11) {
                    hurt(1, false);
                    shots.remove(i);
                    continue;
                }
            }
            if (s.kind == 2) {
                if (Math.abs(s.x - px) < 8 && Math.abs(s.y - (py - 4)) < 10) hurt(1, false);
                continue;
            }
            if (lv.boxHits(s.x - 2, s.y - 2, 4, 4)) {
                for (int k = 0; k < 4; k++)
                    parts.add(new Part(s.x, s.y, (float) (rnd.nextDouble() * 60 - 30), (float) (-rnd.nextDouble() * 60), 0.3f, Art.CYAN, 1));
                shots.remove(i);
            }
        }
    }

    void updatePicks(float dt) {
        for (int i = picks.size() - 1; i >= 0; i--) {
            Pick p = picks.get(i);
            p.t += dt;
            float dx = p.x - px, dy = p.y - (py - 8);
            if (Math.abs(dx) < 14 && Math.abs(dy) < 18) {
                switch (p.kind) {
                    case 0:
                        runCoins++;
                        sfx(Sound.COIN);
                        break;
                    case 1:
                        runJewels++;
                        sfx(Sound.GEM);
                        break;
                    case 2:
                        hearts = Math.min(maxHearts, hearts + 1);
                        sfx(Sound.HEART);
                        texts.add(new Text("قلب", p.x, p.y - 6, Art.RED, 1.2f));
                        break;
                    case 3:
                        levelHadPap = true;
                        papMask |= (1 << lv.index);
                        save();
                        sfx(Sound.PAP);
                        paperText = Story.PAPYRI[lv.index];
                        paperFrom = PLAY;
                        state = PAPER;
                        break;
                    case 4:
                        hasKhopesh = true;
                        sfx(Sound.HEART);
                        texts.add(new Text(Story.NEW_WEAPON, px, py - 26, Art.GOLD_L, 2.0f));
                        break;
                }
                if (p.kind == 0 || p.kind == 1 || p.kind == 2)
                    for (int k = 0; k < 4; k++)
                        parts.add(new Part(p.x, p.y, (float) (rnd.nextDouble() * 60 - 30), (float) (-rnd.nextDouble() * 70), 0.35f, p.kind == 1 ? Art.CYAN : Art.GOLD_L, 1));
                picks.remove(i);
            }
        }
    }

    // ---------------- particles ----------------
    void updateParts(float dt) {
        for (int i = parts.size() - 1; i >= 0; i--) {
            Part p = parts.get(i);
            p.t -= dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.vy += 320 * dt;
            if (p.t <= 0) parts.remove(i);
        }
        for (int i = texts.size() - 1; i >= 0; i--) {
            Text t = texts.get(i);
            t.t -= dt;
            t.y -= 22 * dt;
            if (t.t <= 0) texts.remove(i);
        }
    }

    void puff(float x, float y, int col) {
        parts.add(new Part(x + (float) (rnd.nextDouble() * 8 - 4), y, (float) (rnd.nextDouble() * 50 - 25), (float) (-rnd.nextDouble() * 30), 0.3f, col, 2));
    }

    // =================================================================
    // BOSS
    // =================================================================
    static class Boss {
        float x, y, vx, vy;
        int hp = 90, maxHp = 90, phase = 1;
        float t = 0, timer = 2f, flash = 0;
        boolean grounded = true;
        int act = 0;
        int face = -1;
        float atk = 0, lastX = 0, walkT = 0;
        int pending = -1;      // the attack he is winding up, -1 when none
    }

    static class Ent {
        int type, hp, dir = 1, state = 0;
        float x, y, w = 14, h = 14, vx, vy, speed = 0, homeX, homeY, t = 0, timer = 1.5f, flash = 0, knock = 0, awake = 0, dying = 0;
        float gait = 0;       // steps taken, from distance travelled: drives the walk cycle
        float faceDwell = 0;  // time left before he may flip again, so a turn can never flicker
        float atkWin = 0;     // how long the swing pose stays up once he is in reach
        boolean dead = false, fly = false, burrow = false, onGround = true;
        int variant = 0;
    }

    static class Pick {
        int kind;
        float x, y, t = 0;

        Pick(int k, float x, float y) {
            kind = k;
            this.x = x;
            this.y = y;
        }
    }

    static class Part {
        float x, y, vx, vy, t;
        int col, s;

        Part(float x, float y, float vx, float vy, float t, int col, int s) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.t = t;
            this.col = col;
            this.s = s;
        }
    }

    static class Text {
        String s;
        float x, y, t;
        int col;

        Text(String s, float x, float y, int col, float t) {
            this.s = s;
            this.x = x;
            this.y = y;
            this.col = col;
            this.t = t;
        }
    }

    static class Shot {
        float x, y, vx, vy, t = 0;
        int kind, dmg;

        Shot(float x, float y, float vx, float vy, int kind, int dmg) {
            this.x = x;
            this.y = y;
            this.vx = vx;
            this.vy = vy;
            this.kind = kind;
            this.dmg = dmg;
        }
    }

    void spawnBoss() {
        boss = new Boss();
        boss.x = lv.index == 9 ? Math.min(lv.widthPx() - 90, px + 150)
                               : Math.min(lv.widthPx() - 60, px + 95);
        boss.y = 15 * Level.TILE;
        g.shake = 8;
        sfx(Sound.ROAR);
        vib(300);
        texts.add(new Text(Story.BOSS_NAME, boss.x, boss.y - 60, 0xFFFF3B2E, 3f));
        for (int i = 0; i < 24; i++)
            parts.add(new Part(boss.x + rnd.nextFloat() * 30 - 15, boss.y - rnd.nextFloat() * 30, rnd.nextFloat() * 90 - 45, -rnd.nextFloat() * 90, 0.9f, Art.SAND, 2));
    }

    void hurtBoss(int dmg) {
        if (boss == null || bossDead) return;
        boss.hp -= dmg;
        boss.flash = 0.15f;
        sfx(Sound.BOSS_HIT);
        g.shake = Math.min(9, g.shake + 3);
        vib(25);
        for (int i = 0; i < 8; i++)
            parts.add(new Part(boss.x + rnd.nextFloat() * 20 - 10, boss.y - 10 - rnd.nextFloat() * 30, rnd.nextFloat() * 120 - 60, -rnd.nextFloat() * 100, 0.5f, Art.BLOOD, 2));
        if (boss.hp <= 30 && boss.phase < 2) {
            boss.phase = 2;
            g.shake = 12;
            sfx(Sound.ROAR);
        }
        if (boss.hp <= 0) {
            bossDead = true;
            bossBody = boss;
            bossDieT = (Art.BOSS != null) ? 1.8f : 0f;
            boss = null;
            invuln = 3f;
            flashWhite = 1f;
            g.shake = 14;
            sfx(Sound.ROAR);
            vib(400);
            for (int i = 0; i < 60; i++)
                parts.add(new Part(Math.min(lv.widthPx() - 60, px + 95) + rnd.nextFloat() * 40 - 20, 15 * Level.TILE - rnd.nextFloat() * 40,
                        rnd.nextFloat() * 220 - 110, -rnd.nextFloat() * 200, 1.4f, rnd.nextBoolean() ? Art.GOLD : Art.RED, 2));
            coins += 150;
            jewels += 5;
            unlocked = 10;
            save();
        }
    }

    void updateBoss(float dt) {
        if (boss == null || bossDead) return;
        Boss b = boss;
        b.t += dt;
        if (b.flash > 0) b.flash -= dt;
        b.timer -= dt;
        float dx = px - b.x;
        if (b.atk > 0) b.atk -= dt;
        b.face = dx >= 0 ? 1 : -1;
        if (b.atk <= 0 && Math.abs(dx) > 26) b.x += (dx > 0 ? 1 : -1) * (b.phase == 2 ? 28 : 18) * dt;
        b.x = Math.max(lv.arenaX + 30, Math.min(lv.widthPx() - 30, b.x));
        // 1.0.10: a real wind-up. The attack used to fire on the same frame the timer ran out, so
        // there was nothing to react to; now he stops, holds the attack pose for 0.45 s and only then
        // strikes, and he attacks less often.
        if (b.pending >= 0 && b.atk <= 0.35f) {
            int pick = b.pending;
            b.pending = -1;
            if (pick == 0) { // sandstorm fan
                for (int k = -1; k <= 1; k++)                    // 3 orbs, not 5: the fan had no gap to stand in
                    shots.add(new Shot(b.x, b.y - 26, k * 52, -40, 1, 1));
                sfx(Sound.SHOT);
                b.act = 1;
            } else if (pick == 1) { // slam shockwave
                shots.add(new Shot(b.x - 10, b.y - 4, -120, 0, 2, 1));
                shots.add(new Shot(b.x + 10, b.y - 4, 120, 0, 2, 1));
                g.shake = 10;
                sfx(Sound.BOSS_HIT);
                b.act = 2;
            } else if (pick == 2) { // summon jackals
                addEnt(4, b.x + (dx > 0 ? -34 : 34), b.y);   // one jackal, on his far side
                sfx(Sound.ROAR);
                b.act = 3;
            } else { // dash
                b.x += (dx > 0 ? 1 : -1) * 40;
                b.act = 4;
                g.shake = 6;
            }
        }
        if (b.timer <= 0 && b.pending < 0 && b.atk <= 0) {
            b.atk = 0.80f;                                  // 0.45 s of tell, then the strike
            b.timer = b.phase == 2 ? 2.2f : 2.9f;            // and he swings less often
            b.pending = rnd.nextInt(b.phase == 2 ? 4 : 3);
        }
        if (invuln <= 0 && Math.abs(b.x - px) < 20 && Math.abs((b.y - 20) - (py - 8)) < 26) hurt(1, false);
    }

    // =================================================================
    // RENDER
    // =================================================================
    public void render(Canvas c) {
        if (W == 0) return;
        g.begin(c, W, H);
        g.p.setTypeface(ar != null ? ar : lat);
        g.zoom = 2.0f;
        if (state != PLAY && state != PAUSE && state != DEAD && state != WIN && state != PAPER) {
            g.camX = 0; g.camY = 0; g.zoom = 1f;
        }
        if (state == MENU) renderMenu();
        else if (state == LEVELSEL) renderLevelSel();
        else if (state == SETTINGS) renderSettings();
        else if (state == INTRO) renderIntro();
        else if (state == ENDING) renderEnding();
        else if (state == PAPER) { renderWorld(); renderPaper(); }
        else {
            renderWorld();
            renderHud();
            if (state == PAUSE) renderPause();
            if (state == DEAD) renderDead();
            if (state == WIN) renderWin();
        }
        if (flashWhite > 0) g.uiA(0, 0, Px.VW, Px.VH, Art.WHITE, (int) (flashWhite * 160));
        g.end();
    }

    // ---------------- world ----------------
    void renderWorld() {
        int theme = lv != null ? lv.theme : 0;
        int top = Level.bgTop(theme), bot = Level.bgBottom(theme);
        for (int i = 0; i < 27; i++) {
            int col = Px.mix(top, bot, i / 26f);
            g.ui(0, i * 10, Px.VW, 10, col);
        }
        drawBackdrop(theme);
        drawTiles(theme);
        // decor
        for (int[] d : lv.decor) {
            float x = d[1], y = d[2];
            if (x < camX - 40 || x > camX + Px.VW + 40) continue;
            switch (d[0]) {
                case 0:
                    if (Art.PROP_JARS != null) {
                        android.graphics.Bitmap jb = Art.PROP_JARS[((int) (x / Level.TILE)) & 3];
                        g.spr(jb, x, y - jb.getHeight(), jb.getWidth(), jb.getHeight(), false);
                    } else Art.jar(g, x, y - 14, 0xFFB8894E);
                    break;
                case 1:
                    if (Art.PROP_SARC != null)
                        g.spr(Art.PROP_SARC, x, y - Art.PROP_SARC.getHeight(), Art.PROP_SARC.getWidth(), Art.PROP_SARC.getHeight(), false);
                    else Art.sarcophagus(g, x, y - 26, 0xFF8A6A46);
                    break;
                case 2:
                    if (Art.PROP_PILLAR != null)
                        g.spr(Art.PROP_PILLAR, x + 6 - Art.PROP_PILLAR.getWidth() / 2, y - Art.PROP_PILLAR.getHeight(), Art.PROP_PILLAR.getWidth(), Art.PROP_PILLAR.getHeight(), false);
                    else Art.column(g, x, y - 44, 44, Level.stone(theme));
                    break;
                case 3:
                    if (Art.TREAS_S != null)
                        g.spr(Art.TREAS_S, x, y - Art.TREAS_S.getHeight(), Art.TREAS_S.getWidth(), Art.TREAS_S.getHeight(), false);
                    else Art.rock(g, x, y - 8, 12, 8, Px.mul(Level.stone(theme), 0.7f));
                    break;
                case 4:
                    if (Art.TREAS_B != null)
                        g.spr(Art.TREAS_B, x, y - Art.TREAS_B.getHeight(), Art.TREAS_B.getWidth(), Art.TREAS_B.getHeight(), false);
                    else Art.rock(g, x, y - 12, 18, 12, Px.mul(Level.stone(theme), 0.55f));
                    break;
                case 5: break; // removed: the purple jar decor
                default: Art.torch(g, x, y, time); break;
            }
        }
        // exit gate: his temple gate, passage centred on the entry zone, base on the ground line.
        // on level 10 the same gate is the arena door: barred while Anubis lives, then open and lit
        {
            boolean arenaDoor = lv.index == 9;
            boolean locked = arenaDoor && !bossDead;
            float ex = lv.exitX, ey = lv.exitY;
            float ground = ey + 64;
            if (Art.GATE != null) {
                int gw = Art.GATE.getWidth(), gh = Art.GATE.getHeight();
                float gx = ex + 8 - (gw - 1) / 2f;   // passage is dead centre of the art
                float gy = ground - gh;              // base sits on the ground line, like the old door
                g.spr(Art.GATE, gx, gy, gw, gh, false);
                if (locked) {
                    // barred: three gold bars and a crossbar across the passage, dark behind them
                    g.rectA(gx + gw * 0.28f, gy + 4, gw * 0.44f, gh - 8, 0xE0120C10, 225);
                    for (int b = 0; b < 3; b++) {
                        float bx0 = gx + gw * (0.31f + b * 0.13f);
                        g.rect(bx0, gy + 6, 3, gh - 12, Art.GOLD_D);
                        g.rect(bx0, gy + 6, 1, gh - 12, Art.GOLD_L);
                    }
                    g.rect(gx + gw * 0.27f, gy + gh * 0.44f, gw * 0.46f, 4, Art.GOLD_D);
                    g.rect(gx + gw * 0.27f, gy + gh * 0.44f, gw * 0.46f, 1, Art.GOLD_L);
                } else if (arenaDoor) {
                    g.rectA(gx - 5, gy - 5, gw + 10, gh + 10, Art.GOLD_L, 45 + (int) (Math.sin(time * 3) * 18));
                }
                if (!arenaDoor && Art.PROP_CHEST != null)
                    // slid 24 px further from the gate so the papyrus can stand in front of the door
                    g.spr(Art.PROP_CHEST, gx - Art.PROP_CHEST.getWidth() - 30, ground - Art.PROP_CHEST.getHeight(),
                          Art.PROP_CHEST.getWidth(), Art.PROP_CHEST.getHeight(), false);
            } else {
                g.rect(ex, ey, 16, 64, 0xFF120C10);
                g.rect(ex + 2, ey + 2, 12, 60, 0xFF3A2A20);
                for (int i = 0; i < 5; i++) g.rect(ex + 4, ey + 6 + i * 11, 8, 2, Art.GOLD_D);
                g.rectA(ex - 6, ey - 6, 28, 76, Art.GOLD_L, 30 + (int) (Math.sin(time * 3) * 15));
                if (Art.PROP_CHEST != null)
                    g.spr(Art.PROP_CHEST, ex - 34, ey + 64 - Art.PROP_CHEST.getHeight(), Art.PROP_CHEST.getWidth(), Art.PROP_CHEST.getHeight(), false);
            }
        }
        // picks
        for (Pick p : picks) {
            if (p.x < camX - 20 || p.x > camX + Px.VW + 20) continue;
            switch (p.kind) {
                case 0: Art.coin(g, p.x, p.y, p.t); break;
                case 1: Art.jewel(g, p.x, p.y, p.t); break;
                case 2: Art.heart(g, p.x, p.y, 1); break;
                case 3: Art.papyrus(g, p.x, p.y, p.t); break;
                default: Art.khopeshPickup(g, p.x, p.y, p.t); break;
            }
        }
        // entities
        for (Ent e : ents) {
            if (e.x < camX - 30 || e.x > camX + Px.VW + 30) continue;
            if (e.type == 8 && e.state == 0) continue;
            if (e.type == 9) {
                g.uiA(0, 0, 0, 0, 0, 0);
            }
            Art.mon(g, e.type, g.snapX(e.x), g.snapY(e.y), e.w, e.h, e.t, e.dir < 0, e.flash > 0 ? 1 : 0, monPose(e), e.gait);
        }
        // boss
        if (boss != null) {
            if (Art.BOSS != null) {
                int bi;
                if (boss.atk > 0) bi = boss.face > 0 ? 5 : 4;
                else if (Math.abs(px - boss.x) > 26) bi = ((int) (boss.t * 5) & 1) == 0 ? (boss.face > 0 ? 3 : 2) : (boss.face > 0 ? 0 : 1);
                else bi = boss.face > 0 ? 0 : 1;
                Art.bossSpr(g, g.snapX(boss.x), g.snapY(boss.y), bi, boss.flash > 0);
            } else Art.boss(g, g.snapX(boss.x), g.snapY(boss.y), boss.t, boss.act, boss.flash > 0 ? 1 : 0);
        } else if (bossBody != null && Art.BOSS != null) {
            Art.bossSpr(g, g.snapX(bossBody.x), g.snapY(bossBody.y), 6, bossDieT > 1.6f);
        }
        // shots
        for (Shot s : shots) {
            if (s.kind == 1) { g.rect(s.x - 2, s.y - 2, 4, 4, Art.CYAN); g.rectA(s.x - 5, s.y - 5, 10, 10, Art.CYAN, 90); }
            else if (s.kind == 2) { g.rect(s.x - 3, s.y - 6, 6, 6, Art.ORANGE); g.rectA(s.x - 6, s.y - 9, 12, 12, Art.ORANGE, 80); }
            else if (s.kind == 3) { g.rect(s.x - 3, s.y - 3, 6, 6, Art.PURP); g.rectA(s.x - 6, s.y - 6, 12, 12, Art.PURP, 90); }
        }
        // player
        if (invuln > 0 && ((int) (invuln * 14) % 2 == 0)) {
            // blink: skip
        } else {
            float hx = g.snapX(px), hy = g.snapY(py);
            Art.hero(g, hx, hy, pose, animT, !faceRight, hurtT > 0 ? 1 : 0);
        }
        // particles
        for (Part p : parts) g.rect(p.x, p.y, p.s, p.s, p.col);
        // floating texts
        for (Text t : texts) g.textShadowC(t.s, (t.x - camX) * g.zoom, t.y * g.zoom, t.col, 0xFF120C10, 9);
    }

    /** pose index for sprite monsters: 0 idle, 1 walk, 2 attack, 3 dead */
    int monPose(Ent e) {
        if (e.dying > 0) return 3;
        switch (Art.sheetType(e.type)) {
            case 0: return 0;                              // scarab: always the fly pose
            case 1: return e.atkWin > 0 ? 2 : 1;           // mummy: shuffle, and hold the swing it started
            case 4: return e.onGround ? 1 : 2;             // cat: walk, leap = attack pose
            case 13: return e.onGround ? 0 : 2;            // croc: idle, lunge = attack pose
            case 14: return e.timer > 2.4f ? 2 : 0;        // priest: staff raised for 0.4s after casting
            case 7: return e.timer > 2.1f ? 2 : 0;         // snake warrior: strike pose right after firing
            default: return 0;
        }
    }

    void drawBackdrop(int theme) {
        if (Art.BG != null && theme >= 0 && theme < Art.BG.length && Art.BG[theme] != null) {
            android.graphics.Bitmap bg = Art.BG[theme];
            int bw = bg.getWidth();
            float off = (camX * 0.45f) % bw;
            if (off < 0) off += bw;
            for (float bx = -off; bx < Px.VW; bx += bw) g.uiSpr(bg, bx, 0, bw, Px.VH);
            for (int i = 0; i < 8; i++) g.uiA(0, Px.VH - 40 + i * 5, Px.VW, 5, 0xFF000000, 20 + i * 6); // floor vignette keeps tiles readable
        } else if (theme == 9) { // outside the pyramid: night sky, stars, pyramid silhouette
            for (int i = 0; i < 60; i++) {
                float sx = (i * 137 % 480);
                float sy = (i * 71 % 150);
                int a = (int) (120 + 100 * Math.sin(time * 2 + i));
                g.uiA(sx - camX * 0.1f, sy, 1, 1, Art.WHITE, Math.max(0, a));
            }
            g.ui(0, 150, Px.VW, 30, 0xFF1A1C2E);
            for (int i = 0; i < 3; i++) {
                float bx = 40 + i * 190 - (camX * 0.2f) % 190;
                for (int k = 0; k < 40; k++) g.ui(bx + k, 150 - (40 - k), 1, 40, 0xFF232640);
            }
        } else {
            int wall = Px.mul(Level.stone(theme), 0.20f);
            g.ui(0, 0, Px.VW, Px.VH, wall);
            float off = (camX * 0.45f) % 32;
            for (int y = -14; y < Px.VH + 14; y += 13) {
                int row = (int) ((y + 400) / 13);
                for (int x = -32; x < Px.VW + 32; x += 32) {
                    float bx = x - off + (row % 2 == 0 ? 0 : 16);
                    g.ui(bx + 1, y + 1, 30, 11, Px.mul(Level.stone(theme), 0.26f));
                    g.ui(bx + 1, y + 1, 30, 1, Px.mul(Level.stone(theme), 0.34f));
                    g.ui(bx + 1, y + 11, 30, 1, Px.mul(Level.stone(theme), 0.16f));
                }
            }
            float off2 = (camX * 0.45f) % 96;
            for (int i = -1; i < 7; i++) {
                float x = i * 96 - off2;
                g.uiA(x + 10, 40, 34, 66, Px.mul(Level.stone(theme), 0.16f), 200);
                g.uiA(x + 12, 42, 30, 62, Px.mul(Level.stone(theme), 0.12f), 220);
                for (int k = 0; k < 5; k++) {
                    float gy = 46 + k * 12;
                    g.uiA(x + 16, gy, 4, 4, Level.glow(theme), 70);
                    g.uiA(x + 24, gy, 3, 6, Level.glow(theme), 60);
                    g.uiA(x + 31, gy, 5, 2, Level.glow(theme), 60);
                }
                g.uiA(x + 6, 0, 12, 30, Px.mul(Level.stone(theme), 0.28f), 190);
            }
            for (int i = 0; i < 8; i++) g.uiA(0, Px.VH - 40 + i * 5, Px.VW, 5, 0xFF000000, 20 + i * 6);
        }
    }

    void drawTiles(int theme) {
        int stone = Level.ground(theme);
        int c0 = (int) (camX / Level.TILE) - 1, c1 = c0 + Px.VW / Level.TILE + 3;
        for (int c = Math.max(0, c0); c <= Math.min(lv.cols - 1, c1); c++) {
            for (int r = 0; r < Level.ROWS; r++) {
                byte t = lv.at(c, r);
                if (t == Level.EMPTY) continue;
                float x = c * Level.TILE, y = r * Level.TILE;
                if (t == Level.SOLID || t == Level.STONE2) {
                    int base = t == Level.SOLID ? stone : Px.mul(stone, 0.72f);
                    g.rect(x, y, 16, 16, base);
                    g.rect(x, y, 16, 2, Px.mul(base, 1.22f));
                    g.rect(x, y + 14, 16, 2, Px.mul(base, 0.72f));
                    // brick seam
                    if (((c + r) & 1) == 0) g.rect(x + 7, y + 3, 1, 11, Px.mul(base, 0.82f));
                    else g.rect(x + 3, y + 8, 10, 1, Px.mul(base, 0.82f));
                    if (r > 0 && lv.at(c, r - 1) == Level.EMPTY) {
                        g.rect(x, y, 16, 1, Px.mul(base, 1.45f));
                        if (((c * 7) % 5) == 0) g.rect(x + 2, y + 1, 2, 1, Px.mul(base, 1.1f));
                    }
                } else if (t == Level.PLAT) {
                    // 1.0.10: the one-way ledge is a stone slab, not a flat grey bar. It used to be
                    // three plain fills with no texture at all, which read on a phone as an untextured
                    // grey rectangle floating in the air. Now it has the same lit top lip, brick body
                    // and dark underside as the solid blocks around it, so it reads as built stone.
                    int pb = Px.mul(stone, 0.96f);
                    g.rect(x, y, 16, 16, pb);                                 // the slab is a whole tile tall
                    g.rect(x, y, 16, 2, Px.mul(stone, 1.52f));                // sunlit top lip
                    g.rect(x, y + 2, 16, 1, Px.mul(stone, 1.16f));            // lip shadow line
                    g.rect(x, y + 12, 16, 3, Px.mul(stone, 0.60f));           // shadowed underside
                    g.rect(x, y + 15, 16, 1, Px.mul(stone, 0.42f));           // dark bottom edge
                    g.rect(x, y + 16, 16, 1, 0x50000000);                     // cast shadow in the air below
                    if (((c + r) & 1) == 0) {                                 // brick seam, like the ground
                        g.rect(x + 7, y + 4, 1, 8, Px.mul(stone, 0.74f));
                        g.rect(x + 3, y + 9, 10, 1, Px.mul(stone, 0.74f));
                    } else {
                        g.rect(x + 3, y + 4, 10, 1, Px.mul(stone, 0.74f));
                        g.rect(x + 11, y + 5, 1, 7, Px.mul(stone, 0.74f));
                    }
                    if (((c * 5) % 7) == 0) g.rect(x + 2, y + 3, 3, 1, Px.mul(stone, 1.34f));   // chipped edge
                } else if (t == Level.SPIKE) {
                    for (int k = 0; k < 4; k++) {
                        g.rect(x + k * 4, y + 10, 3, 6, Art.GREY_L);
                        g.rect(x + k * 4, y + 8, 2, 3, Art.GREY);
                    }
                } else if (t == Level.EXIT) {
                    // drawn separately
                }
            }
        }
    }

    // ---------------- HUD ----------------
    void renderHud() {
        float sx = g.camX, sy = g.camY, sz = g.zoom;
        g.camX = 0;
        g.camY = 0;
        g.zoom = 1f;
        // hearts top-left
        for (int i = 0; i < maxHearts; i++) {
            float hx = 16 + i * 20;
            if (i < hearts) {
                Art.heart(g, hx, 16, 2f);
            } else {
                g.uiCircle(hx, 16, 7, 0x66000000);
                g.uiFrame(hx - 7, 9, 14, 14, 0xFF3A2A30, 1);
            }
        }
        // coins + jewels top-right
        Art.coinIcon(g, Px.VW - 104, 15, 2f, time);
        g.textShadow(String.valueOf(coins + runCoins), Px.VW - 94, 19, Art.GOLD_L, 0xFF120C10, 11, Paint.Align.LEFT);
        Art.jewelIcon(g, Px.VW - 52, 15, 2f);
        g.textShadow(String.valueOf(jewels + runJewels), Px.VW - 42, 19, 0xFF9BF0FF, 0xFF120C10, 11, Paint.Align.LEFT);
        // level name top-centre
        if (lv != null) g.textShadowC(Story.LEVEL_NAMES[lv.index], Px.VW / 2f, 18, Art.TAN_L, 0xFF120C10, 9);
        // boss bar
        if (boss != null) {
            float w = 200;
            g.ui(Px.VW / 2f - w / 2, 26, w, 6, 0x88000000);
            g.uiFrame(Px.VW / 2f - w / 2, 26, w, 6, Art.GOLD_D, 1);
            float f = Math.max(0, boss.hp / (float) boss.maxHp);
            g.ui(Px.VW / 2f - w / 2 + 1, 27, (w - 2) * f, 4, 0xFFE8464A);
            g.textShadowC(Story.BOSS_NAME, Px.VW / 2f, 22, Art.RED, 0xFF120C10, 8);
        }
        drawButtons();
        g.camX = sx;
        g.camY = sy;
        g.zoom = sz;
    }

    void drawButtons() {
        drawBtn(44, 206, 22, 3, btn[3], "atk");
        drawBtn(100, 224, 21, 2, btn[2], "jump");
        drawBtn(400, 212, 20, 0, btn[0], "left");
        drawBtn(448, 212, 20, 1, btn[1], "right");
    }

    void drawBtn(float x, float y, float r, int idx, boolean down, String icon) {
        if (Art.BTN != null) { // the user's own button art, whole button
            int k = icon.equals("atk") ? 0 : icon.equals("jump") ? 1 : icon.equals("left") ? 2 : 3;
            android.graphics.Bitmap b = down ? Art.BTN_D[k] : Art.BTN[k];
            g.uiSpr(b, x - r, y - r, r * 2, r * 2);
            return;
        }
        int fill = down ? 0xCC5A2A2A : 0x99140E14;
        g.p.setColor(fill);
        g.ui(x - r, y - r, r * 2, r * 2, fill);
        g.uiFrame(x - r, y - r, r * 2, r * 2, down ? Art.GOLD : 0xFF6A5A50, 2);
        int c = down ? Art.GOLD_L : 0xFFD8CBB0;
        if (icon.equals("left")) {
            for (int i = 0; i < 6; i++) {
                g.ui(x + 4 - i, y - 6 + i, 2, 2, c);
                g.ui(x + 4 - i, y + 6 - i, 2, 2, c);
            }
            g.ui(x - 3, y - 5, 3, 11, c);
        } else if (icon.equals("right")) {
            for (int i = 0; i < 6; i++) {
                g.ui(x - 5 + i, y - 6 + i, 2, 2, c);
                g.ui(x - 5 + i, y + 6 - i, 2, 2, c);
            }
            g.ui(x + 1, y - 5, 3, 11, c);
        } else if (icon.equals("jump")) {
            for (int i = 0; i < 6; i++) {
                g.ui(x - i, y - 8 + i, 2 + i * 2, 2, c);
            }
            g.ui(x - 1, y - 2, 3, 9, c);
        } else {
            if (Art.PROP_SWORD != null) Art.swordIcon(g, x, y, 32, down);
            else Art.attackIcon(g, x, y + 2, 1.4f, down);
        }
    }

    // ---------------- overlays ----------------
    void panel(float x, float y, float w, float h) {
        g.uiA(x + 2, y + 2, w, h, 0xFF000000, 120);
        g.ui(x, y, w, h, 0xFF1A1218);
        g.uiFrame(x, y, w, h, Art.GOLD_D, 2);
        g.uiFrame(x + 3, y + 3, w - 6, h - 6, 0xFF3A2A30, 1);
    }

    void renderPause() {
        float sx = g.camX, sy = g.camY, sz = g.zoom;
        g.camX = 0; g.camY = 0; g.zoom = 1f;
        g.uiA(0, 0, Px.VW, Px.VH, 0xFF000000, 150);
        panel(150, 70, 180, 130);
        g.textShadowC(Story.PAUSED, Px.VW / 2f, 100, Art.GOLD_L, 0xFF120C10, 16);
        button(170, 116, 140, 22, Story.RESUME);
        button(170, 144, 140, 22, Story.RETRY);
        button(170, 172, 140, 22, Story.MENU);
        g.camX = sx; g.camY = sy; g.zoom = sz;
    }

    void renderDead() {
        float sx = g.camX, sy = g.camY, sz = g.zoom;
        g.camX = 0; g.camY = 0; g.zoom = 1f;
        g.uiA(0, 0, Px.VW, Px.VH, 0xFF000000, 170);
        panel(140, 60, 200, 150);
        g.textShadowC(Story.GAME_OVER, Px.VW / 2f, 96, Art.RED, 0xFF120C10, 18);
        g.textC(Story.COINS + " " + runCoins, Px.VW / 2f, 116, Art.GOLD_L, 10);
        button(160, 130, 160, 22, Story.RETRY);
        button(160, 160, 160, 22, Story.LEVELS);
        g.camX = sx; g.camY = sy; g.zoom = sz;
    }

    void renderWin() {
        float sx = g.camX, sy = g.camY, sz = g.zoom;
        g.camX = 0; g.camY = 0; g.zoom = 1f;
        g.uiA(0, 0, Px.VW, Px.VH, 0xFF000000, 150);
        panel(130, 56, 220, 158);
        g.textShadowC(Story.COMPLETE, Px.VW / 2f, 88, Art.GOLD_L, 0xFF120C10, 16);
        g.textC(Story.LEVEL_NAMES[lv.index], Px.VW / 2f, 104, Art.TAN_L, 10);
        g.textC(Story.COINS + " " + runCoins + "   " + Story.JEWELS + " " + runJewels, Px.VW / 2f, 122, Art.GOLD_L, 9);
        if (levelHadPap) g.textC(Story.PAPYRUS_FOUND, Px.VW / 2f, 136, Art.CYAN, 9);
        if (lv.index < 9) button(150, 148, 180, 22, Story.LEVELS);
        else button(150, 148, 180, 22, Story.LEVELS);
        button(150, 176, 180, 22, Story.MENU);
        g.camX = sx; g.camY = sy; g.zoom = sz;
    }

    void renderPaper() {
        float sx = g.camX, sy = g.camY, sz = g.zoom;
        g.camX = 0; g.camY = 0; g.zoom = 1f;
        g.uiA(0, 0, Px.VW, Px.VH, 0xFF000000, 190);
        float x = 60, y = 34, w = 360, h = 202;
        if (Art.PROP_PAPYRUS != null) {
            g.uiSpr(Art.PROP_PAPYRUS, x - 12, y - 10, w + 24, h + 20);
        } else {
            g.ui(x, y, w, h, 0xFFE8D7A8);
            g.uiFrame(x, y, w, h, 0xFF8A6A3A, 3);
            g.ui(x, y, w, 3, 0xFFC9B383);
            g.ui(x, y + h - 3, w, 3, 0xFFC9B383);
        }
        g.textC(Story.PAPYRUS_FOUND, Px.VW / 2f, y + 40, 0xFF5A3A1A, 16);
        // the writing area is the flat part of the papyrus between the two rolled edges: measured off
        // the card art it is x 102..368, y 66..210. The text is wrapped inside that, measured first,
        // then centred, so it can neither run over a roll nor sit jammed under the title.
        float bx = x + w - 52, bwid = w - 94;      // 368 right edge, 266 wide
        float bsize = 14, blh = 18;
        int lines = g.paraLines(paperText, bwid, bsize);
        float blockH = lines * blh;
        float top = y + 48, bot = y + 176;
        float ty = top + Math.max(0, (bot - top - blockH) / 2f) + bsize;
        g.para(paperText, bx, ty, bwid, 0xFF3A2410, bsize, blh);
        g.textC(Story.TAP, Px.VW / 2f, y + h - 14, 0xFF8A6A3A, 9);
        g.camX = sx; g.camY = sy; g.zoom = sz;
    }

    void button(float x, float y, float w, float h, String label) {
        g.ui(x, y, w, h, 0xFF2A1A20);
        g.uiFrame(x, y, w, h, Art.GOLD_D, 2);
        g.textC(label, x + w / 2, y + h / 2 + 4, Art.TAN_L, 10);
    }

    // ---------------- menu ----------------
    static final float[] R_START = {170, 116, 140, 26};
    static final float[] R_SET = {170, 150, 140, 22};
    static final float[] R_BACK = {14, 12, 54, 20};
    static final float[] R_SFX = {240, 96, 150, 26};
    static final float[] R_MUS = {240, 136, 150, 26};
    static final float[] R_RESUME = {170, 116, 140, 22};
    static final float[] R_RETRY = {170, 144, 140, 22};
    static final float[] R_MENU = {170, 172, 140, 22};
    static final float[] R_DEAD_RETRY = {160, 130, 160, 22};
    static final float[] R_DEAD_LEVELS = {160, 160, 160, 22};
    static final float[] R_WIN_A = {150, 148, 180, 22};
    static final float[] R_WIN_B = {150, 176, 180, 22};

    boolean hit(float[] r, float x, float y) {
        return x >= r[0] && x <= r[0] + r[2] && y >= r[1] && y <= r[1] + r[3];
    }

    /** title, start/settings buttons, coin and jewel counters, credit: shared by both backdrops */
    void menuUi() {
        // title
        g.textShadowC(Story.TITLE, Px.VW / 2f, 58, Art.GOLD_L, 0xFF3A1A10, 30);
        g.textC(Story.SUBTITLE, Px.VW / 2f, 76, Art.TAN, 10);
        // buttons
        g.ui(R_START[0], R_START[1], R_START[2], R_START[3], 0xFF3A1A1A);
        g.uiFrame(R_START[0], R_START[1], R_START[2], R_START[3], Art.GOLD, 2);
        g.textShadowC(Story.START, Px.VW / 2f, R_START[1] + 18, Art.GOLD_L, 0xFF3A1A10, 14);
        button(R_SET[0], R_SET[1], R_SET[2], R_SET[3], Story.SETTINGS);
        g.textC(Story.LEVEL + " " + Math.min(unlocked, 10) + " من 10", Px.VW / 2f, 196, Art.TAN_L, 10);
        Art.coinIcon(g, Px.VW / 2f - 44, 214, 2f, time);
        g.text(String.valueOf(coins), Px.VW / 2f - 34, 218, Art.GOLD_L, 11, Paint.Align.LEFT);
        Art.jewelIcon(g, Px.VW / 2f + 16, 214, 2f);
        g.text(String.valueOf(jewels), Px.VW / 2f + 26, 218, 0xFF9BF0FF, 11, Paint.Align.LEFT);
        g.textC(Story.CREDIT, Px.VW / 2f, 258, 0xFF9A8470, 8);
    }

    void renderMenu() {
        if (Art.MENU_BG != null) {
            // his temple hall, full bleed: covers the whole surface including the letterbox, nearest, cover-cropped
            g.fullBleed(Art.MENU_BG);
            // keep the title and the bottom row readable without hiding the scene: dark only at the two ends
            g.bandDev(0, g.oy + Math.round(96 * g.sf), 150, 0);
            g.bandDev(g.oy + Math.round(158 * g.sf), g.devH, 0, 160);
            g.clipVirtual();
            menuUi();
            return;
        }
        // desert night backdrop
        for (int i = 0; i < 27; i++) g.ui(0, i * 10, Px.VW, 10, Px.mix(0xFF1A0E1E, 0xFF5A2A22, i / 26f));
        for (int i = 0; i < 40; i++) {
            float sx = (i * 149 % 480), sy = (i * 53 % 120);
            g.uiA(sx, sy, 1, 1, Art.WHITE, 90 + (int) (60 * Math.sin(time * 2 + i)));
        }
        // moon with craters
        g.uiCircle(402, 46, 17, 0xFFF2E4C0);
        g.uiCircle(396, 40, 4, 0xFFE0CFA8);
        g.uiCircle(408, 50, 5, 0xFFE0CFA8);
        g.uiCircle(398, 54, 3, 0xFFE0CFA8);
        g.uiCircle(402, 46, 24, 0x22F2E4C0);
        // pyramid
        for (int i = 0; i < 150; i++) g.ui(150 + i, 190 - i / 2, 1, 40 + i / 2, 0xFF2A1A24);
        for (int i = 0; i < 150; i++) g.ui(150 + i, 190 - i / 2, 1, 2, 0xFF3A2430);
        // sand
        for (int i = 0; i < 27; i++) g.ui(0, 190 + i * 3, Px.VW, 3, Px.mix(0xFF6A4226, 0xFF3A2016, i / 26f));
        // dust
        for (int i = 0; i < 16; i++) {
            float dx = (i * 61 + time * 14) % 480;
            float dy = 120 + (i * 37 % 80);
            g.uiA(dx, dy, 1, 1, Art.SAND, 80);
        }
        menuUi();
    }

    void renderLevelSel() {
        for (int i = 0; i < 27; i++) g.ui(0, i * 10, Px.VW, 10, Px.mix(0xFF1A1018, 0xFF3A2420, i / 26f));
        g.textShadowC(Story.LEVELS, Px.VW / 2f, 32, Art.GOLD_L, 0xFF120C10, 18);
        button(R_BACK[0], R_BACK[1], R_BACK[2], R_BACK[3], Story.BACK);
        for (int i = 0; i < 10; i++) {
            int col = i % 5, row = i / 5;
            float x = 34 + col * 84, y = 60 + row * 68, w = 76, h = 58;
            boolean open = i < unlocked;
            g.ui(x, y, w, h, open ? 0xFF2A2028 : 0xFF141016);
            g.uiFrame(x, y, w, h, open ? (i == selLevel ? Art.GOLD : Art.GOLD_D) : 0xFF3A3038, 2);
            if (open) {
                g.textC(String.valueOf(i + 1), x + w / 2, y + 30, Art.GOLD_L, 22);
                g.textC(Story.LEVEL_NAMES[i], x + w / 2, y + 46, Art.TAN, 7);
                if ((papMask & (1 << i)) != 0) Art.papyrus(g, x + w - 10, y + 12, time);
            } else {
                g.textC(String.valueOf(i + 1), x + w / 2, y + 30, 0xFF4A4048, 20);
                g.textC(Story.LOCKED, x + w / 2, y + 46, 0xFF5A5058, 7);
            }
        }
        if (selLevel < unlocked) {
            g.textC(Story.LEVEL_NAMES[selLevel], Px.VW / 2f, 214, Art.TAN_L, 10);
            button(180, 224, 120, 22, Story.START);
        } else {
            g.textC(Story.LOCKED, Px.VW / 2f, 226, 0xFF7A6A70, 9);
        }
        g.textC(Story.CREDIT, Px.VW / 2f, 258, 0xFF7A6A70, 8);
    }

    void renderSettings() {
        for (int i = 0; i < 27; i++) g.ui(0, i * 10, Px.VW, 10, Px.mix(0xFF1A1018, 0xFF3A2420, i / 26f));
        g.textShadowC(Story.SETTINGS, Px.VW / 2f, 44, Art.GOLD_L, 0xFF120C10, 18);
        button(R_BACK[0], R_BACK[1], R_BACK[2], R_BACK[3], Story.BACK);
        toggle(R_SFX[0], R_SFX[1], R_SFX[2], R_SFX[3], Story.SFX, sfxOn);
        g.textC(Story.CREDIT, Px.VW / 2f, 258, 0xFF7A6A70, 8);
    }

    void toggle(float x, float y, float w, float h, String label, boolean on) {
        g.ui(x, y, w, h, 0xFF221820);
        g.uiFrame(x, y, w, h, Art.GOLD_D, 2);
        g.text(label, x + w - 10, y + h / 2 + 4, Art.TAN_L, 11, Paint.Align.RIGHT);
        float sx = x + 10, sw = 34;
        g.ui(sx, y + h / 2 - 7, sw, 14, on ? 0xFF2C6A44 : 0xFF3A2A30);
        g.uiFrame(sx, y + h / 2 - 7, sw, 14, on ? Art.GREEN : 0xFF6A5A50, 1);
        g.ui(sx + (on ? sw - 12 : 2), y + h / 2 - 5, 10, 10, on ? Art.GOLD_L : 0xFF8A7A70);
    }

    // ---------------- intro cutscene ----------------
    void renderIntro() {
        if (Art.INTRO != null && cutScene >= 0 && cutScene < Art.INTRO.length && Art.INTRO[cutScene] != null) {
            g.uiSpr(Art.INTRO[cutScene], 0, 0, Px.VW, Px.VH);
        } else {
            drawScene(cutScene);
        }
        String[] lines = Story.INTRO_TEXT[cutScene];
        int n = 0;
        for (String s2 : lines) if (s2.length() > 0) n++;
        float y = 216 + (4 - n) * 6.5f;
        for (String s : lines) {
            if (s.length() > 0) {
                float w = g.textWidth(s, 9);
                g.uiA(Px.VW / 2f - w / 2 - 5, y - 9, w + 10, 12, 0xFF241408, 215); // tight dark-brown backing per line
                g.textC(s, Px.VW / 2f, y, Art.TAN_L, 9);
                y += 13;
            }
        }
        g.textC(Story.TAP, Px.VW - 40, 262, 0xFF7A6A70, 8);
    }

    void drawScene(int s) {
        for (int i = 0; i < 27; i++) g.ui(0, i * 10, Px.VW, 10, Px.mix(0xFF0A0608, 0xFF140A10, i / 26f));
        switch (s) {
            case 0: { // desert, pyramid, sunset
                for (int i = 0; i < 27; i++) g.ui(0, i * 8, Px.VW, 8, Px.mix(0xFF2A1030, 0xFFB05A2A, i / 26f));
                g.ui(330, 60, 40, 40, 0xFFFFC860);
                for (int i = 0; i < 200; i++) g.ui(140 + i, 150 - i / 2, 1, 60 + i / 2, 0xFF3A2430);
                g.ui(0, 150, Px.VW, 60, 0xFF7A4A2A);
                g.ui(0, 150, Px.VW, 2, 0xFFA8683A);
                Art.hero(g, 240, 190, 0, time, false, 0);
                break;
            }
            case 1: { // dark corridor with torch
                g.ui(0, 0, Px.VW, 210, 0xFF0E0808);
                for (int i = 0; i < 8; i++) {
                    float x = 60 + i * 52;
                    g.ui(x, 40, 14, 170, 0xFF241812);
                    g.ui(x + 5, 60, 4, 150, 0xFF1A1008);
                }
                Art.torch(g, 200, 90, time);
                Art.torch(g, 300, 90, time + 1);
                Art.hero(g, 250, 200, 1, time, false, 0);
                break;
            }
            case 2: { // tomb chamber
                g.ui(0, 0, Px.VW, 210, 0xFF120C10);
                for (int i = 0; i < 12; i++) g.ui(0, i * 18, Px.VW, 1, 0xFF241820);
                Art.sarcophagus(g, 200, 120, 0xFF8A6A46);
                Art.jar(g, 160, 168, 0xFFB8894E);
                Art.jar(g, 260, 168, 0xFF6D5F8A);
                Art.coin(g, 216, 130, time * 2);
                Art.hero(g, 300, 200, 0, time, true, 0);
                break;
            }
            case 3: { // mummy close up with glowing eyes
                g.ui(0, 0, Px.VW, 210, 0xFF0A0608);
                // large bandaged mummy bust
                float mx = 240, my = 40;
                g.ui(mx - 46, my + 20, 92, 150, 0xFFD8CDB4);
                g.ui(mx - 46, my + 20, 92, 6, 0xFFEFE7D2);
                g.ui(mx - 40, my + 0, 80, 30, 0xFFD8CDB4);
                for (int i = 0; i < 12; i++) g.ui(mx - 46, my + 26 + i * 12, 92, 3, 0xFFB8A98C);
                for (int i = 0; i < 4; i++) g.ui(mx - 40 + i * 22, my + 2, 3, 26, 0xFFB8A98C);
                // eye sockets
                g.ui(mx - 30, my + 46, 22, 14, 0xFF120C10);
                g.ui(mx + 8, my + 46, 22, 14, 0xFF120C10);
                g.ui(mx - 27, my + 49, 16, 8, 0xFFFF3B2E);
                g.ui(mx + 11, my + 49, 16, 8, 0xFFFF3B2E);
                g.uiA(mx - 40, my + 34, 80, 40, 0xFFFF3B2E, 60);
                // open mouth
                g.ui(mx - 12, my + 92, 24, 16, 0xFF120C10);
                g.ui(mx - 10, my + 94, 20, 4, 0xFFE8DCC0);
                // hands reaching
                g.ui(mx - 78, my + 120, 34, 14, 0xFFD8CDB4);
                g.ui(mx + 44, my + 120, 34, 14, 0xFFD8CDB4);
                Art.hero(g, 240, 218, 5, time, false, 0);
                break;
            }
            default: { // ancient egypt, bright temple
                for (int i = 0; i < 27; i++) g.ui(0, i * 10, Px.VW, 10, Px.mix(0xFF1E3A5A, 0xFFE0C083, i / 26f));
                g.ui(200, 30, 60, 60, 0xFFFFE07A);
                for (int i = 0; i < 6; i++) g.ui(40 + i * 70, 70, 26, 140, 0xFFC9A46A);
                g.ui(0, 190, Px.VW, 40, 0xFFE0C083);
                Art.hero(g, 240, 196, 0, time, false, 0);
                break;
            }
        }
    }

    // ---------------- ending ----------------
    void renderEnding() {
        if (Art.ENDING_ART != null) {
            // his ending scene, whole picture and never cropped: 480x240 inside the 480x270 screen,
            // with the two bands filled from the picture's own edge colours so the frame reads as one
            g.ui(0, 0, Px.VW, 15, 0xFF4B2C1F);
            g.ui(0, 255, Px.VW, 15, 0xFFE48A2F);
            g.uiSpr(Art.ENDING_ART, 0, 15, Px.VW, 240);
            renderEndingScript();
            return;
        }
        for (int i = 0; i < 27; i++) g.ui(0, i * 10, Px.VW, 10, Px.mix(0xFF08060A, 0xFF241018, i / 26f));
        // pyramid under a red moon
        g.uiCircle(415, 55, 16, 0xFFE85A4A);
        g.uiCircle(415, 55, 22, 0x33E85A4A);
        for (int i = 0; i < 190; i++) g.ui(150 + i, 190 - i / 2, 1, 40 + i / 2, 0xFF1E1216);
        for (int i = 0; i < 190; i++) g.ui(150 + i, 190 - i / 2, 1, 2, 0xFF2A1A20);
        g.ui(0, 190, Px.VW, 40, 0xFF2A1418);
        renderEndingScript();
    }

    /** his script over the scene, one line per tap, in a band that always stays inside the frame.
     *  The size shrinks until the line fits, so no screen width can cut a line off. */
    void renderEndingScript() {
        if (endPanel < Story.ENDING_SCRIPT.length) {
            String s = Story.ENDING_SCRIPT[endPanel];
            float size = 15;
            while (size > 8 && g.textWidth(s, size) > Px.VW - 36) size -= 0.5f;
            g.ui(0, 202, Px.VW, 50, 0xB8120C10);
            g.ui(0, 202, Px.VW, 1, 0x66FFD98A);
            g.textC(s, Px.VW / 2f, 234, 0xFFF3E3BC, size);
            g.textC(Story.TAP, Px.VW - 44, 264, 0xFFBFA98A, 8);
        } else {
            g.ui(0, 202, Px.VW, 50, 0xB8120C10);
            g.ui(0, 202, Px.VW, 1, 0x66FFD98A);
            g.textShadowC(Story.TO_BE_CONTINUED, Px.VW / 2f, 220, Art.GOLD_L, 0xFF3A1A10, 14);
            g.textC(Story.TITLE, Px.VW / 2f, 236, Art.RED, 10);
            g.textC(Story.CREDIT, Px.VW / 2f, 248, 0xFFC9B79A, 8);
        }
    }

    // =================================================================
    // TOUCH
    // =================================================================
    public void touch(int phase, int id, float x, float y) {
        if (g.scale <= 0) return;
        float vx = (x - g.ox) / g.sf, vy = (y - g.oy) / g.sf;
        if (phase == 0) {
            tapDown(vx, vy);
            assign(id, vx, vy);
        } else if (phase == 1) {
            assign(id, vx, vy);
        } else {
            if (id >= 0 && id < pointerBtn.length && pointerBtn[id] >= 0) {
                btn[pointerBtn[id]] = false;
                pointerBtn[id] = -1;
            }
        }
    }

    void assign(int id, float vx, float vy) {
        if (id < 0 || id >= pointerBtn.length) return;
        int b = state == PLAY ? buttonAt(vx, vy) : -1;
        if (pointerBtn[id] >= 0 && pointerBtn[id] != b) btn[pointerBtn[id]] = false;
        pointerBtn[id] = b;
        if (b >= 0) btn[b] = true;
    }

    int buttonAt(float x, float y) {
        if (dist(x, y, 44, 206) < 30) return 3;
        if (dist(x, y, 100, 224) < 28) return 2;
        if (dist(x, y, 400, 212) < 26) return 0;
        if (dist(x, y, 448, 212) < 26) return 1;
        return -1;
    }

    float dist(float x1, float y1, float x2, float y2) {
        float dx = x1 - x2, dy = y1 - y2;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    void tapDown(float vx, float vy) {
        if (state == MENU) {
            if (hit(R_START, vx, vy)) {
                sfx(Sound.SELECT);
                if (!introSeen) {
                    state = INTRO;
                    cutScene = 0;
                    introSeen = true;
                    save();
                } else {
                    state = LEVELSEL;
                    selLevel = Math.min(unlocked - 1, 9);
                }
            } else if (hit(R_SET, vx, vy)) {
                sfx(Sound.SELECT);
                state = SETTINGS;
            }
            return;
        }
        if (state == SETTINGS) {
            if (hit(R_BACK, vx, vy)) { sfx(Sound.SELECT); state = MENU; save(); return; }
            if (hit(R_SFX, vx, vy)) { sfxOn = !sfxOn; save(); sfx(Sound.SELECT); return; }
            return;
        }
        if (state == LEVELSEL) {
            if (hit(R_BACK, vx, vy)) { sfx(Sound.SELECT); state = MENU; return; }
            for (int i = 0; i < 10; i++) {
                int col = i % 5, row = i / 5;
                float x = 34 + col * 84, y = 60 + row * 68;
                if (vx >= x && vx <= x + 76 && vy >= y && vy <= y + 58) {
                    if (i < unlocked) {
                        selLevel = i;
                        sfx(Sound.SELECT);
                    }
                }
            }
            if (selLevel < unlocked && vx >= 180 && vx <= 300 && vy >= 224 && vy <= 246) {
                startLevel(selLevel);
            }
            return;
        }
        if (state == INTRO) {
            if (cutT < 0.35f) return;
            cutScene++;
            cutT = 0;
            if (cutScene > 5) {
                state = LEVELSEL;
                selLevel = 0;
            }
            return;
        }
        if (state == PAPER) {
            state = paperFrom;
            return;
        }
        if (state == PAUSE) {
            if (hit(R_RESUME, vx, vy)) state = PLAY;
            else if (hit(R_RETRY, vx, vy)) startLevel(lv.index);
            else if (hit(R_MENU, vx, vy)) state = MENU;
            return;
        }
        if (state == DEAD) {
            if (deadT < 0.5f) return;
            if (hit(R_DEAD_RETRY, vx, vy)) startLevel(lv.index);
            else if (hit(R_DEAD_LEVELS, vx, vy)) state = LEVELSEL;
            return;
        }
        if (state == WIN) {
            if (winT < 0.4f) return;
            if (hit(R_WIN_A, vx, vy)) {
                if (lv.index < 9) startLevel(lv.index + 1);
                else state = LEVELSEL;
            } else if (hit(R_WIN_B, vx, vy)) state = MENU;
            return;
        }
        if (state == ENDING) {
            if (endT < 0.4f) return;
            endPanel++;
            endT = 0;
            if (endPanel > Story.ENDING_SCRIPT.length) {
                state = MENU;
                endPanel = 0;
            }
            return;
        }
    }
}
