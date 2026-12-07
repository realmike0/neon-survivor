package com.neon.survivor;

import android.content.Context;
import android.content.SharedPreferences;

public final class Store {
    private static SharedPreferences sp;

    public static final String[] ITEM_NAME = {
            "Sciarpa del tifoso", "Pugni d'acciaio", "Scarpini dorati", "Cuore di campione",
            "Amuleto fortunato", "Giubbotto antiurto", "Skate turbo", "Megafono"};
    public static final String[] ITEM_DESC = {
            "+10% vincita scommesse", "+1 danno nelle risse", "+15% velocità a piedi (stadio)",
            "+30 vita (stadio e città)", "+20% monete guadagnate", "-30% danni in città",
            "+25% velocità a piedi (città)", "Il tifo si carica più in fretta"};
    public static final int[] ITEM_PRICE = {400, 500, 450, 600, 800, 550, 450, 350};

    private Store() {
    }

    public static void init(Context c) {
        sp = c.getSharedPreferences("hub", Context.MODE_PRIVATE);
        if (!sp.contains("coins")) sp.edit().putInt("coins", 300).apply();
    }

    public static int coins() {
        return sp == null ? 0 : sp.getInt("coins", 0);
    }

    public static void addCoins(int n) {
        if (sp == null) return;
        if (n > 0 && has(4)) n = Math.round(n * 1.2f);
        int v = Math.max(0, coins() + n);
        sp.edit().putInt("coins", v).apply();
    }

    public static boolean has(int item) {
        return sp != null && ((sp.getInt("items", 0) >> item) & 1) != 0;
    }

    public static void give(int item) {
        if (sp == null) return;
        sp.edit().putInt("items", sp.getInt("items", 0) | (1 << item)).apply();
    }

    public static boolean buy(int item) {
        if (has(item) || coins() < ITEM_PRICE[item]) return false;
        addCoinsRaw(-ITEM_PRICE[item]);
        give(item);
        return true;
    }

    private static void addCoinsRaw(int n) {
        sp.edit().putInt("coins", Math.max(0, coins() + n)).apply();
    }

    public static int best(String k) {
        return sp == null ? 0 : sp.getInt("b_" + k, 0);
    }

    public static void setBest(String k, int v) {
        if (sp != null && v > best(k)) sp.edit().putInt("b_" + k, v).apply();
    }

    /** Regala un oggetto non ancora posseduto; ritorna l'indice oppure -1. */
    public static int randomUnownedItem(java.util.Random r) {
        int[] free = new int[ITEM_NAME.length];
        int n = 0;
        for (int i = 0; i < ITEM_NAME.length; i++) if (!has(i)) free[n++] = i;
        if (n == 0) return -1;
        int it = free[r.nextInt(n)];
        give(it);
        return it;
    }
}
