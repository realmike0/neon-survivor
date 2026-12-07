package com.neon.survivor;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;

import java.util.Locale;
import java.util.Random;

public abstract class BaseView extends View implements Choreographer.FrameCallback, GameScreen {

    protected static final float TAU = 6.2831853f;
    protected static final int CYAN = 0xFF22D3EE;
    protected static final int PINK = 0xFFFF4D6D;
    protected static final int GOLD = 0xFFFFD60A;
    protected static final int GREEN = 0xFF3DFFB5;
    protected static final int OUTLINE = 0xFF05070F;
    protected static final int PANEL = 0xFF161D3F;
    protected static final int SOFT = 0xFFB8C0E0;

    protected final float d;
    protected int W, H;
    protected float uiT, safeTop;
    protected final Paint p = new Paint();
    protected final Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
    protected final Random rnd = new Random();
    protected final Path path = new Path();
    protected final Typeface tfB = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD);
    protected final Typeface tfN = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL);

    private boolean running = false;
    private long last = 0;

    // livello pixel-art
    protected Bitmap lowBmp;
    protected Canvas lowC;
    protected int S = 3, lw, lh;
    private final Paint bmpP = new Paint();
    private final Rect dst = new Rect();

    protected BaseView(Context ctx) {
        super(ctx);
        d = ctx.getResources().getDisplayMetrics().density;
        bmpP.setFilterBitmap(false);
    }

    // ---- da implementare ----
    protected abstract void update(float dt);

    protected abstract void render(Canvas c);

    protected abstract void touch(MotionEvent e);

    protected boolean back() {
        return false;
    }

    protected void sized() {
    }

    // ---- ciclo ----
    @Override
    public void onResumeGame() {
        running = true;
        last = 0;
        Choreographer.getInstance().removeFrameCallback(this);
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    public void onPauseGame() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
        paused();
    }

    protected void paused() {
    }

    @Override
    public boolean handleBack() {
        return back();
    }

    @Override
    public void doFrame(long nanos) {
        if (!running) return;
        float dt = last == 0 ? 0.016f : (nanos - last) / 1.0e9f;
        last = nanos;
        if (dt > 0.05f) dt = 0.05f;
        if (dt < 0f) dt = 0f;
        uiT += dt;
        if (W > 0 && H > 0) update(dt);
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
        readInsets();
        sized();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        readInsets();
        if (W > 0) sized();
    }

    private void readInsets() {
        safeTop = 0;
        if (Build.VERSION.SDK_INT >= 28) {
            WindowInsets wi = getRootWindowInsets();
            if (wi != null && wi.getDisplayCutout() != null) {
                safeTop = wi.getDisplayCutout().getSafeInsetTop();
            }
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        if (W == 0 || H == 0 || lowC == null) return;
        render(c);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (W > 0) touch(e);
        return true;
    }

    // ---- livello pixel ----
    protected Canvas pixBegin() {
        lowC.save();
        lowC.scale(1f / S, 1f / S);
        return lowC;
    }

    protected void pixEnd(Canvas c) {
        lowC.restore();
        dst.set(0, 0, lw * S, lh * S);
        c.drawBitmap(lowBmp, null, dst, bmpP);
    }

    // ---- utilità ----
    protected void haptic() {
        performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
    }

    protected static int alpha(int color, int a) {
        if (a < 0) a = 0;
        if (a > 255) a = 255;
        return (a << 24) | (color & 0x00FFFFFF);
    }

    protected static int shade(int color, float f) {
        int r = Math.min(255, (int) (((color >> 16) & 0xFF) * f));
        int g = Math.min(255, (int) (((color >> 8) & 0xFF) * f));
        int b = Math.min(255, (int) ((color & 0xFF) * f));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    protected static float clamp(float v, float a, float b) {
        return v < a ? a : (v > b ? b : v);
    }

    protected static float cos(float a) {
        return (float) Math.cos(a);
    }

    protected static float sin(float a) {
        return (float) Math.sin(a);
    }

    protected static float sqrt(float a) {
        return (float) Math.sqrt(a);
    }

    protected static String fmt(float v, int dec) {
        return String.format(Locale.US, "%." + dec + "f", v);
    }

    protected static String clock(float tm) {
        int s = (int) tm;
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    protected void fillC(Canvas c, float x, float y, float r, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawCircle(x, y, r, p);
    }

    protected void box(Canvas c, float l, float tp, float r, float b, int col) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawRect(l, tp, r, b, p);
    }

    protected void dim(Canvas c, int col) {
        box(c, 0, 0, W, H, col);
    }

    protected void text(Canvas c, String s, float x, float y, float size, int col,
                        Paint.Align al, boolean bold) {
        t.setStyle(Paint.Style.FILL);
        t.setTextSize(size);
        t.setColor(col);
        t.setTextAlign(al);
        t.setTypeface(bold ? tfB : tfN);
        c.drawText(s, x, y, t);
    }

    protected void bar(Canvas c, float l, float tp, float r, float b, float frac, int col) {
        box(c, l - 2f * d, tp - 2f * d, r + 2f * d, b + 2f * d, OUTLINE);
        box(c, l, tp, r, b, 0xFF1A2040);
        if (frac > 0f) {
            float fr = Math.min(1f, frac);
            box(c, l, tp, l + (r - l) * fr, b, col);
            box(c, l, tp, l + (r - l) * fr, tp + (b - tp) * 0.35f, alpha(0xFFFFFFFF, 80));
        }
    }

    protected void panel(Canvas c, RectF r, int border) {
        box(c, r.left + 4f * d, r.top + 4f * d, r.right + 4f * d, r.bottom + 4f * d, OUTLINE);
        box(c, r.left, r.top, r.right, r.bottom, PANEL);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2.5f * d);
        p.setColor(border);
        c.drawRect(r.left + 1.25f * d, r.top + 1.25f * d, r.right - 1.25f * d, r.bottom - 1.25f * d, p);
        p.setStyle(Paint.Style.FILL);
    }

    protected void button(Canvas c, RectF r, String label, int col, boolean on) {
        int fg = on ? col : 0xFF555B78;
        panel(c, r, fg);
        text(c, label, r.centerX(), r.centerY() + 5.5f * d, 15f * d,
                on ? 0xFFFFFFFF : fg, Paint.Align.CENTER, true);
    }

    protected void coinChip(Canvas c, float right, float y) {
        String s = Store.coins() + " $";
        float w = (s.length() * 9.5f + 22f) * d;
        box(c, right - w + 3f * d, y + 3f * d, right + 3f * d, y + 27f * d, OUTLINE);
        box(c, right - w, y, right, y + 24f * d, 0xFF2A2410);
        box(c, right - w, y, right - w + 4f * d, y + 24f * d, GOLD);
        text(c, s, right - 8f * d, y + 17f * d, 14f * d, GOLD, Paint.Align.RIGHT, true);
    }

    protected static boolean hit(RectF r, float x, float y) {
        return r.contains(x, y);
    }
}
