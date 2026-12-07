package com.neon.survivor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.MotionEvent;

import java.util.ArrayList;

public class SpaceView extends BaseView {
    private static class B {
        float x, y, vx, vy;
    }

    private static class E {
        float x, y, hp, shootT, phase, flash, r;
        int type;
    }

    private static class Pu {
        float x, y;
        int kind;
    }

    private static class Pt {
        float x, y, vx, vy, life;
        int col;
    }

    private final Paint bgP = new Paint();
    private final ArrayList<B> pb = new ArrayList<>();
    private final ArrayList<B> eb = new ArrayList<>();
    private final ArrayList<E> en = new ArrayList<>();
    private final ArrayList<Pu> pu = new ArrayList<>();
    private final ArrayList<Pt> pt = new ArrayList<>();
    private final float[] stX = new float[48], stY = new float[48], stS = new float[48];
    private float shipX, shipY, tx, ty, fireT, spawnT, time, inv, nextBoss, overT, bossBanner;
    private int hp, score, best, weapon, state;
    private boolean touching;

    public SpaceView(Context ctx) {
        super(ctx);
        best = Store.best("g5");
    }

    @Override
    protected void sized() {
        bgP.setShader(new LinearGradient(0, 0, 0, H, 0xFF050818, 0xFF1A0E3A, Shader.TileMode.CLAMP));
        for (int i = 0; i < stX.length; i++) {
            stX[i] = rnd.nextFloat() * W;
            stY[i] = rnd.nextFloat() * H;
            stS[i] = 20f + rnd.nextFloat() * 90f;
        }
        reset();
    }

    private void reset() {
        pb.clear();
        eb.clear();
        en.clear();
        pu.clear();
        pt.clear();
        shipX = W / 2f;
        shipY = H * 0.8f;
        tx = shipX;
        ty = shipY;
        hp = 3;
        score = 0;
        weapon = 1;
        time = 0;
        spawnT = 0.8f;
        inv = 0;
        nextBoss = 60f;
        fireT = 0;
        bossBanner = 0;
        state = 0;
    }

    private void burst(float x, float y, int col, int n) {
        for (int i = 0; i < n && pt.size() < 300; i++) {
            Pt q = new Pt();
            float a = rnd.nextFloat() * TAU, s = (40f + rnd.nextFloat() * 160f) * d;
            q.x = x;
            q.y = y;
            q.vx = cos(a) * s;
            q.vy = sin(a) * s;
            q.life = 0.3f + rnd.nextFloat() * 0.4f;
            q.col = col;
            pt.add(q);
        }
    }

    private void shootB(float x, float y, float vx, float vy, boolean player) {
        B b = new B();
        b.x = x;
        b.y = y;
        b.vx = vx;
        b.vy = vy;
        (player ? pb : eb).add(b);
    }

    @Override
    protected void update(float dt) {
        for (int i = 0; i < stX.length; i++) {
            stY[i] += stS[i] * d * dt * (state == 1 ? 1.5f : 1f);
            if (stY[i] > H) {
                stY[i] = 0;
                stX[i] = rnd.nextFloat() * W;
            }
        }
        for (int i = pt.size() - 1; i >= 0; i--) {
            Pt q = pt.get(i);
            q.life -= dt;
            q.x += q.vx * dt;
            q.y += q.vy * dt;
            if (q.life <= 0) pt.remove(i);
        }
        if (state == 0) {
            shipX += (tx - shipX) * Math.min(1f, 10f * dt);
            return;
        }
        if (state == 2) {
            overT += dt;
            return;
        }
        time += dt;
        inv = Math.max(0f, inv - dt);
        bossBanner -= dt;
        float k = Math.min(1f, 12f * dt);
        shipX += (tx - shipX) * k;
        shipY += (ty - shipY) * k;
        shipX = clamp(shipX, 20f * d, W - 20f * d);
        shipY = clamp(shipY, H * 0.35f, H - 50f * d);

        fireT -= dt;
        if (fireT <= 0) {
            fireT = 0.17f;
            float sp = -620f * d;
            if (weapon == 1) {
                shootB(shipX, shipY - 18f * d, 0, sp, true);
            } else if (weapon == 2) {
                shootB(shipX - 8f * d, shipY - 14f * d, 0, sp, true);
                shootB(shipX + 8f * d, shipY - 14f * d, 0, sp, true);
            } else {
                shootB(shipX, shipY - 18f * d, 0, sp, true);
                shootB(shipX - 9f * d, shipY - 12f * d, -120f * d, sp, true);
                shootB(shipX + 9f * d, shipY - 12f * d, 120f * d, sp, true);
            }
        }

        spawnT -= dt;
        if (spawnT <= 0) {
            spawnT = Math.max(0.32f, 1.05f - time * 0.011f);
            E e = new E();
            e.x = 30f * d + rnd.nextFloat() * (W - 60f * d);
            e.y = -30f * d;
            float roll = rnd.nextFloat();
            if (time > 35f && roll < 0.25f) {
                e.type = 2;
                e.hp = 4;
                e.r = 17f * d;
            } else if (time > 12f && roll < 0.55f) {
                e.type = 1;
                e.hp = 2;
                e.r = 14f * d;
            } else {
                e.type = 0;
                e.hp = 1;
                e.r = 12f * d;
            }
            e.shootT = 1f;
            e.phase = rnd.nextFloat() * TAU;
            en.add(e);
        }
        if (time >= nextBoss) {
            nextBoss += 60f;
            E e = new E();
            e.type = 3;
            e.x = W / 2f;
            e.y = -60f * d;
            e.hp = 50 + (int) (time / 60f) * 25;
            e.r = 38f * d;
            e.shootT = 1.2f;
            en.add(e);
            bossBanner = 2.5f;
        }

        for (int i = en.size() - 1; i >= 0; i--) {
            E e = en.get(i);
            e.flash -= dt;
            e.phase += dt * 3f;
            if (e.type == 0) {
                e.y += (95f + time * 0.6f) * d * dt;
            } else if (e.type == 1) {
                e.y += 80f * d * dt;
                e.x += cos(e.phase) * 130f * d * dt;
            } else if (e.type == 2) {
                if (e.y < H * 0.22f) e.y += 70f * d * dt;
                e.x += cos(e.phase * 0.5f) * 40f * d * dt;
                e.shootT -= dt;
                if (e.shootT <= 0) {
                    e.shootT = 1.4f;
                    float ang = (float) Math.atan2(shipY - e.y, shipX - e.x);
                    shootB(e.x, e.y, cos(ang) * 230f * d, sin(ang) * 230f * d, false);
                }
            } else {
                if (e.y < H * 0.15f) e.y += 60f * d * dt;
                e.x = W / 2f + cos(e.phase * 0.4f) * (W * 0.32f);
                e.shootT -= dt;
                if (e.shootT <= 0) {
                    e.shootT = 0.9f;
                    for (int a = -2; a <= 2; a++) {
                        float ang = 1.5708f + a * 0.28f;
                        shootB(e.x, e.y + 20f * d, cos(ang) * 220f * d, sin(ang) * 220f * d, false);
                    }
                }
            }
            if (e.y > H + 40f * d) {
                en.remove(i);
                continue;
            }
            // proiettili del giocatore
            for (int j = pb.size() - 1; j >= 0; j--) {
                B b = pb.get(j);
                float dx = b.x - e.x, dy = b.y - e.y;
                if (dx * dx + dy * dy < (e.r + 4f * d) * (e.r + 4f * d)) {
                    pb.remove(j);
                    e.hp -= 1;
                    e.flash = 0.06f;
                    burst(b.x, b.y, 0xFFFFE066, 2);
                    if (e.hp <= 0) break;
                }
            }
            if (e.hp <= 0) {
                burst(e.x, e.y, e.type == 3 ? GOLD : PINK, e.type == 3 ? 50 : 12);
                score += e.type == 0 ? 10 : (e.type == 1 ? 20 : (e.type == 2 ? 40 : 500));
                if (e.type == 3 || rnd.nextFloat() < 0.1f) {
                    Pu q = new Pu();
                    q.x = e.x;
                    q.y = e.y;
                    q.kind = rnd.nextFloat() < 0.5f ? 0 : 1;
                    pu.add(q);
                }
                en.remove(i);
                continue;
            }
            float dx = shipX - e.x, dy = shipY - e.y;
            float rr = e.r + 12f * d;
            if (dx * dx + dy * dy < rr * rr) {
                hurt();
                if (e.type != 3) {
                    burst(e.x, e.y, PINK, 10);
                    en.remove(i);
                }
            }
        }
        for (int i = pb.size() - 1; i >= 0; i--) {
            B b = pb.get(i);
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            if (b.y < -20f * d || b.x < -20f * d || b.x > W + 20f * d) pb.remove(i);
        }
        for (int i = eb.size() - 1; i >= 0; i--) {
            B b = eb.get(i);
            b.x += b.vx * dt;
            b.y += b.vy * dt;
            float dx = shipX - b.x, dy = shipY - b.y;
            if (dx * dx + dy * dy < (14f * d) * (14f * d)) {
                eb.remove(i);
                hurt();
                continue;
            }
            if (b.y > H + 20f * d || b.y < -40f * d || b.x < -20f * d || b.x > W + 20f * d) eb.remove(i);
        }
        for (int i = pu.size() - 1; i >= 0; i--) {
            Pu q = pu.get(i);
            q.y += 90f * d * dt;
            float dx = shipX - q.x, dy = shipY - q.y;
            if (dx * dx + dy * dy < (24f * d) * (24f * d)) {
                if (q.kind == 0) weapon = Math.min(3, weapon + 1);
                else hp = Math.min(5, hp + 1);
                score += 25;
                pu.remove(i);
            } else if (q.y > H + 20f * d) {
                pu.remove(i);
            }
        }
    }

    private void hurt() {
        if (inv > 0 || state != 1) return;
        hp--;
        inv = 1.3f;
        weapon = Math.max(1, weapon - 1);
        burst(shipX, shipY, CYAN, 14);
        haptic();
        if (hp <= 0) {
            state = 2;
            overT = 0;
            burst(shipX, shipY, GOLD, 40);
            Store.addCoins(score / 25);
            if (score > best) {
                best = score;
                Store.setBest("g5", best);
            }
        }
    }

    @Override
    protected void render(Canvas c) {
        Canvas wc = pixBegin();
        wc.drawRect(0, 0, W, H, bgP);
        for (int i = 0; i < stX.length; i++) {
            float s = stS[i] > 70f ? 3f * d : 1.8f * d;
            box(wc, stX[i], stY[i], stX[i] + s, stY[i] + s, alpha(0xFFFFFFFF, stS[i] > 70f ? 230 : 120));
        }
        for (int i = 0; i < pu.size(); i++) {
            Pu q = pu.get(i);
            int col = q.kind == 0 ? GOLD : GREEN;
            fillC(wc, q.x, q.y, 14f * d, alpha(col, 50));
            box(wc, q.x - 9f * d, q.y - 9f * d, q.x + 9f * d, q.y + 9f * d, OUTLINE);
            box(wc, q.x - 7f * d, q.y - 7f * d, q.x + 7f * d, q.y + 7f * d, col);
            if (q.kind == 0) {
                box(wc, q.x - 1.5f * d, q.y - 5f * d, q.x + 1.5f * d, q.y + 5f * d, OUTLINE);
                box(wc, q.x - 5f * d, q.y - 1.5f * d, q.x + 5f * d, q.y + 1.5f * d, OUTLINE);
            } else {
                box(wc, q.x - 5f * d, q.y - 1.5f * d, q.x + 5f * d, q.y + 1.5f * d, OUTLINE);
            }
        }
        for (int i = 0; i < en.size(); i++) {
            E e = en.get(i);
            int col = e.flash > 0 ? 0xFFFFFFFF : (e.type == 0 ? PINK : (e.type == 1 ? 0xFFFFA62B : (e.type == 2 ? 0xFFB05CFF : GOLD)));
            fillC(wc, e.x, e.y, e.r * 1.8f, alpha(col, 34));
            p.setStyle(Paint.Style.FILL);
            p.setColor(OUTLINE);
            drawShip(wc, e.x, e.y, e.r + 2.5f * d, false);
            p.setColor(col);
            drawShip(wc, e.x, e.y, e.r, false);
            fillC(wc, e.x, e.y + e.r * 0.1f, e.r * 0.3f, 0xFF200820);
            if (e.type == 3) {
                float bw = 90f * d;
                bar(wc, e.x - bw / 2, e.y - e.r - 14f * d, e.x + bw / 2, e.y - e.r - 8f * d,
                        e.hp / (float) (50 + (int) (time / 60f) * 25), GOLD);
            }
        }
        for (int i = 0; i < pb.size(); i++) {
            B b = pb.get(i);
            box(wc, b.x - 5f * d, b.y - 4f * d, b.x + 5f * d, b.y + 12f * d, OUTLINE);
            box(wc, b.x - 3f * d, b.y - 2f * d, b.x + 3f * d, b.y + 10f * d, 0xFFFFE066);
        }
        for (int i = 0; i < eb.size(); i++) {
            B b = eb.get(i);
            fillC(wc, b.x, b.y, 8f * d, OUTLINE);
            fillC(wc, b.x, b.y, 5.5f * d, PINK);
            fillC(wc, b.x, b.y, 2.5f * d, 0xFFFFFFFF);
        }
        if (state != 2) {
            boolean blink = inv > 0 && ((int) (inv * 16f) & 1) == 0;
            if (!blink) {
                float fl = 10f * d + 6f * d * sin(uiT * 40f);
                box(wc, shipX - 4f * d, shipY + 12f * d, shipX + 4f * d, shipY + 12f * d + fl, 0xFFFFA62B);
                p.setStyle(Paint.Style.FILL);
                p.setColor(OUTLINE);
                drawShip(wc, shipX, shipY, 18f * d, true);
                p.setColor(CYAN);
                drawShip(wc, shipX, shipY, 15f * d, true);
                fillC(wc, shipX, shipY - 2f * d, 4f * d, 0xFFFFFFFF);
            }
        }
        for (int i = 0; i < pt.size(); i++) {
            Pt q = pt.get(i);
            float s = 3.2f * d;
            box(wc, q.x - s, q.y - s, q.x + s, q.y + s, alpha(q.col, (int) (q.life * 500f)));
        }
        pixEnd(c);

        text(c, "" + score, 16f * d, safeTop + 36f * d, 24f * d, 0xFFFFFFFF, Paint.Align.LEFT, true);
        text(c, "Record " + best, 16f * d, safeTop + 56f * d, 11f * d, GOLD, Paint.Align.LEFT, true);
        for (int i = 0; i < hp; i++) box(c, W - 24f * d - i * 22f * d, safeTop + 20f * d,
                W - 10f * d - i * 22f * d, safeTop + 34f * d, PINK);
        text(c, "ARMA " + weapon, W - 14f * d, safeTop + 58f * d, 11f * d, CYAN, Paint.Align.RIGHT, true);
        if (bossBanner > 0) {
            text(c, "ATTENTO: BOSS!", W / 2f, H * 0.3f, 22f * d,
                    alpha(GOLD, 150 + (int) (100 * sin(uiT * 10f))), Paint.Align.CENTER, true);
        }
        if (state == 0) {
            text(c, "ASTRO BLASTER", W / 2f, H * 0.3f, 30f * d, CYAN, Paint.Align.CENTER, true);
            text(c, "Trascina il dito per muovere la nave", W / 2f, H * 0.3f + 30f * d, 12f * d, SOFT,
                    Paint.Align.CENTER, false);
            text(c, "Tocca per iniziare", W / 2f, H * 0.3f + 58f * d, 15f * d,
                    alpha(0xFFFFFFFF, 170 + (int) (80 * sin(uiT * 4f))), Paint.Align.CENTER, true);
        } else if (state == 2 && overT > 0.6f) {
            dim(c, 0xA0070A18);
            text(c, "GAME OVER", W / 2f, H * 0.4f, 32f * d, PINK, Paint.Align.CENTER, true);
            text(c, score + " punti  (+" + (score / 25) + " $)", W / 2f, H * 0.4f + 34f * d, 15f * d,
                    0xFFFFFFFF, Paint.Align.CENTER, true);
            text(c, "Tocca per riprovare", W / 2f, H * 0.4f + 64f * d, 13f * d, SOFT, Paint.Align.CENTER, false);
        }
    }

    private void drawShip(Canvas c, float x, float y, float r, boolean up) {
        float s = up ? -1f : 1f;
        path.reset();
        path.moveTo(x, y + s * r * 1.1f);
        path.lineTo(x + r, y - s * r * 0.8f);
        path.lineTo(x + r * 0.35f, y - s * r * 0.45f);
        path.lineTo(x - r * 0.35f, y - s * r * 0.45f);
        path.lineTo(x - r, y - s * r * 0.8f);
        path.close();
        c.drawPath(path, p);
    }

    @Override
    protected void touch(MotionEvent e) {
        int act = e.getActionMasked();
        float x = e.getX(), y = e.getY();
        if (act == MotionEvent.ACTION_DOWN) {
            touching = true;
            if (state == 0) {
                state = 1;
            } else if (state == 2 && overT > 0.7f) {
                reset();
                return;
            }
            tx = x;
            ty = y - 90f * d;
        } else if (act == MotionEvent.ACTION_MOVE && touching) {
            tx = x;
            ty = y - 90f * d;
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            touching = false;
        }
    }
}
