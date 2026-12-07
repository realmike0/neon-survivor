package com.neon.survivor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;

public class HubView extends BaseView {

    public interface Launcher {
        void launch(int id);
    }

    public static final String[] NAMES = {
            "NEON SURVIVOR", "STADIO 3D", "NEON CITY", "MERGE 2048",
            "SNAKE NEON", "ASTRO BLASTER", "NEON HOP"};
    private static final String[] DESC = {
            "Sopravvivi alle orde, sali di livello",
            "Tifa, scommetti e fai a botte in campo",
            "Storia e sandbox libero in città",
            "Unisci i blocchi fino a 2048",
            "Mangia, cresci, non toccarti",
            "Sparatutto spaziale a ondate",
            "Un tocco per saltare tra i tubi"};
    private static final int[] COL = {
            CYAN, GREEN, GOLD, 0xFFB05CFF, 0xFF80ED99, 0xFF4CC9F0, PINK};

    private final Launcher launcher;
    private final Paint bgP = new Paint();
    private final RectF r = new RectF();
    private final RectF shopBtn = new RectF();
    private final RectF closeBtn = new RectF();
    private float scroll = 0, startY = 0, lastY = 0, downX = 0, downY = 0;
    private boolean dragging = false, moved = false, shop = false;
    private float headerH, cardH, gap;
    private String msg = "";
    private float msgT = 0;

    public HubView(Context ctx, Launcher l) {
        super(ctx);
        launcher = l;
    }

    @Override
    protected void sized() {
        bgP.setShader(new LinearGradient(0, 0, 0, H, 0xFF090D1C, 0xFF1A1740, Shader.TileMode.CLAMP));
        headerH = safeTop + 118f * d;
        cardH = 86f * d;
        gap = 12f * d;
        shopBtn.set(W - 132f * d, safeTop + 14f * d, W - 14f * d, safeTop + 50f * d);
        closeBtn.set(W / 2f - 100f * d, H - 70f * d, W / 2f + 100f * d, H - 22f * d);
    }

    @Override
    protected void update(float dt) {
        if (msgT > 0) msgT -= dt;
    }

    private float maxScroll() {
        float content = NAMES.length * (cardH + gap);
        return Math.max(0f, content - (H - headerH) + 24f * d);
    }

    private int bestOf(int i) {
        if (i == 0) return getContext().getSharedPreferences("neon_survivor", Context.MODE_PRIVATE).getInt("best", 0);
        return Store.best("g" + i);
    }

    @Override
    protected void render(Canvas c) {
        Canvas wc = pixBegin();
        wc.drawRect(0, 0, W, H, bgP);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(S);
        p.setColor(0x246B7CFF);
        float g = 64f * d;
        float off = (uiT * 14f * d) % g;
        for (float x = -off; x < W + g; x += g) wc.drawLine(x, 0, x, H, p);
        for (float y = -off; y < H + g; y += g) wc.drawLine(0, y, W, y, p);
        p.setStyle(Paint.Style.FILL);
        pixEnd(c);

        // carte
        c.save();
        c.clipRect(0, headerH - 6f * d, W, H);
        for (int i = 0; i < NAMES.length; i++) {
            float top = headerH + i * (cardH + gap) - scroll;
            if (top > H || top + cardH < headerH - 10f * d) continue;
            r.set(18f * d, top, W - 18f * d, top + cardH);
            panel(c, r, COL[i]);
            box(c, r.left + 8f * d, r.top + 10f * d, r.left + 14f * d, r.bottom - 10f * d, COL[i]);
            text(c, NAMES[i], r.left + 28f * d, r.top + 32f * d, 17f * d, 0xFFFFFFFF, Paint.Align.LEFT, true);
            text(c, DESC[i], r.left + 28f * d, r.top + 54f * d, 10.5f * d, SOFT, Paint.Align.LEFT, false);
            int b = bestOf(i);
            text(c, b > 0 ? "Record " + b : "Nuovo!", r.left + 28f * d, r.top + 73f * d, 10.5f * d,
                    b > 0 ? GOLD : GREEN, Paint.Align.LEFT, true);
            text(c, ">", r.right - 20f * d, r.centerY() + 9f * d, 28f * d, COL[i], Paint.Align.CENTER, true);
        }
        c.restore();

        // intestazione
        box(c, 0, 0, W, headerH - 8f * d, 0xE6090D1C);
        t.setLetterSpacing(0.08f);
        text(c, "ARCADE", 18f * d, safeTop + 48f * d, 30f * d, CYAN, Paint.Align.LEFT, true);
        text(c, "NEON", 18f * d, safeTop + 84f * d, 30f * d, PINK, Paint.Align.LEFT, true);
        t.setLetterSpacing(0f);
        button(c, shopBtn, "NEGOZIO", GOLD, true);
        coinChip(c, W - 14f * d, safeTop + 62f * d);
        text(c, "7 giochi - monete condivise", 18f * d, safeTop + 104f * d, 10.5f * d, SOFT, Paint.Align.LEFT, false);

        if (shop) drawShop(c);
        if (msgT > 0) {
            text(c, msg, W / 2f, H - 90f * d, 14f * d, alpha(GREEN, (int) Math.min(255f, msgT * 400f)),
                    Paint.Align.CENTER, true);
        }
    }

    private float shopTop() {
        return safeTop + 70f * d;
    }

    private void drawShop(Canvas c) {
        dim(c, 0xEE070A18);
        text(c, "NEGOZIO", W / 2f, safeTop + 40f * d, 26f * d, GOLD, Paint.Align.CENTER, true);
        coinChip(c, W - 14f * d, safeTop + 52f * d);
        float rowH = Math.min(64f * d, (H - shopTop() - 90f * d) / Store.ITEM_NAME.length);
        for (int i = 0; i < Store.ITEM_NAME.length; i++) {
            float top = shopTop() + 14f * d + i * rowH;
            r.set(16f * d, top, W - 16f * d, top + rowH - 6f * d);
            boolean own = Store.has(i);
            panel(c, r, own ? GREEN : (Store.coins() >= Store.ITEM_PRICE[i] ? GOLD : 0xFF555B78));
            text(c, Store.ITEM_NAME[i], r.left + 12f * d, r.top + rowH * 0.38f, 13f * d,
                    0xFFFFFFFF, Paint.Align.LEFT, true);
            text(c, Store.ITEM_DESC[i], r.left + 12f * d, r.top + rowH * 0.70f, 10f * d,
                    SOFT, Paint.Align.LEFT, false);
            text(c, own ? "POSSEDUTO" : Store.ITEM_PRICE[i] + " $", r.right - 12f * d, r.top + rowH * 0.5f,
                    12f * d, own ? GREEN : GOLD, Paint.Align.RIGHT, true);
        }
        button(c, closeBtn, "CHIUDI", CYAN, true);
    }

    @Override
    protected void touch(MotionEvent e) {
        int act = e.getActionMasked();
        float x = e.getX(), y = e.getY();
        if (shop) {
            if (act == MotionEvent.ACTION_UP) {
                if (hit(closeBtn, x, y)) {
                    shop = false;
                    return;
                }
                float rowH = Math.min(64f * d, (H - shopTop() - 90f * d) / Store.ITEM_NAME.length);
                for (int i = 0; i < Store.ITEM_NAME.length; i++) {
                    float top = shopTop() + 14f * d + i * rowH;
                    if (y >= top && y <= top + rowH - 6f * d) {
                        if (Store.has(i)) {
                            msg = "Già posseduto";
                        } else if (Store.buy(i)) {
                            msg = "Acquistato: " + Store.ITEM_NAME[i];
                        } else {
                            msg = "Monete insufficienti";
                        }
                        msgT = 1.8f;
                        break;
                    }
                }
            }
            return;
        }
        switch (act) {
            case MotionEvent.ACTION_DOWN:
                downX = x;
                downY = y;
                lastY = y;
                dragging = true;
                moved = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    float dy = y - lastY;
                    lastY = y;
                    if (Math.abs(y - downY) > 10f * d) moved = true;
                    if (moved) scroll = clamp(scroll - dy, 0f, maxScroll());
                }
                break;
            case MotionEvent.ACTION_UP:
                dragging = false;
                if (!moved) {
                    if (hit(shopBtn, x, y)) {
                        shop = true;
                    } else if (y > headerH) {
                        int i = (int) ((y + scroll - headerH) / (cardH + gap));
                        float within = (y + scroll - headerH) - i * (cardH + gap);
                        if (i >= 0 && i < NAMES.length && within <= cardH) launcher.launch(i);
                    }
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                break;
            default:
                break;
        }
    }

    @Override
    protected boolean back() {
        if (shop) {
            shop = false;
            return true;
        }
        return false;
    }
}
