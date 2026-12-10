package dev.restjack.draconicascension.tank.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.tank.TankLogic;

/**
 * The sample view the Rift Tank's screen export shots are fed ({@link TankShots}), in the same shape as
 * TankTile.buildView. #258: every number comes from {@link TankLogic#DEFAULT} for the tier (slots, mB per slot, side
 * rate, card slots, OP pool, XP), so a shot never shows what the tier can't hold. Plain Java (Gson only), so
 * {@code TankShotDataTest} checks it.
 */
final class TankShotData {
    private TankShotData() {}

    /** The tier the shots show (Draconic: 8 slots, more than the Fluids page shows, so the list scrolls). */
    static final int TIER = TankLogic.DRACONIC;

    /** A tank on "Main Store" (or on no channel), at {@code tier}, two fluids, a Fluid Filter card. */
    static JsonObject view(int tier, boolean linked) {
        TankLogic.Tuning u = TankLogic.DEFAULT;
        int t = TankLogic.tier(tier), maxRate = u.maxRate()[t];
        long cap = u.capacity(t), opCap = u.buffer()[t];
        JsonObject o = new JsonObject();
        o.add("key", ints(14, 4, 11));
        o.addProperty("sc", 1);
        o.addProperty("tier", t);
        o.addProperty("own", "Player");
        o.addProperty("name", linked ? "Main Store" : "");
        o.addProperty("lk", linked);
        o.addProperty("st", linked ? TankLogic.ST_READY : TankLogic.ST_NOT_LINKED);
        o.addProperty("op", opCap * 2 / 5);
        o.addProperty("opcap", opCap);
        o.addProperty("mode", 0);
        o.addProperty("cmp", 0);
        o.addProperty("show", 0);
        o.addProperty("sig", 9);
        o.addProperty("unit", TankLogic.UNIT_B);
        o.addProperty("pick", 1);
        o.addProperty("slosh", true);
        o.addProperty("beam", false);
        o.addProperty("crosses", u.crosses(t));
        o.addProperty("cost", Math.max(0, u.crossCost()[t]));
        o.addProperty("cards", u.cardSlots()[t]);
        o.addProperty("maxrate", maxRate);
        o.addProperty("msg", "");
        o.add("sides", ints(1, 2, 0, 0, 3, 0));
        o.add("rates", ints(TankLogic.rate(maxRate / 2, maxRate), TankLogic.rate(maxRate / 2, maxRate), TankLogic.rate(0, maxRate),
                TankLogic.rate(0, maxRate), TankLogic.rate(maxRate / 4, maxRate), TankLogic.rate(0, maxRate)));
        JsonArray sfl = new JsonArray();
        for (int i = 0; i < 6; i++) sfl.add(i == 1 ? "minecraft:lava" : "");
        o.add("sfl", sfl);
        JsonArray kinds = new JsonArray();
        for (int j = 0; j < 4; j++) kinds.add(j == 0 ? "filter" : "");
        o.add("kinds", kinds);
        JsonObject filter = new JsonObject();
        filter.addProperty("allow", true);
        JsonArray list = new JsonArray();
        list.add("minecraft:water");
        list.add("minecraft:lava");
        filter.add("list", list);
        o.add("filter", filter);
        if (!linked) return o;
        o.addProperty("cap", cap);
        o.addProperty("away", 0);
        o.addProperty("home", true);
        o.addProperty("members", 3);
        long xpCap = TankLogic.xpCap(u, t);
        o.addProperty("xp", xpCap / 8);
        o.addProperty("xpcap", xpCap);
        o.addProperty("xpl", false);
        int n = u.fluids(t);
        JsonArray slots = new JsonArray();
        JsonArray hist = new JsonArray();
        for (int i = 0; i < n; i++) {
            long a = switch (i) {
                case 0 -> cap * 71 / 100; // water, filling
                case 1 -> cap * 38 / 100; // lava, draining
                default -> 0;
            };
            String fluid = i == 0 ? "minecraft:water" : i == 1 ? "minecraft:lava" : null;
            slots.add(slot(fluid, a, i == 1 ? "minecraft:lava" : null, i == 1 ? TankLogic.VOID : i == 2 ? TankLogic.SPILL : TankLogic.STOP,
                    i == 0 ? maxRate / 50 : i == 1 ? -maxRate / 100 : 0));
            int from = i == 0 ? 50 : i == 1 ? 60 : 0, to = (int) TankLogic.percent(a, cap);
            JsonArray row = new JsonArray();
            for (int j = 0; j < TankLogic.SAMPLES; j++) row.add(from + (to - from) * j / (TankLogic.SAMPLES - 1));
            hist.add(row);
        }
        o.add("slots", slots);
        o.add("spill", ints(14, -1, -1));
        o.addProperty("al", true);
        o.addProperty("ab", true);
        o.addProperty("apct", 90);
        o.add("hist", hist);
        return o;
    }

    private static JsonObject slot(String fluid, long amount, String lock, int overflow, long rate) {
        JsonObject r = new JsonObject();
        if (fluid != null && amount > 0) r.addProperty("f", fluid);
        r.addProperty("a", amount);
        if (lock != null) r.addProperty("lk", lock);
        r.addProperty("of", overflow);
        r.addProperty("r", rate);
        return r;
    }

    private static JsonArray ints(int... v) {
        JsonArray a = new JsonArray();
        for (int i : v) a.add(i);
        return a;
    }
}
