package com.neon.survivor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.MotionEvent;

public class SnakeView extends BaseView {
    private static final int COLS = 16;
    private final Paint bgP = new Paint();
    private int rows, len, dx, dy, ndx, ndy, ax, ay, score, best, state; // 0 pronto, 1 gioco, 2 fine
    private int[] sx = new int[1], sy = new int[1];
    private float cell, ox, oy, timer, deathT;
    private float downX, downY;
    private boolean tracking;

    public SnakeView(Context ctx) {
        super(ctx);
        best = Store.best("g4");
    }

    @Override
    protected void sized() {
        bgP.setShader(new LinearGradient(0, 0, 0, H, 0xFF08130F, 0xFF0F1F2C, Shader.TileMode.CLAMP));
        cell = (W - 24f * d) / COLS;
        float top = safeTop + 90f * d;
        rows = Math.max(8, (int) ((H - top - 24f * d) / cell));
        ox = (W - cell * COLS) / 2f;
        oy = top;
        sx = new int[COLS * rows + 2];
        sy = new int[COLS * rows + 2];
        reset();
    }

    private void reset() {
        len = 3;
        for (int i = 0; i < len; i++) {
            sx[i] = COLS / 2 - i;
            sy[i] = rows / 2;
        }
        dx = 1;
        dy = 0;
        ndx = 1;
        ndy = 0;
        score = 0;
        timer = 0;
        state = 0;
        placeApple();
    }

    private void placeApple() {
        for (int tries = 0; tries < 200; tries++) {
            int x = rnd.nextInt(COLS), y = rnd.nextInt(rows);
            boolean free = true;
            for (int i = 0; i < len; i++) if (sx[i] == x && sy[i] == y) free = false;
            if (free) {
                ax = x;
                ay = y;
                return;
            }
        }
        ax = 0;
        ay = 0;
    }

    private void turn(int x, int y) {
        if (x == -dx && y == -dy) return;
        ndx = x;
        ndy = y;
    }

    @Override
    protected void update(float dt) {
        if (state == 2) {
            deathT += dt;
            return;
        }
        if (state != 1) return;
        timer += dt;
        float step = Math.max(0.065f, 0.15f - score * 0.0025f);
        while (timer >= step) {
            timer -= step;
            dx = ndx;
            dy = ndy;
            int nx = sx[0] + dx, ny = sy[0] + dy;
            boolean dead = nx < 0 || ny < 0 || nx >= COLS || ny >= rows;
            for (int i = 0; i < len - 1 && !dead; i++) if (sx[i] == nx && sy[i] == ny) dead = true;
            if (dead) {
                state = 2;
                deathT = 0;
                haptic();
                Store.addCoins(score * 3);
                if (score > best) {
                    best = score;
                    Store.setBest("g4", best);
                }
                return;
            }
            boolean eat = nx == ax && ny == ay;
            int end = eat ? len : len - 1;
            for (int i = end; i > 0; i--) {
                sx[i] = sx[i - 1];
                sy[i] = sy[i - 1];
            }
            sx[0] = nx;
            sy[0] = ny;
            if (eat) {
                len++;
                score++;
                haptic();
                placeApple();
            }
        }
    }

    @Override
    protected void render(Canvas c) {
        Canvas wc = pixBegin();
        wc.drawRect(0, 0, W, H, bgP);
        box(wc, ox - 4f * d, oy - 4f * d, ox + cell * COLS + 4f * d, oy + cell * rows + 4f * d, OUTLINE);
        for (int y = 0; y < rows; y++)
            for (int x = 0; x < COLS; x++) {
                box(wc, ox + x * cell, oy + y * cell, ox + (x + 1) * cell, oy + (y + 1) * cell,
                        ((x + y) & 1) == 0 ? 0xFF0E1A22 : 0xFF111F29);
            }
        float pulse = 0.8f + 0.2f * sin(uiT * 8f);
        float ac = cell * 0.5f * pulse;
        fillC(wc, ox + (ax + 0.5f) * cell, oy + (ay + 0.5f) * cell, cell * 0.7f, alpha(PINK, 50));
        box(wc, ox + (ax + 0.5f) * cell - ac, oy + (ay + 0.5f) * cell - ac,
                ox + (ax + 0.5f) * cell + ac, oy + (ay + 0.5f) * cell + ac, PINK);
        for (int i = len - 1; i >= 0; i--) {
            float f = 1f - 0.5f * i / Math.max(1, len);
            int col = i == 0 ? 0xFFFFFFFF : (state == 2 && ((int) (deathT * 8f) & 1) == 0 ? PINK : shade(GREEN, f));
            float m = i == 0 ? 0.5f : 1.5f;
            box(wc, ox + sx[i] * cell + m * d, oy + sy[i] * cell + m * d,
                    ox + (sx[i] + 1) * cell - m * d, oy + (sy[i] + 1) * cell - m * d, col);
        }
        pixEnd(c);

        text(c, "SNAKE", 18f * d, safeTop + 44f * d, 28f * d, GREEN, Paint.Align.LEFT, true);
        text(c, "Mele " + score + "   Record " + best, 18f * d, safeTop + 72f * d, 13f * d,
                0xFFFFFFFF, Paint.Align.LEFT, true);
        coinChip(c, W - 16f * d, safeTop + 28f * d);
        if (state == 0) {
            text(c, "Scorri per partire", W / 2f, H * 0.5f, 18f * d, alpha(0xFFFFFFFF, 170 + (int) (80 * sin(uiT * 4f))),
                    Paint.Align.CENTER, true);
        } else if (state == 2 && deathT > 0.4f) {
            dim(c, 0xA0070A18);
            text(c, "GAME OVER", W / 2f, H * 0.42f, 30f * d, PINK, Paint.Align.CENTER, true);
            text(c, score + " mele  (+" + (score * 3) + " $)", W / 2f, H * 0.42f + 34f * d, 15f * d,
                    0xFFFFFFFF, Paint.Align.CENTER, true);
            text(c, "Tocca per riprovare", W / 2f, H * 0.42f + 64f * d, 13f * d, SOFT, Paint.Align.CENTER, false);
        }
    }

    @Override
    protected void touch(MotionEvent e) {
        int act = e.getActionMasked();
        float x = e.getX(), y = e.getY();
        if (act == MotionEvent.ACTION_DOWN) {
            downX = x;
            downY = y;
            tracking = true;
        } else if (act == MotionEvent.ACTION_MOVE && tracking) {
            float ddx = x - downX, ddy = y - downY;
            if (Math.abs(ddx) > 22f * d || Math.abs(ddy) > 22f * d) {
                if (Math.abs(ddx) > Math.abs(ddy)) turn(ddx < 0 ? -1 : 1, 0);
                else turn(0, ddy < 0 ? -1 : 1);
                downX = x;
                downY = y;
                if (state == 0) state = 1;
            }
        } else if (act == MotionEvent.ACTION_UP) {
            tracking = false;
            if (state == 2 && deathT > 0.6f) reset();
        }
    }
}
