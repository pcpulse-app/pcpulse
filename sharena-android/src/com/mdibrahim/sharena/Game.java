package com.mdibrahim.sharena;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class Game {
    public interface Store { int getInt(String k, int d); void putInt(String k, int v); }
    public interface Host { void vibrate(int ms); void checkUpdate(); }

    static final int MENU = 0, PLAY = 1, DEAD = 2, OVER = 3, PAUSE = 4;
    static final int BARRIER = 0, POTHOLE = 1, TUK = 2, LAUNDRY = 3, GATE = 4, COIN = 5, FALAFEL = 6, TEA = 7, SCARAB = 8;
    static final String[] ZONE_NAMES = {"حي الجمالية", "خان الخليلي", "الزمالك"};

    static class Ent {
        int type, seed;
        float z, x, v, open;
        boolean hit, dead;
        int need;
    }

    static class Part {
        float x, y, vx, vy, life, max, size, rot, vr, grav;
        int color, kind;
    }

    static class FT {
        String s;
        float x, y, life, size;
        int color;
        boolean ar;
    }

    static class Item {
        float d, x;
        int kind, sub, seed;
        Ent e;
    }

    final Gfx g = new Gfx();
    final World.Pal pal = new World.Pal();
    final Store store;
    final Host host;
    final Random rnd = new Random(7);

    int state = MENU;
    float time, dist, speed, stumble, deadT, overT;
    int hearts = 5, coins, runCoins, gateCoins, score, best;
    int zoneCur = 0, zoneNext = 0;
    float zoneT = 1f, bannerT;
    String bannerText = "";
    // player
    int lane = 0;
    float px, jumpH, jumpV, slideT, hurtT, shieldT, phase, lean, dustT, shake, flash, coinBump, heartBump;
    boolean slideQueued;
    // world
    final List<Ent> ents = new ArrayList<>();
    final List<Part> parts = new ArrayList<>();
    final List<FT> fts = new ArrayList<>();
    float nextRow;
    float nextGateAt;
    int gatesDone;
    boolean gateSpawned;
    // input
    float[] downX = new float[10], downY = new float[10];
    boolean[] swiped = new boolean[10], isBtn = new boolean[10];
    float btnL, btnR;
    int hintStep = 0;
    final Item[] pool = new Item[400];
    final ArrayList<Item> items = new ArrayList<>();
    final Comparator<Item> cmp = (a, b) -> Float.compare(b.d, a.d);
    float W, H;

    public Game(Store st, Host h) {
        store = st;
        host = h;
        for (int i = 0; i < pool.length; i++) pool[i] = new Item();
        coins = st.getInt("coins", 250);
        best = st.getInt("best", 0);
        hintStep = st.getInt("hints", 0);
        World.blend(pal, 0, 0, 0);
        reset(false);
    }

    public void setFonts(android.graphics.Typeface ar, android.graphics.Typeface lat) {
        g.ar = ar;
        g.lat = lat;
    }

    public void resize(float w, float h) {
        W = w;
        H = h;
        g.init(w, h);
    }

    void reset(boolean play) {
        ents.clear();
        parts.clear();
        fts.clear();
        dist = 0;
        speed = play ? 13f : 7f;
        hearts = 5;
        runCoins = 0;
        gateCoins = 0;
        score = 0;
        lane = 0;
        px = 0;
        jumpH = 0;
        jumpV = 0;
        slideT = 0;
        hurtT = 0;
        shieldT = 0;
        stumble = 0;
        zoneCur = 0;
        zoneNext = 0;
        zoneT = 1f;
        gatesDone = 0;
        nextGateAt = 320;
        gateSpawned = false;
        nextRow = 60;
        bannerT = 0;
        deadT = 0;
        overT = 0;
        lean = 0;
        state = play ? PLAY : MENU;
    }

    // ------------------------------------------------------------------ input
    public void touch(int act, int id, float x, float y) {
        if (id < 0 || id >= 10) return;
        if (act == 0) {
            downX[id] = x;
            downY[id] = y;
            swiped[id] = false;
            isBtn[id] = false;
            if (state == PLAY) {
                float r = 92 * g.u;
                if (dist2(x, y, btnL, H - 135 * g.u) < r * r) { isBtn[id] = true; doSlide(); }
                else if (dist2(x, y, btnR, H - 135 * g.u) < r * r) { isBtn[id] = true; doJump(); }
                else if (inPause(x, y)) { isBtn[id] = true; state = PAUSE; }
            }
        } else if (act == 1) {
            if (state == PLAY && !isBtn[id] && !swiped[id]) {
                float dx = x - downX[id], dy = y - downY[id];
                float th = 52 * g.u;
                if (Math.abs(dx) > th && Math.abs(dx) > Math.abs(dy)) {
                    swiped[id] = true;
                    lane = Math.max(-1, Math.min(1, lane + (dx > 0 ? 1 : -1)));
                } else if (Math.abs(dy) > th) {
                    swiped[id] = true;
                    if (dy < 0) doJump(); else doSlide();
                }
            }
        } else if (act == 2) {
            float dx = x - downX[id], dy = y - downY[id];
            boolean tap = dx * dx + dy * dy < (30 * g.u) * (30 * g.u);
            if (tap && !isBtn[id]) onTap(x, y);
        }
    }

    float dist2(float a, float b, float c, float d) { return (a - c) * (a - c) + (b - d) * (b - d); }

    boolean inPause(float x, float y) {
        return x > W - 120 * g.u && y < 150 * g.u + 40 * g.u && y > 50 * g.u;
    }

    void onTap(float x, float y) {
        if (state == MENU) {
            if (y > H * 0.28f) { reset(true); startBurst(); }
        } else if (state == OVER) {
            if (overT > 0.7f && y > H * 0.55f) { reset(true); startBurst(); }
        } else if (state == PAUSE) {
            if (y > H * 0.40f && y < H * 0.52f) state = PLAY;
            else if (y >= H * 0.52f && y < H * 0.66f) { reset(true); }
        } else if (state == PLAY && inPause(x, y)) {
            state = PAUSE;
        }
    }

    public void debug(String cmd, float v) {
        if (cmd.equals("play")) { reset(true); }
        else if (cmd.equals("gate")) { dist = nextGateAt - v; nextRow = dist + 40; ents.clear(); }
        else if (cmd.equals("coins")) gateCoins = (int) v;
        else if (cmd.equals("die")) { hearts = 1; hurtT = 0; damage(1); }
        else if (cmd.equals("shield")) shieldT = v;
        else if (cmd.equals("zone")) { zoneCur = (int) v; zoneNext = (int) v; zoneT = 1f; }
        else if (cmd.equals("pause")) state = PAUSE;
        else if (cmd.equals("hearts")) hearts = (int) v;
    }

    public void back() {
        if (state == PLAY) state = PAUSE;
        else if (state == PAUSE) state = PLAY;
    }

    public void pause() {
        if (state == PLAY) state = PAUSE;
    }

    void startBurst() {
        flash = 0.5f;
        for (int i = 0; i < 24; i++) spawnConfetti(g.cx, g.gy - 300 * g.u, 1.2f);
    }

    void doJump() {
        if (state != PLAY) return;
        if (jumpH <= 0.02f) {
            jumpV = 9.6f;
            slideT = 0;
            for (int i = 0; i < 8; i++) dust(g.cx + px * g.LW, g.gy, 1.4f);
        }
    }

    void doSlide() {
        if (state != PLAY) return;
        if (jumpH > 0.05f) { jumpV = -15f; slideQueued = true; }
        else { slideT = 0.8f; for (int i = 0; i < 6; i++) dust(g.cx + px * g.LW, g.gy, 1.2f); }
    }

    // ----------------------------------------------------------------- update
    public void update(float dt) {
        if (dt > 0.05f) dt = 0.05f;
        if (state == PAUSE) return;
        time += dt;
        float sim = dt;
        if (state == DEAD) sim = dt * 0.35f;
        // zone blend
        if (zoneT < 1f) {
            zoneT = Math.min(1f, zoneT + dt / 3.2f);
            if (zoneT >= 1f) zoneCur = zoneNext;
        }
        World.blend(pal, zoneCur, zoneNext, zoneT >= 1f ? 0f : smooth(zoneT));
        if (zoneT >= 1f) World.blend(pal, zoneCur, zoneCur, 0);
        if (bannerT > 0) bannerT -= dt;
        shake = Math.max(0, shake - dt * 2.4f);
        flash = Math.max(0, flash - dt * 2.2f);
        coinBump = Math.max(0, coinBump - dt * 4);
        heartBump = Math.max(0, heartBump - dt * 3);
        updateParts(sim);
        updateTexts(dt);

        if (state == MENU) {
            dist += 5f * dt;
            phase += dt * 11f;
            speed = 7f;
            return;
        }
        if (state == OVER) {
            overT += dt;
            return;
        }
        if (state == DEAD) {
            deadT += dt;
            dist += speed * sim * 0.4f;
            phase += sim * 4;
            if (deadT > 1.5f) { state = OVER; overT = 0; }
            return;
        }
        // --- playing ---
        float target = Math.min(13f + dist / 100f, 29f);
        if (stumble > 0) stumble = Math.max(0, stumble - dt);
        speed += (target * (stumble > 0 ? 0.55f : 1f) - speed) * Math.min(1f, dt * 3f);
        dist += speed * dt;
        score = (int) dist + runCoins * 5;
        phase += dt * (8f + speed * 0.28f);
        // lane motion
        float old = px;
        px += (lane - px) * Math.min(1f, dt * 14f);
        lean += (((px - old) / Math.max(dt, 0.001f)) * 0.22f - lean) * Math.min(1f, dt * 12f);
        // jump physics
        if (jumpH > 0 || jumpV != 0) {
            jumpV -= 27f * dt;
            jumpH += jumpV * dt;
            if (jumpH <= 0) {
                jumpH = 0;
                jumpV = 0;
                for (int i = 0; i < 10; i++) dust(g.cx + px * g.LW, g.gy, 1.5f);
                if (slideQueued) { slideT = 0.8f; slideQueued = false; }
            }
        }
        if (slideT > 0) slideT -= dt;
        if (hurtT > 0) hurtT -= dt;
        if (shieldT > 0) shieldT -= dt;
        // dust
        dustT -= dt;
        if (dustT <= 0 && jumpH <= 0) {
            dustT = 0.06f;
            dust(g.cx + px * g.LW + (rnd.nextFloat() - 0.5f) * 30 * g.u, g.gy - 4 * g.u, 0.8f);
        }
        spawn();
        updateEnts(dt);
        if (hintStep < 3 && dist > 25 + hintStep * 60) {
            hintStep++;
            store.putInt("hints", hintStep);
        }
    }

    float smooth(float t) { return t * t * (3 - 2 * t); }

    void spawn() {
        // gate
        if (!gateSpawned && dist + 125 >= nextGateAt) {
            Ent e = new Ent();
            e.type = GATE;
            e.z = nextGateAt;
            e.need = 12 + gatesDone * 5;
            ents.add(e);
            gateSpawned = true;
        }
        while (nextRow - dist < 125) {
            float z = nextRow;
            boolean nearGate = gateSpawned ? Math.abs(z - nextGateAt) < 24 : (nextGateAt - z < 24 && nextGateAt - z > -2);
            if (z > nextGateAt - 40 && z < nextGateAt + 6) nearGate = true;
            spawnRow(z, nearGate);
            float diff = Math.min(1f, dist / 2500f);
            nextRow += Math.max(11f, speed * 0.62f) + rnd.nextFloat() * (7f - 3f * diff);
        }
    }

    void add(int type, float z, float x, float v) {
        Ent e = new Ent();
        e.type = type;
        e.z = z;
        e.x = x;
        e.v = v;
        e.seed = rnd.nextInt(1000);
        ents.add(e);
    }

    void coinLine(float z, int lane, int n, float lift) {
        for (int i = 0; i < n; i++) add(COIN, z + i * 1.3f, lane, 0.35f + lift);
    }

    void spawnRow(float z, boolean nearGate) {
        float diff = Math.min(1f, dist / 2500f);
        int L = rnd.nextInt(3) - 1;
        float r = rnd.nextFloat();
        if (nearGate) {
            coinLine(z, L, 4 + rnd.nextInt(4), 0);
            return;
        }
        if (dist < 40) { coinLine(z, L, 5, 0); return; }
        if (r < 0.26f) {
            coinLine(z, L, 4 + rnd.nextInt(5), 0);
        } else if (r < 0.44f) {
            add(BARRIER, z, L, 0);
            int other = ((L + 2 + rnd.nextInt(2)) % 3) - 1;
            if (rnd.nextFloat() < 0.5f) { // arc of coins over the barrier
                for (int i = 0; i < 5; i++) add(COIN, z - 2.6f + i * 1.3f, L, 0.4f + (float) Math.sin(i / 4f * Math.PI) * 1.35f);
            } else coinLine(z - 1, other, 5, 0);
        } else if (r < 0.56f + 0.06f * diff) {
            int free = rnd.nextInt(3) - 1;
            for (int l = -1; l <= 1; l++) if (l != free) add(BARRIER, z, l, 0);
            coinLine(z - 3, free, 7, 0);
        } else if (r < 0.68f) {
            int n = 1 + rnd.nextInt(2);
            for (int i = 0; i < n; i++) add(POTHOLE, z + i * 3.2f, L, 0);
            if (rnd.nextFloat() < 0.5f) for (int i = 0; i < n * 3; i++) add(COIN, z - 1.5f + i * 1.3f, L, 0.45f + (float) Math.sin(Math.min(1f, i / (n * 3f)) * Math.PI) * 1.25f);
        } else if (r < 0.77f) {
            Ent e = new Ent();
            e.type = TUK;
            e.z = z;
            e.x = L;
            e.seed = rnd.nextInt(100);
            ents.add(e);
            coinLine(z - 6, ((L + 2) % 3) - 1, 4, 0);
        } else if (r < 0.84f) {
            add(LAUNDRY, z, 0, 0);
            coinLine(z - 1, L, 6, 0);
        } else if (r < 0.92f) {
            int t = hearts < 5 && rnd.nextFloat() < 0.5f ? TEA : FALAFEL;
            add(t, z, L, 0.5f);
            coinLine(z + 3, L, 3, 0);
        } else if (r < 0.96f) {
            add(SCARAB, z, L, 0.6f);
            coinLine(z + 3, L, 4, 0);
        } else {
            add(TEA, z, L, 0.5f);
        }
    }

    void updateEnts(float dt) {
        for (int i = ents.size() - 1; i >= 0; i--) {
            Ent e = ents.get(i);
            if (e.type == TUK) e.z -= 6.5f * dt;
            float d = e.z - dist;
            if (e.type == COIN && shieldT > 0 && d < 12 && d > -1 && Math.abs(e.x - px) < 2.2f) {
                e.x += (px - e.x) * Math.min(1f, dt * 9f);
                e.z += ((dist + 0.1f) - e.z) * Math.min(1f, dt * 6f);
                e.v += (jumpH + 0.9f - e.v) * Math.min(1f, dt * 8f);
            }
            d = e.z - dist;
            if (e.type == GATE) {
                float want = 0f;
                if (d < 22 && gateCoins >= e.need) want = 1f;
                if (e.hit) want = 1f;
                if (want > e.open) {
                    e.open = Math.min(1f, e.open + dt * 1.1f);
                    if (e.open > 0.05f && !e.dead) { e.dead = true; gateOpened(e, true); }
                }
                if (d < 0.3f && !e.hit && gateCoins < e.need) {
                    e.hit = true;
                    if (shieldT <= 0) damage(1);
                    smash(e);
                    gateOpened(e, false);
                }
            } else if (!e.hit && d > -0.55f && d < 0.55f) {
                collide(e, d);
            }
            if (d < -9f || e.dead && e.type != GATE) ents.remove(i);
            else if (e.type == GATE && d < -10f) {
                ents.remove(i);
                gatesDone++;
                nextGateAt += 330 + gatesDone * 55;
                gateSpawned = false;
                gateCoins = 0;
            }
        }
    }

    void gateOpened(Ent e, boolean clean) {
        zoneNext = (zoneCur + 1) % 3;
        if (zoneT >= 1f) zoneT = 0f;
        bannerT = 3.2f;
        bannerText = ZONE_NAMES[zoneNext];
        if (clean) {
            score += 50;
            flash = 0.6f;
            for (int i = 0; i < 70; i++) spawnConfetti(g.cx + (rnd.nextFloat() - 0.5f) * W * 0.8f, g.hz + 160 * g.u, 1.6f);
            floatText("+50", g.cx, g.H * 0.4f, 0xFFFFE066, 64, false);
        }
    }

    void smash(Ent e) {
        shake = 1.2f;
        host.vibrate(60);
        for (int i = 0; i < 40; i++) {
            Part p = newPart();
            p.x = g.cx + (rnd.nextFloat() - 0.5f) * W * 0.5f;
            p.y = g.py(g.s(1f)) - rnd.nextFloat() * 200 * g.u;
            p.vx = (rnd.nextFloat() - 0.5f) * 900 * g.u;
            p.vy = -rnd.nextFloat() * 700 * g.u;
            p.life = p.max = 0.9f;
            p.size = (6 + rnd.nextFloat() * 14) * g.u;
            p.grav = 1800 * g.u;
            p.kind = 3;
            p.color = rnd.nextBoolean() ? 0xFF6C7A8E : 0xFF58667A;
            p.vr = (rnd.nextFloat() - 0.5f) * 14;
        }
    }

    void collide(Ent e, float d) {
        float dx = Math.abs(e.x - px);
        switch (e.type) {
            case BARRIER:
                if (dx < 0.62f && jumpH < 0.8f) { e.hit = true; obstacleHit(e, true); }
                break;
            case POTHOLE:
                if (dx < 0.6f && jumpH < 0.25f) { e.hit = true; obstacleHit(e, false); }
                break;
            case TUK:
                if (dx < 0.72f && jumpH < 1.55f) { e.hit = true; obstacleHit(e, true); }
                break;
            case LAUNDRY:
                if (slideT <= 0 || jumpH > 0.1f) { e.hit = true; obstacleHit(e, false); }
                else e.hit = true;
                break;
            case COIN: {
                float lo = jumpH - 0.25f, hi = jumpH + (slideT > 0 ? 0.9f : 1.95f);
                if (dx < 0.62f && e.v > lo && e.v < hi) {
                    e.dead = true;
                    gotCoin(e);
                }
                break;
            }
            case FALAFEL:
                if (dx < 0.7f) { e.dead = true; score += 100; coins += 5; runCoins += 2; gateCoins += 2; floatText("+100", sx(e.x), g.H * 0.56f, 0xFFFFE066, 52, false); itemBurst(sx(e.x), g.gy - 280 * g.u, 0xFFFFC928); host.vibrate(15); }
                break;
            case TEA:
                if (dx < 0.7f) {
                    e.dead = true;
                    if (hearts < 5) { hearts++; heartBump = 1; floatText("+1", sx(e.x), g.H * 0.56f, 0xFFFF6A7A, 58, false); }
                    else { score += 60; floatText("+60", sx(e.x), g.H * 0.56f, 0xFFFFE066, 50, false); }
                    itemBurst(sx(e.x), g.gy - 280 * g.u, 0xFFFF5A4A);
                    host.vibrate(15);
                }
                break;
            case SCARAB:
                if (dx < 0.7f) { e.dead = true; shieldT = 7f; floatText("درع", sx(e.x), g.H * 0.52f, 0xFF7FC8FF, 70, true); itemBurst(sx(e.x), g.gy - 280 * g.u, 0xFF4C92FF); flash = 0.35f; host.vibrate(25); }
                break;
        }
    }

    float sx(float x) { return g.cx + x * g.LW; }

    void gotCoin(Ent e) {
        coins++;
        runCoins++;
        gateCoins++;
        coinBump = 1f;
        for (int i = 0; i < 4; i++) {
            Part p = newPart();
            p.x = sx(e.x);
            p.y = g.gy - (e.v + 0.1f) * g.LW;
            float a = rnd.nextFloat() * 6.28f;
            p.vx = (float) Math.cos(a) * 260 * g.u;
            p.vy = (float) Math.sin(a) * 260 * g.u - 120 * g.u;
            p.life = p.max = 0.45f;
            p.size = (8 + rnd.nextFloat() * 8) * g.u;
            p.kind = 1;
            p.color = 0xFFFFE066;
            p.grav = 500 * g.u;
        }
    }

    void obstacleHit(Ent e, boolean big) {
        if (shieldT > 0) { // smash through
            e.dead = true;
            score += 30;
            shake = 0.5f;
            host.vibrate(30);
            for (int i = 0; i < 26; i++) {
                Part p = newPart();
                p.x = sx(e.x);
                p.y = g.gy - 120 * g.u - rnd.nextFloat() * 160 * g.u;
                p.vx = (rnd.nextFloat() - 0.5f) * 1100 * g.u;
                p.vy = -rnd.nextFloat() * 900 * g.u;
                p.life = p.max = 0.8f;
                p.size = (6 + rnd.nextFloat() * 12) * g.u;
                p.grav = 2000 * g.u;
                p.kind = e.type == BARRIER ? 3 : 0;
                p.color = e.type == BARRIER ? 0xFFFF7A2A : e.type == TUK ? 0xFF2F9A52 : 0xFFFFFFFF;
                p.vr = (rnd.nextFloat() - 0.5f) * 16;
            }
            floatText("+30", sx(e.x), g.H * 0.56f, 0xFF7FC8FF, 48, false);
            return;
        }
        if (hurtT > 0) return;
        damage(1);
    }

    void damage(int n) {
        if (hurtT > 0 && n > 0 && state != PLAY) return;
        hearts -= n;
        heartBump = 1f;
        hurtT = 1.7f;
        stumble = 0.7f;
        shake = 1f;
        flash = 1f;
        host.vibrate(70);
        for (int i = 0; i < 14; i++) {
            Part p = newPart();
            p.x = g.cx + px * g.LW;
            p.y = g.gy - 300 * g.u;
            float a = rnd.nextFloat() * 6.28f;
            p.vx = (float) Math.cos(a) * 520 * g.u;
            p.vy = (float) Math.sin(a) * 520 * g.u - 200 * g.u;
            p.life = p.max = 0.6f;
            p.size = (14 + rnd.nextFloat() * 14) * g.u;
            p.kind = 1;
            p.color = 0xFFFF5A4A;
            p.grav = 400 * g.u;
        }
        if (hearts <= 0) {
            hearts = 0;
            state = DEAD;
            deadT = 0;
            int d = (int) dist;
            if (d > best) { best = d; store.putInt("best", best); }
            store.putInt("coins", coins);
        }
    }

    // --------------------------------------------------------------- particles
    Part newPart() {
        Part p = new Part();
        if (parts.size() > 500) parts.remove(0);
        parts.add(p);
        return p;
    }

    void dust(float x, float y, float k) {
        Part p = newPart();
        p.x = x + (rnd.nextFloat() - 0.5f) * 40 * g.u;
        p.y = y;
        p.vx = (rnd.nextFloat() - 0.5f) * 140 * g.u * k;
        p.vy = -(30 + rnd.nextFloat() * 90) * g.u * k;
        p.life = p.max = 0.5f + rnd.nextFloat() * 0.3f;
        p.size = (10 + rnd.nextFloat() * 14) * g.u * k;
        p.kind = 0;
        p.color = state == PLAY && zoneCur == 1 ? 0xFF8A86A8 : 0xFFD8B890;
    }

    void itemBurst(float x, float y, int color) {
        for (int i = 0; i < 18; i++) {
            Part p = newPart();
            p.x = x;
            p.y = y;
            float a = rnd.nextFloat() * 6.28f, s = (200 + rnd.nextFloat() * 500) * g.u;
            p.vx = (float) Math.cos(a) * s;
            p.vy = (float) Math.sin(a) * s;
            p.life = p.max = 0.7f;
            p.size = (10 + rnd.nextFloat() * 16) * g.u;
            p.kind = i % 2 == 0 ? 1 : 0;
            p.color = i % 3 == 0 ? 0xFFFFFFFF : color;
            p.grav = 300 * g.u;
        }
    }

    static final int[] CONF = {0xFFE63946, 0xFFFFC928, 0xFF2EAD6B, 0xFF2D7FD6, 0xFFFF7A2A, 0xFFB44FD6, 0xFFFFFFFF};

    void spawnConfetti(float x, float y, float k) {
        Part p = newPart();
        p.x = x;
        p.y = y;
        p.vx = (rnd.nextFloat() - 0.5f) * 1000 * g.u * k;
        p.vy = -(300 + rnd.nextFloat() * 900) * g.u * k;
        p.life = p.max = 1.4f + rnd.nextFloat();
        p.size = (8 + rnd.nextFloat() * 10) * g.u;
        p.kind = 3;
        p.color = CONF[rnd.nextInt(CONF.length)];
        p.grav = 1100 * g.u;
        p.rot = rnd.nextFloat() * 6;
        p.vr = (rnd.nextFloat() - 0.5f) * 18;
    }

    void updateParts(float dt) {
        for (int i = parts.size() - 1; i >= 0; i--) {
            Part p = parts.get(i);
            p.life -= dt;
            if (p.life <= 0) { parts.remove(i); continue; }
            p.vy += p.grav * dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.rot += p.vr * dt;
            if (p.kind == 0) { p.vx *= 0.96f; p.size += 18 * g.u * dt; }
        }
    }

    void floatText(String s, float x, float y, int color, float size, boolean ar) {
        if (size < 5) return;
        FT f = new FT();
        f.s = s;
        f.x = x;
        f.y = y;
        f.color = color;
        f.size = size * g.u;
        f.ar = ar;
        f.life = 1.1f;
        fts.add(f);
    }

    void updateTexts(float dt) {
        for (int i = fts.size() - 1; i >= 0; i--) {
            FT f = fts.get(i);
            f.life -= dt;
            f.y -= 90 * g.u * dt;
            if (f.life <= 0) fts.remove(i);
        }
    }

    // ----------------------------------------------------------------- render
    int propType(int i, int side, int slot) {
        if (slot == 0 && i % 2 == 0) return 1; // lamp
        float r = Gfx.hash(i * 11 + side * 3 + slot * 17 + 77);
        if (r < 0.22f) return 2;               // plant
        if (r < 0.34f) return side > 0 ? 3 : 4; // fruit cart / bread table
        if (r < 0.46f) return 5;               // stool
        if (r < 0.54f) return 6;               // bin
        if (r < 0.64f) return 7;               // parked tuk-tuk
        return 0;
    }

    Item item(int n) {
        Item it = pool[n];
        return it;
    }

    public void render(Canvas canvas) {
        g.c = canvas;
        g.time = time;
        g.dist = dist;
        boolean night = pal.lamp > 0.4f;
        // camera follows the lane a bit
        g.cx = W / 2f - px * g.LW * 0.22f;
        float sh = shake * shake;
        canvas.save();
        if (sh > 0.001f) canvas.translate((rnd.nextFloat() - 0.5f) * 26 * g.u * sh, (rnd.nextFloat() - 0.5f) * 26 * g.u * sh);
        World.sky(g, pal, time);
        World.skyline(g, pal, dist);
        World.ground(g, pal, dist);
        World.walls(g, pal, dist, time);
        godRays();
        // gather sprites
        items.clear();
        int n = 0;
        int si = (int) Math.floor(dist / World.SEG);
        for (int i = si - 1; i < si + 15; i++) {
            for (int side = -1; side <= 1; side += 2) {
                for (int slot = 0; slot < 2; slot++) {
                    int t = propType(i, side, slot);
                    if (t == 0) continue;
                    float d = i * World.SEG + (slot == 0 ? 1.5f : 4.3f) - dist;
                    if (d < -3f || d > 80f || n >= pool.length - 1) continue;
                    Item it = pool[n++];
                    it.d = d;
                    it.x = side * (t == 7 ? 2.02f : 2.0f);
                    it.kind = 100 + t;
                    it.sub = side;
                    it.seed = i;
                    it.e = null;
                    items.add(it);
                }
            }
        }
        int bj = (int) Math.floor(dist / 14f);
        for (int j = bj - 1; j < bj + 7; j++) {
            float d = j * 14f + 7f - dist;
            if (d < -3f || d > 100f || n >= pool.length - 1) continue;
            Item it = pool[n++];
            it.d = d;
            it.kind = 200;
            it.seed = j;
            it.e = null;
            items.add(it);
        }
        for (Ent e : ents) {
            float d = e.z - dist;
            if (d < -5f || d > 98f || n >= pool.length - 1) continue;
            Item it = pool[n++];
            it.d = d;
            it.x = e.x;
            it.kind = e.type;
            it.e = e;
            items.add(it);
        }
        Collections.sort(items, cmp);
        boolean playerDrawn = false;
        for (Item it : items) {
            if (!playerDrawn && it.d < 0.0f) {
                drawPlayer(night);
                playerDrawn = true;
            }
            drawItem(it, night);
        }
        if (!playerDrawn) drawPlayer(night);
        drawParticles();
        canvas.restore();
        post(night);
        hud();
        screens();
    }

    void godRays() {
        float k = 1f - pal.lamp;
        if (k < 0.05f) return;
        float sx = g.cx, sy = g.hz - g.H * 0.085f;
        for (int i = 0; i < 5; i++) {
            float a = (float) (Math.PI * (0.32 + i * 0.09)) + (float) Math.sin(time * 0.4 + i) * 0.03f;
            float w = 0.07f;
            float lx = (float) Math.cos(a), ly = (float) Math.sin(a);
            float len = g.H * 1.2f;
            g.poly(Gfx.alpha(pal.sun, 0.07f * k * (0.6f + 0.4f * (float) Math.sin(time * 0.8 + i * 2))), sx, sy, sx + (float) Math.cos(a - w) * len, sy + (float) Math.sin(a - w) * len, sx + (float) Math.cos(a + w) * len, sy + (float) Math.sin(a + w) * len);
        }
    }

    void drawItem(Item it, boolean night) {
        float s = g.s(it.d);
        float k = g.LW * s;
        float x = g.px(it.x, s), y = g.py(s);
        if (it.kind == 200) { // bunting spans the street, drawn at the top
            g.c.save();
            g.c.translate(g.cx, y);
            g.c.scale(k, k);
            Sprites.bunting(g, time, night, it.seed);
            g.c.restore();
            return;
        }
        g.c.save();
        g.c.translate(x, y);
        g.c.scale(k, k);
        if (it.kind >= 100) {
            switch (it.kind - 100) {
                case 1: Sprites.lamppost(g, night, time); break;
                case 2: Sprites.plant(g, it.seed); break;
                case 3: Sprites.fruitCart(g, time); break;
                case 4: Sprites.breadTable(g); break;
                case 5: Sprites.stool(g); break;
                case 6: Sprites.bin(g); break;
                case 7: g.c.scale(0.85f * (it.sub), 0.85f); g.c.scale(1f, 1f); Sprites.tuktuk(g, time, night, 0.18f); break;
            }
            fog(it.d, k);
            g.c.restore();
            return;
        }
        Ent e = it.e;
        switch (it.kind) {
            case BARRIER: Sprites.barrier(g, night); break;
            case POTHOLE: Sprites.pothole(g); break;
            case TUK: Sprites.tuktuk(g, time, night, 0f); break;
            case LAUNDRY:
                g.c.translate(g.cx - x, 0);
                Sprites.laundry(g, time, e.seed);
                break;
            case GATE:
                g.c.translate(g.cx - x, 0);
                Sprites.gate(g, e.open, time, e.need, Math.min(gateCoins, e.need), night, Math.max(0f, Math.min(1f, (it.d - 1f) / 5f)));
                break;
            case COIN: g.c.translate(0, -e.v); Sprites.coin(g, time, e.seed); break;
            case FALAFEL: g.c.translate(0, -0.45f - 0.08f * (float) Math.sin(time * 3)); Sprites.falafel(g, time); break;
            case TEA: g.c.translate(0, -0.45f - 0.08f * (float) Math.sin(time * 3 + 1)); Sprites.tea(g, time); break;
            case SCARAB: g.c.translate(0, -0.45f - 0.1f * (float) Math.sin(time * 3 + 2)); Sprites.scarab(g, time); break;
        }
        if (it.kind <= TUK) fog(it.d, k);
        g.c.restore();
    }

    void fog(float d, float k) {
        float f = Math.max(0f, Math.min(0.7f, (d - 25f) / 90f));
        if (f > 0.03f) g.rrect(-1.1f, -2.0f, 1.1f, 0.1f, 0.3f, Gfx.alpha(pal.haze, f * 0.55f));
    }

    void drawPlayer(boolean night) {
        float x = g.cx + px * g.LW, y = g.gy;
        float k = g.LW * 1.0f;
        // shadow
        float sj = Math.max(0.55f, 1f - jumpH * 0.22f);
        g.oval(x - 0.5f * k * sj, y - 0.06f * k, x + 0.5f * k * sj, y + 0.08f * k, Gfx.alpha(0xFF000000, 0.32f * sj));
        boolean blink = hurtT > 0 && ((int) (time * 14)) % 2 == 0;
        if (state == DEAD) blink = false;
        if (blink && state == PLAY) return;
        g.c.save();
        g.c.translate(x, y - jumpH * k);
        float rot = lean * 12f;
        if (state == DEAD) rot = Math.min(80f, deadT * 90f);
        if (stumble > 0.3f) rot += (float) Math.sin(time * 30) * 3f;
        g.c.rotate(rot);
        g.c.scale(k, k);
        Sprites.player(g, phase, jumpH, slideT, state == DEAD || (hurtT > 1.2f), time);
        g.c.restore();
        if (shieldT > 0) {
            float a = shieldT < 1.5f ? (((int) (time * 10)) % 2 == 0 ? 0.3f : 1f) : 1f;
            float pulse = 1f + 0.05f * (float) Math.sin(time * 8);
            float cyp = y - jumpH * k - 0.95f * k;
            g.glow(x, cyp, 1.55f * k * pulse, 2, 0.55f * a);
            g.p.setShader(null);
            g.p.setStyle(Paint.Style.STROKE);
            g.p.setStrokeWidth(5 * g.u);
            g.p.setColor(Gfx.alpha(0xFF9FD8FF, 0.7f * a));
            g.c.drawCircle(x, cyp, 1.05f * k * pulse, g.p);
            g.p.setStyle(Paint.Style.FILL);
            g.p.setColor(Gfx.alpha(0xFF6FC3FF, 0.15f * a));
            g.c.drawCircle(x, cyp, 1.05f * k * pulse, g.p);
        }
    }

    void drawParticles() {
        for (Part p : parts) {
            float a = Math.max(0, Math.min(1, p.life / p.max));
            switch (p.kind) {
                case 0: g.circ(p.x, p.y, p.size, Gfx.alpha(p.color, a * 0.5f)); break;
                case 1: {
                    float r = p.size * (0.5f + 0.5f * a);
                    g.c.save();
                    g.c.translate(p.x, p.y);
                    g.c.rotate(p.rot * 20);
                    g.poly(Gfx.alpha(p.color, a), 0, -r, r * 0.25f, -r * 0.25f, r, 0, r * 0.25f, r * 0.25f, 0, r, -r * 0.25f, r * 0.25f, -r, 0, -r * 0.25f, -r * 0.25f);
                    g.c.restore();
                    break;
                }
                case 3: {
                    g.c.save();
                    g.c.translate(p.x, p.y);
                    g.c.rotate(p.rot * 57f);
                    g.c.scale(1f, 0.4f + 0.6f * (float) Math.abs(Math.sin(p.rot * 2f)));
                    g.rect(-p.size, -p.size * 0.6f, p.size, p.size * 0.6f, Gfx.alpha(p.color, Math.min(1f, a * 2)));
                    g.c.restore();
                    break;
                }
            }
        }
        for (FT f : fts) {
            float a = Math.min(1f, f.life * 2.5f);
            float sc = 1f + 0.25f * Math.max(0, f.life - 0.8f) * 4;
            g.textOutline(f.s, f.x, f.y, f.size * sc, Gfx.alpha(f.color, a), Gfx.alpha(0xFF2A1040, a), 9 * g.u, 0, 0, Paint.Align.CENTER, f.ar);
        }
    }

    void post(boolean night) {
        // speed lines
        if (state == PLAY && speed > 16f) {
            float k = Math.min(1f, (speed - 16f) / 12f);
            for (int i = 0; i < 18; i++) {
                float ang = Gfx.hash(i * 5 + 3) * 6.2832f;
                float ph = (time * (1.4f + Gfx.hash(i)) + Gfx.hash(i + 70)) % 1f;
                float r0 = (0.35f + ph * 0.9f) * g.H * 0.5f, r1 = r0 + g.H * (0.04f + 0.1f * ph);
                float cxp = g.cx, cyp = g.hz + (g.gy - g.hz) * 0.45f;
                g.line(cxp + (float) Math.cos(ang) * r0 * 1.0f, cyp + (float) Math.sin(ang) * r0 * 1.4f, cxp + (float) Math.cos(ang) * r1, cyp + (float) Math.sin(ang) * r1 * 1.4f, 3 * g.u, Gfx.alpha(0xFFFFFFFF, 0.1f * k * ph));
            }
        }
        // sun lens glow
        float sx = g.cx, sy = g.hz - g.H * 0.085f;
        g.glow(sx, sy, 260 * g.u, 0, 0.18f * (1 - pal.lamp));
        // night / evening tint
        if (pal.lamp > 0.05f) g.rect(0, 0, W, H, Gfx.alpha(0xFF0C1040, 0.16f * pal.lamp));
        // vignette
        g.p.setStyle(Paint.Style.FILL);
        g.p.setShader(new android.graphics.RadialGradient(W / 2, H * 0.52f, H * 0.78f, new int[]{0x00000000, 0x00000000, 0x66100820}, new float[]{0f, 0.6f, 1f}, android.graphics.Shader.TileMode.CLAMP));
        g.p.setAlpha(255);
        g.c.drawRect(0, 0, W, H, g.p);
        g.p.setShader(null);
        // damage / pickup flash
        if (flash > 0.01f) {
            boolean good = hurtT < 1.2f || state != PLAY;
            int col = (hurtT > 0.9f && state == PLAY) ? 0xFFFF2A2A : 0xFFFFFFFF;
            g.rect(0, 0, W, H, Gfx.alpha(col, Math.min(0.5f, flash * 0.4f)));
        }
    }

    // -------------------------------------------------------------------- HUD
    void hud() {
        float u = g.u;
        float top = 58 * u;
        // hearts bar
        float bx = 24 * u, bw = 330 * u, bh = 52 * u;
        float by = top;
        g.rrect(bx, by, bx + bw, by + bh, 26 * u, 0xFF2A0A12);
        g.rrect(bx + 2 * u, by + 2 * u, bx + bw - 2 * u, by + bh - 2 * u, 24 * u, 0xFFD0343F);
        g.rrect(bx + 4 * u, by + 4 * u, bx + bw - 4 * u, by + bh * 0.5f, 22 * u, Gfx.alpha(0xFFFFFFFF, 0.18f));
        g.rrect(bx + 56 * u, by + 7 * u, bx + bw - 8 * u, by + bh - 7 * u, 19 * u, 0xFF3A0A14);
        for (int i = 0; i < 5; i++) {
            float hx = bx + 92 * u + i * 49 * u, hy = by + bh / 2;
            Path hp = g.heart(hx, hy, 13 * u * (heartBump > 0 && i == hearts - 1 ? 1f + 0.4f * heartBump : 1f));
            if (i < hearts) { g.fillPath(hp, 0xFFFF3B4A); g.circ(hx - 5 * u, hy - 5 * u, 3.5f * u, Gfx.alpha(0xFFFFFFFF, 0.7f)); }
            else g.fillPath(hp, 0xFF22222A);
        }
        // big heart badge
        float hb = 1f + 0.25f * heartBump;
        g.circ(bx + 34 * u, by + bh / 2, 33 * u * 1f, 0xFF2A0A12);
        Path big = g.heart(bx + 34 * u, by + bh / 2 + 1 * u, 25 * u * hb);
        g.fillPath(big, 0xFFE8283A);
        g.strokePath(big, 3 * u, 0xFF8A0F1C);
        g.circ(bx + 24 * u, by + bh / 2 - 8 * u, 6 * u, Gfx.alpha(0xFFFFFFFF, 0.65f));

        // coins pill
        float cw = 190 * u, cx0 = W - 24 * u - 84 * u - 14 * u - cw;
        g.rrect(cx0, by, cx0 + cw, by + bh, 26 * u, 0xFF1A1228);
        g.rrect(cx0 + 2 * u, by + 2 * u, cx0 + cw - 2 * u, by + bh - 2 * u, 24 * u, 0xFF2E2440);
        float cr = (30 + 6 * coinBump) * u;
        g.circ(cx0 + 30 * u, by + bh / 2, cr, 0xFF8A5A10);
        g.circ(cx0 + 30 * u, by + bh / 2, cr - 3 * u, 0xFFFFCF3A);
        g.circ(cx0 + 30 * u, by + bh / 2, cr - 9 * u, 0xFFE8A81A);
        g.poly(0xFFFFE680, cx0 + 30 * u, by + bh / 2 - 11 * u, cx0 + 35 * u, by + bh / 2 - 3 * u, cx0 + 44 * u, by + bh / 2 - 2 * u, cx0 + 37 * u, by + bh / 2 + 4 * u, cx0 + 40 * u, by + bh / 2 + 13 * u, cx0 + 30 * u, by + bh / 2 + 7 * u, cx0 + 20 * u, by + bh / 2 + 13 * u, cx0 + 23 * u, by + bh / 2 + 4 * u, cx0 + 16 * u, by + bh / 2 - 2 * u, cx0 + 25 * u, by + bh / 2 - 3 * u);
        g.text(String.valueOf(coins), cx0 + cw - 24 * u, by + bh / 2 + 15 * u, 42 * u, 0xFFFFFFFF, Paint.Align.RIGHT, false);

        // map / pause button
        float mx = W - 24 * u - 84 * u, mw = 84 * u;
        g.rrect(mx, by - 12 * u, mx + mw, by - 12 * u + 76 * u, 16 * u, 0xFF0E2A5A);
        g.rrect(mx + 3 * u, by - 9 * u, mx + mw - 3 * u, by - 12 * u + 76 * u - 3 * u, 14 * u, 0xFF2D7FD6);
        g.rrect(mx + 3 * u, by - 9 * u, mx + mw - 3 * u, by + 14 * u, 14 * u, Gfx.alpha(0xFFFFFFFF, 0.2f));
        float mcx = mx + mw / 2, mcy = by - 12 * u + 38 * u;
        g.poly(0xFF8FD08A, mcx - 24 * u, mcy - 14 * u, mcx - 8 * u, mcy - 20 * u, mcx + 8 * u, mcy - 14 * u, mcx + 24 * u, mcy - 20 * u, mcx + 24 * u, mcy + 18 * u, mcx + 8 * u, mcy + 24 * u, mcx - 8 * u, mcy + 18 * u, mcx - 24 * u, mcy + 24 * u);
        g.poly(0xFFB8E8B0, mcx - 8 * u, mcy - 20 * u, mcx + 8 * u, mcy - 14 * u, mcx + 8 * u, mcy + 24 * u, mcx - 8 * u, mcy + 18 * u);
        g.circ(mcx + 4 * u, mcy - 8 * u, 11 * u, 0xFFE63946);
        g.poly(0xFFE63946, mcx - 5 * u, mcy - 2 * u, mcx + 13 * u, mcy - 2 * u, mcx + 4 * u, mcy + 14 * u);
        g.circ(mcx + 4 * u, mcy - 8 * u, 4.5f * u, 0xFFFFFFFF);

        if (state == PLAY || state == DEAD || state == PAUSE) {
            // distance
            g.textOutline((int) dist + " م", g.W / 2, by + 112 * u, 44 * u, 0xFFFFFFFF, Gfx.alpha(0xFF2A1040, 0.9f), 8 * u, 0, 0, Paint.Align.CENTER, true);
            // gate progress
            if (state == PLAY) {
                float dg = nextGateAt - dist;
                if (gateSpawned || dg < 140) {
                    int need = 12 + gatesDone * 5;
                    float f = Math.min(1f, gateCoins / (float) need);
                    float gx = W / 2 - 150 * u, gy = by + 140 * u;
                    g.rrect(gx, gy, gx + 300 * u, gy + 30 * u, 15 * u, Gfx.alpha(0xFF14101E, 0.8f));
                    g.rrect(gx + 3 * u, gy + 3 * u, gx + 3 * u + 294 * u * Math.max(0.04f, f), gy + 27 * u, 12 * u, f >= 1 ? 0xFF4CD964 : 0xFFFFC928);
                    g.text("بوابة  " + Math.min(gateCoins, need) + "/" + need, W / 2, gy + 24 * u, 22 * u, 0xFFFFFFFF, Paint.Align.CENTER, true);
                }
            }
            // buttons
            btnL = 112 * u;
            btnR = W - 112 * u;
            button(btnL, H - 135 * u, true);
            button(btnR, H - 135 * u, false);
            // hints
            if (state == PLAY && hintStep < 3 && dist < 200) {
                String t = hintStep == 0 ? "اسحب يمين وشمال لتغيير الحارة" : hintStep == 1 ? "اسحب فوق أو اضغط السهم للقفز" : "اسحب تحت أو اضغط الجري للانزلاق";
                float a = Math.min(1f, 0.5f + 0.5f * (float) Math.sin(time * 4));
                g.textOutline(t, W / 2, H * 0.30f, 32 * u, Gfx.alpha(0xFFFFFFFF, 0.9f), Gfx.alpha(0xFF2A1040, 0.9f), 8 * u, 0, 0, Paint.Align.CENTER, true);
            }
        }
        // zone banner
        if (bannerT > 0) {
            float a = Math.min(1f, Math.min(bannerT, 3.2f - bannerT) * 3f);
            float yy = H * 0.24f - (1 - a) * 40 * u;
            g.rrect(W / 2 - 250 * u, yy - 62 * u, W / 2 + 250 * u, yy + 76 * u, 40 * u, Gfx.alpha(0xFF1A1030, 0.78f * a));
            g.text("منطقة جديدة", W / 2, yy - 14 * u, 30 * u, Gfx.alpha(0xFFFFC928, a), Paint.Align.CENTER, true);
            g.text(bannerText, W / 2, yy + 46 * u, 50 * u, Gfx.alpha(0xFFFFFFFF, a), Paint.Align.CENTER, true);
        }
        // credit
        if (state == MENU || state == OVER || state == PAUSE)
            g.text("Designed by Mohamed Ibrahim © 2027", W / 2, H - 34 * u, 22 * u, Gfx.alpha(0xFFFFFFFF, 0.8f), Paint.Align.CENTER, false);
    }

    void button(float x, float y, boolean slide) {
        float u = g.u, r = 78 * u;
        g.circ(x, y + 6 * u, r + 8 * u, Gfx.alpha(0xFF000000, 0.35f));
        g.circ(x, y, r + 6 * u, 0xFF8A5A10);
        g.circ(x, y, r + 1 * u, 0xFFFFC928);
        g.circ(x, y, r - 8 * u, 0xFF0E3C8C);
        g.circ(x, y, r - 11 * u, 0xFF2D7FD6);
        g.oval(x - r * 0.7f, y - r * 0.82f, x + r * 0.7f, y - r * 0.05f, Gfx.alpha(0xFFFFFFFF, 0.2f));
        if (slide) {
            // runner icon
            float s = u * 1.05f;
            g.circ(x + 8 * s, y - 34 * s, 11 * s, 0xFFFFF3D0);
            g.line(x + 2 * s, y - 20 * s, x - 6 * s, y + 8 * s, 12 * s, 0xFFFFF3D0);
            g.line(x - 6 * s, y + 8 * s, x + 14 * s, y + 18 * s, 10 * s, 0xFFFFF3D0);
            g.line(x + 14 * s, y + 18 * s, x + 12 * s, y + 36 * s, 9 * s, 0xFFFFF3D0);
            g.line(x - 6 * s, y + 8 * s, x - 22 * s, y + 30 * s, 9 * s, 0xFFFFF3D0);
            g.line(x + 2 * s, y - 16 * s, x + 24 * s, y - 6 * s, 8 * s, 0xFFFFF3D0);
            g.line(x + 2 * s, y - 16 * s, x - 18 * s, y - 2 * s, 8 * s, 0xFFFFF3D0);
            g.line(x - 36 * s, y - 14 * s, x - 22 * s, y - 14 * s, 4 * s, Gfx.alpha(0xFFFFFFFF, 0.8f));
            g.line(x - 40 * s, y + 0 * s, x - 28 * s, y + 0 * s, 4 * s, Gfx.alpha(0xFFFFFFFF, 0.8f));
        } else {
            float s = u;
            g.poly(0xFFFFF3D0, x, y - 40 * s, x + 38 * s, y + 0 * s, x + 16 * s, y + 0 * s, x + 16 * s, y + 36 * s, x - 16 * s, y + 36 * s, x - 16 * s, y + 0 * s, x - 38 * s, y + 0 * s);
        }
    }

    // ---------------------------------------------------------------- screens
    void screens() {
        float u = g.u;
        if (state == MENU) {
            g.rect(0, 0, W, H * 0.30f, Gfx.alpha(0xFF000000, 0.0f));
            logo(W / 2, H * 0.165f, 1f);
            g.text("اجري في شوارع القاهرة", W / 2, H * 0.165f + 150 * u, 34 * u, 0xFFFFFFFF, Paint.Align.CENTER, true);
            // play button
            float pulse = 1f + 0.05f * (float) Math.sin(time * 4);
            float cx = W / 2, cy = H * 0.455f;
            float w = 250 * u * pulse, h = 92 * u * pulse;
            g.rrect(cx - w, cy - h + 10 * u, cx + w, cy + h + 10 * u, h, Gfx.alpha(0xFF000000, 0.35f));
            g.rrect(cx - w, cy - h, cx + w, cy + h, h, 0xFF8A2A10);
            g.rrect(cx - w + 5 * u, cy - h + 5 * u, cx + w - 5 * u, cy + h - 5 * u, h - 5 * u, 0xFFFF8A1F);
            g.rrect(cx - w + 14 * u, cy - h + 12 * u, cx + w - 14 * u, cy - 4 * u, h * 0.5f, Gfx.alpha(0xFFFFFFFF, 0.3f));
            g.textOutline("العب", cx, cy + 34 * u * pulse, 92 * u * pulse, 0xFFFFFFFF, 0xFF8A2A10, 14 * u, 0, 0, Paint.Align.CENTER, true);
            if (best > 0) g.text("أفضل مسافة  " + best + " م", W / 2, cy + 190 * u, 34 * u, 0xFFFFE066, Paint.Align.CENTER, true);
            g.text("اسحب يمين وشمال، فوق للقفز، تحت للانزلاق", W / 2, cy + 250 * u, 26 * u, Gfx.alpha(0xFFFFFFFF, 0.85f), Paint.Align.CENTER, true);
        } else if (state == OVER) {
            float a = Math.min(1f, overT * 2.5f);
            g.rect(0, 0, W, H, Gfx.alpha(0xFF0A0614, 0.62f * a));
            float yy = H * 0.20f + (1 - a) * 60 * u;
            g.textOutline("خلصت", W / 2, yy + 80 * u, 130 * u, 0xFFFFC928, 0xFF3A1A5E, 26 * u, 0xFFFF8A1F, 12 * u, Paint.Align.CENTER, true);
            float px0 = W / 2 - 330 * u, px1 = W / 2 + 330 * u, py0 = yy + 150 * u, py1 = py0 + 400 * u;
            g.rrect(px0, py0 + 8 * u, px1, py1 + 8 * u, 40 * u, Gfx.alpha(0xFF000000, 0.35f));
            g.rrect(px0, py0, px1, py1, 40 * u, 0xFF2A2040);
            g.rrect(px0 + 5 * u, py0 + 5 * u, px1 - 5 * u, py1 - 5 * u, 36 * u, 0xFF3A2E58);
            g.text("المسافة", W / 2, py0 + 80 * u, 34 * u, 0xFFB8AEE0, Paint.Align.CENTER, true);
            g.text((int) dist + " م", W / 2, py0 + 170 * u, 90 * u, 0xFFFFFFFF, Paint.Align.CENTER, true);
            g.text("العملات  " + runCoins, W / 2, py0 + 250 * u, 40 * u, 0xFFFFE066, Paint.Align.CENTER, true);
            boolean nb = (int) dist >= best && dist > 10;
            g.text(nb ? "رقم قياسي جديد" : "أفضل مسافة  " + best + " م", W / 2, py0 + 330 * u, 38 * u, nb ? 0xFF8CFF9A : 0xFFFFFFFF, Paint.Align.CENTER, true);
            float cx = W / 2, cy = H * 0.72f;
            float pulse = 1f + 0.04f * (float) Math.sin(time * 4);
            float w = 250 * u * pulse, h = 82 * u * pulse;
            g.rrect(cx - w, cy - h, cx + w, cy + h, h, 0xFF8A2A10);
            g.rrect(cx - w + 5 * u, cy - h + 5 * u, cx + w - 5 * u, cy + h - 5 * u, h - 5 * u, 0xFFFF8A1F);
            g.rrect(cx - w + 14 * u, cy - h + 10 * u, cx + w - 14 * u, cy - 2 * u, h * 0.5f, Gfx.alpha(0xFFFFFFFF, 0.3f));
            g.textOutline("العب تاني", cx, cy + 30 * u, 78 * u, 0xFFFFFFFF, 0xFF8A2A10, 12 * u, 0, 0, Paint.Align.CENTER, true);
        } else if (state == PAUSE) {
            g.rect(0, 0, W, H, Gfx.alpha(0xFF0A0614, 0.65f));
            g.textOutline("وقفة", W / 2, H * 0.30f, 120 * u, 0xFFFFC928, 0xFF3A1A5E, 24 * u, 0xFFFF8A1F, 10 * u, Paint.Align.CENTER, true);
            for (int i = 0; i < 2; i++) {
                float cy = H * (i == 0 ? 0.46f : 0.59f);
                float w = 260 * u, h = 62 * u;
                g.rrect(cx(0) - w, cy - h, cx(0) + w, cy + h, h, i == 0 ? 0xFF8A2A10 : 0xFF1A3A7A);
                g.rrect(cx(0) - w + 5 * u, cy - h + 5 * u, cx(0) + w - 5 * u, cy + h - 5 * u, h - 5 * u, i == 0 ? 0xFFFF8A1F : 0xFF2D7FD6);
                g.text(i == 0 ? "كمّل" : "من الأول", W / 2, cy + 24 * u, 66 * u, 0xFFFFFFFF, Paint.Align.CENTER, true);
            }
        }
    }

    float cx(int k) { return W / 2; }

    void logo(float cx, float cy, float sc) {
        float u = g.u * sc;
        // skyline emblem behind the name
        int sil = 0xFF2E1A52;
        float bx = cx, by = cy + 20 * u;
        g.rect(bx - 150 * u, by - 40 * u, bx + 150 * u, by + 10 * u, sil);
        Path dm = new Path();
        dm.moveTo(bx - 70 * u, by - 40 * u);
        dm.cubicTo(bx - 70 * u, by - 130 * u, bx + 70 * u, by - 130 * u, bx + 70 * u, by - 40 * u);
        dm.close();
        g.fillPath(dm, sil);
        g.rect(bx - 2 * u, by - 125 * u, bx + 2 * u, by - 100 * u, sil);
        g.circ(bx, by - 128 * u, 5 * u, sil);
        for (int s = -1; s <= 1; s += 2) {
            g.rect(bx + s * 105 * u - 6 * u, by - 110 * u, bx + s * 105 * u + 6 * u, by, sil);
            g.poly(sil, bx + s * 105 * u - 9 * u, by - 110 * u, bx + s * 105 * u + 9 * u, by - 110 * u, bx + s * 105 * u, by - 138 * u);
            g.rect(bx + s * 135 * u - 14 * u, by - 70 * u, bx + s * 135 * u + 14 * u, by, sil);
            g.line(bx + s * 175 * u, by + 5 * u, bx + s * 178 * u, by - 80 * u, 5 * u, sil);
            for (int f = 0; f < 5; f++) {
                float a = (float) (-Math.PI + f * Math.PI / 4f);
                g.line(bx + s * 178 * u, by - 80 * u, bx + s * 178 * u + (float) Math.cos(a) * 28 * u, by - 80 * u + (float) Math.sin(a) * 18 * u + 6 * u, 4 * u, sil);
            }
        }
        float bob = (float) Math.sin(time * 2.2f) * 4 * u;
        g.textOutline("شارعنا", cx, cy + 110 * u + bob, 150 * u, 0xFFFFD43A, 0xFF2E1252, 30 * u, 0xFFFF7A1F, 14 * u, Paint.Align.CENTER, true);
        g.text("شارعنا", cx, cy + 108 * u + bob, 150 * u, Gfx.alpha(0xFFFFF4B0, 0.35f), Paint.Align.CENTER, true);
    }
}
