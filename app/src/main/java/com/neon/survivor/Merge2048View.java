package com.neon.survivor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;

public class Merge2048View extends BaseView {
    private static final int[] TILE_COL = {
            0xFF1E2548, 0xFF3A86FF, 0xFF22D3EE, 0xFF3DFFB5, 0xFF80ED99, 0xFFFFD60A,
            0xFFF8961E, 0xFFFF6B6B, 0xFFFF4D9D, 0xFFB05CFF, 0xFF7B2FF7, 0xFFFFFFFF};

    private final int[][] g = new int[4][4];
    private final float[][] pop = new float[4][4];
    private final Paint bgP = new Paint();
    private final RectF r = new RectF();
    private final RectF newBtn = new RectF();
    private int score, best;
    private boolean over, rewarded;
    private float sx, sy;
    private boolean tracking;
    private float bx, by, bs;

    public Merge2048View(Context ctx) {
        super(ctx);
        best = Store.best("g3");
        newGame();
    }

    private void newGame() {
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++) {
                g[i][j] = 0;
                pop[i][j] = 0;
            }
        score = 0;
        over = false;
        rewarded = false;
        spawn();
        spawn();
    }

    private void spawn() {
        int n = 0;
        for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) if (g[i][j] == 0) n++;
        if (n == 0) return;
        int k = rnd.nextInt(n);
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++) {
                if (g[i][j] != 0) continue;
                if (k-- == 0) {
                    g[i][j] = rnd.nextFloat() < 0.9f ? 2 : 4;
                    pop[i][j] = 1f;
                }
            }
    }

    private int get(int dir, int i, int k) {
        switch (dir) {
            case 0:
                return g[i][k];
            case 1:
                return g[i][3 - k];
            case 2:
                return g[k][i];
            default:
                return g[3 - k][i];
        }
    }

    private void set(int dir, int i, int k, int v) {
        switch (dir) {
            case 0:
                g[i][k] = v;
                break;
            case 1:
                g[i][3 - k] = v;
                break;
            case 2:
                g[k][i] = v;
                break;
            default:
                g[3 - k][i] = v;
                break;
        }
    }

    private boolean move(int dir) {
        boolean moved = false;
        for (int i = 0; i < 4; i++) {
            int[] line = new int[4];
            int[] out = new int[4];
            for (int k = 0; k < 4; k++) line[k] = get(dir, i, k);
            int n = 0, prev = 0;
            for (int k = 0; k < 4; k++) {
                int v = line[k];
                if (v == 0) continue;
                if (prev == v) {
                    out[n - 1] = v * 2;
                    score += v * 2;
                    prev = 0;
                } else {
                    out[n++] = v;
                    prev = v;
                }
            }
            for (int k = 0; k < 4; k++) {
                if (out[k] != line[k]) moved = true;
                set(dir, i, k, out[k]);
            }
        }
        return moved;
    }

    private boolean canMove() {
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++) {
                if (g[i][j] == 0) return true;
                if (i < 3 && g[i][j] == g[i + 1][j]) return true;
                if (j < 3 && g[i][j] == g[i][j + 1]) return true;
            }
        return false;
    }

    private void swipe(int dir) {
        if (over) return;
        if (move(dir)) {
            spawn();
            haptic();
            if (score > best) {
                best = score;
                Store.setBest("g3", best);
            }
            if (!canMove()) {
                over = true;
                if (!rewarded) {
                    rewarded = true;
                    Store.addCoins(score / 40);
                }
            }
        }
    }

    @Override
    protected void sized() {
        bgP.setShader(new LinearGradient(0, 0, 0, H, 0xFF090D1C, 0xFF1A1740, Shader.TileMode.CLAMP));
        bs = Math.min(W - 36f * d, H * 0.55f);
        bx = (W - bs) / 2f;
        by = safeTop + 150f * d;
        newBtn.set(W - 128f * d, safeTop + 22f * d, W - 16f * d, safeTop + 58f * d);
    }

    @Override
    protected void update(float dt) {
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++) if (pop[i][j] > 0) pop[i][j] = Math.max(0f, pop[i][j] - dt * 5f);
    }

    @Override
    protected void render(Canvas c) {
        Canvas wc = pixBegin();
        wc.drawRect(0, 0, W, H, bgP);
        float cell = bs / 4f;
        float pad = 6f * d;
        box(wc, bx - 8f * d, by - 8f * d, bx + bs + 8f * d, by + bs + 8f * d, OUTLINE);
        box(wc, bx - 4f * d, by - 4f * d, bx + bs + 4f * d, by + bs + 4f * d, 0xFF10163A);
        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++) {
                float x = bx + j * cell, y = by + i * cell;
                int v = g[i][j];
                int idx = 0;
                for (int q = v; q > 1; q >>= 1) idx++;
                int col = v == 0 ? 0xFF161C42 : TILE_COL[Math.min(idx, TILE_COL.length - 1)];
                float grow = pop[i][j] * 5f * d;
                box(wc, x + pad - grow + 2f * d, y + pad - grow + 2f * d, x + cell - pad + grow + 2f * d,
                        y + cell - pad + grow + 2f * d, v == 0 ? 0x00000000 : OUTLINE);
                box(wc, x + pad - grow, y + pad - grow, x + cell - pad + grow, y + cell - pad + grow, col);
                if (v != 0) {
                    box(wc, x + pad - grow, y + pad - grow, x + cell - pad + grow,
                            y + pad - grow + 5f * d, alpha(0xFFFFFFFF, 70));
                }
            }
        pixEnd(c);

        for (int i = 0; i < 4; i++)
            for (int j = 0; j < 4; j++) {
                int v = g[i][j];
                if (v == 0) continue;
                float x = bx + j * cell + cell / 2f, y = by + i * cell + cell / 2f;
                float sz = v < 100 ? 30f * d : (v < 1000 ? 24f * d : 19f * d);
                int idx = 0;
                for (int q = v; q > 1; q >>= 1) idx++;
                text(c, "" + v, x, y + sz * 0.35f, sz, idx >= 11 || idx == 5 ? 0xFF1A1A2E : 0xFFFFFFFF,
                        Paint.Align.CENTER, true);
            }

        text(c, "2048", 18f * d, safeTop + 50f * d, 36f * d, 0xFFB05CFF, Paint.Align.LEFT, true);
        button(c, newBtn, "NUOVA", CYAN, true);
        text(c, "Punti " + score, 18f * d, safeTop + 82f * d, 15f * d, 0xFFFFFFFF, Paint.Align.LEFT, true);
        text(c, "Record " + best, 18f * d, safeTop + 104f * d, 13f * d, GOLD, Paint.Align.LEFT, true);
        coinChip(c, W - 16f * d, safeTop + 72f * d);
        text(c, "Scorri per muovere i blocchi", W / 2f, by + bs + 44f * d, 12f * d, SOFT, Paint.Align.CENTER, false);

        if (over) {
            dim(c, 0xB0070A18);
            text(c, "NESSUNA MOSSA", W / 2f, H * 0.42f, 26f * d, PINK, Paint.Align.CENTER, true);
            text(c, score + " punti  (+" + (score / 40) + " $)", W / 2f, H * 0.42f + 34f * d, 15f * d,
                    0xFFFFFFFF, Paint.Align.CENTER, true);
            text(c, "Tocca NUOVA per ricominciare", W / 2f, H * 0.42f + 62f * d, 12f * d, SOFT,
                    Paint.Align.CENTER, false);
        }
    }

    @Override
    protected void touch(MotionEvent e) {
        int act = e.getActionMasked();
        float x = e.getX(), y = e.getY();
        if (act == MotionEvent.ACTION_DOWN) {
            sx = x;
            sy = y;
            tracking = true;
        } else if (act == MotionEvent.ACTION_UP && tracking) {
            tracking = false;
            float dx = x - sx, dy = y - sy;
            if (Math.abs(dx) < 14f * d && Math.abs(dy) < 14f * d) {
                if (hit(newBtn, x, y)) newGame();
                return;
            }
            if (Math.abs(dx) > Math.abs(dy)) swipe(dx < 0 ? 0 : 1);
            else swipe(dy < 0 ? 2 : 3);
        } else if (act == MotionEvent.ACTION_CANCEL) {
            tracking = false;
        }
    }
}
