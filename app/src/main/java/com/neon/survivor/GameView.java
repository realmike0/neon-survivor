package com.neon.survivor;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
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

public class GameView extends View implements Choreographer.FrameCallback, GameScreen {

    // ---------- costanti ----------
    private static final int MENU = 0, PLAY = 1, LEVELUP = 2, PAUSED = 3, OVER = 4;
    private static final float TAU = 6.2831853f;
    private static final float ARENA = 650f; // mezza larghezza della mappa (dp)
    private static final int CYAN = 0xFF22D3EE;
    private static final int PINK = 0xFFFF4D6D;
    private static final int GOLD = 0xFFFFD60A;
    private static final int OUTLINE = 0xFF05070F;

    private static final int[] UP_COL = {
            0xFFFF6B6B, 0xFFFFD60A, 0xFF4CC9F0, 0xFF3DFFB5, 0xFFFF4D9D,
            0xFFB05CFF, 0xFFF8961E, 0xFFB8F2E6, 0xFF80ED99, 0xFFFFFFFF};
    private static final String[] UP_NAME = {
            "Potenza", "Cadenza", "Multishot", "Velocità", "Vitalità",
            "Magnete", "Perforazione", "Lame orbitanti", "Rigenerazione", "Gittata"};
    private static final String[] UP_CODE = {
            "POT", "CAD", "MUL", "VEL", "VIT", "MAG", "PER", "LAM", "RIG", "GIT"};
    private static final String[] UP_DESC = {
            "+25% danni",
            "+20% cadenza di fuoco",
            "+1 proiettile per raffica",
            "+10% velocità di movimento",
            "+25 vita massima e cura",
            "+40% raggio raccolta XP",
            "I colpi trapassano +1 nemico",
            "+1 lama che ruota attorno",
            "+0,6 vita al secondo",
            "+15% distanza di tiro"};

    // ---------- entità ----------
    private static class Enemy {
        float x, y, hp, maxHp, r, spd, dmg, flash, bladeCd, kx, ky, ang;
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
    private final float A; // mezza mappa in pixel
    private final SharedPreferences prefs;
    private final Random rnd = new Random();
    private final Paint p = new Paint();
    private final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgP = new Paint();
    private final Paint vigP = new Paint();
    private final Paint bmpP = new Paint();
    private final Path path = new Path();
    private final Rect dstR = new Rect();
    private final RectF pauseR = new RectF();
    private final RectF[] cardR = new RectF[3];
    private final RectF[] btn = new RectF[3];
    private final Typeface tfB = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
    private final Typeface tfN = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL);

    private final ArrayList<Enemy> enemies = new ArrayList<>();
    private final ArrayList<Bullet> bullets = new ArrayList<>();
    private final ArrayList<Gem> gems = new ArrayList<>();
    private final ArrayList<Part> parts = new ArrayList<>();

    private Bitmap lowBmp;
    private Canvas lowC;
    private int S = 3, lw, lh;

    private int W, H;
    private float safeTop, hudTop;
    private int state = MENU;
    private boolean running = false;
    private boolean armed = false;
    private long lastNanos = 0;
    private float uiT = 0, overT = 0, levelT = 0, ambT = 0, saveMsgT = 0;

    // giocatore
    private float px, py, hp, maxHp, regen, iframes, aimAng, hurtFlash, shake;
    private float dmg, fireRate, speedMul, magnetR, range, fireT, orbitAng;
    private int proj, pierce, orbit;
    private int level, pendingLvl;
    private float xp, xpNeed;
    private float time, spawnT, nextBoss, bannerT;
    private String bannerTxt = "";
    private int bannerCol = GOLD;
    private int lastEnemyLvl = 1;
    private int kills, score, best;
    private boolean newBest;
    private final int[] upLv = new int[UP_NAME.length];
    private final int[] choice = new int[3];

    // salvataggio
    private boolean hasSave;
    private float saveTime;
    private int saveLevel, saveScore;

    // joystick
    private boolean joyActive;
    private int joyId = -1;
    private float joyBX, joyBY, joyX, joyY, jx, jy;

    public GameView(Context ctx) {
        super(ctx);
        d = ctx.getResources().getDisplayMetrics().density;
        A = ARENA * d;
        prefs = ctx.getSharedPreferences("neon_survivor", Context.MODE_PRIVATE);
        best = prefs.getInt("best", 0);
        bmpP.setFilterBitmap(false);
        bmpP.setAntiAlias(false);
        for (int i = 0; i < 3; i++) {
            cardR[i] = new RectF();
            btn[i] = new RectF();
        }
        refreshSave();
        resetGame();
    }

    // ---------- ciclo di vita ----------
    @Override
    public void onResumeGame() {
        running = true;
        lastNanos = 0;
        Choreographer.getInstance().removeFrameCallback(this);
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    public void onPauseGame() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
        if (state == PLAY) setState(PAUSED);
        stopJoy();
    }

    @Override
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
        S = Math.max(2, Math.round(d * 1.3f));
        lw = (w + S - 1) / S;
        lh = (h + S - 1) / S;
        if (lowBmp != null) lowBmp.recycle();
        lowBmp = Bitmap.createBitmap(lw, lh, Bitmap.Config.ARGB_8888);
        lowC = new Canvas(lowBmp);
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
        layoutButtons();
    }

    private void layoutButtons() {
        float bw = Math.min(280f * d, W - 40f * d), bh = 50f * d;
        float cx = W / 2f;
        if (state == MENU) {
            float y0 = H * 0.50f;
            btn[0].set(cx - bw / 2, y0, cx + bw / 2, y0 + bh);
            btn[1].set(cx - bw / 2, y0 + 66f * d, cx + bw / 2, y0 + 66f * d + bh);
        } else if (state == OVER) {
            float y0 = H * 0.70f;
            btn[0].set(cx - bw / 2, y0, cx + bw / 2, y0 + bh);
            btn[1].set(cx - bw / 2, y0 + 66f * d, cx + bw / 2, y0 + 66f * d + bh);
        } else if (state == PAUSED) {
            float gap = 10f * d, bh2 = 46f * d;
            float bottom = H - 26f * d;
            for (int i = 2; i >= 0; i--) {
                btn[i].set(cx - bw / 2, bottom - bh2, cx + bw / 2, bottom);
                bottom -= bh2 + gap;
            }
        }
    }

    private void setState(int s) {
        state = s;
        armed = false;
        if (s != PLAY) stopJoy();
        if (s == LEVELUP) levelT = 0;
        if (s == OVER) overT = 0;
        if (s == LEVELUP || s == PAUSED) hurtFlash = 0;
        if (s == MENU) refreshSave();
        layoutButtons();
    }

    // ---------- reset / salvataggio ----------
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
        range = 300f * d;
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
        lastEnemyLvl = 1;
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

    private void saveGame() {
        float[] v = {px, py, hp, maxHp, regen, dmg, fireRate, speedMul, magnetR, range,
                proj, pierce, orbit, level, xp, xpNeed, time, nextBoss, kills, score};
        StringBuilder sb = new StringBuilder("1");
        for (float f : v) sb.append(',').append(String.format(Locale.US, "%.3f", f));
        for (int i = 0; i < upLv.length; i++) sb.append(',').append(upLv[i]);
        prefs.edit().putString("save", sb.toString()).apply();
        saveMsgT = 2.2f;
        refreshSave();
    }

    private float[] readSave() {
        String s = prefs.getString("save", null);
        if (s == null) return null;
        try {
            String[] a = s.split(",");
            if (a.length != 1 + 20 + UP_NAME.length || !a[0].equals("1")) return null;
            float[] v = new float[a.length - 1];
            for (int i = 0; i < v.length; i++) v[i] = Float.parseFloat(a[i + 1]);
            return v;
        } catch (Exception ex) {
            return null;
        }
    }

    private void refreshSave() {
        float[] v = readSave();
        hasSave = v != null;
        if (v != null) {
            saveTime = v[16];
            saveLevel = (int) v[13];
            saveScore = (int) v[19];
        }
    }

    private void loadGame() {
        float[] v = readSave();
        if (v == null) return;
        resetGame();
        px = Math.max(-A + 20f * d, Math.min(A - 20f * d, v[0]));
        py = Math.max(-A + 20f * d, Math.min(A - 20f * d, v[1]));
        maxHp = Math.max(1f, v[3]);
        hp = Math.max(1f, Math.min(maxHp, v[2]));
        regen = v[4];
        dmg = v[5];
        fireRate = v[6];
        speedMul = v[7];
        magnetR = v[8];
        range = v[9];
        proj = (int) v[10];
        pierce = (int) v[11];
        orbit = (int) v[12];
        level = Math.max(1, (int) v[13]);
        xp = v[14];
        xpNeed = Math.max(1f, v[15]);
        time = v[16];
        nextBoss = v[17];
        kills = (int) v[18];
        score = (int) v[19];
        for (int i = 0; i < upLv.length; i++) upLv[i] = (int) v[20 + i];
        iframes = 2.5f;
        spawnT = 2f;
        lastEnemyLvl = enemyLevel();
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

    private static String clock(float tm) {
        int s = (int) tm;
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    private static String fmt(float v, int dec) {
        return String.format(Locale.US, "%." + dec + "f", v);
    }

    private int enemyLevel() {
        return 1 + (int) (time / 30f);
    }

    private float hpMul() {
        return 1f + (enemyLevel() - 1) * 0.45f;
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
        if (saveMsgT > 0) saveMsgT -= dt;
        switch (state) {
            case MENU:
                px = sin(uiT * 0.15f) * 300f * d;
                py = cos(uiT * 0.11f) * 300f * d;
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

        // livello dei nemici
        int el = enemyLevel();
        if (el > lastEnemyLvl) {
            lastEnemyLvl = el;
            if (bannerT <= 0) {
                bannerTxt = "NEMICI LIVELLO " + el + "!";
                bannerCol = PINK;
                bannerT = 2.2f;
            }
        }

        // movimento giocatore (limitato alla mappa)
        float sp = 165f * d * speedMul;
        px += jx * sp * dt;
        py += jy * sp * dt;
        px = Math.max(-A + pr, Math.min(A - pr, px));
        py = Math.max(-A + pr, Math.min(A - pr, py));
        iframes = Math.max(0f, iframes - dt);
        if (regen > 0) hp = Math.min(maxHp, hp + regen * dt);
        shake = Math.max(0f, shake - 60f * d * dt);
        if (hurtFlash > 0) hurtFlash -= dt;
        bannerT -= dt;

        // sparo automatico: solo se un nemico è nel raggio di tiro
        fireT -= dt;
        if (fireT <= 0) {
            Enemy tg = nearest(range);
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
            e.x = Math.max(-A + e.r, Math.min(A - e.r, e.x));
            e.y = Math.max(-A + e.r, Math.min(A - e.r, e.y));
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
            bannerTxt = "ATTENTO: ARRIVA UN BOSS!";
            bannerCol = GOLD;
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
            burst(px, py, GOLD, 30, 260f * d, 3f * d);
            rollChoices();
            setState(LEVELUP);
        }
    }

    private Enemy nearest(float rng) {
        Enemy best2 = null;
        float bd = rng * rng;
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
        float speed = 470f * d;
        for (int i = 0; i < proj; i++) {
            float ang = a + (i - (proj - 1) / 2f) * spread;
            Bullet b = new Bullet();
            b.x = px + cos(ang) * 16f * d;
            b.y = py + sin(ang) * 16f * d;
            b.vx = cos(ang) * speed;
            b.vy = sin(ang) * speed;
            b.life = (range + 24f * d) / speed;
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
        float dist = (float) Math.hypot(W, H) * 0.5f + 50f * d;
        float lim = A - 14f * d;
        float sx = 0, sy = 0;
        boolean ok = false;
        for (int tries = 0; tries < 12 && !ok; tries++) {
            float a = rnd.nextFloat() * TAU;
            sx = px + cos(a) * dist;
            sy = py + sin(a) * dist;
            ok = Math.abs(sx) < lim && Math.abs(sy) < lim;
        }
        if (!ok) {
            sx = Math.max(-lim, Math.min(lim, sx));
            sy = Math.max(-lim, Math.min(lim, sy));
        }
        e.x = sx;
        e.y = sy;
        int el = enemyLevel();
        if (boss) {
            e.type = 3;
            e.r = 38f * d;
            e.spd = 46f * d;
            e.hp = 700f * (1f + (el - 1) * 0.3f);
            e.dmg = 22f;
            e.xp = 0;
            e.pts = 500;
            e.color = GOLD;
        } else {
            float hm = hpMul();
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
        e.maxHp = e.hp;
        enemies.add(e);
    }

    private void gameOver() {
        hp = 0;
        burst(px, py, CYAN, 50, 320f * d, 4f * d);
        shake = 16f * d;
        haptic();
        Store.addCoins(score / 20);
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
            if (i == 9 && upLv[9] >= 6) continue;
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
            case 8:
                regen += 0.6f;
                break;
            default:
                range *= 1.15f;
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
                if (act == MotionEvent.ACTION_UP && armed) {
                    float x = e.getX(idx), y = e.getY(idx);
                    if (btn[0].contains(x, y)) {
                        startGame();
                    } else if (hasSave && btn[1].contains(x, y)) {
                        loadGame();
                    }
                }
                break;
            case OVER:
                if (act == MotionEvent.ACTION_UP && armed && overT > 0.9f) {
                    float x = e.getX(idx), y = e.getY(idx);
                    if (btn[0].contains(x, y)) {
                        startGame();
                    } else if (btn[1].contains(x, y)) {
                        resetGame();
                        setState(MENU);
                    }
                }
                break;
            case PAUSED:
                if (act == MotionEvent.ACTION_UP && armed) {
                    float x = e.getX(idx), y = e.getY(idx);
                    if (btn[0].contains(x, y)) {
                        setState(PLAY);
                    } else if (btn[1].contains(x, y)) {
                        saveGame();
                    } else if (btn[2].contains(x, y)) {
                        resetGame();
                        setState(MENU);
                    }
                }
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

    private void box(Canvas c, float l, float tp, float r, float b, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawRect(l, tp, r, b, p);
    }

    private void glow(Canvas c, float x, float y, float r, int col) {
        fillC(c, x, y, r * 1.8f, alpha(col, 38));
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
        p.setStyle(Paint.Style.FILL);
        c.drawPath(path, p);
    }

    private void text(Canvas c, String s, float x, float y, float size, int col,
                      Paint.Align al, boolean bold) {
        t.setStyle(Paint.Style.FILL);
        t.setTextSize(size);
        t.setColor(col);
        t.setTextAlign(al);
        t.setTypeface(bold ? tfB : tfN);
        c.drawText(s, x, y, t);
    }

    private void bar(Canvas c, float l, float tp, float r, float b, float frac, int col) {
        box(c, l - 2f * d, tp - 2f * d, r + 2f * d, b + 2f * d, OUTLINE);
        box(c, l, tp, r, b, 0xFF1A2040);
        if (frac > 0f) {
            float fr = Math.min(1f, frac);
            box(c, l, tp, l + (r - l) * fr, b, col);
            box(c, l, tp, l + (r - l) * fr, tp + (b - tp) * 0.35f, alpha(0xFFFFFFFF, 80));
        }
    }

    private void panel(Canvas c, RectF r, int border) {
        box(c, r.left + 4f * d, r.top + 4f * d, r.right + 4f * d, r.bottom + 4f * d, OUTLINE);
        box(c, r.left, r.top, r.right, r.bottom, 0xFF161D3F);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * d);
        p.setColor(border);
        c.drawRect(r.left + 1.25f * d, r.top + 1.25f * d, r.right - 1.25f * d, r.bottom - 1.25f * d, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void button(Canvas c, RectF r, String label, int col, boolean on) {
        int fg = on ? col : 0xFF555B78;
        panel(c, r, fg);
        text(c, label, r.centerX(), r.centerY() + 6f * d, 17f * d,
                on ? 0xFFFFFFFF : fg, Paint.Align.CENTER, true);
    }

    private void dim(Canvas c, int col) {
        box(c, 0, 0, W, H, col);
    }

    // ---------- disegno ----------
    @Override
    protected void onDraw(Canvas c) {
        if (W == 0 || H == 0 || lowC == null) return;

        // mondo disegnato in bassa risoluzione, poi ingrandito senza filtro = pixel art
        Canvas wc = lowC;
        wc.save();
        wc.scale(1f / S, 1f / S);
        wc.drawRect(0, 0, W, H, bgP);

        float camX = Math.round((px - W / 2f) / S) * S;
        float camY = Math.round((py - H / 2f) / S) * S;
        float ox = 0, oy = 0;
        if (shake > 0) {
            ox = Math.round(((rnd.nextFloat() - 0.5f) * 2f * shake) / S) * S;
            oy = Math.round(((rnd.nextFloat() - 0.5f) * 2f * shake) / S) * S;
        }
        wc.save();
        wc.translate(-camX + ox, -camY + oy);
        drawGrid(wc, camX, camY);
        drawArena(wc);
        drawGems(wc, camX, camY);
        drawEnemies(wc, camX, camY);
        drawBullets(wc);
        if (state != MENU && state != OVER) drawBlades(wc);
        if (state != OVER) drawPlayer(wc);
        drawParticles(wc);
        wc.restore();

        wc.drawRect(0, 0, W, H, vigP);
        if (state == PLAY) drawJoystick(wc);
        wc.restore();

        dstR.set(0, 0, lw * S, lh * S);
        c.drawBitmap(lowBmp, null, dstR, bmpP);

        if (hurtFlash > 0) {
            dim(c, alpha(0xFFFF0033, (int) (80f * hurtFlash / 0.25f)));
        }

        switch (state) {
            case MENU:
                drawMenu(c);
                break;
            case PLAY:
                drawHud(c);
                break;
            case LEVELUP:
                drawHud(c);
                drawLevelUp(c);
                break;
            case PAUSED:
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
        p.setStrokeWidth(S);
        p.setColor(0x286B7CFF);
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

    private void drawArena(Canvas c) {
        float B = 3000f * d;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0xEE04060F);
        c.drawRect(-A - B, -A - B, A + B, -A, p);
        c.drawRect(-A - B, A, A + B, A + B, p);
        c.drawRect(-A - B, -A, -A, A, p);
        c.drawRect(A, -A, A + B, A, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(S * 8f);
        p.setColor(alpha(PINK, 40));
        c.drawRect(-A + S * 4f, -A + S * 4f, A - S * 4f, A - S * 4f, p);
        p.setStrokeWidth(S * 2f);
        p.setColor(PINK);
        c.drawRect(-A, -A, A, A, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void drawGems(Canvas c, float camX, float camY) {
        for (int i = 0; i < gems.size(); i++) {
            Gem g = gems.get(i);
            if (g.x < camX - 30 * d || g.x > camX + W + 30 * d
                    || g.y < camY - 30 * d || g.y > camY + H + 30 * d) continue;
            float bob = sin(uiT * 4f + g.x * 0.05f) * 1.5f * d;
            if (g.kind == 0) {
                p.setColor(OUTLINE);
                poly(c, g.x, g.y + bob, 8f * d, 4, 0.7854f);
                p.setColor(0xFF3DFFB5);
                poly(c, g.x, g.y + bob, 5.5f * d, 4, 0.7854f);
            } else {
                fillC(c, g.x, g.y + bob, 9f * d, OUTLINE);
                fillC(c, g.x, g.y + bob, 7f * d, 0xFFFF4D9D);
                p.setColor(0xFFFFFFFF);
                c.drawRect(g.x - 4f * d, g.y + bob - 1.4f * d, g.x + 4f * d, g.y + bob + 1.4f * d, p);
                c.drawRect(g.x - 1.4f * d, g.y + bob - 4f * d, g.x + 1.4f * d, g.y + bob + 4f * d, p);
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
            switch (e.type) {
                case 0:
                    fillC(c, e.x, e.y, e.r + 1.6f * d, OUTLINE);
                    fillC(c, e.x, e.y, e.r, col);
                    fillC(c, e.x, e.y, e.r * 0.55f, 0xB4200610);
                    fillC(c, e.x + cos(e.ang + 0.6f) * e.r * 0.5f,
                            e.y + sin(e.ang + 0.6f) * e.r * 0.5f, e.r * 0.22f, 0xFFFFFFFF);
                    fillC(c, e.x + cos(e.ang - 0.6f) * e.r * 0.5f,
                            e.y + sin(e.ang - 0.6f) * e.r * 0.5f, e.r * 0.22f, 0xFFFFFFFF);
                    break;
                case 1:
                    p.setStyle(Paint.Style.FILL);
                    p.setColor(OUTLINE);
                    triangle(c, e, e.r * 1.5f + 2f * d, e.r + 2f * d);
                    p.setColor(col);
                    triangle(c, e, e.r * 1.5f, e.r);
                    fillC(c, e.x, e.y, e.r * 0.3f, 0xAA3A1A00);
                    break;
                case 2:
                    p.setColor(OUTLINE);
                    poly(c, e.x, e.y, e.r + 2f * d, 6, uiT * 0.6f);
                    p.setColor(col);
                    poly(c, e.x, e.y, e.r, 6, uiT * 0.6f);
                    p.setColor(0xB4120430);
                    poly(c, e.x, e.y, e.r * 0.6f, 6, uiT * 0.6f);
                    fillC(c, e.x, e.y, e.r * 0.22f, 0xFFFFFFFF);
                    break;
                default:
                    p.setColor(OUTLINE);
                    poly(c, e.x, e.y, e.r + 2.5f * d, 8, uiT * 0.5f);
                    p.setColor(col);
                    poly(c, e.x, e.y, e.r, 8, uiT * 0.5f);
                    p.setColor(0xB4401800);
                    poly(c, e.x, e.y, e.r * 0.7f, 8, -uiT * 0.5f);
                    fillC(c, e.x + cos(e.ang + 0.5f) * e.r * 0.3f,
                            e.y + sin(e.ang + 0.5f) * e.r * 0.3f, e.r * 0.13f, 0xFFFFFFFF);
                    fillC(c, e.x + cos(e.ang - 0.5f) * e.r * 0.3f,
                            e.y + sin(e.ang - 0.5f) * e.r * 0.3f, e.r * 0.13f, 0xFFFFFFFF);
                    float bw = 90f * d;
                    float frac = Math.max(0f, Math.min(1f, e.hp / e.maxHp));
                    bar(c, e.x - bw / 2, e.y - e.r - 18f * d, e.x + bw / 2,
                            e.y - e.r - 10f * d, frac, GOLD);
                    break;
            }
        }
    }

    private void triangle(Canvas c, Enemy e, float tip, float side) {
        path.reset();
        path.moveTo(e.x + cos(e.ang) * tip, e.y + sin(e.ang) * tip);
        path.lineTo(e.x + cos(e.ang + 2.5f) * side, e.y + sin(e.ang + 2.5f) * side);
        path.lineTo(e.x + cos(e.ang - 2.5f) * side, e.y + sin(e.ang - 2.5f) * side);
        path.close();
        c.drawPath(path, p);
    }

    private void drawBullets(Canvas c) {
        for (int i = 0; i < bullets.size(); i++) {
            Bullet b = bullets.get(i);
            float h = 4.5f * d;
            box(c, b.x - h - 2f * d, b.y - h - 2f * d, b.x + h + 2f * d, b.y + h + 2f * d, OUTLINE);
            box(c, b.x - h, b.y - h, b.x + h, b.y + h, 0xFFFFE066);
            box(c, b.x - h * 0.45f, b.y - h * 0.45f, b.x + h * 0.45f, b.y + h * 0.45f, 0xFFFFFFFF);
        }
    }

    private void drawBlades(Canvas c) {
        if (orbit <= 0) return;
        float orR = 78f * d;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(S);
        p.setColor(0x30B8F2E6);
        c.drawCircle(px, py, orR, p);
        p.setStyle(Paint.Style.FILL);
        for (int k = 0; k < orbit; k++) {
            float a = orbitAng + k * TAU / orbit;
            float bx = px + cos(a) * orR, by = py + sin(a) * orR;
            glow(c, bx, by, 8f * d, 0xFFB8F2E6);
            p.setColor(OUTLINE);
            poly(c, bx, by, 14f * d, 4, a * 2f);
            p.setColor(0xFFB8F2E6);
            poly(c, bx, by, 11f * d, 4, a * 2f);
            fillC(c, bx, by, 3f * d, 0xFFFFFFFF);
        }
    }

    private void drawPlayer(Canvas c) {
        boolean blink = iframes > 0 && (((int) (iframes * 18f)) & 1) == 0;
        // anello di gittata
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(S);
        p.setColor(0x22FFFFFF);
        c.drawCircle(px, py, range, p);
        p.setStyle(Paint.Style.FILL);
        if (!blink) glow(c, px, py, 14f * d, CYAN);
        int a = blink ? 110 : 255;
        fillC(c, px, py, 16f * d, alpha(OUTLINE, a));
        fillC(c, px, py, 14f * d, alpha(CYAN, a));
        fillC(c, px, py, 8f * d, alpha(0xFFFFFFFF, a));
        float nx = px + cos(aimAng) * 18f * d, ny = py + sin(aimAng) * 18f * d;
        box(c, nx - 5.5f * d, ny - 5.5f * d, nx + 5.5f * d, ny + 5.5f * d, alpha(OUTLINE, a));
        box(c, nx - 3.5f * d, ny - 3.5f * d, nx + 3.5f * d, ny + 3.5f * d, alpha(0xFFFFFFFF, a));
    }

    private void drawParticles(Canvas c) {
        for (int i = 0; i < parts.size(); i++) {
            Part q = parts.get(i);
            float f = Math.max(0f, Math.min(1f, q.life / q.max));
            float s = q.size * (0.4f + 0.6f * f);
            box(c, q.x - s, q.y - s, q.x + s, q.y + s, alpha(q.color, (int) (255 * f)));
        }
    }

    private void drawJoystick(Canvas c) {
        if (!joyActive) return;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x18FFFFFF);
        c.drawCircle(joyBX, joyBY, 56f * d, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(S);
        p.setColor(0x66FFFFFF);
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
        float hf = Math.max(0f, Math.min(1f, hp / maxHp));
        bar(c, m, top, m + bw, top + bh, hf, hf < 0.3f ? 0xFFFF3B3B : PINK);
        text(c, "HP " + (int) Math.ceil(hp) + "/" + (int) maxHp, m + bw / 2, top + bh - 3.5f * d,
                10.5f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);

        // tempo e livello nemici
        float tx = W / 2f + 30f * d;
        text(c, clock(time), tx, top + 16f * d, 20f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);
        text(c, "NEMICI LV " + enemyLevel(), tx, top + 34f * d, 11f * d, PINK, Paint.Align.CENTER, true);

        // pausa
        box(c, pauseR.left + 3f * d, pauseR.top + 3f * d, pauseR.right + 3f * d, pauseR.bottom + 3f * d, OUTLINE);
        box(c, pauseR.left, pauseR.top, pauseR.right, pauseR.bottom, 0xFF161D3F);
        float cx = pauseR.centerX(), cy = pauseR.centerY();
        box(c, cx - 6f * d, cy - 8f * d, cx - 2.5f * d, cy + 8f * d, 0xFFFFFFFF);
        box(c, cx + 2.5f * d, cy - 8f * d, cx + 6f * d, cy + 8f * d, 0xFFFFFFFF);

        // barra XP
        float xy = top + bh + 14f * d;
        float xh = 8f * d;
        bar(c, m, xy, W - m, xy + xh, xp / xpNeed, CYAN);
        text(c, "LV " + level, m, xy + xh + 18f * d, 14f * d, CYAN, Paint.Align.LEFT, true);
        text(c, score + " pt", W - m, xy + xh + 18f * d, 14f * d, 0xFFFFFFFF, Paint.Align.RIGHT, true);

        if (state == PLAY) {
            // potenziamenti posseduti
            float cyc = xy + xh + 34f * d;
            for (int i = 0; i < UP_NAME.length; i++) {
                if (upLv[i] <= 0) continue;
                box(c, m, cyc, m + 64f * d, cyc + 20f * d, 0x99000000);
                box(c, m, cyc, m + 5f * d, cyc + 20f * d, UP_COL[i]);
                text(c, UP_CODE[i] + " " + upLv[i], m + 11f * d, cyc + 14.5f * d, 11f * d,
                        0xFFFFFFFF, Paint.Align.LEFT, true);
                cyc += 24f * d;
            }

            if (bannerT > 0) {
                int a = (int) (140 + 115 * sin(uiT * 10f));
                text(c, bannerTxt, W / 2f, H * 0.28f, 19f * d,
                        alpha(bannerCol, a), Paint.Align.CENTER, true);
            }
            float edge = A - Math.max(Math.abs(px), Math.abs(py));
            if (edge < 70f * d) {
                text(c, "LIMITE DELLA MAPPA", W / 2f, H * 0.22f, 15f * d,
                        alpha(PINK, (int) (150 + 100 * sin(uiT * 8f))), Paint.Align.CENTER, true);
            }
            if (time < 6f) {
                int ta = (int) (255 * Math.min(1f, (6f - time)));
                text(c, "Trascina il dito per muoverti", W / 2f, H * 0.82f, 14f * d,
                        alpha(0xFFFFFFFF, ta), Paint.Align.CENTER, false);
                text(c, "Spari ai nemici dentro il cerchio", W / 2f, H * 0.82f + 22f * d, 12f * d,
                        alpha(0xFFB8C0E0, ta), Paint.Align.CENTER, false);
            }
        }
    }

    private void drawMenu(Canvas c) {
        dim(c, 0x55050814);
        t.setLetterSpacing(0.08f);
        text(c, "NEON", W / 2f + 2f * d, H * 0.22f + 3f * d, 62f * d, alpha(PINK, 120), Paint.Align.CENTER, true);
        text(c, "NEON", W / 2f, H * 0.22f, 62f * d, CYAN, Paint.Align.CENTER, true);
        t.setLetterSpacing(0.1f);
        text(c, "SURVIVOR", W / 2f, H * 0.22f + 46f * d, 30f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);
        t.setLetterSpacing(0f);

        if (best > 0) {
            text(c, "Record: " + best, W / 2f, H * 0.22f + 84f * d, 15f * d, GOLD, Paint.Align.CENTER, true);
        }
        button(c, btn[0], "NUOVA PARTITA", CYAN, true);
        button(c, btn[1], "CONTINUA", 0xFF3DFFB5, hasSave);
        if (hasSave) {
            text(c, "Salvataggio: " + clock(saveTime) + "  Lv " + saveLevel + "  " + saveScore + " pt",
                    W / 2f, btn[1].bottom + 24f * d, 11.5f * d, 0xFFB8C0E0, Paint.Align.CENTER, false);
        } else {
            text(c, "Nessun salvataggio (salva dal menu pausa)",
                    W / 2f, btn[1].bottom + 24f * d, 11f * d, 0xFF8890B0, Paint.Align.CENTER, false);
        }
        text(c, "Trascina per muoverti - si spara da solo", W / 2f, H - 52f * d,
                11.5f * d, 0xFFB8C0E0, Paint.Align.CENTER, false);
        text(c, "Resta dentro la mappa e sopravvivi!", W / 2f, H - 32f * d,
                11.5f * d, 0xFFB8C0E0, Paint.Align.CENTER, false);
    }

    private void drawLevelUp(Canvas c) {
        dim(c, 0xCC070A18);
        text(c, "LIVELLO " + level + "!", W / 2f, cardR[0].top - 52f * d, 28f * d,
                GOLD, Paint.Align.CENTER, true);
        text(c, "Scegli un potenziamento", W / 2f, cardR[0].top - 24f * d, 13f * d,
                0xFFB8C0E0, Paint.Align.CENTER, false);
        for (int i = 0; i < 3; i++) {
            int id = choice[i];
            RectF r = cardR[i];
            int col = UP_COL[id];
            panel(c, r, col);
            float icx = r.left + 46f * d, icy = r.centerY();
            box(c, icx - 24f * d, icy - 24f * d, icx + 24f * d, icy + 24f * d, OUTLINE);
            box(c, icx - 21f * d, icy - 21f * d, icx + 21f * d, icy + 21f * d, col);
            text(c, UP_CODE[id], icx, icy + 6f * d, 15f * d, 0xFF0B0F1E, Paint.Align.CENTER, true);
            text(c, UP_NAME[id], r.left + 84f * d, r.top + 40f * d, 17f * d,
                    0xFFFFFFFF, Paint.Align.LEFT, true);
            text(c, UP_DESC[id], r.left + 84f * d, r.top + 66f * d, 11f * d,
                    0xFFB8C0E0, Paint.Align.LEFT, false);
            text(c, "Nv " + upLv[id] + " > " + (upLv[id] + 1), r.right - 14f * d, r.top + 26f * d, 11f * d,
                    col, Paint.Align.RIGHT, true);
        }
        text(c, "Nemici livello " + enemyLevel() + "  -  prossimo tra " + (int) (30f - time % 30f) + "s",
                W / 2f, cardR[2].bottom + 34f * d, 12f * d, PINK, Paint.Align.CENTER, false);
    }

    private void drawPaused(Canvas c) {
        dim(c, 0xE0070A18);
        float m = 22f * d;
        float colW = (W - 2 * m) / 2f;
        float y = hudTop + 40f * d;
        text(c, "PAUSA", W / 2f, y, 32f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);
        y += 32f * d;

        // potenziamenti
        text(c, "POTENZIAMENTI", m, y, 12f * d, GOLD, Paint.Align.LEFT, true);
        int n = 0;
        for (int i = 0; i < UP_NAME.length; i++) {
            if (upLv[i] <= 0) continue;
            float cx = m + (n % 2) * colW;
            float cy = y + (n / 2) * 21f * d + 22f * d;
            box(c, cx, cy - 9f * d, cx + 8f * d, cy - 1f * d, UP_COL[i]);
            text(c, UP_NAME[i] + " Nv" + upLv[i], cx + 14f * d, cy, 11.5f * d,
                    0xFFFFFFFF, Paint.Align.LEFT, false);
            n++;
        }
        if (n == 0) {
            text(c, "Nessuno ancora", m, y + 22f * d, 11.5f * d, 0xFF8890B0, Paint.Align.LEFT, false);
            n = 1;
        }
        y += ((n + 1) / 2) * 21f * d + 34f * d;

        // statistiche
        text(c, "STATISTICHE", m, y, 12f * d, CYAN, Paint.Align.LEFT, true);
        String[] st = {
                "Danni " + (int) dmg,
                "Cadenza " + fmt(fireRate, 1) + "/s",
                "Gittata " + (int) (range / d),
                "Velocità x" + fmt(speedMul, 2),
                "Vita " + (int) hp + "/" + (int) maxHp,
                "Rigen. " + fmt(regen, 1) + "/s",
                "Magnete " + (int) (magnetR / d),
                "Proiettili " + proj,
                "Perfora " + pierce,
                "Lame " + orbit};
        for (int k = 0; k < st.length; k++) {
            text(c, st[k], m + (k % 2) * colW, y + (k / 2) * 18f * d + 20f * d, 11.5f * d,
                    0xFFFFFFFF, Paint.Align.LEFT, false);
        }
        y += 5 * 18f * d + 34f * d;

        // nemici
        float hm = hpMul();
        text(c, "NEMICI - LIVELLO " + enemyLevel() + " (prossimo tra " + (int) (30f - time % 30f) + "s)",
                m, y, 12f * d, PINK, Paint.Align.LEFT, true);
        float ly = y + 20f * d;
        text(c, "Base      PV " + (int) (20f * hm) + "  Danno 10", m, ly, 11.5f * d,
                0xFFFFFFFF, Paint.Align.LEFT, false);
        ly += 17f * d;
        if (time > 18f) {
            text(c, "Veloce    PV " + (int) (11f * hm) + "  Danno 8", m, ly, 11.5f * d,
                    0xFFFFFFFF, Paint.Align.LEFT, false);
            ly += 17f * d;
        }
        if (time > 45f) {
            text(c, "Corazzato PV " + (int) (90f * hm) + "  Danno 16", m, ly, 11.5f * d,
                    0xFFFFFFFF, Paint.Align.LEFT, false);
            ly += 17f * d;
        }
        text(c, "Boss tra " + Math.max(0, (int) (nextBoss - time)) + "s  PV "
                        + (int) (700f * (1f + (enemyLevel() - 1) * 0.3f)),
                m, ly, 11.5f * d, GOLD, Paint.Align.LEFT, false);

        if (saveMsgT > 0) {
            text(c, "Partita salvata!", W / 2f, btn[0].top - 12f * d, 15f * d,
                    0xFF3DFFB5, Paint.Align.CENTER, true);
        }
        button(c, btn[0], "RIPRENDI", CYAN, true);
        button(c, btn[1], "SALVA PARTITA", 0xFF3DFFB5, true);
        button(c, btn[2], "ESCI AL MENU", PINK, true);
    }

    private void drawGameOver(Canvas c) {
        dim(c, 0xCC12030C);
        float cy = H * 0.24f;
        text(c, "GAME OVER", W / 2f, cy, 40f * d, PINK, Paint.Align.CENTER, true);
        float y = cy + 50f * d;
        text(c, "Sopravvissuto " + clock(time), W / 2f, y, 16f * d, 0xFFFFFFFF, Paint.Align.CENTER, false);
        text(c, "Nemici sconfitti: " + kills, W / 2f, y + 28f * d, 16f * d,
                0xFFFFFFFF, Paint.Align.CENTER, false);
        text(c, "Livello " + level + "  -  Nemici Lv " + enemyLevel(), W / 2f, y + 56f * d, 16f * d,
                0xFFFFFFFF, Paint.Align.CENTER, false);
        text(c, score + " punti", W / 2f, y + 106f * d, 30f * d, CYAN, Paint.Align.CENTER, true);
        if (newBest) {
            text(c, "NUOVO RECORD!", W / 2f, y + 138f * d, 17f * d,
                    alpha(GOLD, (int) (170 + 85 * sin(uiT * 6f))), Paint.Align.CENTER, true);
        } else {
            text(c, "Record: " + best, W / 2f, y + 138f * d, 15f * d, GOLD, Paint.Align.CENTER, true);
        }
        if (overT > 0.9f) {
            button(c, btn[0], "RIPROVA", CYAN, true);
            button(c, btn[1], "MENU", PINK, true);
        }
    }
}
