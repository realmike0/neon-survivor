package com.neon.survivor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.view.MotionEvent;

import java.util.ArrayList;

public class HopView extends BaseView {
    private static class Pipe {
        float x, gapY;
        boolean passed;
    }

    private final Paint bgP = new Paint();
    private final ArrayList<Pipe> pipes = new ArrayList<>();
    private float by, vy, spawnT, dist, deadT;
    private int score, best, state; // 0 pronto, 1 gioco, 2 fine
    private float gap, bx, bird, ground;

    public HopView(Context ctx) {
        super(ctx);
        best = Store.best("g6");
    }

    @Override
    protected void sized() {
        bgP.setShader(new LinearGradient(0, 0, 0, H, 0xFF1B1040, 0xFFFF7BAC, Shader.TileMode.CLAMP));
        gap = 170f * d;
        bx = W * 0.28f;
        bird = 13f * d;
        ground = H - 70f * d;
        reset();
    }

    private void reset() {
        pipes.clear();
        by = H * 0.45f;
        vy = 0;
        spawnT = 0.5f;
        dist = 0;
        score = 0;
        state = 0;
    }

    private void flap() {
        if (state == 0) state = 1;
        if (state == 1) {
            vy = -400f * d;
            haptic();
        }
    }

    @Override
    protected void update(float dt) {
        dist += 150f * d * dt;
        if (state == 0) {
            by = H * 0.45f + sin(uiT * 4f) * 10f * d;
            return;
        }
        if (state == 2) {
            deadT += dt;
            if (by < ground - bird) {
                vy += 1400f * d * dt;
                by += vy * dt;
            }
            return;
        }
        vy += 1150f * d * dt;
        by += vy * dt;
        spawnT -= dt;
        if (spawnT <= 0) {
            spawnT = 1.55f;
            Pipe pp = new Pipe();
            pp.x = W + 40f * d;
            pp.gapY = 120f * d + safeTop + rnd.nextFloat() * (ground - gap - 200f * d - safeTop);
            pipes.add(pp);
        }
        float pw = 54f * d;
        for (int i = pipes.size() - 1; i >= 0; i--) {
            Pipe pp = pipes.get(i);
            pp.x -= 150f * d * dt;
            if (pp.x < -pw - 20f * d) {
                pipes.remove(i);
                continue;
            }
            if (!pp.passed && pp.x + pw < bx) {
                pp.passed = true;
                score++;
            }
            if (bx + bird > pp.x && bx - bird < pp.x + pw
                    && (by - bird < pp.gapY || by + bird > pp.gapY + gap)) {
                die();
            }
        }
        if (by + bird > ground || by - bird < -40f * d) die();
    }

    private void die() {
        if (state == 2) return;
        state = 2;
        deadT = 0;
        vy = -150f * d;
        haptic();
        Store.addCoins(score * 2);
        if (score > best) {
            best = score;
            Store.setBest("g6", best);
        }
    }

    @Override
    protected void render(Canvas c) {
        Canvas wc = pixBegin();
        wc.drawRect(0, 0, W, H, bgP);
        // skyline
        for (int i = 0; i < 9; i++) {
            float bw = 46f * d;
            float x = i * bw - (dist * 0.2f) % bw;
            float h = (60f + ((i * 37) % 90)) * d;
            box(wc, x, ground - h, x + bw - 4f * d, ground, 0xFF2A1458);
            for (int k = 0; k < 4; k++)
                box(wc, x + 6f * d, ground - h + 10f * d + k * 18f * d, x + 14f * d,
                        ground - h + 16f * d + k * 18f * d, k % 2 == 0 ? 0xFFFFD60A : 0xFF4CC9F0);
        }
        float pw = 54f * d;
        for (int i = 0; i < pipes.size(); i++) {
            Pipe pp = pipes.get(i);
            box(wc, pp.x - 2f * d, -10f, pp.x + pw + 2f * d, pp.gapY + 2f * d, OUTLINE);
            box(wc, pp.x, -10f, pp.x + pw, pp.gapY, GREEN);
            box(wc, pp.x, -10f, pp.x + 10f * d, pp.gapY, shade(GREEN, 1.25f));
            box(wc, pp.x - 5f * d, pp.gapY - 22f * d, pp.x + pw + 5f * d, pp.gapY, shade(GREEN, 0.8f));
            float by2 = pp.gapY + gap;
            box(wc, pp.x - 2f * d, by2 - 2f * d, pp.x + pw + 2f * d, ground, OUTLINE);
            box(wc, pp.x, by2, pp.x + pw, ground, GREEN);
            box(wc, pp.x, by2, pp.x + 10f * d, ground, shade(GREEN, 1.25f));
            box(wc, pp.x - 5f * d, by2, pp.x + pw + 5f * d, by2 + 22f * d, shade(GREEN, 0.8f));
        }
        box(wc, 0, ground, W, H, 0xFF1A0D3A);
        box(wc, 0, ground, W, ground + 6f * d, PINK);
        for (float x = -(dist % (24f * d)); x < W; x += 24f * d)
            box(wc, x, ground + 14f * d, x + 12f * d, ground + 20f * d, 0xFF2E1A66);
        float tilt = clamp(vy / (500f * d), -0.8f, 1f);
        fillC(wc, bx, by, bird + 2.5f * d, OUTLINE);
        fillC(wc, bx, by, bird, GOLD);
        fillC(wc, bx - 3f * d, by + 3f * d + tilt * 3f * d, bird * 0.55f, 0xFFF8961E);
        fillC(wc, bx + 5f * d, by - 4f * d, 4.5f * d, 0xFFFFFFFF);
        fillC(wc, bx + 6.5f * d, by - 4f * d, 2f * d, OUTLINE);
        box(wc, bx + 9f * d, by - 1f * d, bx + 19f * d, by + 4f * d, PINK);
        pixEnd(c);

        text(c, "" + score, W / 2f, safeTop + 90f * d, 52f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);
        coinChip(c, W - 14f * d, safeTop + 14f * d);
        text(c, "Record " + best, 16f * d, safeTop + 32f * d, 13f * d, GOLD, Paint.Align.LEFT, true);
        if (state == 0) {
            text(c, "NEON HOP", W / 2f, H * 0.28f, 34f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);
            text(c, "Tocca per saltare", W / 2f, H * 0.28f + 34f * d, 15f * d,
                    alpha(0xFFFFFFFF, 170 + (int) (80 * sin(uiT * 4f))), Paint.Align.CENTER, true);
        } else if (state == 2 && deadT > 0.5f) {
            dim(c, 0x90070A18);
            text(c, "GAME OVER", W / 2f, H * 0.38f, 32f * d, PINK, Paint.Align.CENTER, true);
            text(c, score + " tubi  (+" + (score * 2) + " $)", W / 2f, H * 0.38f + 34f * d, 15f * d,
                    0xFFFFFFFF, Paint.Align.CENTER, true);
            text(c, "Tocca per riprovare", W / 2f, H * 0.38f + 64f * d, 13f * d, SOFT, Paint.Align.CENTER, false);
        }
    }

    @Override
    protected void touch(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            if (state == 2) {
                if (deadT > 0.6f) reset();
            } else {
                flap();
            }
        }
    }
}
