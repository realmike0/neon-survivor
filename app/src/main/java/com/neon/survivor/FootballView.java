package com.neon.survivor;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;

public class FootballView extends BaseView {

    // ---------- costanti ----------
    private static final float HW = 20f, HL = 30f, GW = 3.6f, GH = 2.4f, NEAR = 0.6f;
    private static final int PRE = 0, PLAY = 1, PAUSED = 2, END = 3;
    private static final String[] TN = {"Leoni Rossi", "Aquile Blu", "Api Gialle", "Corvi Viola", "Tigri Arancio", "Lupi Bianchi"};
    private static final String[] TS = {"ROS", "BLU", "GIA", "VIO", "ARA", "BIA"};
    private static final int[] TC = {0xFFE63946, 0xFF3A86FF, 0xFFFFD60A, 0xFFB05CFF, 0xFFF8961E, 0xFFF1F1F1};
    private static final int[] TR = {7, 6, 5, 4, 5, 6};
    private static final int[] CHIPS = {0, 50, 100, 250, 500};
    private static final int[] SKIN = {0xFFE0AC69, 0xFFC68642, 0xFFF1C27D, 0xFF8D5524};

    // ---------- entità ----------
    private static class Pl {
        float x, z, face, stun, hostile, atkCd, kickCd, hx, hz;
        int team, role, hp;
    }

    private static class Steward {
        float x, z, stun, atkCd;
        boolean on;
        int hp;
    }

    private static class Crate {
        float x, z;
        boolean on;
    }

    private static class Fx {
        float x, y, z, vx, vy, vz, life, max;
        int color;
    }

    private static class FT {
        String s;
        float x, y, life;
        int col;
    }

    private static class Obj {
        int kind, i;
        float key;
    }

    private static final Comparator<Obj> CMP = new Comparator<Obj>() {
        @Override
        public int compare(Obj a, Obj b) {
            return Float.compare(b.key, a.key);
        }
    };

    // ---------- stato ----------
    private final Paint skyP = new Paint();
    private final Joy joy;
    private final Pl[] pl = new Pl[10];
    private final Steward[] st = new Steward[4];
    private final Crate[] cr = new Crate[3];
    private final ArrayList<Fx> fx = new ArrayList<>();
    private final ArrayList<FT> fts = new ArrayList<>();
    private final Obj[] objs = new Obj[260];
    private int nObj;
    private final int[] chaser = new int[2];
    private final float[] chaseD = new float[2];

    // pubblico
    private final int CROWD = 84;
    private final float[] crX = new float[CROWD], crY = new float[CROWD], crZ = new float[CROWD], crPh = new float[CROWD];
    private final int[] crCol = new int[CROWD];

    private int state = PRE;
    private int ta, tb, support, betOutcome = 0, betAmount = 100, paidBet;
    private final float[] odds = new float[3];
    private boolean sandbox;
    private int scoreA, scoreB, kos, outcome, payout, itemWon = -1;
    private float minute, cheer, celeb, crateT, shake, bannerT;
    private String bannerTxt = "";

    // palla
    private float bx, by, bz, bvx, bvy, bvz;

    // tifoso
    private boolean fanOn;
    private float fanX, fanZ, fanFace, fanHp, fanMaxHp, fanPunchCd, fanKickCd, heat;

    // camera
    private float camX = -36f, camY = 12f, camZ = 0f, camYaw = 1.5708f, camPitch = 0.52f;
    private float cY, sY, cP, sP, F, hy;
    private final float[] vv = new float[3];
    private final float[] t3 = new float[3];
    private final float[] qa = new float[3], qb = new float[3];
    private final float[] px8 = new float[8], py8 = new float[8];
    private final boolean[] ok8 = new boolean[8];

    // layout
    private final RectF oddsR[] = new RectF[3], supR[] = new RectF[2], chipR[] = new RectF[5];
    private final RectF bStart = new RectF(), bSand = new RectF(), bSwap = new RectF(), matchR = new RectF();
    private final RectF bTifa = new RectF(), bDown = new RectF(), bPunch = new RectF(), bKick = new RectF(), bUp = new RectF();
    private final RectF pauseR = new RectF();
    private final RectF[] pauseBtn = new RectF[2];
    private final RectF endBtn = new RectF();
    private float hudTop;

    public FootballView(Context ctx) {
        super(ctx);
        joy = new Joy(52f * d);
        for (int i = 0; i < 10; i++) pl[i] = new Pl();
        for (int i = 0; i < 4; i++) st[i] = new Steward();
        for (int i = 0; i < 3; i++) cr[i] = new Crate();
        for (int i = 0; i < objs.length; i++) objs[i] = new Obj();
        for (int i = 0; i < 3; i++) oddsR[i] = new RectF();
        for (int i = 0; i < 2; i++) {
            supR[i] = new RectF();
            pauseBtn[i] = new RectF();
        }
        for (int i = 0; i < 5; i++) chipR[i] = new RectF();
        buildCrowd();
        setupMatch();
    }

    private void buildCrowd() {
        int n = 0;
        int[] cols = {0xFFFF6B6B, 0xFF4CC9F0, 0xFFFFD60A, 0xFF80ED99, 0xFFFF9EC7, 0xFFFFFFFF, 0xFFF8961E};
        for (int i = 0; i < CROWD; i++) {
            int side = i % 3;
            int j = rnd.nextInt(3);
            float top = 1.2f * (j + 1);
            if (side == 0) {
                crX[n] = HW + 4f + j * 2.6f;
                crZ[n] = -29f + rnd.nextFloat() * 58f;
            } else if (side == 1) {
                crX[n] = -21f + rnd.nextFloat() * 42f;
                crZ[n] = HL + 4f + j * 2.6f;
            } else {
                crX[n] = -21f + rnd.nextFloat() * 42f;
                crZ[n] = -(HL + 4f + j * 2.6f);
            }
            crY[n] = top;
            crPh[n] = rnd.nextFloat() * TAU;
            crCol[n] = cols[rnd.nextInt(cols.length)];
            n++;
        }
    }

    // ---------- partita ----------
    private int tid(int team) {
        return team == 0 ? ta : tb;
    }

    private void setupMatch() {
        ta = rnd.nextInt(TN.length);
        do {
            tb = rnd.nextInt(TN.length);
        } while (tb == ta);
        float diff = TR[ta] - TR[tb];
        float pA = clamp(0.36f + diff * 0.07f, 0.12f, 0.7f);
        float pB = clamp(0.36f - diff * 0.07f, 0.12f, 0.7f);
        float pX = Math.max(0.18f, 1f - pA - pB);
        float sum = pA + pB + pX;
        odds[0] = Math.round(0.92f / (pA / sum) * 20f) / 20f;
        odds[1] = Math.round(0.92f / (pX / sum) * 20f) / 20f;
        odds[2] = Math.round(0.92f / (pB / sum) * 20f) / 20f;
        support = 0;
        betOutcome = 0;
        if (betAmount > Store.coins()) {
            betAmount = 0;
            for (int i = CHIPS.length - 1; i >= 0; i--) {
                if (CHIPS[i] <= Store.coins()) {
                    betAmount = CHIPS[i];
                    break;
                }
            }
        }
        scoreA = 0;
        scoreB = 0;
        fanOn = false;
        resetPositions();
        for (int i = 0; i < 10; i++) {
            pl[i].hp = 3;
            pl[i].stun = 0;
            pl[i].hostile = 0;
        }
        fx.clear();
        fts.clear();
        camX = -36f;
        camY = 12f;
        camZ = 0f;
        camYaw = 1.5708f;
        camPitch = 0.52f;
    }

    private void resetPositions() {
        for (int i = 0; i < 10; i++) {
            Pl q = pl[i];
            q.team = i < 5 ? 0 : 1;
            q.role = i % 5;
            float own = q.team == 0 ? 1f : -1f;
            switch (q.role) {
                case 0:
                    q.hx = 0;
                    q.hz = own * (HL - 1.5f);
                    break;
                case 1:
                    q.hx = -10f;
                    q.hz = own * 14f;
                    break;
                case 2:
                    q.hx = 10f;
                    q.hz = own * 14f;
                    break;
                case 3:
                    q.hx = -5f;
                    q.hz = own * 5f;
                    break;
                default:
                    q.hx = 5f;
                    q.hz = own * 5f;
                    break;
            }
            q.x = q.hx;
            q.z = q.hz;
            q.face = q.team == 0 ? 3.1416f : 0f;
            q.kickCd = 0.5f;
        }
        bx = 0;
        bz = 0;
        by = 0.3f;
        bvx = 0;
        bvy = 0;
        bvz = 0;
    }

    private void startMatch(boolean sb) {
        if (!sb && betAmount > Store.coins()) return;
        sandbox = sb;
        paidBet = 0;
        if (!sb && betAmount > 0) {
            Store.addCoins(-betAmount);
            paidBet = betAmount;
        }
        scoreA = 0;
        scoreB = 0;
        minute = 0;
        cheer = 0;
        celeb = 0;
        kos = 0;
        heat = 0;
        crateT = 6f;
        fanOn = false;
        itemWon = -1;
        payout = 0;
        for (int i = 0; i < 4; i++) st[i].on = false;
        for (int i = 0; i < 3; i++) cr[i].on = false;
        resetPositions();
        for (int i = 0; i < 10; i++) {
            pl[i].hp = 3;
            pl[i].stun = 0;
            pl[i].hostile = 0;
        }
        fanMaxHp = 100f + (Store.has(3) ? 30f : 0f);
        fanHp = fanMaxHp;
        fx.clear();
        fts.clear();
        bannerT = 2f;
        bannerTxt = sb ? "SANDBOX LIBERO" : "FISCHIO D'INIZIO!";
        state = PLAY;
    }

    private void endMatch() {
        state = END;
        fanOn = false;
        joy.up();
        outcome = scoreA > scoreB ? 0 : (scoreA == scoreB ? 1 : 2);
        payout = 0;
        itemWon = -1;
        if (paidBet > 0 && betOutcome == outcome) {
            payout = (int) (paidBet * odds[outcome] * (Store.has(0) ? 1.1f : 1f));
            Store.addCoins(payout);
            if (rnd.nextFloat() < 0.35f) itemWon = Store.randomUnownedItem(rnd);
        }
    }

    private void ft(String s, int col) {
        FT f = new FT();
        f.s = s;
        f.x = W / 2f + (rnd.nextFloat() - 0.5f) * 80f * d;
        f.y = H * 0.38f + (rnd.nextFloat() - 0.5f) * 30f * d;
        f.life = 1.6f;
        f.col = col;
        fts.add(f);
    }

    private void burst3(float x, float y, float z, int col, int n, float spd) {
        for (int i = 0; i < n && fx.size() < 200; i++) {
            Fx q = new Fx();
            float a = rnd.nextFloat() * TAU;
            float s = spd * (0.3f + rnd.nextFloat() * 0.7f);
            q.x = x;
            q.y = y;
            q.z = z;
            q.vx = cos(a) * s;
            q.vz = sin(a) * s;
            q.vy = 2f + rnd.nextFloat() * spd * 0.8f;
            q.life = 0.6f + rnd.nextFloat() * 0.6f;
            q.max = q.life;
            q.color = col;
            fx.add(q);
        }
    }

    // ---------- aggiornamento ----------
    @Override
    protected void paused() {
        if (state == PLAY) state = PAUSED;
        joy.up();
    }

    @Override
    protected boolean back() {
        if (state == PLAY) {
            state = PAUSED;
            joy.up();
            return true;
        }
        if (state == PAUSED) {
            state = PLAY;
            return true;
        }
        if (state == END) {
            state = PRE;
            setupMatch();
            return true;
        }
        return false;
    }

    @Override
    protected void update(float dt) {
        // camera
        float tYaw, tX, tY, tZ, tP;
        if (fanOn) {
            tYaw = 0f;
            tX = fanX;
            tY = 8.6f;
            tZ = fanZ - 11.5f;
            tP = 0.60f;
        } else {
            tYaw = 1.5708f;
            tX = -36f;
            tY = 12f;
            tZ = clamp(bz * 0.55f, -12f, 12f);
            tP = 0.52f;
        }
        float k = 1f - (float) Math.exp(-4f * dt);
        camYaw += (tYaw - camYaw) * k;
        camX += (tX - camX) * k;
        camY += (tY - camY) * k;
        camZ += (tZ - camZ) * k;
        camPitch += (tP - camPitch) * k;
        shake = Math.max(0f, shake - dt * 2f);
        if (bannerT > 0) bannerT -= dt;

        for (int i = fx.size() - 1; i >= 0; i--) {
            Fx q = fx.get(i);
            q.life -= dt;
            if (q.life <= 0) {
                fx.remove(i);
                continue;
            }
            q.x += q.vx * dt;
            q.z += q.vz * dt;
            q.vy -= 14f * dt;
            q.y += q.vy * dt;
            if (q.y < 0.1f) {
                q.y = 0.1f;
                q.vy = 0;
            }
        }
        for (int i = fts.size() - 1; i >= 0; i--) {
            FT f = fts.get(i);
            f.life -= dt;
            f.y -= 34f * d * dt;
            if (f.life <= 0) fts.remove(i);
        }
        if (state != PLAY) return;
        stepMatch(dt);
    }

    private float teamMult(int team) {
        return 1f + 0.025f * (TR[tid(team)] - 5) + (team == support ? cheer * 0.0015f : 0f);
    }

    private void stepMatch(float dt) {
        if (!sandbox) {
            minute += dt * 0.9f;
            if (minute >= 90f) {
                endMatch();
                return;
            }
        }
        cheer = Math.max(0f, cheer - 7f * dt);
        stepFan(dt);

        if (celeb > 0) {
            celeb -= dt;
            if (celeb <= 0) {
                resetPositions();
                for (int i = 0; i < 10; i++) pl[i].stun = 0;
            }
            return;
        }

        chaser[0] = -1;
        chaser[1] = -1;
        chaseD[0] = 1e9f;
        chaseD[1] = 1e9f;
        for (int i = 0; i < 10; i++) {
            Pl q = pl[i];
            if (q.role == 0 || q.stun > 0) continue;
            float dx = bx - q.x, dz = bz - q.z;
            float dd = dx * dx + dz * dz;
            if (dd < chaseD[q.team]) {
                chaseD[q.team] = dd;
                chaser[q.team] = i;
            }
        }

        for (int i = 0; i < 10; i++) {
            Pl q = pl[i];
            q.atkCd -= dt;
            q.kickCd -= dt;
            if (q.stun > 0) {
                q.stun -= dt;
                continue;
            }
            if (q.hostile > 0) q.hostile -= dt;
            float spd = 6.0f * teamMult(q.team);
            if (q.hostile > 0 && fanOn) {
                moveToward(q, fanX, fanZ, spd * 0.95f, dt);
                float dx = fanX - q.x, dz = fanZ - q.z;
                if (dx * dx + dz * dz < 1.6f * 1.6f && q.atkCd <= 0) {
                    hurtFan(7f);
                    q.atkCd = 0.9f;
                }
                continue;
            }
            float goalZ = q.team == 0 ? -HL : HL;
            float own = q.team == 0 ? 1f : -1f;
            if (q.role == 0) {
                float dxb = bx - q.x, dzb = bz - q.z;
                float db = sqrt(dxb * dxb + dzb * dzb);
                if (db < 5.5f) {
                    moveToward(q, bx, bz, spd * 1.1f, dt);
                } else {
                    moveToward(q, clamp(bx * 0.6f, -GW + 0.5f, GW - 0.5f), own * (HL - 1.4f), spd, dt);
                }
                if (db < 1.6f && q.kickCd <= 0) {
                    kickBall(q.x, q.z, (rnd.nextFloat() - 0.5f) * 16f, 0f, 17f, 4f);
                    q.kickCd = 0.6f;
                }
            } else if (i == chaser[q.team]) {
                moveToward(q, bx + bvx * 0.15f, bz + bvz * 0.15f, spd, dt);
                float dx = bx - q.x, dz = bz - q.z;
                if (dx * dx + dz * dz < 1.2f * 1.2f && q.kickCd <= 0 && by < 1.5f) {
                    float dg = Math.abs(q.z - goalZ);
                    int r = TR[tid(q.team)];
                    if (dg < 22f && rnd.nextFloat() < 0.85f) {
                        float spread = 1.1f - 0.05f * (r - 5) - (q.team == support ? cheer * 0.0012f : 0f);
                        float aimX = (rnd.nextFloat() - 0.5f) * 2f * GW * spread * 1.3f;
                        kickBall(q.x, q.z, aimX, goalZ, 21f, 1.5f + rnd.nextFloat() * 3.5f);
                    } else if (rnd.nextFloat() < 0.35f) {
                        Pl mate = pl[q.team * 5 + 1 + rnd.nextInt(4)];
                        if (mate != q) kickBall(q.x, q.z, mate.x, mate.z, 13f, 1f);
                        else kickBall(q.x, q.z, q.x, goalZ, 9f, 0.5f);
                    } else {
                        kickBall(q.x, q.z, q.x + (rnd.nextFloat() - 0.5f) * 8f, goalZ, 9f, 0.5f);
                    }
                    q.kickCd = 0.5f;
                }
            } else {
                float tz = clamp(q.hz * 0.7f + bz * 0.4f, -(HL - 4f), HL - 4f);
                float dx = q.hx - q.x, dz = tz - q.z;
                if (dx * dx + dz * dz > 0.4f) moveToward(q, q.hx, tz, spd * 0.8f, dt);
            }
        }

        // palla
        bx += bvx * dt;
        by += bvy * dt;
        bz += bvz * dt;
        bvy -= 20f * dt;
        if (by < 0.3f) {
            by = 0.3f;
            if (bvy < -2f) bvy = -bvy * 0.45f;
            else bvy = 0;
        }
        if (by <= 0.31f) {
            float fr = Math.max(0f, 1f - 1.4f * dt);
            bvx *= fr;
            bvz *= fr;
        }
        if (bx > HW) {
            bx = HW;
            bvx = -bvx * 0.6f;
        }
        if (bx < -HW) {
            bx = -HW;
            bvx = -bvx * 0.6f;
        }
        if (Math.abs(bz) > HL) {
            if (Math.abs(bx) < GW && by < GH) {
                goal(bz < 0 ? 0 : 1);
            } else {
                bz = Math.signum(bz) * HL;
                bvz = -bvz * 0.6f;
            }
        }
    }

    private void moveToward(Pl q, float tx, float tz, float spd, float dt) {
        float dx = tx - q.x, dz = tz - q.z;
        float dist = sqrt(dx * dx + dz * dz);
        if (dist < 0.25f) return;
        q.x += dx / dist * spd * dt;
        q.z += dz / dist * spd * dt;
        q.face = (float) Math.atan2(dx, dz);
        q.x = clamp(q.x, -HW - 1f, HW + 1f);
        q.z = clamp(q.z, -HL - 1f, HL + 1f);
    }

    private void kickBall(float fx0, float fz0, float tx, float tz, float speed, float vy) {
        float dx = tx - fx0, dz = tz - fz0;
        float len = sqrt(dx * dx + dz * dz);
        if (len < 0.001f) {
            dx = 0;
            dz = 1;
            len = 1;
        }
        bvx = dx / len * speed;
        bvz = dz / len * speed;
        bvy = vy;
    }

    private void goal(int team) {
        if (team == 0) scoreA++;
        else scoreB++;
        celeb = 2.6f;
        bvx = 0;
        bvz = 0;
        bvy = 0;
        by = 0.3f;
        bannerT = 2.4f;
        bannerTxt = "GOOOL " + TS[tid(team)] + "!";
        shake = 0.5f;
        haptic();
        float gz = team == 0 ? -HL : HL;
        for (int i = 0; i < 40; i++) {
            int col = i % 2 == 0 ? TC[tid(team)] : 0xFFFFFFFF;
            burst3((rnd.nextFloat() - 0.5f) * 30f, 6f, gz * 0.7f, col, 1, 6f);
        }
        if (team == support) cheer = 100f;
    }

    // ---------- tifoso ----------
    private void stepFan(float dt) {
        if (!fanOn) return;
        fanPunchCd -= dt;
        fanKickCd -= dt;
        float jx = joy.jx, jy = joy.jy;
        float wx = jx * cos(camYaw) - jy * sin(camYaw);
        float wz = -jx * sin(camYaw) - jy * cos(camYaw);
        float mag = sqrt(wx * wx + wz * wz);
        float spd = 6.4f * (Store.has(2) ? 1.15f : 1f);
        fanX += wx * spd * dt;
        fanZ += wz * spd * dt;
        if (mag > 0.2f) fanFace = (float) Math.atan2(wx, wz);
        fanX = clamp(fanX, -HW - 4f, HW + 4f);
        fanZ = clamp(fanZ, -HL - 4f, HL + 4f);

        heat = Math.max(0f, heat - 3f * dt);
        heat = Math.min(100f, heat + 1.0f * dt);
        int want = heat > 25f ? Math.min(4, 1 + (int) ((heat - 25f) / 25f)) : 0;
        for (int i = 0; i < 4; i++) {
            Steward s = st[i];
            if (i < want && !s.on) {
                s.on = true;
                s.x = -HW - 8f;
                s.z = (rnd.nextFloat() - 0.5f) * 30f;
                s.hp = 2;
                s.stun = 0;
            }
            if (!s.on) continue;
            s.atkCd -= dt;
            if (s.stun > 0) {
                s.stun -= dt;
                continue;
            }
            float dx = fanX - s.x, dz = fanZ - s.z;
            float dist = sqrt(dx * dx + dz * dz);
            if (dist > 0.01f) {
                float sp = 4.6f + heat * 0.012f;
                s.x += dx / dist * sp * dt;
                s.z += dz / dist * sp * dt;
            }
            if (dist < 1.3f && s.stun <= 0) {
                expel("PRESO DAGLI STEWARD!", 60);
                return;
            }
        }

        for (int i = 0; i < 3; i++) {
            Crate c = cr[i];
            if (!c.on) continue;
            float dx = fanX - c.x, dz = fanZ - c.z;
            if (dx * dx + dz * dz < 1.8f * 1.8f) {
                c.on = false;
                int it = rnd.nextFloat() < 0.3f ? Store.randomUnownedItem(rnd) : -1;
                if (it >= 0) {
                    ft("OGGETTO: " + Store.ITEM_NAME[it], GOLD);
                } else {
                    int coins = 20 + rnd.nextInt(80);
                    Store.addCoins(coins);
                    ft("+" + coins + " $", GOLD);
                }
                haptic();
            }
        }
        crateT -= dt;
        if (crateT <= 0) {
            crateT = sandbox ? 6f : 14f;
            for (int i = 0; i < 3; i++) {
                if (!cr[i].on) {
                    cr[i].on = true;
                    cr[i].x = (rnd.nextFloat() - 0.5f) * 28f;
                    cr[i].z = (rnd.nextFloat() - 0.5f) * 44f;
                    break;
                }
            }
        }
    }

    private void goDown() {
        if (fanOn) return;
        fanOn = true;
        fanX = -HW - 2f;
        fanZ = clamp(bz, -15f, 15f);
        fanFace = 1.5708f;
        fanHp = fanMaxHp;
        heat = 0;
        joy.up();
        ft("SEI IN CAMPO!", CYAN);
    }

    private void leaveField() {
        fanOn = false;
        heat = 0;
        for (int i = 0; i < 4; i++) st[i].on = false;
        for (int i = 0; i < 10; i++) pl[i].hostile = 0;
        joy.up();
    }

    private void expel(String why, int fine) {
        Store.addCoins(-fine);
        ft(why + " -" + fine + " $", PINK);
        bannerT = 2.2f;
        bannerTxt = why;
        shake = 0.6f;
        haptic();
        leaveField();
    }

    private void hurtFan(float a) {
        fanHp -= a;
        shake = Math.max(shake, 0.35f);
        haptic();
        if (fanHp <= 0) expel("SEI K.O.! PORTATO FUORI", 30);
    }

    private void punch() {
        if (fanPunchCd > 0 || !fanOn) return;
        fanPunchCd = 0.45f;
        float fxv = sin(fanFace), fzv = cos(fanFace);
        int dmg = 1 + (Store.has(1) ? 1 : 0);
        boolean any = false;
        for (int i = 0; i < 10; i++) {
            Pl q = pl[i];
            if (q.stun > 1f) continue;
            float dx = q.x - fanX, dz = q.z - fanZ;
            float dist = sqrt(dx * dx + dz * dz);
            if (dist < 2.3f && dx * fxv + dz * fzv > 0.3f * dist) {
                any = true;
                q.hp -= dmg;
                q.stun = 2.2f;
                q.x += fxv * 1.3f;
                q.z += fzv * 1.3f;
                burst3(q.x, 1.4f, q.z, 0xFFFFE066, 8, 5f);
                heat = Math.min(100f, heat + 14f);
                for (int j = 0; j < 10; j++) {
                    if (pl[j].team == q.team && j != i) {
                        float ex = pl[j].x - q.x, ez = pl[j].z - q.z;
                        if (ex * ex + ez * ez < 81f) pl[j].hostile = 9f;
                    }
                }
                if (q.hp <= 0) {
                    q.hp = 3;
                    q.stun = 7f;
                    kos++;
                    Store.addCoins(40);
                    ft("K.O.! +40 $", GOLD);
                    shake = Math.max(shake, 0.4f);
                    if (rnd.nextFloat() < 0.12f) {
                        int it = Store.randomUnownedItem(rnd);
                        if (it >= 0) ft("OGGETTO: " + Store.ITEM_NAME[it], GOLD);
                    }
                } else {
                    ft("POW!", 0xFFFFFFFF);
                }
                haptic();
            }
        }
        for (int i = 0; i < 4; i++) {
            Steward s = st[i];
            if (!s.on || s.stun > 0.5f) continue;
            float dx = s.x - fanX, dz = s.z - fanZ;
            float dist = sqrt(dx * dx + dz * dz);
            if (dist < 2.3f && dx * fxv + dz * fzv > 0.3f * dist) {
                any = true;
                s.hp -= dmg;
                s.stun = 3f;
                s.x += fxv * 1.5f;
                s.z += fzv * 1.5f;
                heat = Math.min(100f, heat + 10f);
                burst3(s.x, 1.4f, s.z, 0xFFFFD60A, 8, 5f);
                if (s.hp <= 0) {
                    s.hp = 2;
                    s.stun = 6f;
                    ft("STEWARD KO!", CYAN);
                }
            }
        }
        if (!any) burst3(fanX + fxv, 1.2f, fanZ + fzv, 0x88FFFFFF, 3, 2f);
    }

    private void kickBtn() {
        if (!fanOn || fanKickCd > 0) return;
        float dx = bx - fanX, dz = bz - fanZ;
        if (dx * dx + dz * dz < 2.6f * 2.6f) {
            fanKickCd = 0.4f;
            kickBall(fanX, fanZ, fanX + sin(fanFace) * 10f, fanZ + cos(fanFace) * 10f, 22f, 3.5f);
            ft("TIRO!", CYAN);
        }
    }

    private void cheerTap() {
        cheer = Math.min(100f, cheer + (Store.has(7) ? 22f : 14f));
        ft("FORZA " + TS[tid(support)] + "!", TC[tid(support)]);
        haptic();
    }

    // ---------- proiezione 3D ----------
    private void toView(float x, float y, float z, float[] o) {
        float dx = x - camX, dy = y - camY, dz = z - camZ;
        float x1 = dx * cY - dz * sY;
        float z1 = dx * sY + dz * cY;
        o[0] = x1;
        o[1] = dy * cP + z1 * sP;
        o[2] = -dy * sP + z1 * cP;
    }

    private boolean scr(float x, float y, float z, float[] o) {
        toView(x, y, z, vv);
        if (vv[2] < NEAR) return false;
        o[0] = W / 2f + vv[0] / vv[2] * F;
        o[1] = hy - vv[1] / vv[2] * F;
        o[2] = vv[2];
        return true;
    }

    private void groundQuad(Canvas c, float x1, float z1, float x2, float z2, float y, int col) {
        float[] xs = new float[4], ys = new float[4];
        float[] cx = {x1, x2, x2, x1};
        float[] cz = {z1, z1, z2, z2};
        float minX = 1e9f, maxX = -1e9f, minY = 1e9f, maxY = -1e9f;
        for (int i = 0; i < 4; i++) {
            if (!scr(cx[i], y, cz[i], t3)) return;
            xs[i] = t3[0];
            ys[i] = t3[1];
            minX = Math.min(minX, xs[i]);
            maxX = Math.max(maxX, xs[i]);
            minY = Math.min(minY, ys[i]);
            maxY = Math.max(maxY, ys[i]);
        }
        if (maxX < 0 || minX > W || maxY < 0 || minY > H) return;
        path.reset();
        path.moveTo(xs[0], ys[0]);
        path.lineTo(xs[1], ys[1]);
        path.lineTo(xs[2], ys[2]);
        path.lineTo(xs[3], ys[3]);
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawPath(path, p);
    }

    private void quad3(Canvas c, float[] pts, int col) {
        path.reset();
        for (int i = 0; i < 4; i++) {
            if (!scr(pts[i * 3], pts[i * 3 + 1], pts[i * 3 + 2], t3)) return;
            if (i == 0) path.moveTo(t3[0], t3[1]);
            else path.lineTo(t3[0], t3[1]);
        }
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawPath(path, p);
    }

    private void line3(Canvas c, float x1, float z1, float x2, float z2) {
        toView(x1, 0.03f, z1, qa);
        toView(x2, 0.03f, z2, qb);
        if (qa[2] < NEAR && qb[2] < NEAR) return;
        if (qa[2] < NEAR) {
            float tt = (NEAR - qa[2]) / (qb[2] - qa[2]);
            qa[0] += (qb[0] - qa[0]) * tt;
            qa[1] += (qb[1] - qa[1]) * tt;
            qa[2] = NEAR;
        } else if (qb[2] < NEAR) {
            float tt = (NEAR - qb[2]) / (qa[2] - qb[2]);
            qb[0] += (qa[0] - qb[0]) * tt;
            qb[1] += (qa[1] - qb[1]) * tt;
            qb[2] = NEAR;
        }
        c.drawLine(W / 2f + qa[0] / qa[2] * F, hy - qa[1] / qa[2] * F,
                W / 2f + qb[0] / qb[2] * F, hy - qb[1] / qb[2] * F, p);
    }

    private void face(Canvas c, int a, int b, int e, int f, int col) {
        if (!(ok8[a] && ok8[b] && ok8[e] && ok8[f])) return;
        path.reset();
        path.moveTo(px8[a], py8[a]);
        path.lineTo(px8[b], py8[b]);
        path.lineTo(px8[e], py8[e]);
        path.lineTo(px8[f], py8[f]);
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawPath(path, p);
    }

    private void box3(Canvas c, float cx, float y0, float cz, float sx, float sy, float sz, int col) {
        float hx = sx / 2f, hz = sz / 2f, y1 = y0 + sy;
        for (int i = 0; i < 8; i++) {
            float x = cx + ((i & 1) != 0 ? hx : -hx);
            float y = (i & 2) != 0 ? y1 : y0;
            float z = cz + ((i & 4) != 0 ? hz : -hz);
            ok8[i] = scr(x, y, z, t3);
            px8[i] = t3[0];
            py8[i] = t3[1];
        }
        if (camY > y1) face(c, 2, 3, 7, 6, shade(col, 1.0f));
        if (camX > cx + hx) face(c, 1, 3, 7, 5, shade(col, 0.85f));
        if (camX < cx - hx) face(c, 0, 2, 6, 4, shade(col, 0.6f));
        if (camZ > cz + hz) face(c, 4, 5, 7, 6, shade(col, 0.78f));
        if (camZ < cz - hz) face(c, 0, 1, 3, 2, shade(col, 0.68f));
    }

    private void shadow(Canvas c, float x, float z, float r) {
        groundQuad(c, x - r, z - r, x + r, z + r, 0.02f, 0x66000000);
    }

    private void person(Canvas c, float x, float z, float faceA, int shirt, int shorts, int skin,
                        boolean lie, float bob, boolean armsUp) {
        shadow(c, x, z, lie ? 1.1f : 0.8f);
        if (lie) {
            box3(c, x, 0f, z, 1.7f, 0.45f, 0.8f, shirt);
            box3(c, x + 1.05f, 0f, z, 0.5f, 0.45f, 0.5f, skin);
            return;
        }
        float y = bob;
        box3(c, x, y, z, 0.7f, 0.8f, 0.45f, shorts);
        box3(c, x, y + 0.8f, z, 0.9f, 0.9f, 0.55f, shirt);
        box3(c, x, y + 1.72f, z, 0.5f, 0.5f, 0.5f, skin);
        box3(c, x + sin(faceA) * 0.27f, y + 1.88f, z + cos(faceA) * 0.27f, 0.3f, 0.12f, 0.3f, 0xFF222233);
        float ax = cos(faceA) * 0.58f, az = -sin(faceA) * 0.58f;
        float ay = armsUp ? y + 1.35f : y + 0.85f;
        float fo = armsUp ? 0.4f : 0f;
        box3(c, x + ax + sin(faceA) * fo, ay, z + az + cos(faceA) * fo, 0.22f, 0.75f, 0.25f, skin);
        box3(c, x - ax + sin(faceA) * fo, ay, z - az + cos(faceA) * fo, 0.22f, 0.75f, 0.25f, skin);
    }

    // ---------- disegno ----------
    @Override
    protected void sized() {
        skyP.setShader(new LinearGradient(0, 0, 0, H, 0xFF0A0F2C, 0xFF3A2160, Shader.TileMode.CLAMP));
        hudTop = safeTop + 12f * d;
        float m = 16f * d;
        float ytop = safeTop + 70f * d;
        matchR.set(m, ytop, W - m, ytop + 100f * d);
        float oy = ytop + 114f * d;
        float ow = (W - 2 * m - 16f * d) / 3f;
        for (int i = 0; i < 3; i++) oddsR[i].set(m + i * (ow + 8f * d), oy, m + i * (ow + 8f * d) + ow, oy + 54f * d);
        float sy2 = oy + 54f * d + 34f * d;
        supR[0].set(m, sy2, W / 2f - 4f * d, sy2 + 40f * d);
        supR[1].set(W / 2f + 4f * d, sy2, W - m, sy2 + 40f * d);
        float cy2 = sy2 + 40f * d + 34f * d;
        float cw = (W - 2 * m - 4 * 6f * d) / 5f;
        for (int i = 0; i < 5; i++) chipR[i].set(m + i * (cw + 6f * d), cy2, m + i * (cw + 6f * d) + cw, cy2 + 38f * d);
        float by0 = cy2 + 38f * d + 40f * d;
        bStart.set(m, by0, W - m, by0 + 46f * d);
        bSand.set(m, by0 + 54f * d, W - m, by0 + 100f * d);
        bSwap.set(m, by0 + 108f * d, W - m, by0 + 154f * d);

        pauseR.set(W - 56f * d, hudTop - 4f * d, W - 16f * d, hudTop + 36f * d);
        bTifa.set(16f * d, H - 96f * d, 16f * d + 150f * d, H - 24f * d);
        bDown.set(W - 190f * d, H - 96f * d, W - 16f * d, H - 24f * d);
        bPunch.set(W - 120f * d, H - 130f * d, W - 16f * d, H - 26f * d);
        bKick.set(W - 236f * d, H - 100f * d, W - 132f * d, H - 26f * d);
        bUp.set(14f * d, hudTop + 58f * d, 126f * d, hudTop + 88f * d);
        float bw = Math.min(260f * d, W - 40f * d);
        pauseBtn[0].set(W / 2f - bw / 2, H * 0.42f, W / 2f + bw / 2, H * 0.42f + 50f * d);
        pauseBtn[1].set(W / 2f - bw / 2, H * 0.42f + 64f * d, W / 2f + bw / 2, H * 0.42f + 114f * d);
        endBtn.set(W / 2f - bw / 2, H * 0.72f, W / 2f + bw / 2, H * 0.72f + 50f * d);
    }

    private void addObj(int kind, int i, float x, float z) {
        if (nObj >= objs.length) return;
        toView(x, 0f, z, vv);
        Obj o = objs[nObj++];
        o.kind = kind;
        o.i = i;
        o.key = vv[2];
    }

    @Override
    protected void render(Canvas c) {
        cY = cos(camYaw);
        sY = sin(camYaw);
        cP = cos(camPitch);
        sP = sin(camPitch);
        F = W * 1.1f;
        hy = H * 0.42f;
        float sox = 0, soy = 0;
        if (shake > 0) {
            sox = (rnd.nextFloat() - 0.5f) * shake * 30f;
            soy = (rnd.nextFloat() - 0.5f) * shake * 30f;
        }

        Canvas wc = pixBegin();
        wc.drawRect(0, 0, W, H, skyP);
        wc.save();
        wc.translate(sox, soy);
        drawGround(wc);
        drawLines(wc);
        drawStands(wc);
        drawObjects(wc);
        wc.restore();
        pixEnd(c);

        // pulsanti e HUD
        switch (state) {
            case PRE:
                drawPre(c);
                break;
            case PLAY:
                drawHud(c);
                break;
            case PAUSED:
                drawHud(c);
                dim(c, 0xCC070A18);
                text(c, "PAUSA", W / 2f, H * 0.34f, 34f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);
                button(c, pauseBtn[0], "RIPRENDI", CYAN, true);
                button(c, pauseBtn[1], "ESCI DALLA PARTITA", PINK, true);
                break;
            default:
                drawEnd(c);
                break;
        }
    }

    private void drawGround(Canvas c) {
        float ts = 5f;
        for (int iz = -8; iz < 8; iz++) {
            for (int ix = -6; ix < 6; ix++) {
                float x1 = ix * ts, z1 = iz * ts;
                boolean inside = x1 >= -HW && x1 + ts <= HW && z1 >= -HL && z1 + ts <= HL;
                int col;
                if (inside) col = ((iz & 1) == 0) ? 0xFF2E8B3A : 0xFF37A046;
                else col = ((ix + iz) & 1) == 0 ? 0xFF1F3B2A : 0xFF234431;
                groundQuad(c, x1, z1, x1 + ts, z1 + ts, 0f, col);
            }
        }
    }

    private void drawLines(Canvas c) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(S * 1.1f);
        p.setColor(0xFFFFFFFF);
        line3(c, -HW, -HL, HW, -HL);
        line3(c, -HW, HL, HW, HL);
        line3(c, -HW, -HL, -HW, HL);
        line3(c, HW, -HL, HW, HL);
        line3(c, -HW, 0, HW, 0);
        for (int s = -1; s <= 1; s += 2) {
            float z0 = s * HL, z1 = s * (HL - 12f);
            line3(c, -9f, z0, -9f, z1);
            line3(c, 9f, z0, 9f, z1);
            line3(c, -9f, z1, 9f, z1);
            float z2 = s * (HL - 5f);
            line3(c, -4.5f, z0, -4.5f, z2);
            line3(c, 4.5f, z0, 4.5f, z2);
            line3(c, -4.5f, z2, 4.5f, z2);
        }
        int seg = 20;
        for (int i = 0; i < seg; i++) {
            float a1 = i * TAU / seg, a2 = (i + 1) * TAU / seg;
            line3(c, cos(a1) * 5f, sin(a1) * 5f, cos(a2) * 5f, sin(a2) * 5f);
        }
        p.setStyle(Paint.Style.FILL);
    }

    private void drawStands(Canvas c) {
        for (int j = 2; j >= 0; j--) {
            float h = 1.2f * (j + 1);
            int col = j == 2 ? 0xFF2A2E4A : (j == 1 ? 0xFF343A5E : 0xFF3E4572);
            box3(c, HW + 4f + j * 2.6f, 0f, 0f, 2.6f, h, 70f, col);
            box3(c, 0f, 0f, HL + 4f + j * 2.6f, 52f, h, 2.6f, col);
            box3(c, 0f, 0f, -(HL + 4f + j * 2.6f), 52f, h, 2.6f, col);
        }
        // cartelloni
        box3(c, HW + 1.6f, 0f, 0f, 0.4f, 0.9f, 60f, 0xFF1D3557);
        box3(c, 0f, 0f, HL + 1.6f, 44f, 0.9f, 0.4f, 0xFF7B2D26);
        box3(c, 0f, 0f, -(HL + 1.6f), 44f, 0.9f, 0.4f, 0xFF7B2D26);
    }

    private void drawObjects(Canvas c) {
        nObj = 0;
        for (int i = 0; i < 10; i++) addObj(0, i, pl[i].x, pl[i].z);
        if (fanOn) addObj(1, 0, fanX, fanZ);
        for (int i = 0; i < 4; i++) if (st[i].on) addObj(2, i, st[i].x, st[i].z);
        for (int i = 0; i < 3; i++) if (cr[i].on) addObj(3, i, cr[i].x, cr[i].z);
        addObj(4, 0, bx, bz);
        addObj(5, 0, 0f, -HL);
        addObj(5, 1, 0f, HL);
        for (int i = 0; i < CROWD; i++) addObj(6, i, crX[i], crZ[i]);
        Arrays.sort(objs, 0, nObj, CMP);
        int fc = TC[tid(support)];
        for (int n = 0; n < nObj; n++) {
            Obj o = objs[n];
            switch (o.kind) {
                case 0: {
                    Pl q = pl[o.i];
                    int shirt = q.role == 0 ? 0xFF1DD1A1 : TC[tid(q.team)];
                    boolean moving = q.stun <= 0;
                    float bob = moving ? Math.abs(sin(uiT * 11f + o.i)) * 0.1f : 0f;
                    person(c, q.x, q.z, q.face, shirt, shade(TC[tid(q.team)], 0.45f), SKIN[o.i % 4],
                            q.stun > 1f, bob, celeb > 0 && q.team == (scoreA > scoreB ? 0 : 1) || q.hostile > 0);
                    break;
                }
                case 1: {
                    float bob = joy.active ? Math.abs(sin(uiT * 12f)) * 0.1f : 0f;
                    person(c, fanX, fanZ, fanFace, fc, 0xFF222233, 0xFFE0AC69, false, bob, fanPunchCd > 0.2f);
                    box3(c, fanX, 1.45f, fanZ, 1.0f, 0.18f, 0.62f, 0xFFFFFFFF);
                    break;
                }
                case 2: {
                    Steward s = st[o.i];
                    person(c, s.x, s.z, (float) Math.atan2(fanX - s.x, fanZ - s.z), 0xFFFFD60A, 0xFF222233,
                            0xFFC68642, s.stun > 0.8f, Math.abs(sin(uiT * 10f)) * 0.1f, false);
                    break;
                }
                case 3: {
                    Crate cc = cr[o.i];
                    float bob = 0.2f + Math.abs(sin(uiT * 3f)) * 0.3f;
                    shadow(c, cc.x, cc.z, 0.8f);
                    box3(c, cc.x, bob, cc.z, 1.1f, 1.1f, 1.1f, GOLD);
                    box3(c, cc.x, bob + 0.45f, cc.z, 1.14f, 0.2f, 1.14f, 0xFFF8961E);
                    break;
                }
                case 4: {
                    shadow(c, bx, bz, 0.5f);
                    box3(c, bx, by - 0.28f, bz, 0.56f, 0.56f, 0.56f, 0xFFFFFFFF);
                    box3(c, bx, by - 0.1f, bz, 0.6f, 0.2f, 0.6f, 0xFF222233);
                    break;
                }
                case 5: {
                    float gz = o.i == 0 ? -HL : HL;
                    float back = gz + (o.i == 0 ? -2.2f : 2.2f);
                    quad3(c, new float[]{-GW, 0f, back, GW, 0f, back, GW, GH, back, -GW, GH, back}, 0x55FFFFFF);
                    box3(c, -GW, 0f, gz, 0.3f, GH, 0.3f, 0xFFFFFFFF);
                    box3(c, GW, 0f, gz, 0.3f, GH, 0.3f, 0xFFFFFFFF);
                    box3(c, 0f, GH, gz, 2f * GW + 0.3f, 0.3f, 0.3f, 0xFFFFFFFF);
                    break;
                }
                default: {
                    int i = o.i;
                    float amp = 0.1f + cheer * 0.004f;
                    float bob = Math.abs(sin(uiT * (5f + cheer * 0.06f) + crPh[i])) * amp;
                    int col = (i % 3 == 0 && cheer > 20f) ? fc : crCol[i];
                    box3(c, crX[i], crY[i] + bob, crZ[i], 0.8f, 1.0f, 0.6f, col);
                    box3(c, crX[i], crY[i] + 1.0f + bob, crZ[i], 0.5f, 0.45f, 0.5f, SKIN[i % 4]);
                    break;
                }
            }
        }
        for (int i = 0; i < fx.size(); i++) {
            Fx q = fx.get(i);
            float a = q.life / q.max;
            box3(c, q.x, q.y, q.z, 0.28f, 0.28f, 0.28f, alpha(q.color, 255) | 0xFF000000);
            if (a < 0) break;
        }
    }

    // ---------- interfaccia 2D ----------
    private void drawPre(Canvas c) {
        dim(c, 0x88070A18);
        text(c, "STADIO", W / 2f, safeTop + 40f * d, 28f * d, GREEN, Paint.Align.CENTER, true);
        coinChip(c, W - 14f * d, safeTop + 8f * d);
        panel(c, matchR, 0xFF3A4170);
        float cx = matchR.centerX();
        text(c, TN[ta], matchR.left + 14f * d, matchR.top + 34f * d, 15f * d, TC[ta], Paint.Align.LEFT, true);
        text(c, "forza " + TR[ta], matchR.left + 14f * d, matchR.top + 56f * d, 11f * d, SOFT, Paint.Align.LEFT, false);
        text(c, "VS", cx, matchR.centerY() + 6f * d, 18f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);
        text(c, TN[tb], matchR.right - 14f * d, matchR.top + 34f * d, 15f * d, TC[tb], Paint.Align.RIGHT, true);
        text(c, "forza " + TR[tb], matchR.right - 14f * d, matchR.top + 56f * d, 11f * d, SOFT, Paint.Align.RIGHT, false);
        text(c, "Premio: scommessa x quota", cx, matchR.bottom - 12f * d, 10.5f * d, GOLD, Paint.Align.CENTER, false);

        text(c, "SCOMMETTI SUL RISULTATO", W / 2f, oddsR[0].top - 8f * d, 11f * d, GOLD, Paint.Align.CENTER, true);
        String[] lab = {"1 " + TS[ta], "X PARI", "2 " + TS[tb]};
        for (int i = 0; i < 3; i++) {
            boolean sel = betOutcome == i;
            panel(c, oddsR[i], sel ? GOLD : 0xFF3A4170);
            text(c, lab[i], oddsR[i].centerX(), oddsR[i].top + 22f * d, 12f * d,
                    sel ? GOLD : 0xFFFFFFFF, Paint.Align.CENTER, true);
            text(c, "x" + fmt(odds[i], 2), oddsR[i].centerX(), oddsR[i].top + 42f * d, 15f * d,
                    sel ? GOLD : SOFT, Paint.Align.CENTER, true);
        }
        text(c, "TIFI PER", W / 2f, supR[0].top - 8f * d, 11f * d, CYAN, Paint.Align.CENTER, true);
        for (int i = 0; i < 2; i++) {
            boolean sel = support == i;
            panel(c, supR[i], sel ? TC[tid(i)] : 0xFF3A4170);
            text(c, TN[tid(i)], supR[i].centerX(), supR[i].centerY() + 5f * d, 12f * d,
                    sel ? TC[tid(i)] : 0xFFFFFFFF, Paint.Align.CENTER, true);
        }
        text(c, "PUNTATA", W / 2f, chipR[0].top - 8f * d, 11f * d, GREEN, Paint.Align.CENTER, true);
        for (int i = 0; i < 5; i++) {
            boolean ok = CHIPS[i] <= Store.coins();
            boolean sel = betAmount == CHIPS[i];
            panel(c, chipR[i], !ok ? 0xFF3A3F55 : (sel ? GREEN : 0xFF3A4170));
            text(c, CHIPS[i] == 0 ? "NO" : "" + CHIPS[i], chipR[i].centerX(), chipR[i].centerY() + 5f * d,
                    12f * d, !ok ? 0xFF555B78 : (sel ? GREEN : 0xFFFFFFFF), Paint.Align.CENTER, true);
        }
        int win = (int) (betAmount * odds[betOutcome] * (Store.has(0) ? 1.1f : 1f));
        text(c, betAmount > 0 ? "Vincita possibile: " + win + " $" : "Nessuna scommessa",
                W / 2f, bStart.top - 12f * d, 12f * d, betAmount > 0 ? GOLD : SOFT, Paint.Align.CENTER, true);
        button(c, bStart, "INIZIA PARTITA", GREEN, betAmount <= Store.coins());
        button(c, bSand, "SANDBOX LIBERO", CYAN, true);
        button(c, bSwap, "CAMBIA SQUADRE", PINK, true);
    }

    private void drawHud(Canvas c) {
        float cx = W / 2f;
        RectF r = new RectF(cx - 95f * d, hudTop, cx + 95f * d, hudTop + 52f * d);
        panel(c, r, 0xFF3A4170);
        text(c, TS[tid(0)], r.left + 12f * d, hudTop + 24f * d, 14f * d, TC[tid(0)], Paint.Align.LEFT, true);
        text(c, TS[tid(1)], r.right - 12f * d, hudTop + 24f * d, 14f * d, TC[tid(1)], Paint.Align.RIGHT, true);
        text(c, scoreA + " - " + scoreB, cx, hudTop + 26f * d, 21f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);
        text(c, sandbox ? "SANDBOX" : (int) minute + "'", cx, hudTop + 44f * d, 11f * d, GOLD, Paint.Align.CENTER, true);
        box(c, pauseR.left + 3f * d, pauseR.top + 3f * d, pauseR.right + 3f * d, pauseR.bottom + 3f * d, OUTLINE);
        box(c, pauseR.left, pauseR.top, pauseR.right, pauseR.bottom, PANEL);
        box(c, pauseR.centerX() - 6f * d, pauseR.centerY() - 8f * d, pauseR.centerX() - 2.5f * d, pauseR.centerY() + 8f * d, 0xFFFFFFFF);
        box(c, pauseR.centerX() + 2.5f * d, pauseR.centerY() - 8f * d, pauseR.centerX() + 6f * d, pauseR.centerY() + 8f * d, 0xFFFFFFFF);
        coinChip(c, W - 14f * d, hudTop + 44f * d);

        if (state == PLAY) {
            if (!fanOn) {
                button(c, bTifa, "TIFA!", TC[tid(support)], true);
                bar(c, bTifa.left, bTifa.top - 20f * d, bTifa.right, bTifa.top - 10f * d, cheer / 100f, TC[tid(support)]);
                button(c, bDown, "SCENDI IN CAMPO", PINK, true);
            } else {
                button(c, bPunch, "PUGNO", PINK, true);
                button(c, bKick, "CALCIO", CYAN, true);
                button(c, bUp, "SALI SU", GREEN, true);
                bar(c, 14f * d, hudTop + 98f * d, 134f * d, hudTop + 108f * d, fanHp / fanMaxHp, 0xFFFF3B3B);
                text(c, "VITA", 140f * d, hudTop + 107f * d, 10f * d, 0xFFFFFFFF, Paint.Align.LEFT, true);
                bar(c, 14f * d, hudTop + 120f * d, 134f * d, hudTop + 130f * d, heat / 100f, GOLD);
                text(c, "ALLARME", 140f * d, hudTop + 129f * d, 10f * d, GOLD, Paint.Align.LEFT, true);
                joy.draw(c, p);
            }
            if (bannerT > 0) {
                text(c, bannerTxt, cx, H * 0.30f, 26f * d,
                        alpha(GOLD, 170 + (int) (80 * sin(uiT * 10f))), Paint.Align.CENTER, true);
            }
        }
        for (int i = 0; i < fts.size(); i++) {
            FT f = fts.get(i);
            text(c, f.s, f.x, f.y, 16f * d, alpha(f.col, (int) (255 * Math.min(1f, f.life))),
                    Paint.Align.CENTER, true);
        }
    }

    private void drawEnd(Canvas c) {
        dim(c, 0xCC070A18);
        float y = H * 0.18f;
        text(c, "FISCHIO FINALE", W / 2f, y, 26f * d, GOLD, Paint.Align.CENTER, true);
        text(c, TN[ta] + "  " + scoreA + " - " + scoreB + "  " + TN[tb], W / 2f, y + 40f * d, 15f * d,
                0xFFFFFFFF, Paint.Align.CENTER, true);
        String res = outcome == 0 ? "Vince " + TN[ta] : (outcome == 1 ? "Pareggio" : "Vince " + TN[tb]);
        text(c, res, W / 2f, y + 66f * d, 14f * d, SOFT, Paint.Align.CENTER, false);
        if (paidBet > 0) {
            if (payout > 0) {
                text(c, "SCOMMESSA VINTA!", W / 2f, y + 110f * d, 22f * d, GREEN, Paint.Align.CENTER, true);
                text(c, "+" + payout + " $", W / 2f, y + 140f * d, 24f * d, GOLD, Paint.Align.CENTER, true);
            } else {
                text(c, "SCOMMESSA PERSA", W / 2f, y + 110f * d, 22f * d, PINK, Paint.Align.CENTER, true);
                text(c, "-" + paidBet + " $", W / 2f, y + 140f * d, 24f * d, PINK, Paint.Align.CENTER, true);
            }
        } else {
            text(c, "Nessuna scommessa", W / 2f, y + 110f * d, 16f * d, SOFT, Paint.Align.CENTER, false);
        }
        text(c, "Knock-out in rissa: " + kos, W / 2f, y + 176f * d, 14f * d, 0xFFFFFFFF, Paint.Align.CENTER, false);
        if (itemWon >= 0) {
            text(c, "NUOVO OGGETTO!", W / 2f, y + 210f * d, 16f * d, GOLD, Paint.Align.CENTER, true);
            text(c, Store.ITEM_NAME[itemWon], W / 2f, y + 232f * d, 15f * d, 0xFFFFFFFF, Paint.Align.CENTER, true);
        }
        coinChip(c, W - 14f * d, safeTop + 8f * d);
        button(c, endBtn, "ANCORA", GREEN, true);
    }

    // ---------- input ----------
    @Override
    protected void touch(MotionEvent e) {
        int act = e.getActionMasked();
        int idx = e.getActionIndex();
        float x = e.getX(idx), y = e.getY(idx);
        switch (state) {
            case PRE:
                if (act == MotionEvent.ACTION_UP) preTap(x, y);
                break;
            case PAUSED:
                if (act == MotionEvent.ACTION_UP) {
                    if (hit(pauseBtn[0], x, y)) {
                        state = PLAY;
                    } else if (hit(pauseBtn[1], x, y)) {
                        state = PRE;
                        setupMatch();
                    }
                }
                break;
            case END:
                if (act == MotionEvent.ACTION_UP && hit(endBtn, x, y)) {
                    state = PRE;
                    setupMatch();
                }
                break;
            default:
                playTouch(e, act, idx, x, y);
                break;
        }
    }

    private void preTap(float x, float y) {
        for (int i = 0; i < 3; i++) if (hit(oddsR[i], x, y)) betOutcome = i;
        for (int i = 0; i < 2; i++) if (hit(supR[i], x, y)) support = i;
        for (int i = 0; i < 5; i++) if (hit(chipR[i], x, y) && CHIPS[i] <= Store.coins()) betAmount = CHIPS[i];
        if (hit(bStart, x, y)) startMatch(false);
        else if (hit(bSand, x, y)) startMatch(true);
        else if (hit(bSwap, x, y)) setupMatch();
    }

    private void playTouch(MotionEvent e, int act, int idx, float x, float y) {
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
            if (hit(pauseR, x, y)) {
                state = PAUSED;
                joy.up();
                return;
            }
            if (!fanOn) {
                if (hit(bTifa, x, y)) cheerTap();
                else if (hit(bDown, x, y)) goDown();
            } else {
                if (hit(bPunch, x, y)) punch();
                else if (hit(bKick, x, y)) kickBtn();
                else if (hit(bUp, x, y)) leaveField();
                else if (!joy.active && x < W * 0.6f) joy.down(e.getPointerId(idx), x, y);
            }
        } else {
            joy.onEvent(e);
        }
    }
}
