package com.neon.survivor;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.util.Random;

public class GameView extends View implements Choreographer.FrameCallback {

    // ---------- costanti ----------
    private static final int MENU = 0, PLAY = 1, LEVELUP = 2, PAUSED = 3, OVER = 4;
    private static final float TAU = 6.2831853f;
    private static final int CYAN = 0xFF22D3EE;
    private static final int PINK = 0xFFFF4D6D;

    private static final int[] UP_COL = {
            0xFFFF6B6B, 0xFFFFD60A, 0xFF4CC9F0, 0xFF3DFFB5, 0xFFFF4D9D,
            0xFFB05CFF, 0xFFF8961E, 0xFFB8F2E6, 0xFF80ED99};
    private static final String[] UP_NAME = {
            "Potenza", "Cadenza", "Multishot", "Velocità", "Vitalità",
            "Magnete", "Perforazione", "Lame orbitanti", "Rigenerazione"};
    private static final String[] UP_DESC = {
            "+25% danni",
            "+20% cadenza di fuoco",
            "+1 proiettile per raffica",
            "+10% velocità di movimento",
            "+25 vita massima e cura",
            "+40% raggio raccolta XP",
            "I colpi trapassano +1 nemico",
            "+1 lama che ruota attorno a te",
            "+0,6 vita al secondo"};

    // ---------- entità ----------
    private static class Enemy {
        float x, y, hp, r, spd, dmg, flash, bladeCd, kx, ky, ang;
        int type, color, xp, pts;
        boolean dead;
    }

    private static class Bullet {
        float x, y, vx, vy, life, dmg;
        int pierce;
        Enemy last1, last2;
    }

    private static class Gem {
        float x, y;
        int v, kind;
        boolean magnet;
    }

    private static class Part {
        float x, y, vx, vy, life, max, size;
        int color;
    }

    // ---------- stato ----------
    private final float d;
    private final SharedPreferences prefs;
    private final Random rnd = new Random();
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgP = new Paint();
    private final Paint vigP = new Paint();
    private final Path path = new Path();
    private final RectF rr = new RectF();
    private final RectF pauseR = new RectF();
    private final RectF[] cardR = new RectF[3];

    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final ArrayList<Bullet> bullets = new ArrayList<>();
    private final ArrayList<Gem> gems = new ArrayList<>();
    private final ArrayList<Part> parts = new ArrayList<>();

    private int W, H;
    private float safeTop, hudTop;
    private int state = MENU;
    private boolean running = false;
    private boolean armed = false;
    private long lastNanos = 0;
    private float uiT = 0, overT = 0, levelT = 0, ambT = 0;

    // giocatore
    private float px, py, hp, maxHp, regen, iframes, aimAng, hurtFlash, shake;
    private float dmg, fireRate, speedMul, magnetR, fireT, orbitAng;
    private int proj, pierce, orbit;
    private int level, pendingLvl;
    private float xp, xpNeed;
    private float time, spawnT, nextBoss, bannerT;
    private int kills, score, best;
    private boolean newBest;
    private final int[] upLv = new int[9];
    private final int[] choice = new int[3];

    // joystick
    private boolean joyActive;
    private int joyId = -1;
    private float joyBX, joyBY, joyX, joyY, jx, jy;

    public GameView(Context ctx) {
        super(ctx);
        d = ctx.getResources().getDisplayMetrics().density;
        prefs = ctx.getSharedPreferences("neon_survivor", Context.MODE_PRIVATE);
        best = prefs.getInt("best", 0);
        for (int i = 0; i < 3; i++) cardR[i] = new RectF();
        resetGame();
    }

    // ---------- ciclo di vita ----------
    public void onResumeGame() {
        running = true;
        lastNanos = 0;
        Choreographer.getInstance().removeFrameCallback(this);
        Choreographer.getInstance().postFrameCallback(this);
    }

    public void onPauseGame() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
        if (state == PLAY) setState(PAUSED);
        stopJoy();
    }

    public boolean handleBack() {
        if (state == PLAY) {
            setState(PAUSED);
            return true;
        }
        if (state == PAUSED) {
            setState(PLAY);
            return true;
        }
        if (state == LEVELUP) return true;
        if (state == OVER) {
            resetGame();
            setState(MENU);
            return true;
        }
        return false;
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        if (!running) return;
        float dt = lastNanos == 0 ? 0.016f : (frameTimeNanos - lastNanos) / 1.0e9f;
        lastNanos = frameTimeNanos;
        if (dt > 0.05f) dt = 0.05f;
        if (dt < 0f) dt = 0f;
        onFrame(dt);
        invalidate();
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        W = w;
        H = h;
        bgP.setShader(new LinearGradient(0, 0, 0, h, 0xFF090D1C, 0xFF171D40, Shader.TileMode.CLAMP));
        vigP.setShader(new RadialGradient(w / 2f, h / 2f, (float) Math.hypot(w, h) / 2f,
                new int[]{0x00000000, 0x00000000, 0xB8000000},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        updateInsets();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateInsets();
    }

    private void updateInsets() {
        safeTop = 0;
        if (Build.VERSION.SDK_INT >= 28) {
            WindowInsets wi = getRootWindowInsets();
            if (wi != null && wi.getDisplayCutout() != null) {
                safeTop = wi.getDisplayCutout().getSafeInsetTop();
            }
        }
        hudTop = safeTop + 12f * d;
        float m = 14f * d;
        pauseR.set(W - m - 40f * d, hudTop - 6f * d, W - m, hudTop + 34f * d);
        float cw = W - 40f * d, ch = 100f * d, gap = 14f * d;
        float total = 3 * ch + 2 * gap;
        float sy = H / 2f - total / 2f + 30f * d;
        for (int i = 0; i < 3; i++) {
            float top = sy + i * (ch + gap);
            cardR[i].set(20f * d, top, 20f * d + cw, top + ch);
        }
    }

    private void setState(int s) {
        state = s;
        armed = false;
        if (s != PLAY) stopJoy();
        if (s == LEVELUP) levelT = 0;
        if (s == LEVELUP || s == PAUSED) hurtFlash = 0;
        if (s == OVER) overT = 0;
    }

    // ---------- reset ----------
    private void resetGame() {
        enemies.clear();
        bullets.clear();
        gems.clear();
        parts.clear();
        px = 0;
        py = 0;
        maxHp = 100;
        hp = 100;
        regen = 0;
        iframes = 0;
        aimAng = -1.5708f;
        hurtFlash = 0;
        shake = 0;
        dmg = 10;
        fireRate = 2.0f;
        speedMul = 1f;
        magnetR = 80f * d;
        fireT = 0;
        orbitAng = 0;
        proj = 1;
        pierce = 0;
        orbit = 0;
        level = 1;
        pendingLvl = 0;
        xp = 0;
        xpNeed = 7;
        time = 0;
        spawnT = 0.6f;
        nextBoss = 70f;
        bannerT = 0;
        kills = 0;
        score = 0;
        newBest = false;
        for (int i = 0; i < upLv.length; i++) upLv[i] = 0;
        jx = 0;
        jy = 0;
    }

    private void startGame() {
        resetGame();
        updateInsets();
        setState(PLAY);
    }

    // ---------- helpers ----------
    private static float cos(float a) {
        return (float) Math.cos(a);
    }

    private static float sin(float a) {
        return (float) Math.sin(a);
    }

    private static float sqrt(float a) {
        return (float) Math.sqrt(a);
    }

    private static int alpha(int color, int a) {
        if (a < 0) a = 0;
        if (a > 255) a = 255;
        return (a << 24) | (color & 0x00FFFFFF);
    }

    private void haptic() {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    private void burst(float x, float y, int col, int n, float spd, float size) {
        for (int i = 0; i < n && parts.size() < 600; i++) {
            Part q = new Part();
            float a = rnd.nextFloat() * TAU;
            float s = spd * (0.3f + rnd.nextFloat() * 0.7f);
            q.x = x;
            q.y = y;
            q.vx = cos(a) * s;
            q.vy = sin(a) * s;
            q.life = 0.35f + rnd.nextFloat() * 0.45f;
            q.max = q.life;
            q.size = size * (0.6f + rnd.nextFloat() * 0.8f);
            q.color = col;
            parts.add(q);
        }
    }

    private void updateParticles(float dt) {
        float damp = 1f - Math.min(1f, 2.2f * dt);
        for (int i = parts.size() - 1; i >= 0; i--) {
            Part q = parts.get(i);
            q.life -= dt;
            if (q.life <= 0) {
                parts.remove(i);
                continue;
            }
            q.x += q.vx * dt;
            q.y += q.vy * dt;
            q.vx *= damp;
            q.vy *= damp;
        }
    }

    // ---------- logica ----------
    private void onFrame(float dt) {
        uiT += dt;
        switch (state) {
            case MENU:
                px += 26f * d * dt;
                py += 14f * d * dt;
                ambT -= dt;
                if (ambT <= 0) {
                    ambT = 0.07f;
                    if (parts.size() < 120) {
                        Part q = new Part();
                        q.x = px - W / 2f + rnd.nextFloat() * W;
                        q.y = py - H / 2f + rnd.nextFloat() * H;
                        q.vx = (rnd.nextFloat() - 0.5f) * 14f * d;
                        q.vy = (rnd.nextFloat() - 0.5f) * 14f * d;
                        q.life = 3f + rnd.nextFloat() * 2f;
                        q.max = q.life;
                        q.size = (1.5f + rnd.nextFloat() * 2.5f) * d;
                        q.color = rnd.nextBoolean() ? CYAN : PINK;
                        parts.add(q);
                    }
                }
                updateParticles(dt);
                break;
            case PLAY:
                step(dt);
                break;
            case LEVELUP:
                levelT += dt;
                updateParticles(dt);
                break;
            case OVER:
                overT += dt;
                shake = Math.max(0f, shake - 60f * d * dt);
                if (hurtFlash > 0) hurtFlash -= dt;
                updateParticles(dt);
                break;
            default:
                break;
        }
    }

    private void step(float dt) {
        time += dt;
        float pr = 14f * d;

        // movimento giocatore
        float sp = 165f * d * speedMul;
        px += jx * sp * dt;
        py += jy * sp * dt;
        iframes = Math.max(0f, iframes - dt);
        if (regen > 0) hp = Math.min(maxHp, hp + regen * dt);
        shake = Math.max(0f, shake - 60f * d * dt);
        if (hurtFlash > 0) hurtFlash -= dt;
        bannerT -= dt;

        // sparo automatico
        fireT -= dt;
        if (fireT <= 0) {
            Enemy tg = nearest(560f * d);
            if (tg != null) {
                shoot(tg);
                fireT = 1f / fireRate;
            } else {
                fireT = 0;
            }
        }

        // nemici
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (e.dead) continue;
            e.flash -= dt;
            e.bladeCd -= dt;
            float dx = px - e.x, dy = py - e.y;
            float dist = sqrt(dx * dx + dy * dy);
            if (dist < 0.001f) dist = 0.001f;
            e.ang = (float) Math.atan2(dy, dx);
            float mv = dist > pr + e.r * 0.7f ? e.spd : 0f;
            e.x += (dx / dist * mv + e.kx) * dt;
            e.y += (dy / dist * mv + e.ky) * dt;
            float damp = 1f - Math.min(1f, 9f * dt);
            e.kx *= damp;
            e.ky *= damp;
            if (dist < pr + e.r && iframes <= 0f) {
                hurt(e.dmg);
            }
        }
        // separazione tra nemici
        int n = enemies.size();
        for (int i = 0; i < n; i++) {
            Enemy a = enemies.get(i);
            if (a.dead) continue;
            for (int j = i + 1; j < n; j++) {
                Enemy b = enemies.get(j);
                if (b.dead) continue;
                float dx = b.x - a.x, dy = b.y - a.y;
                float min = (a.r + b.r) * 0.85f;
                float d2 = dx * dx + dy * dy;
                if (d2 < min * min && d2 > 0.0001f) {
                    float dd = sqrt(d2);
                    float push = (min - dd) * 0.35f;
                    float nx = dx / dd, ny = dy / dd;
                    a.x -= nx * push;
                    a.y -= ny * push;
                    b.x += nx * push;
                    b.y += ny * push;
                }
            }
        }

        // proiettili
        for (int i = bullets.size() - 1; i >= 0; i--) {
            Bullet b = bullets.get(i);
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            b.life -= dt;
            boolean remove = b.life <= 0;
            if (!remove) {
                for (int j = 0; j < enemies.size(); j++) {
                    Enemy e = enemies.get(j);
                    if (e.dead || e == b.last1 || e == b.last2) continue;
                    float dx = e.x - b.x, dy = e.y - b.y;
                    float rad = e.r + 5f * d;
                    if (dx * dx + dy * dy < rad * rad) {
                        hit(e, b.dmg, b.vx, b.vy);
                        burst(b.x, b.y, 0xFFFFE066, 3, 120f * d, 2f * d);
                        b.last2 = b.last1;
                        b.last1 = e;
                        if (b.pierce <= 0) {
                            remove = true;
                            break;
                        } else {
                            b.pierce--;
                        }
                    }
                }
            }
            if (remove) bullets.remove(i);
        }

        // lame orbitanti
        if (orbit > 0) {
            orbitAng += 3.4f * dt;
            float orR = 78f * d;
            for (int k = 0; k < orbit; k++) {
                float a = orbitAng + k * TAU / orbit;
                float bx = px + cos(a) * orR, by = py + sin(a) * orR;
                for (int j = 0; j < enemies.size(); j++) {
                    Enemy e = enemies.get(j);
                    if (e.dead || e.bladeCd > 0) continue;
                    float dx = e.x - bx, dy = e.y - by;
                    float rad = e.r + 11f * d;
                    if (dx * dx + dy * dy < rad * rad) {
                        hit(e, dmg * 0.9f, e.x - px, e.y - py);
                        e.bladeCd = 0.3f;
                    }
                }
            }
        }

        // gemme
        for (int i = gems.size() - 1; i >= 0; i--) {
            Gem g = gems.get(i);
            float dx = px - g.x, dy = py - g.y;
            float dist = sqrt(dx * dx + dy * dy);
            if (!g.magnet && dist < magnetR) g.magnet = true;
            if (g.magnet && dist > 0.001f) {
                float s = 380f * d * dt;
                g.x += dx / dist * s;
                g.y += dy / dist * s;
            }
            if (dist < pr + 8f * d) {
                if (g.kind == 0) {
                    xp += g.v;
                    burst(g.x, g.y, 0xFF3DFFB5, 3, 90f * d, 2f * d);
                } else {
                    hp = Math.min(maxHp, hp + 22f);
                    burst(g.x, g.y, 0xFFFF4D9D, 10, 140f * d, 3f * d);
                }
                gems.remove(i);
            }
        }

        updateParticles(dt);

        // spawn
        spawnT -= dt;
        if (spawnT <= 0) {
            spawnT = Math.max(0.3f, 0.95f - time * 0.0075f);
            int cnt = 1 + (int) (time / 55f);
            for (int k = 0; k < cnt; k++) {
                if (enemies.size() < 150) spawnEnemy(false);
            }
        }
        if (time >= nextBoss) {
            spawnEnemy(true);
            nextBoss += 80f;
            bannerT = 2.6f;
        }

        // rimuovi nemici morti
        for (int i = enemies.size() - 1; i >= 0; i--) {
            if (enemies.get(i).dead) enemies.remove(i);
        }

        // morte
        if (hp <= 0) {
            gameOver();
            return;
        }

        // livello
        while (xp >= xpNeed) {
            xp -= xpNeed;
            level++;
            xpNeed = 4f + level * 3.5f;
            pendingLvl++;
        }
        if (pendingLvl > 0) {
            hp = Math.min(maxHp, hp + maxHp * 0.1f);
            burst(px, py, 0xFFFFD60A, 30, 260f * d, 3f * d);
            rollChoices();
            setState(LEVELUP);
        }
    }

    private Enemy nearest(float range) {
        Enemy best2 = null;
        float bd = range * range;
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (e.dead) continue;
            float dx = e.x - px, dy = e.y - py;
            float dd = dx * dx + dy * dy;
            if (dd < bd) {
                bd = dd;
                best2 = e;
            }
        }
        return best2;
    }

    private void shoot(Enemy tg) {
        float a = (float) Math.atan2(tg.y - py, tg.x - px);
        aimAng = a;
        float spread = 0.16f;
        for (int i = 0; i < proj; i++) {
            float ang = a + (i - (proj - 1) / 2f) * spread;
            Bullet b = new Bullet();
            b.x = px + cos(ang) * 16f * d;
            b.y = py + sin(ang) * 16f * d;
            b.vx = cos(ang) * 470f * d;
            b.vy = sin(ang) * 470f * d;
            b.life = 1.25f;
            b.dmg = dmg;
            b.pierce = pierce;
            bullets.add(b);
        }
    }

    private void hit(Enemy e, float dm, float kdx, float kdy) {
        if (e.dead) return;
        e.hp -= dm;
        e.flash = 0.08f;
        float kl = sqrt(kdx * kdx + kdy * kdy);
        if (kl > 0.001f) {
            float kf = (e.type == 3 ? 40f : 150f) * d;
            e.kx += kdx / kl * kf;
            e.ky += kdy / kl * kf;
        }
        if (e.hp <= 0) kill(e);
    }

    private void kill(Enemy e) {
        e.dead = true;
        kills++;
        score += e.pts;
        burst(e.x, e.y, e.color, e.type == 3 ? 45 : 9, (e.type == 3 ? 300f : 170f) * d, 3f * d);
        if (e.type == 3) {
            shake = Math.max(shake, 14f * d);
            for (int i = 0; i < 10; i++) {
                dropGem(e.x + (rnd.nextFloat() - 0.5f) * 70f * d,
                        e.y + (rnd.nextFloat() - 0.5f) * 70f * d, 4, 0);
            }
            dropGem(e.x, e.y, 0, 1);
        } else {
            dropGem(e.x, e.y, e.xp, 0);
            if (rnd.nextFloat() < 0.025f) dropGem(e.x + 6f * d, e.y, 0, 1);
        }
    }

    private void dropGem(float x, float y, int v, int kind) {
        if (kind == 0 && gems.size() > 260) {
            xp += v;
            return;
        }
        Gem g = new Gem();
        g.x = x;
        g.y = y;
        g.v = v;
        g.kind = kind;
        gems.add(g);
    }

    private void hurt(float amt) {
        hp -= amt;
        iframes = 0.55f;
        shake = Math.max(shake, 9f * d);
        hurtFlash = 0.25f;
        burst(px, py, PINK, 12, 200f * d, 3f * d);
        haptic();
    }

    private void spawnEnemy(boolean boss) {
        Enemy e = new Enemy();
        float a = rnd.nextFloat() * TAU;
        float dist = (float) Math.hypot(W, H) * 0.5f + 50f * d;
        e.x = px + cos(a) * dist;
        e.y = py + sin(a) * dist;
        if (boss) {
            float hm = 1f + time / 90f;
            e.type = 3;
            e.r = 38f * d;
            e.spd = 46f * d;
            e.hp = 700f * hm;
            e.dmg = 22f;
            e.xp = 0;
            e.pts = 500;
            e.color = 0xFFFFD60A;
        } else {
            float hm = 1f + time / 55f;
            float roll = rnd.nextFloat();
            if (time > 45f && roll < 0.14f) {
                e.type = 2;
                e.r = 17f * d;
                e.spd = 42f * d;
                e.hp = 90f * hm;
                e.dmg = 16f;
                e.xp = 5;
                e.pts = 30;
                e.color = 0xFFB05CFF;
            } else if (time > 18f && roll < 0.40f) {
                e.type = 1;
                e.r = 9f * d;
                e.spd = 115f * d;
                e.hp = 11f * hm;
                e.dmg = 8f;
                e.xp = 2;
                e.pts = 15;
                e.color = 0xFFFFA62B;
            } else {
                e.type = 0;
                e.r = 11f * d;
                e.spd = (62f + rnd.nextFloat() * 14f) * d;
                e.hp = 20f * hm;
                e.dmg = 10f;
                e.xp = 1;
                e.pts = 10;
                e.color = PINK;
            }
        }
        enemies.add(e);
    }

    private void gameOver() {
        hp = 0;
        burst(px, py, CYAN, 50, 320f * d, 4f * d);
        shake = 16f * d;
        haptic();
        newBest = score > best;
        if (newBest) {
            best = score;
            prefs.edit().putInt("best", best).apply();
        }
        setState(OVER);
    }

    private void rollChoices() {
        ArrayList<Integer> avail = new ArrayList<>();
        for (int i = 0; i < UP_NAME.length; i++) {
            if (i == 2 && proj >= 6) continue;
            if (i == 6 && pierce >= 5) continue;
            if (i == 7 && orbit >= 6) continue;
            avail.add(i);
        }
        Collections.shuffle(avail, rnd);
        for (int i = 0; i < 3; i++) choice[i] = avail.get(i);
    }

    private void choose(int slot) {
        int id = choice[slot];
        upLv[id]++;
        switch (id) {
            case 0:
                dmg *= 1.25f;
                break;
            case 1:
                fireRate *= 1.2f;
                break;
            case 2:
                proj++;
                break;
            case 3:
                speedMul *= 1.1f;
                break;
            case 4:
                maxHp += 25f;
                hp = Math.min(maxHp, hp + 25f);
                break;
            case 5:
                magnetR *= 1.4f;
                break;
            case 6:
                pierce++;
                break;
            case 7:
                orbit++;
                break;
            default:
                regen += 0.6f;
                break;
        }
        pendingLvl--;
        if (pendingLvl > 0) {
            rollChoices();
            setState(LEVELUP);
        } else {
            setState(PLAY);
        }
    }

    // ---------- input ----------
    private void startJoy(int id, float x, float y) {
        joyActive = true;
        joyId = id;
        joyBX = x;
        joyBY = y;
        joyX = x;
        joyY = y;
        jx = 0;
        jy = 0;
    }

    private void moveJoy(float x, float y) {
        joyX = x;
        joyY = y;
        float maxR = 56f * d;
        float dx = joyX - joyBX, dy = joyY - joyBY;
        float len = sqrt(dx * dx + dy * dy);
        if (len > maxR) {
            joyBX = joyX - dx / len * maxR;
            joyBY = joyY - dy / len * maxR;
            dx = joyX - joyBX;
            dy = joyY - joyBY;
            len = maxR;
        }
        if (len < 6f * d) {
            jx = 0;
            jy = 0;
        } else {
            jx = dx / maxR;
            jy = dy / maxR;
        }
    }

    private void stopJoy() {
        joyActive = false;
        joyId = -1;
        jx = 0;
        jy = 0;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked();
        int idx = e.getActionIndex();
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
            armed = true;
        }
        switch (state) {
            case MENU:
                if (act == MotionEvent.ACTION_UP && armed) startGame();
                break;
            case OVER:
                if (act == MotionEvent.ACTION_UP && armed && overT > 0.9f) startGame();
                break;
            case PAUSED:
                if (act == MotionEvent.ACTION_UP && armed) setState(PLAY);
                break;
            case LEVELUP:
                if (act == MotionEvent.ACTION_UP && armed && levelT > 0.35f) {
                    float x = e.getX(idx), y = e.getY(idx);
                    for (int i = 0; i < 3; i++) {
                        if (cardR[i].contains(x, y)) {
                            choose(i);
                            break;
                        }
                    }
                }
                break;
            case PLAY:
                handlePlayTouch(e, act, idx);
                break;
            default:
                break;
        }
        return true;
    }

    private void handlePlayTouch(MotionEvent e, int act, int idx) {
        switch (act) {
            case MotionEvent.ACTION_DOWN: {
                float x = e.getX(), y = e.getY();
                if (pauseR.contains(x, y)) {
                    setState(PAUSED);
                } else {
                    startJoy(e.getPointerId(0), x, y);
                }
                break;
            }
            case MotionEvent.ACTION_POINTER_DOWN: {
                float x = e.getX(idx), y = e.getY(idx);
                if (pauseR.contains(x, y)) {
                    setState(PAUSED);
                } else if (!joyActive) {
                    startJoy(e.getPointerId(idx), x, y);
                }
                break;
            }
            case MotionEvent.ACTION_MOVE:
                if (joyActive) {
                    int pi = e.findPointerIndex(joyId);
                    if (pi >= 0) moveJoy(e.getX(pi), e.getY(pi));
                }
                break;
            case MotionEvent.ACTION_POINTER_UP:
                if (e.getPointerId(idx) == joyId) stopJoy();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                stopJoy();
                break;
            default:
                break;
        }
    }

    // ---------- disegno: utilità ----------
    private void fillC(Canvas c, float x, float y, float r, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawCircle(x, y, r, p);
    }

    private void glow(Canvas c, float x, float y, float r, int col) {
        fillC(c, x, y, r * 2.3f, alpha(col, 26));
        fillC(c, x, y, r * 1.55f, alpha(col, 46));
    }

    private void poly(Canvas c, float x, float y, float r, int n, float rot) {
        path.reset();
        for (int i = 0; i < n; i++) {
            float a = rot + i * TAU / n;
            float qx = x + cos(a) * r, qy = y + sin(a) * r;
            if (i == 0) path.moveTo(qx, qy);
            else path.lineTo(qx, qy);
        }
        path.close();
        c.drawPath(path, p);
    }

    private void text(Canvas c, String s, float x, float y, float size, int col,
                      Paint.Align al, boolean bold) {
        t.setStyle(Paint.Style.FILL);
        t.setTextSize(size);
        t.setColor(col);
        t.setTextAlign(al);
        t.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        c.drawText(s, x, y, t);
    }

    private void round(Canvas c, float l, float tp, float r, float b, float rad, int col) {
        rr.set(l, tp, r, b);
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawRoundRect(rr, rad, rad, p);
    }

    // ---------- disegno ----------
    @Override
    protected void onDraw(Canvas c) {
        if (W == 0 || H == 0) return;
        c.drawRect(0, 0, W, H, bgP);

        float camX = px - W / 2f, camY = py - H / 2f;
        float ox = 0, oy = 0;
        if (shake > 0) {
            ox = (rnd.nextFloat() - 0.5f) * 2f * shake;
            oy = (rnd.nextFloat() - 0.5f) * 2f * shake;
        }
        c.save();
        c.translate(-camX + ox, -camY + oy);
        drawGrid(c, camX, camY);
        drawGems(c, camX, camY);
        drawEnemies(c, camX, camY);
        drawBullets(c);
        if (state != MENU && state != OVER) drawBlades(c);
        if (state != OVER) drawPlayer(c);
        drawParticles(c);
        c.restore();

        c.drawRect(0, 0, W, H, vigP);
        if (hurtFlash > 0) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(alpha(0xFFFF0033, (int) (80f * hurtFlash / 0.25f)));
            c.drawRect(0, 0, W, H, p);
        }

        switch (state) {
            case MENU:
                drawMenu(c);
                break;
            case PLAY:
                drawHud(c);
                drawJoystick(c);
                break;
            case LEVELUP:
                drawHud(c);
                drawLevelUp(c);
                break;
            case PAUSED:
                drawHud(c);
                drawPaused(c);
                break;
            case OVER:
                drawGameOver(c);
                break;
            default:
                break;
        }
    }

    private void drawGrid(Canvas c, float camX, float camY) {
        float g = 64f * d;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, d));
        p.setColor(0x246B7CFF);
        float x0 = (float) Math.floor(camX / g) * g;
        for (float x = x0; x < camX + W + g; x += g) {
            c.drawLine(x, camY - g, x, camY + H + g, p);
        }
        float y0 = (float) Math.floor(camY / g) * g;
        for (float y = y0; y < camY + H + g; y += g) {
            c.drawLine(camX - g, y, camX + W + g, y, p);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawGems(Canvas c, float camX, float camY) {
        for (int i = 0; i < gems.size(); i++) {
            Gem g = gems.get(i);
            if (g.x < camX - 30 * d || g.x > camX + W + 30 * d
                    || g.y < camY - 30 * d || g.y > camY + H + 30 * d) continue;
            float bob = sin(uiT * 4f + g.x * 0.05f) * 1.5f * d;
            if (g.kind == 0) {
                glow(c, g.x, g.y + bob, 4f * d, 0xFF3DFFB5);
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF3DFFB5);
                poly(c, g.x, g.y + bob, 5.5f * d, 4, 0.7854f);
            } else {
                glow(c, g.x, g.y + bob, 6f * d, 0xFFFF4D9D);
                fillC(c, g.x, g.y + bob, 7f * d, 0xFFFF4D9D);
                p.setColor(0xFFFFFFFF);
                c.drawRect(g.x - 4f * d, g.y + bob - 1.2f * d, g.x + 4f * d, g.y + bob + 1.2f * d, p);
                c.drawRect(g.x - 1.2f * d, g.y + bob - 4f * d, g.x + 1.2f * d, g.y + bob + 4f * d, p);
            }
        }
    }

    private void drawEnemies(Canvas c, float camX, float camY) {
        for (int i = 0; i < enemies.size(); i++) {
            Enemy e = enemies.get(i);
            if (e.dead) continue;
            float mg = e.r * 2.5f;
            if (e.x < camX - mg || e.x > camX + W + mg || e.y < camY - mg || e.y > camY + H + mg)
                continue;
            int col = e.flash > 0 ? 0xFFFFFFFF : e.color;
            glow(c, e.x, e.y, e.r, e.color);
            p.setStyle(Paint.Style.FILL);
            p.setColor(col);
            switch (e.type) {
                case 0:
                    c.drawCircle(e.x, e.y, e.r, p);
                    fillC(c, e.x, e.y, e.r * 0.55f, 0x96200610);
                    fillC(c, e.x + cos(e.ang + 0.6f) * e.r * 0.5f,
                            e.y + sin(e.ang + 0.6f) * e.r * 0.5f, e.r * 0.2f, 0xFFFFFFFF);
                    fillC(c, e.x + cos(e.ang - 0.6f) * e.r * 0.5f,
                            e.y + sin(e.ang - 0.6f) * e.r * 0.5f, e.r * 0.2f, 0xFFFFFFFF);
                    break;
                case 1:
                    path.reset();
                    path.moveTo(e.x + cos(e.ang) * e.r * 1.5f, e.y + sin(e.ang) * e.r * 1.5f);
                    path.lineTo(e.x + cos(e.ang + 2.5f) * e.r, e.y + sin(e.ang + 2.5f) * e.r);
                    path.lineTo(e.x + cos(e.ang - 2.5f) * e.r, e.y + sin(e.ang - 2.5f) * e.r);
                    path.close();
                    c.drawPath(path, p);
                    fillC(c, e.x, e.y, e.r * 0.3f, 0xAA3A1A00);
                    break;
                case 2:
                    poly(c, e.x, e.y, e.r, 6, uiT * 0.6f);
                    p.setColor(0x96120430);
                    poly(c, e.x, e.y, e.r * 0.6f, 6, uiT * 0.6f);
                    fillC(c, e.x, e.y, e.r * 0.22f, 0xFFFFFFFF);
                    break;
                default:
                    poly(c, e.x, e.y, e.r, 8, uiT * 0.5f);
                    p.setColor(0x96401800);
                    poly(c, e.x, e.y, e.r * 0.7f, 8, -uiT * 0.5f);
                    fillC(c, e.x + cos(e.ang + 0.5f) * e.r * 0.3f,
                            e.y + sin(e.ang + 0.5f) * e.r * 0.3f, e.r * 0.13f, 0xFFFFFFFF);
                    fillC(c, e.x + cos(e.ang - 0.5f) * e.r * 0.3f,
                            e.y + sin(e.ang - 0.5f) * e.r * 0.3f, e.r * 0.13f, 0xFFFFFFFF);
                    float bw = 90f * d;
                    float frac = Math.max(0f, Math.min(1f, e.hp / (700f * (1f + time / 90f))));
                    round(c, e.x - bw / 2, e.y - e.r - 16f * d, e.x + bw / 2,
                            e.y - e.r - 8f * d, 4f * d, 0x88000000);
                    round(c, e.x - bw / 2, e.y - e.r - 16f * d, e.x - bw / 2 + bw * frac,
                            e.y - e.r - 8f * d, 4f * d, 0xFFFFD60A);
                    break;
            }
        }
    }

    private void drawBullets(Canvas c) {
        for (int i = 0; i < bullets.size(); i++) {
            Bullet b = bullets.get(i);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3f * d);
            p.setColor(0x88FFE066);
            c.drawLine(b.x, b.y, b.x - b.vx * 0.035f, b.y - b.vy * 0.035f, p);
            p.setStyle(Paint.Style.FILL);
            fillC(c, b.x, b.y, 8f * d, 0x30FFE066);
            fillC(c, b.x, b.y, 4.5f * d, 0xFFFFE066);
            fillC(c, b.x, b.y, 2.2f * d, 0xFFFFFFFF);
        }
    }

    private void drawBlades(Canvas c) {
        if (orbit <= 0) return;
        float orR = 78f * d;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(Math.max(1f, d));
        p.setColor(0x26B8F2E6);
        c.drawCircle(px, py, orR, p);
        p.setStyle(Paint.Style.FILL);
        for (int k = 0; k < orbit; k++) {
            float a = orbitAng + k * TAU / orbit;
            float bx = px + cos(a) * orR, by = py + sin(a) * orR;
            glow(c, bx, by, 8f * d, 0xFFB8F2E6);
            p.setColor(0xFFB8F2E6);
            poly(c, bx, by, 11f * d, 4, a * 2f);
            fillC(c, bx, by, 3f * d, 0xFFFFFFFF);
        }
    }

    private void drawPlayer(Canvas c) {
        boolean blink = iframes > 0 && (((int) (iframes * 18f)) & 1) == 0;
        if (!blink) glow(c, px, py, 14f * d, CYAN);
        int a = blink ? 100 : 255;
        fillC(c, px, py, 14f * d, alpha(CYAN, a));
        fillC(c, px, py, 8f * d, alpha(0xFFFFFFFF, a));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f * d);
        p.setColor(alpha(0xFFFFFFFF, blink ? 60 : 140));
        c.drawCircle(px, py, 14f * d, p);
        p.setStyle(Paint.Style.FILL);
        fillC(c, px + cos(aimAng) * 17f * d, py + sin(aimAng) * 17f * d, 4.5f * d, alpha(0xFFFFFFFF, a));
    }

    private void drawParticles(Canvas c) {
        for (int i = 0; i < parts.size(); i++) {
            Part q = parts.get(i);
            float f = Math.max(0f, Math.min(1f, q.life / q.max));
            fillC(c, q.x, q.y, q.size * (0.4f + 0.6f * f), alpha(q.color, (int) (255 * f)));
        }
    }

    private void drawJoystick(Canvas c) {
        if (!joyActive) return;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x18FFFFFF);
        c.drawCircle(joyBX, joyBY, 56f * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2f * d);
        p.setColor(0x55FFFFFF);
        c.drawCircle(joyBX, joyBY, 56f * d, p);
        p.setStyle(Paint.Style.FILL);
        float sx = joyBX + jx * 56f * d, sy = joyBY + jy * 56f * d;
        fillC(c, sx, sy, 24f * d, 0x66FFFFFF);
        fillC(c, sx, sy, 12f * d, 0x99FFFFFF);
    }

    private void drawHud(Canvas c) {
        float m = 14f * d;
        float top = hudTop;

        // barra vita
        float bw = W * 0.38f, bh = 16f * d;
        round(c, m, top, m + bw, top + bh, bh / 2, 0x66000000);
        float hf = Math.max(0f, Math.min(1f, hp / maxHp));
        if (hf > 0) {
            round(c, m, top, m + Math.max(bh, bw * hf), top + bh, bh / 2,
                    hf < 0.3f ? 0xFFFF3B3B : PINK);
        }
        text(c, "HP " + (int) Math.ceil(hp) + "/" + (int) maxHp, m + bw / 2, top + bh - 3.5f * d,
                10.5f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);

        // tempo
        int s = (int) time;
        text(c, String.format(Locale.US, "%02d:%02d", s / 60, s % 60), W / 2f + 30f * d,
                top + 16f * d, 20f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);

        // pausa
        round(c, pauseR.left, pauseR.top, pauseR.right, pauseR.bottom, 10f * d, 0x44FFFFFF);
        p.setColor(0xFFFFFFFF);
        float cx = pauseR.centerX(), cy = pauseR.centerY();
        c.drawRect(cx - 6f * d, cy - 8f * d, cx - 2.5f * d, cy + 8f * d, p);
        c.drawRect(cx + 2.5f * d, cy - 8f * d, cx + 6f * d, cy + 8f * d, p);

        // barra XP
        float xy = top + bh + 12f * d;
        float xh = 8f * d;
        round(c, m, xy, W - m, xy + xh, xh / 2, 0x55000000);
        float xf = Math.max(0f, Math.min(1f, xp / xpNeed));
        if (xf > 0) {
            round(c, m, xy, m + Math.max(xh, (W - 2 * m) * xf), xy + xh, xh / 2, CYAN);
        }
        text(c, "LV " + level, m, xy + xh + 18f * d, 14f * d, CYAN, Paint.Align.LEFT, true);
        text(c, score + " pt", W - m, xy + xh + 18f * d, 14f * d, 0xFFFFFFFF, Paint.Align.RIGHT, true);

        if (state == PLAY && bannerT > 0) {
            int a = (int) (140 + 115 * sin(uiT * 10f));
            text(c, "ATTENTO: ARRIVA UN BOSS!", W / 2f, H * 0.28f, 20f * d,
                    alpha(0xFFFFD60A, a), Paint.Align.CENTER, true);
        }
        if (state == PLAY && time < 6f) {
            text(c, "Trascina il dito per muoverti", W / 2f, H * 0.82f, 15f * d,
                    alpha(0xFFFFFFFF, (int) (255 * Math.min(1f, (6f - time)))), Paint.Align.CENTER, false);
            text(c, "Spari in automatico", W / 2f, H * 0.82f + 22f * d, 13f * d,
                    alpha(0xFFB8C0E0, (int) (255 * Math.min(1f, (6f - time)))), Paint.Align.CENTER, false);
        }
    }

    private void dim(Canvas c, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawRect(0, 0, W, H, p);
    }

    private void drawMenu(Canvas c) {
        dim(c, 0x55050814);
        t.setLetterSpacing(0.12f);
        text(c, "NEON", W / 2f + 2f * d, H * 0.27f + 3f * d, 68f * d, alpha(PINK, 90), Paint.Align.CENTER, true);
        text(c, "NEON", W / 2f, H * 0.27f, 68f * d, CYAN, Paint.Align.CENTER, true);
        t.setLetterSpacing(0.2f);
        text(c, "SURVIVOR", W / 2f, H * 0.27f + 52f * d, 34f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);
        t.setLetterSpacing(0f);

        if (best > 0) {
            text(c, "Record: " + best, W / 2f, H * 0.27f + 92f * d, 16f * d, 0xFFFFD60A, Paint.Align.CENTER, true);
        }
        int a = (int) (170 + 85 * sin(uiT * 3.5f));
        round(c, W / 2f - 130f * d, H * 0.62f - 30f * d, W / 2f + 130f * d, H * 0.62f + 30f * d,
                30f * d, alpha(CYAN, 40));
        text(c, "TOCCA PER GIOCARE", W / 2f, H * 0.62f + 7f * d, 19f * d,
                alpha(0xFFFFFFFF, a), Paint.Align.CENTER, true);
        text(c, "Trascina per muoverti  -  si spara da solo", W / 2f, H * 0.62f + 80f * d,
                13f * d, 0xFFB8C0E0, Paint.Align.CENTER, false);
        text(c, "Raccogli gemme, sali di livello, sopravvivi!", W / 2f, H * 0.62f + 102f * d,
                13f * d, 0xFFB8C0E0, Paint.Align.CENTER, false);
    }

    private void drawLevelUp(Canvas c) {
        dim(c, 0xCC070A18);
        text(c, "LIVELLO " + level + "!", W / 2f, cardR[0].top - 52f * d, 30f * d,
                0xFFFFD60A, Paint.Align.CENTER, true);
        text(c, "Scegli un potenziamento", W / 2f, cardR[0].top - 24f * d, 14f * d,
                0xFFB8C0E0, Paint.Align.CENTER, false);
        for (int i = 0; i < 3; i++) {
            int id = choice[i];
            RectF r = cardR[i];
            int col = UP_COL[id];
            round(c, r.left, r.top, r.right, r.bottom, 18f * d, 0xFF161D3F);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(2f * d);
            p.setColor(alpha(col, 200));
            rr.set(r.left, r.top, r.right, r.bottom);
            c.drawRoundRect(rr, 18f * d, 18f * d, p);
            p.setStyle(Paint.Style.FILL);
            float icx = r.left + 46f * d, icy = r.centerY();
            glow(c, icx, icy, 20f * d, col);
            fillC(c, icx, icy, 22f * d, col);
            text(c, "+", icx, icy + 11f * d, 32f * d, 0xFF0B0F1E, Paint.Align.CENTER, true);
            text(c, UP_NAME[id], r.left + 84f * d, r.top + 42f * d, 19f * d,
                    0xFFFFFFFF, Paint.Align.LEFT, true);
            text(c, UP_DESC[id], r.left + 84f * d, r.top + 68f * d, 12.5f * d,
                    0xFFB8C0E0, Paint.Align.LEFT, false);
            text(c, "Nv " + (upLv[id] + 1), r.right - 16f * d, r.top + 30f * d, 12f * d,
                    col, Paint.Align.RIGHT, true);
        }
    }

    private void drawPaused(Canvas c) {
        dim(c, 0xAA070A18);
        text(c, "PAUSA", W / 2f, H * 0.45f, 44f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);
        text(c, "Tocca per riprendere", W / 2f, H * 0.45f + 40f * d, 16f * d,
                alpha(0xFFB8C0E0, (int) (170 + 85 * sin(uiT * 3.5f))), Paint.Align.CENTER, false);
    }

    private void drawGameOver(Canvas c) {
        dim(c, 0xCC12030C);
        float cy = H * 0.30f;
        text(c, "GAME OVER", W / 2f, cy, 44f * d, PINK, Paint.Align.CENTER, true);
        int s = (int) time;
        float y = cy + 56f * d;
        text(c, "Sopravvissuto " + String.format(Locale.US, "%02d:%02d", s / 60, s % 60),
                W / 2f, y, 18f * d, 0xFFFFFFFF, Paint.Align.CENTER, false);
        text(c, "Nemici sconfitti: " + kills, W / 2f, y + 30f * d, 18f * d,
                0xFFFFFFFF, Paint.Align.CENTER, false);
        text(c, "Livello raggiunto: " + level, W / 2f, y + 60f * d, 18f * d,
                0xFFFFFFFF, Paint.Align.CENTER, false);
        text(c, score + " punti", W / 2f, y + 112f * d, 34f * d, CYAN, Paint.Align.CENTER, true);
        if (newBest) {
            text(c, "NUOVO RECORD!", W / 2f, y + 146f * d, 18f * d,
                    alpha(0xFFFFD60A, (int) (170 + 85 * sin(uiT * 6f))), Paint.Align.CENTER, true);
        } else {
            text(c, "Record: " + best, W / 2f, y + 146f * d, 16f * d,
                    0xFFFFD60A, Paint.Align.CENTER, true);
        }
        if (overT > 0.9f) {
            round(c, W / 2f - 130f * d, H * 0.74f - 30f * d, W / 2f + 130f * d, H * 0.74f + 30f * d,
                    30f * d, alpha(CYAN, 40));
            text(c, "TOCCA PER RIPROVARE", W / 2f, H * 0.74f + 7f * d, 18f * d,
                    alpha(0xFFFFFFFF, (int) (170 + 85 * sin(uiT * 3.5f))), Paint.Align.CENTER, true);
        }
    }
}
