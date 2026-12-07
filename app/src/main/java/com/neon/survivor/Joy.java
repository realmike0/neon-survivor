package com.neon.survivor;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;

public final class Joy {
    public boolean active;
    public int id = -1;
    public float bx, by, x, y, jx, jy;
    private final float R;

    public Joy(float radius) {
        R = radius;
    }

    public void down(int pid, float px, float py) {
        active = true;
        id = pid;
        bx = px;
        by = py;
        x = px;
        y = py;
        jx = 0;
        jy = 0;
    }

    public void onEvent(MotionEvent e) {
        int act = e.getActionMasked();
        int idx = e.getActionIndex();
        if (act == MotionEvent.ACTION_MOVE) {
            move(e);
        } else if (act == MotionEvent.ACTION_POINTER_UP) {
            if (e.getPointerId(idx) == id) up();
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            up();
        }
    }

    private void move(MotionEvent e) {
        if (!active) return;
        int i = e.findPointerIndex(id);
        if (i < 0) return;
        x = e.getX(i);
        y = e.getY(i);
        float dx = x - bx, dy = y - by;
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len > R) {
            bx = x - dx / len * R;
            by = y - dy / len * R;
            dx = x - bx;
            dy = y - by;
            len = R;
        }
        if (len < R * 0.12f) {
            jx = 0;
            jy = 0;
        } else {
            jx = dx / R;
            jy = dy / R;
        }
    }

    public void up() {
        active = false;
        id = -1;
        jx = 0;
        jy = 0;
    }

    public void draw(Canvas c, Paint p) {
        if (!active) return;
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x18FFFFFF);
        c.drawCircle(bx, by, R, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3f);
        p.setColor(0x66FFFFFF);
        c.drawCircle(bx, by, R, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(0x66FFFFFF);
        c.drawCircle(bx + jx * R, by + jy * R, R * 0.42f, p);
        p.setColor(0x99FFFFFF);
        c.drawCircle(bx + jx * R, by + jy * R, R * 0.2f, p);
    }
}
