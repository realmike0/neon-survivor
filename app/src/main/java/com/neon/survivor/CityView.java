package com.neon.survivor;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.MotionEvent;

import java.util.ArrayList;

public class CityView extends BaseView {

    private static final int N = 40;
    private static final int[] BUILD = {0xFF3B3F7A, 0xFF5A3A7A, 0xFF7A3A55, 0xFF2F5F7A, 0xFF4A4F66, 0xFF6B4A2F};
    private static final int[] WIN = {0xFFFFD60A, 0xFF4CC9F0, 0xFFFF4D9D, 0xFF80ED99};
    private static final int[] CAR_COL = {0xFFE63946, 0xFF3A86FF, 0xFFFFD60A, 0xFF80ED99, 0xFFB05CFF, 0xFFF1F1F1, 0xFFF8961E};
    private static final int[][] SPOTS = {{1, 1}, {9, 1}, {17, 1}, {25, 1}, {33, 1}, {1, 9}, {9, 9}, {17, 9}, {25, 9}, {33, 9},
            {1, 17}, {9, 17}, {17, 17}, {25, 17}, {33, 17}, {1, 25}, {9, 25}, {17, 25}, {25, 25}, {33, 25},
            {1, 33}, {9, 33}, {17, 33}, {25, 33}, {33, 33}};

    private static class Stage {
        int type; // 0 vai, 1 vai in auto, 2 combatti, 3 prendi un'auto
        int tx, ty, n, reward;
        float time;
        String txt, say;

        Stage(int type, int tx, int ty, int n, float time, int reward, String txt, String say) {
            this.type = type;
            this.tx = tx;
            this.ty = ty;
            this.n = n;
            this.time = time;
            this.reward = reward;
            this.txt = txt;
            this.say = say;
        }
    }

    private static final String[] M_NAME = {"IL CORRIERE", "RUOTE", "RISSA DI QUARTIERE", "CORSA NOTTURNA", "IL BOSS"};
    private static final Stage[][] MISSIONS = {
            {new Stage(0, 9, 9, 0, 0, 0, "Raggiungi il negozio di Gino",
                    "Gino: Eccoti! Il pacco e' pronto. Portalo alla stazione, presto!"),
                    new Stage(0, 25, 9, 0, 90, 150, "Consegna il pacco alla stazione",
                            "Gino ti paga 150 $. Bel lavoro, corriere!")},
            {new Stage(3, 0, 0, 0, 0, 0, "Prendi un'auto parcheggiata (tasto SALI)",
                    "Capo: Ora servono le ruote. Prendi un'auto e portala al porto."),
                    new Stage(1, 33, 25, 0, 80, 250, "Porta l'auto al porto",
                            "Consegna fatta. Il capo e' soddisfatto.")},
            {new Stage(0, 17, 17, 0, 0, 0, "Vai in piazza centrale",
                    "I Ratti controllano la piazza. Mostragli chi comanda!"),
                    new Stage(2, 17, 17, 4, 0, 300, "Sconfiggi i Ratti",
                            "I Ratti scappano! Il quartiere e' tuo.")},
            {new Stage(1, 9, 25, 0, 60, 0, "Checkpoint 1/4 (in auto!)",
                    "Corsa clandestina: 4 checkpoint, sempre in auto. Via!"),
                    new Stage(1, 25, 25, 0, 40, 0, "Checkpoint 2/4", null),
                    new Stage(1, 33, 9, 0, 45, 0, "Checkpoint 3/4", null),
                    new Stage(1, 17, 1, 0, 45, 400, "Checkpoint 4/4", "Vittoria! Il premio e' tuo.")},
            {new Stage(0, 33, 33, 0, 0, 0, "Raggiungi la Torre Neon",
                    "Il Re dei Ratti ti aspetta in cima. Sistemalo una volta per tutte."),
                    new Stage(2, 33, 33, -1, 0, 1000, "Sconfiggi il Re dei Ratti",
                            "FINE DELLA STORIA! Neon City e' libera. Ora puoi fare il tassista.")}};

    private static class Car {
        float x, y, ang, speed, stopT;
        int color, dir;
        boolean ai;
    }

    private static class Ped {
        float x, y, vx, vy, t;
        int color;
    }

    private static class Thug {
        float x, y, hp, atkCd, stun, kx, ky;
        boolean boss;
    }

    private static class Pick {
        float x, y, respawn;
        int kind;
    }

    private static class FT {
        String s;
        float x, y, life;
        int col;
    }

    private final byte[] tile = new byte[N * N];
    private final Paint bgP = new Paint();
    private final Paint mmP = new Paint();
    private final Rect mmDst = new Rect();
    private final Joy joy;
    private final ArrayList<Car> cars = new ArrayList<>();
    private final ArrayList<Ped> peds = new ArrayList<>();
    private final ArrayList<Thug> thugs = new ArrayList<>();
    private final ArrayList<Pick> picks = new ArrayList<>();
    private final ArrayList<FT> fts = new ArrayList<>();
    private final RectF bAct = new RectF(), bCar = new RectF();
    private final Bitmap mini;
    private float ts;

    private float px, py, pang, hp, maxHp, punchCd, hurtCd, shake;
    private int inCar = -1;
    private int mIdx, sIdx, jobStage;
    private Stage cur;
    private float stageT;
    private String dlg;
    private float objX, objY;
    private boolean hasObj;
    private boolean ready;
    private int killsTotal;

    public CityView(Context ctx) {
        super(ctx);
        joy = new Joy(52f * d);
        mmP.setFilterBitmap(false);
        mini = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888);
        mIdx = Math.min(Store.best("cityM"), MISSIONS.length);
        genMap();
    }

    private static int hash(int a, int b) {
        return ((a * 73856093) ^ (b * 19349663)) & 0x7fffffff;
    }

    private void genMap() {
        for (int ty = 0; ty < N; ty++)
            for (int tx = 0; tx < N; tx++) {
                int m = tx % 8, n = ty % 8;
                byte v;
                if (m < 2 || n < 2) v = 0;
                else {
                    int bx = m - 2, by = n - 2;
                    if (bx == 0 || bx == 5 || by == 0 || by == 5) v = 1;
                    else v = (byte) (hash(tx / 8, ty / 8) % 5 == 0 ? 3 : 2);
                }
                tile[ty * N + tx] = v;
            }
    }

    private int tileAt(int tx, int ty) {
        if (tx < 0 || ty < 0 || tx >= N || ty >= N) return 2;
        return tile[ty * N + tx];
    }

    private boolean solidAt(float x, float y) {
        return tileAt((int) Math.floor(x / ts), (int) Math.floor(y / ts)) == 2;
    }

    @Override
    protected void sized() {
        ts = 36f * d;
        bgP.setShader(new LinearGradient(0, 0, 0, H, 0xFF0B0F1E, 0xFF161C3A, Shader.TileMode.CLAMP));
        bAct.set(W - 112f * d, H - 124f * d, W - 16f * d, H - 28f * d);
        bCar.set(W - 232f * d, H - 100f * d, W - 128f * d, H - 28f * d);
        // minimappa
        for (int ty = 0; ty < N; ty++)
            for (int tx = 0; tx < N; tx++) {
                int v = tile[ty * N + tx];
                int col = v == 0 ? 0xFF2A3045 : (v == 1 ? 0xFF4A5070 : (v == 2 ? BUILD[hash(tx / 8, ty / 8) % BUILD.length] : 0xFF1D5A35));
                mini.setPixel(tx, ty, col);
            }
        mmDst.set(W - (int) (94f * d), (int) (safeTop + 64f * d), W - (int) (14f * d), (int) (safeTop + 64f * d + 80f * d));
        if (!ready) {
            ready = true;
            newWorld();
        }
    }

    private void newWorld() {
        cars.clear();
        peds.clear();
        thugs.clear();
        picks.clear();
        px = 1.5f * ts;
        py = 1.5f * ts;
        pang = 0;
        hp = maxHp = 100f + (Store.has(3) ? 30f : 0f);
        inCar = -1;
        // auto parcheggiate
        int[][] parked = {{2, 4}, {10, 4}, {18, 12}, {26, 20}, {34, 28}, {2, 28}, {18, 36}};
        for (int i = 0; i < parked.length; i++) {
            Car c = new Car();
            c.x = (parked[i][0] + 0.5f) * ts;
            c.y = (parked[i][1] + 0.5f) * ts;
            c.ang = 1.5708f;
            c.color = CAR_COL[i % CAR_COL.length];
            cars.add(c);
        }
        // traffico
        for (int i = 0; i < 14; i++) {
            Car c = new Car();
            c.ai = true;
            c.dir = i % 4;
            int lane = rnd.nextInt(5) * 8;
            float along = rnd.nextFloat() * N * ts;
            switch (c.dir) {
                case 0:
                    c.y = (lane + 1.5f) * ts;
                    c.x = along;
                    c.ang = 0;
                    break;
                case 1:
                    c.y = (lane + 0.5f) * ts;
                    c.x = along;
                    c.ang = 3.1416f;
                    break;
                case 2:
                    c.x = (lane + 1.5f) * ts;
                    c.y = along;
                    c.ang = 1.5708f;
                    break;
                default:
                    c.x = (lane + 0.5f) * ts;
                    c.y = along;
                    c.ang = -1.5708f;
                    break;
            }
            c.color = CAR_COL[rnd.nextInt(CAR_COL.length)];
            c.speed = 80f * d;
            cars.add(c);
        }
        for (int i = 0; i < 14; i++) {
            Ped pd = new Ped();
            float[] pos = randomWalkable();
            pd.x = pos[0];
            pd.y = pos[1];
            pd.color = CAR_COL[rnd.nextInt(CAR_COL.length)];
            pd.t = rnd.nextFloat() * 2f;
            peds.add(pd);
        }
        for (int i = 0; i < 30; i++) {
            Pick pk = new Pick();
            float[] pos = randomWalkable();
            pk.x = pos[0];
            pk.y = pos[1];
            pk.kind = i < 24 ? 0 : 1;
            picks.add(pk);
        }
        startMission();
    }

    private float[] randomWalkable() {
        for (int i = 0; i < 100; i++) {
            int tx = rnd.nextInt(N), ty = rnd.nextInt(N);
            if (tileAt(tx, ty) != 2) return new float[]{(tx + 0.3f + rnd.nextFloat() * 0.4f) * ts, (ty + 0.3f + rnd.nextFloat() * 0.4f) * ts};
        }
        return new float[]{1.5f * ts, 1.5f * ts};
    }

    // ---------- missioni ----------
    private void startMission() {
        sIdx = 0;
        jobStage = 0;
        beginStage();
    }

    private void beginStage() {
        stageT = 0;
        thugs.clear();
        if (mIdx < MISSIONS.length) {
            cur = MISSIONS[mIdx][sIdx];
        } else {
            // lavoro da tassista
            int a = rnd.nextInt(SPOTS.length), b;
            do {
                b = rnd.nextInt(SPOTS.length);
            } while (b == a);
            if (jobStage == 0) {
                jobA = a;
                jobB = b;
                cur = new Stage(0, SPOTS[a][0], SPOTS[a][1], 0, 0, 0, "Raggiungi il cliente", null);
            } else {
                int dist = Math.abs(SPOTS[jobA][0] - SPOTS[jobB][0]) + Math.abs(SPOTS[jobA][1] - SPOTS[jobB][1]);
                cur = new Stage(0, SPOTS[jobB][0], SPOTS[jobB][1], 0, 10f + dist * 2.2f, 40 + dist * 5,
                        "Porta il cliente a destinazione", null);
            }
        }
        hasObj = cur.type == 0 || cur.type == 1 || (cur.type == 2);
        objX = (cur.tx + 0.5f) * ts;
        objY = (cur.ty + 0.5f) * ts;
        if (cur.type == 3) hasObj = false;
        if (cur.type == 2) {
            spawnThugs();
            hasObj = false;
        }
        if (cur.say != null) dlg = cur.say;
    }

    private int jobA, jobB;

    private void spawnThugs() {
        int n = cur.n < 0 ? 3 : cur.n;
        for (int i = 0; i < n; i++) addThug(false);
        if (cur.n < 0) addThug(true);
    }

    private void addThug(boolean boss) {
        Thug t2 = new Thug();
        for (int tries = 0; tries < 40; tries++) {
            float a = rnd.nextFloat() * TAU;
            float r = (1.5f + rnd.nextFloat() * 2.5f) * ts;
            float x = objX + cos(a) * r, y = objY + sin(a) * r;
            if (!solidAt(x, y)) {
                t2.x = x;
                t2.y = y;
                break;
            }
            t2.x = objX;
            t2.y = objY;
        }
        t2.boss = boss;
        t2.hp = boss ? 14f : 3f;
        thugs.add(t2);
    }

    private void completeStage() {
        if (cur.reward > 0) {
            Store.addCoins(cur.reward);
            ft("+" + cur.reward + " $", GOLD);
        }
        haptic();
        if (mIdx < MISSIONS.length) {
            sIdx++;
            if (sIdx >= MISSIONS[mIdx].length) {
                if (mIdx == MISSIONS.length - 1) {
                    int it = Store.randomUnownedItem(rnd);
                    if (it >= 0) ft("OGGETTO: " + Store.ITEM_NAME[it], GOLD);
                }
                mIdx++;
                Store.setBest("cityM", mIdx);
                sIdx = 0;
                ft("MISSIONE COMPLETATA!", GREEN);
            }
            beginStage();
        } else {
            jobStage = jobStage == 0 ? 1 : 0;
            beginStage();
            if (jobStage == 0) ft("CORSA COMPLETATA!", GREEN);
        }
    }

    private void failStage() {
        ft("TEMPO SCADUTO!", PINK);
        if (mIdx < MISSIONS.length) sIdx = 0;
        jobStage = 0;
        beginStage();
    }

    private void ft(String s, int col) {
        FT f = new FT();
        f.s = s;
        f.x = W / 2f + (rnd.nextFloat() - 0.5f) * 60f * d;
        f.y = H * 0.4f;
        f.life = 1.7f;
        f.col = col;
        fts.add(f);
    }

    // ---------- aggiornamento ----------
    @Override
    protected void update(float dt) {
        for (int i = fts.size() - 1; i >= 0; i--) {
            FT f = fts.get(i);
            f.life -= dt;
            f.y -= 30f * d * dt;
            if (f.life <= 0) fts.remove(i);
        }
        shake = Math.max(0f, shake - dt * 3f);
        if (dlg != null) return;

        punchCd -= dt;
        hurtCd -= dt;
        stageT += dt;
        float mag = Math.min(1f, sqrt(joy.jx * joy.jx + joy.jy * joy.jy));

        if (inCar >= 0) {
            Car c = cars.get(inCar);
            if (mag > 0.15f) {
                float want = (float) Math.atan2(joy.jy, joy.jx);
                float diff = want - c.ang;
                while (diff > 3.1416f) diff -= TAU;
                while (diff < -3.1416f) diff += TAU;
                float mx = 3.4f * dt;
                c.ang += clamp(diff, -mx, mx);
                float target = mag * 250f * d;
                c.speed += (target - c.speed) * Math.min(1f, 2.5f * dt);
            } else {
                c.speed *= Math.max(0f, 1f - 2.5f * dt);
            }
            float nx = c.x + cos(c.ang) * c.speed * dt;
            float ny = c.y + sin(c.ang) * c.speed * dt;
            boolean blocked = false;
            for (int k = -1; k <= 1; k++) {
                float ox = cos(c.ang) * 13f * d * k, oy = sin(c.ang) * 13f * d * k;
                if (solidAt(nx + ox, ny + oy)) blocked = true;
            }
            if (blocked) {
                if (Math.abs(c.speed) > 110f * d) {
                    shake = 0.4f;
                    haptic();
                    hurtPlayer(3f);
                }
                c.speed = -c.speed * 0.25f;
            } else {
                c.x = nx;
                c.y = ny;
            }
            px = c.x;
            py = c.y;
            pang = c.ang;
        } else {
            float sp = 105f * d * (Store.has(6) ? 1.25f : 1f);
            float nx = px + joy.jx * sp * dt;
            float ny = py + joy.jy * sp * dt;
            float r = 6f * d;
            if (!solidAt(nx - r, py - r) && !solidAt(nx + r, py - r) && !solidAt(nx - r, py + r) && !solidAt(nx + r, py + r)) px = nx;
            if (!solidAt(px - r, ny - r) && !solidAt(px + r, ny - r) && !solidAt(px - r, ny + r) && !solidAt(px + r, ny + r)) py = ny;
            if (mag > 0.2f) pang = (float) Math.atan2(joy.jy, joy.jx);
        }
        px = clamp(px, 4f * d, N * ts - 4f * d);
        py = clamp(py, 4f * d, N * ts - 4f * d);

        // traffico
        float world = N * ts;
        for (int i = 0; i < cars.size(); i++) {
            Car c = cars.get(i);
            if (!c.ai) continue;
            if (c.stopT > 0) {
                c.stopT -= dt;
            } else {
                float v = 85f * d * dt;
                if (c.dir == 0) c.x += v;
                else if (c.dir == 1) c.x -= v;
                else if (c.dir == 2) c.y += v;
                else c.y -= v;
                if (c.x > world) c.x = 0;
                if (c.x < 0) c.x = world;
                if (c.y > world) c.y = 0;
                if (c.y < 0) c.y = world;
            }
            float dx = px - c.x, dy = py - c.y;
            float dist2 = dx * dx + dy * dy;
            if (inCar >= 0) {
                if (dist2 < (28f * d) * (28f * d) && c.stopT <= 0) {
                    c.stopT = 1.3f;
                    cars.get(inCar).speed = -cars.get(inCar).speed * 0.3f;
                    shake = 0.35f;
                    haptic();
                    hurtPlayer(3f);
                }
            } else if (dist2 < (17f * d) * (17f * d) && c.stopT <= 0 && hurtCd <= 0) {
                c.stopT = 1f;
                hurtPlayer(10f);
                haptic();
                float dd = sqrt(dist2);
                if (dd > 0.01f) {
                    px += dx / dd * 22f * d;
                    py += dy / dd * 22f * d;
                    if (solidAt(px, py)) {
                        px -= dx / dd * 22f * d;
                        py -= dy / dd * 22f * d;
                    }
                }
            }
        }
        // passanti
        for (int i = 0; i < peds.size(); i++) {
            Ped pd = peds.get(i);
            pd.t -= dt;
            if (pd.t <= 0) {
                pd.t = 1f + rnd.nextFloat() * 2f;
                float a = rnd.nextFloat() * TAU;
                float sp = rnd.nextFloat() < 0.3f ? 0f : 30f * d;
                pd.vx = cos(a) * sp;
                pd.vy = sin(a) * sp;
            }
            float nx = pd.x + pd.vx * dt, ny = pd.y + pd.vy * dt;
            if (solidAt(nx, ny) || nx < 0 || ny < 0 || nx > world || ny > world) {
                pd.vx = -pd.vx;
                pd.vy = -pd.vy;
            } else {
                pd.x = nx;
                pd.y = ny;
            }
        }
        // oggetti
        for (int i = 0; i < picks.size(); i++) {
            Pick pk = picks.get(i);
            if (pk.respawn > 0) {
                pk.respawn -= dt;
                continue;
            }
            float dx = px - pk.x, dy = py - pk.y;
            if (dx * dx + dy * dy < (16f * d) * (16f * d)) {
                if (pk.kind == 0) {
                    Store.addCoins(10);
                    ft("+10 $", GOLD);
                } else if (hp < maxHp) {
                    hp = Math.min(maxHp, hp + 35f);
                    ft("+VITA", GREEN);
                } else {
                    continue;
                }
                pk.respawn = 45f;
            }
        }
        // teppisti
        for (int i = thugs.size() - 1; i >= 0; i--) {
            Thug t2 = thugs.get(i);
            t2.atkCd -= dt;
            float dx = px - t2.x, dy = py - t2.y;
            float dist = sqrt(dx * dx + dy * dy);
            if (t2.stun > 0) {
                t2.stun -= dt;
            } else if (dist < 9f * ts && dist > 0.01f) {
                float sp = (t2.boss ? 82f : 68f) * d;
                float nx = t2.x + dx / dist * sp * dt + t2.kx * dt;
                float ny = t2.y + dy / dist * sp * dt + t2.ky * dt;
                if (!solidAt(nx, t2.y)) t2.x = nx;
                if (!solidAt(t2.x, ny)) t2.y = ny;
            }
            t2.kx *= Math.max(0f, 1f - 8f * dt);
            t2.ky *= Math.max(0f, 1f - 8f * dt);
            float reach = (t2.boss ? 26f : 18f) * d;
            if (inCar < 0 && dist < reach && t2.atkCd <= 0 && t2.stun <= 0) {
                hurtPlayer(t2.boss ? 12f : 6f);
                t2.atkCd = 0.9f;
            }
            if (inCar >= 0) {
                Car c = cars.get(inCar);
                if (Math.abs(c.speed) > 120f * d && dist < 24f * d) {
                    t2.hp -= 3f;
                    t2.stun = 0.8f;
                    if (dist > 0.01f) {
                        t2.kx = -dx / dist * 260f * d;
                        t2.ky = -dy / dist * 260f * d;
                    }
                    haptic();
                }
            }
            if (t2.hp <= 0) {
                thugs.remove(i);
                killsTotal++;
                Store.addCoins(25);
                ft("+25 $", GOLD);
            }
        }
        // obiettivo
        if (cur != null) {
            boolean done = false;
            float dx = px - objX, dy = py - objY;
            boolean near = dx * dx + dy * dy < (ts * 0.9f) * (ts * 0.9f);
            if (cur.type == 0) done = near;
            else if (cur.type == 1) done = near && inCar >= 0;
            else if (cur.type == 2) done = thugs.isEmpty();
            else done = inCar >= 0;
            if (done) completeStage();
            else if (cur.time > 0 && stageT > cur.time) failStage();
        }
        // morte
        if (hp <= 0) {
            ft("SEI K.O.! -40 $", PINK);
            Store.addCoins(-40);
            inCar = -1;
            px = 1.5f * ts;
            py = 1.5f * ts;
            hp = maxHp;
            stageT = 0;
            if (mIdx < MISSIONS.length) sIdx = Math.min(sIdx, MISSIONS[mIdx].length - 1);
            beginStage();
        }
    }

    private void hurtPlayer(float a) {
        if (hurtCd > 0 && a < 8f) return;
        hurtCd = 0.5f;
        hp -= a * (Store.has(5) ? 0.7f : 1f);
        shake = Math.max(shake, 0.25f);
    }

    private void doPunch() {
        if (inCar >= 0 || punchCd > 0 || dlg != null) return;
        punchCd = 0.4f;
        float fx = cos(pang), fy = sin(pang);
        int dmg = 1 + (Store.has(1) ? 1 : 0);
        for (int i = 0; i < thugs.size(); i++) {
            Thug t2 = thugs.get(i);
            float dx = t2.x - px, dy = t2.y - py;
            float dist = sqrt(dx * dx + dy * dy);
            if (dist < 36f * d && (dx * fx + dy * fy) > 0.2f * dist) {
                t2.hp -= dmg;
                t2.stun = 0.35f;
                if (dist > 0.01f) {
                    t2.kx = dx / dist * 240f * d;
                    t2.ky = dy / dist * 240f * d;
                }
                haptic();
            }
        }
    }

    private void enterExit() {
        if (dlg != null) return;
        if (inCar >= 0) {
            Car c = cars.get(inCar);
            c.speed = 0;
            float[][] offs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            float ex = c.x, ey = c.y;
            for (int i = 0; i < 4; i++) {
                float tx = c.x + offs[i][0] * 24f * d, ty = c.y + offs[i][1] * 24f * d;
                if (!solidAt(tx, ty)) {
                    ex = tx;
                    ey = ty;
                    break;
                }
            }
            px = ex;
            py = ey;
            inCar = -1;
        } else {
            int bi = nearestCar();
            if (bi >= 0) {
                inCar = bi;
                Car c = cars.get(bi);
                c.speed = 0;
                px = c.x;
                py = c.y;
            }
        }
    }

    private int nearestCar() {
        int bi = -1;
        float bd = (52f * d) * (52f * d);
        for (int i = 0; i < cars.size(); i++) {
            Car c = cars.get(i);
            if (c.ai) continue;
            float dx = c.x - px, dy = c.y - py;
            float dd = dx * dx + dy * dy;
            if (dd < bd) {
                bd = dd;
                bi = i;
            }
        }
        return bi;
    }

    // ---------- disegno ----------
    private void rotRect(Canvas c, float x, float y, float ang, float len, float wid, int col) {
        float ca = cos(ang), sa = sin(ang);
        float hl = len / 2f, hw = wid / 2f;
        path.reset();
        path.moveTo(x + ca * hl - sa * hw, y + sa * hl + ca * hw);
        path.lineTo(x + ca * hl + sa * hw, y + sa * hl - ca * hw);
        path.lineTo(x - ca * hl + sa * hw, y - sa * hl - ca * hw);
        path.lineTo(x - ca * hl - sa * hw, y - sa * hl + ca * hw);
        path.close();
        p.setStyle(Paint.Style.FILL);
        p.setColor(col);
        c.drawPath(path, p);
    }

    private void drawCar(Canvas c, Car cr, boolean mine) {
        rotRect(c, cr.x, cr.y, cr.ang, 32f * d, 18f * d, OUTLINE);
        rotRect(c, cr.x, cr.y, cr.ang, 29f * d, 15f * d, cr.color);
        rotRect(c, cr.x - cos(cr.ang) * 2f * d, cr.y - sin(cr.ang) * 2f * d, cr.ang, 11f * d, 12f * d, shade(cr.color, 0.5f));
        rotRect(c, cr.x + cos(cr.ang) * 8f * d, cr.y + sin(cr.ang) * 8f * d, cr.ang, 4f * d, 12f * d, 0xFFA8E6FF);
        fillC(c, cr.x + cos(cr.ang) * 14f * d - sin(cr.ang) * 5f * d, cr.y + sin(cr.ang) * 14f * d + cos(cr.ang) * 5f * d, 2f * d, 0xFFFFF3B0);
        fillC(c, cr.x + cos(cr.ang) * 14f * d + sin(cr.ang) * 5f * d, cr.y + sin(cr.ang) * 14f * d - cos(cr.ang) * 5f * d, 2f * d, 0xFFFFF3B0);
        if (mine) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(S);
            p.setColor(alpha(CYAN, 150));
            c.drawCircle(cr.x, cr.y, 24f * d, p);
            p.setStyle(Paint.Style.FILL);
        }
    }

    private void drawPerson(Canvas c, float x, float y, float ang, int col, float r, boolean hurt) {
        fillC(c, x, y, r + 2f * d, OUTLINE);
        fillC(c, x, y, r, hurt ? 0xFFFFFFFF : col);
        fillC(c, x, y - r * 0.15f, r * 0.55f, 0xFFE0AC69);
        fillC(c, x + cos(ang) * r * 0.9f, y + sin(ang) * r * 0.9f, r * 0.3f, 0xFFFFFFFF);
    }

    @Override
    protected void render(Canvas c) {
        float camX = Math.round((px - W / 2f) / S) * S;
        float camY = Math.round((py - H / 2f) / S) * S;
        float ox = 0, oy = 0;
        if (shake > 0) {
            ox = Math.round(((rnd.nextFloat() - 0.5f) * shake * 24f * d) / S) * S;
            oy = Math.round(((rnd.nextFloat() - 0.5f) * shake * 24f * d) / S) * S;
        }
        Canvas wc = pixBegin();
        wc.drawRect(0, 0, W, H, bgP);
        wc.save();
        wc.translate(-camX + ox, -camY + oy);

        int tx0 = Math.max(0, (int) Math.floor(camX / ts)), tx1 = Math.min(N - 1, (int) Math.floor((camX + W) / ts));
        int ty0 = Math.max(0, (int) Math.floor(camY / ts)), ty1 = Math.min(N - 1, (int) Math.floor((camY + H) / ts));
        for (int ty = ty0; ty <= ty1; ty++)
            for (int tx = tx0; tx <= tx1; tx++) {
                int v = tile[ty * N + tx];
                float x = tx * ts, y = ty * ts;
                int h = hash(tx, ty);
                if (v == 0) {
                    box(wc, x, y, x + ts, y + ts, 0xFF22283B);
                    if (ty % 8 == 1 && tx % 8 >= 2) box(wc, x + ts * 0.25f, y - 1.5f * d, x + ts * 0.75f, y + 1.5f * d, 0xFFE0B83A);
                    if (tx % 8 == 1 && ty % 8 >= 2) box(wc, x - 1.5f * d, y + ts * 0.25f, x + 1.5f * d, y + ts * 0.75f, 0xFFE0B83A);
                } else if (v == 1) {
                    box(wc, x, y, x + ts, y + ts, 0xFF3C4260);
                    box(wc, x, y, x + ts, y + 2f * d, 0xFF4C5478);
                } else if (v == 3) {
                    box(wc, x, y, x + ts, y + ts, 0xFF1D5A35);
                    if ((h & 3) == 0) {
                        fillC(wc, x + ts * 0.5f, y + ts * 0.5f, 9f * d, 0xFF14401F);
                        fillC(wc, x + ts * 0.5f, y + ts * 0.45f, 6f * d, 0xFF2E8B4A);
                    }
                } else {
                    int roof = BUILD[hash(tx / 8, ty / 8) % BUILD.length];
                    box(wc, x, y, x + ts, y + ts, roof);
                    box(wc, x + 3f * d, y + 3f * d, x + ts - 3f * d, y + ts - 3f * d, shade(roof, 1.12f));
                    if ((h & 7) == 0) box(wc, x + 10f * d, y + 10f * d, x + 22f * d, y + 20f * d, shade(roof, 0.6f));
                    if (tileAt(tx, ty + 1) != 2) {
                        box(wc, x, y + ts - 14f * d, x + ts, y + ts, shade(roof, 0.5f));
                        box(wc, x + 6f * d, y + ts - 10f * d, x + 12f * d, y + ts - 4f * d, WIN[(h >> 3) & 3]);
                        box(wc, x + 22f * d, y + ts - 10f * d, x + 28f * d, y + ts - 4f * d, WIN[(h >> 5) & 3]);
                    }
                }
            }

        for (int i = 0; i < picks.size(); i++) {
            Pick pk = picks.get(i);
            if (pk.respawn > 0) continue;
            if (pk.x < camX - 20 * d || pk.x > camX + W + 20 * d || pk.y < camY - 20 * d || pk.y > camY + H + 20 * d) continue;
            float bob = sin(uiT * 5f + i) * 1.5f * d;
            if (pk.kind == 0) {
                fillC(wc, pk.x, pk.y + bob, 7f * d, OUTLINE);
                fillC(wc, pk.x, pk.y + bob, 5f * d, GOLD);
                fillC(wc, pk.x, pk.y + bob, 2f * d, 0xFFFFF3B0);
            } else {
                box(wc, pk.x - 8f * d, pk.y + bob - 8f * d, pk.x + 8f * d, pk.y + bob + 8f * d, OUTLINE);
                box(wc, pk.x - 6f * d, pk.y + bob - 6f * d, pk.x + 6f * d, pk.y + bob + 6f * d, 0xFFFFFFFF);
                box(wc, pk.x - 4f * d, pk.y + bob - 1.3f * d, pk.x + 4f * d, pk.y + bob + 1.3f * d, PINK);
                box(wc, pk.x - 1.3f * d, pk.y + bob - 4f * d, pk.x + 1.3f * d, pk.y + bob + 4f * d, PINK);
            }
        }
        if (hasObj) {
            float pr = ts * 0.55f + sin(uiT * 6f) * 3f * d;
            fillC(wc, objX, objY, ts * 0.9f, alpha(GOLD, 45));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(S * 1.5f);
            p.setColor(GOLD);
            wc.drawCircle(objX, objY, pr, p);
            p.setStyle(Paint.Style.FILL);
        }
        for (int i = 0; i < peds.size(); i++) {
            Ped pd = peds.get(i);
            drawPerson(wc, pd.x, pd.y, (float) Math.atan2(pd.vy, pd.vx), pd.color, 5f * d, false);
        }
        for (int i = 0; i < cars.size(); i++) {
            Car cr = cars.get(i);
            if (cr.x < camX - 40 * d || cr.x > camX + W + 40 * d || cr.y < camY - 40 * d || cr.y > camY + H + 40 * d) continue;
            drawCar(wc, cr, i == inCar);
        }
        for (int i = 0; i < thugs.size(); i++) {
            Thug t2 = thugs.get(i);
            float r = t2.boss ? 11f * d : 7f * d;
            drawPerson(wc, t2.x, t2.y, (float) Math.atan2(py - t2.y, px - t2.x), t2.boss ? 0xFFB05CFF : PINK, r, t2.stun > 0.2f);
            if (t2.boss) bar(wc, t2.x - 20f * d, t2.y - r - 12f * d, t2.x + 20f * d, t2.y - r - 7f * d, t2.hp / 14f, GOLD);
        }
        if (inCar < 0) {
            boolean blink = hurtCd > 0 && ((int) (hurtCd * 20f) & 1) == 0;
            if (!blink) drawPerson(wc, px, py, pang, CYAN, 7f * d, false);
            if (punchCd > 0.2f) fillC(wc, px + cos(pang) * 14f * d, py + sin(pang) * 14f * d, 4f * d, 0xFFFFFFFF);
        }
        if (hasObj) {
            float dx = objX - px, dy = objY - py;
            float dd = sqrt(dx * dx + dy * dy);
            if (dd > ts * 2f) {
                float a = (float) Math.atan2(dy, dx);
                float ax = px + cos(a) * 44f * d, ay = py + sin(a) * 44f * d;
                path.reset();
                path.moveTo(ax + cos(a) * 9f * d, ay + sin(a) * 9f * d);
                path.lineTo(ax + cos(a + 2.5f) * 7f * d, ay + sin(a + 2.5f) * 7f * d);
                path.lineTo(ax + cos(a - 2.5f) * 7f * d, ay + sin(a - 2.5f) * 7f * d);
                path.close();
                p.setStyle(Paint.Style.FILL);
                p.setColor(GOLD);
                wc.drawPath(path, p);
            }
        }
        wc.restore();
        // notte
        wc.drawRect(0, 0, W, H, alphaPaint(0x30060A24));
        pixEnd(c);

        drawHud(c);
    }

    private final Paint ap = new Paint();

    private Paint alphaPaint(int col) {
        ap.setStyle(Paint.Style.FILL);
        ap.setColor(col);
        return ap;
    }

    private void drawHud(Canvas c) {
        float m = 14f * d;
        float top = safeTop + 12f * d;
        float bw = W * 0.4f;
        bar(c, m, top, m + bw, top + 14f * d, hp / maxHp, hp / maxHp < 0.3f ? 0xFFFF3B3B : PINK);
        text(c, "VITA " + (int) Math.ceil(Math.max(0f, hp)), m + 6f * d, top + 11f * d, 10f * d, 0xFFFFFFFF, Paint.Align.LEFT, true);
        coinChip(c, W - m, top - 2f * d);

        // pannello missione
        String title = mIdx < MISSIONS.length ? "MISSIONE " + (mIdx + 1) + ": " + M_NAME[mIdx] : "TASSISTA LIBERO";
        float pw = W - 2 * m - 96f * d;
        box(c, m + 3f * d, top + 28f * d + 3f * d, m + pw + 3f * d, top + 82f * d + 3f * d, OUTLINE);
        box(c, m, top + 28f * d, m + pw, top + 82f * d, 0xDD161D3F);
        box(c, m, top + 28f * d, m + 4f * d, top + 82f * d, GOLD);
        text(c, title, m + 12f * d, top + 46f * d, 11f * d, GOLD, Paint.Align.LEFT, true);
        if (cur != null) {
            text(c, cur.txt, m + 12f * d, top + 63f * d, 10.5f * d, 0xFFFFFFFF, Paint.Align.LEFT, false);
            if (cur.time > 0) {
                float left = Math.max(0f, cur.time - stageT);
                text(c, "Tempo " + (int) Math.ceil(left) + "s", m + 12f * d, top + 77f * d, 10.5f * d,
                        left < 10f ? PINK : GREEN, Paint.Align.LEFT, true);
            } else if (cur.type == 2) {
                text(c, "Nemici rimasti: " + thugs.size(), m + 12f * d, top + 77f * d, 10.5f * d, PINK, Paint.Align.LEFT, true);
            } else if (mIdx >= MISSIONS.length && jobStage == 1) {
                text(c, "Corsa: +" + cur.reward + " $", m + 12f * d, top + 77f * d, 10.5f * d, GREEN, Paint.Align.LEFT, true);
            }
        }
        // minimappa
        box(c, mmDst.left - 3f * d, mmDst.top - 3f * d, mmDst.right + 3f * d, mmDst.bottom + 3f * d, OUTLINE);
        c.drawBitmap(mini, null, mmDst, mmP);
        float sx = (mmDst.right - mmDst.left) / (N * ts), sy = (mmDst.bottom - mmDst.top) / (N * ts);
        fillC(c, mmDst.left + px * sx, mmDst.top + py * sy, 3f * d, CYAN);
        if (hasObj) fillC(c, mmDst.left + objX * sx, mmDst.top + objY * sy, 3.2f * d, GOLD);
        for (int i = 0; i < thugs.size(); i++)
            fillC(c, mmDst.left + thugs.get(i).x * sx, mmDst.top + thugs.get(i).y * sy, 2f * d, PINK);

        joy.draw(c, p);
        if (inCar < 0) button(c, bAct, "PUGNO", PINK, true);
        if (inCar >= 0) button(c, bCar, "SCENDI", GREEN, true);
        else if (nearestCar() >= 0) button(c, bCar, "SALI", GREEN, true);

        for (int i = 0; i < fts.size(); i++) {
            FT f = fts.get(i);
            text(c, f.s, f.x, f.y, 16f * d, alpha(f.col, (int) (255 * Math.min(1f, f.life))), Paint.Align.CENTER, true);
        }
        if (dlg != null) drawDialog(c);
    }

    private void drawDialog(Canvas c) {
        dim(c, 0x66070A18);
        float m = 18f * d;
        float h = 128f * d;
        float y = H * 0.55f;
        RectF r = new RectF(m, y, W - m, y + h);
        panel(c, r, GOLD);
        int maxChars = Math.max(12, (int) ((W - 2 * m - 28f * d) / (12.5f * d * 0.6f)));
        String[] words = dlg.split(" ");
        StringBuilder line = new StringBuilder();
        float ly = y + 30f * d;
        for (int i = 0; i < words.length; i++) {
            if (line.length() > 0 && line.length() + 1 + words[i].length() > maxChars) {
                text(c, line.toString(), r.left + 14f * d, ly, 12.5f * d, 0xFFFFFFFF, Paint.Align.LEFT, false);
                ly += 20f * d;
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            line.append(words[i]);
        }
        if (line.length() > 0) text(c, line.toString(), r.left + 14f * d, ly, 12.5f * d, 0xFFFFFFFF, Paint.Align.LEFT, false);
        text(c, "tocca per continuare", r.right - 12f * d, r.bottom - 10f * d, 10f * d,
                alpha(GOLD, 160 + (int) (90 * sin(uiT * 5f))), Paint.Align.RIGHT, true);
    }

    // ---------- input ----------
    @Override
    protected void touch(MotionEvent e) {
        int act = e.getActionMasked();
        int idx = e.getActionIndex();
        float x = e.getX(idx), y = e.getY(idx);
        if (dlg != null) {
            if (act == MotionEvent.ACTION_UP) dlg = null;
            return;
        }
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
            if (inCar < 0 && hit(bAct, x, y)) doPunch();
            else if ((inCar >= 0 || nearestCar() >= 0) && hit(bCar, x, y)) enterExit();
            else if (!joy.active && x < W * 0.62f) joy.down(e.getPointerId(idx), x, y);
        } else {
            joy.onEvent(e);
        }
    }

    @Override
    protected void paused() {
        joy.up();
    }
}
