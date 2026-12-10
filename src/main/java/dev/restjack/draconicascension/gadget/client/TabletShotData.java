package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.tablet.TabletLogic;
import dev.restjack.draconicascension.tablet.TabletService;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The sample state the Portal Tablet's screen export shots are fed ({@link TabletShots}), in the format
 * {@code TabletService.state} sends. #258: the numbers come from {@link TabletLogic.Tuning#DEFAULT} for the tier (charge
 * inside the tier's capacity, the real cooldown, portals at once, active points), and each point's refusal from
 * {@link TabletLogic#why}, so a cooldown shot's cards say the cooldown too. Gson and plain logic only
 * ({@code TabletShotDataTest}).
 */
final class TabletShotData {
    private TabletShotData() {}

    static final String TID = UUID.nameUUIDFromBytes("tablet".getBytes()).toString();
    private static final TabletLogic.Tuning T = TabletLogic.Tuning.DEFAULT;
    private static final String OW = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";

    /** The charge a shot shows: about two thirds of the tier's capacity (21.5M of 32M at Draconic). */
    static long charge(int tier) {
        return TabletLogic.capacity(T, tier) * 43 / 64;
    }

    /** Cooldown left in the cooldown shot: two thirds of the real cooldown (10 s of 15 s by default). */
    static long cooldownShown() {
        return T.cooldownTicks() * 2L / 3;
    }

    record Sample(String name, int x, int y, int z, String dim, long used, boolean fav, String icon) {}

    static final Sample[] POINTS = {
            new Sample("Main Base", 420, 70, -120, OW, 3_600_000L, true, ""),
            new Sample("Farm", 900, 64, 300, OW, 86_400_000L, true, "minecraft:wheat"),
            new Sample("Nether Hub", 60, 70, -40, NETHER, 7_200_000L, true, ""),
            new Sample("Mine", -1500, 12, 800, OW, -1, false, "minecraft:diamond_pickaxe"),
            new Sample("Birch Forest", 2300, 80, -2100, OW, 600_000L, true, ""),
            new Sample("End City", 1200, 90, 400, END, 3 * 86_400_000L, true, ""),
            new Sample("Village", -300, 68, -900, OW, -1, true, "minecraft:bell"),
            new Sample("Ocean Monument", 4100, 40, 2200, OW, 14 * 86_400_000L, true, ""),
            new Sample("Spawner", 120, 30, -510, OW, 120_000L, true, "minecraft:spawner"),
            new Sample("Bastion", -400, 50, 700, NETHER, -1, true, ""),
            new Sample("Witch Hut", 2800, 63, 3100, OW, -1, true, ""),
            new Sample("Desert Temple", -2200, 64, -300, OW, -1, false, ""),
    };

    private static JsonObject point(Sample p, int tier, boolean active, boolean home, boolean favs, long cd, long stored) {
        boolean cross = !p.dim().equals(OW);
        long dist = cross ? -1 : Math.round(Math.hypot(p.x() - 116, p.z() + 330));
        long cost = (50_000 + 25 * Math.max(0, dist < 0 ? Math.round(Math.hypot(p.x(), p.z())) : dist)) * (cross ? 4 : 1);
        JsonObject j = new JsonObject();
        j.addProperty("id", UUID.nameUUIDFromBytes(p.name().getBytes()).toString());
        j.addProperty("n", p.name());
        j.addProperty("d", p.dim());
        j.addProperty("px", p.x());
        j.addProperty("py", p.y());
        j.addProperty("pz", p.z());
        j.addProperty("c", cost);
        j.addProperty("fav", favs && p.fav());
        j.addProperty("ped", false);
        j.addProperty("ic", p.icon().isEmpty() ? PedestalList.defaultIcon(p.dim(), -1) : p.icon());
        j.addProperty("ica", p.icon().isEmpty());
        j.addProperty("u", p.used());
        j.addProperty("dist", dist);
        j.addProperty("far", PedestalList.far(OW, 116, -330, p.dim(), p.x(), p.z(), Math.max(0, dist)));
        j.addProperty("act", active);
        j.addProperty("home", home);
        // #258: the server's own refusal order (cooldown included), with no portal open yet so the cards stay readable
        String why = TabletLogic.why(T, tier, TabletLogic.NORMAL, active, cross, cd, 0, stored, cost);
        if (why != null) j.addProperty("why", why);
        return j;
    }

    static JsonObject state(int tier, int tab, boolean favs) {
        return state(tier, tab, favs, 0);
    }

    /** The state at {@code tier}; {@code cd}: ticks of cooldown left (0 = ready). */
    static JsonObject state(int tier, int tab, boolean favs, long cd) {
        int max = TabletLogic.activeMax(T, tier);
        long stored = charge(tier);
        JsonObject o = new JsonObject();
        o.addProperty("tid", TID);
        o.addProperty("t", tier);
        o.addProperty("e", stored);
        o.addProperty("m", TabletLogic.capacity(T, tier));
        o.addProperty("cd", cd);
        o.addProperty("cdmax", T.cooldownTicks());
        o.addProperty("max", TabletLogic.portalsAtOnce(T, tier));
        o.addProperty("worn", "worn");
        o.addProperty("curios", true);
        o.addProperty("enabled", true);
        o.addProperty("cross", TabletLogic.crossDim(T, tier));
        o.addProperty("recall", TabletLogic.recall(T, tier));
        o.addProperty("party", TabletLogic.party(T, tier));
        o.addProperty("secs", T.openTicks() / 20);
        o.addProperty("psecs", T.partyOpenTicks() / 20);
        o.addProperty("pmult", T.partyCostMultiplier());
        o.addProperty("xm", 4.0);
        JsonArray open = new JsonArray();
        JsonObject op = new JsonObject();
        op.addProperty("id", 1);
        op.addProperty("n", "Farm");
        op.addProperty("st", 1);
        op.addProperty("left", 7);
        op.addProperty("party", false);
        op.addProperty("p", "");
        open.add(op);
        o.add("open", open);
        int act = max == 0 ? POINTS.length : Math.min(max, POINTS.length);
        o.addProperty("act", act);
        o.addProperty("actMax", max);
        o.addProperty("np", POINTS.length);
        o.addProperty("home", UUID.nameUUIDFromBytes(POINTS[0].name().getBytes()).toString());
        o.addProperty("homeVia", "point");
        JsonObject rec = new JsonObject();
        rec.addProperty("n", "Main Base");
        rec.addProperty("d", OW);
        rec.addProperty("px", 420);
        rec.addProperty("py", 70);
        rec.addProperty("pz", -120);
        rec.addProperty("c", 59_200L);
        rec.addProperty("far", "370");
        String recWhy = TabletLogic.why(T, tier, TabletLogic.RECALL, true, false, cd, 0, stored, 59_200L);
        if (recWhy != null) rec.addProperty("why", recWhy);
        o.add("rec", rec);
        JsonObject link = new JsonObject();
        link.addProperty("n", "Hall");
        link.addProperty("owner", "Player");
        link.addProperty("tier", 1);
        link.addProperty("d", OW);
        link.addProperty("px", 116);
        link.addProperty("pz", -330);
        link.addProperty("edit", true);
        link.addProperty("placed", true);
        link.addProperty("np", 9);
        o.add("link", link);
        o.addProperty("syncedAgo", 120_000L);
        o.addProperty("autosync", true);
        o.addProperty("confirm", true);
        o.addProperty("pets", true);
        o.addProperty("petsok", true);
        o.addProperty("holder", "Player");
        JsonObject back = new JsonObject();
        back.addProperty("d", OW);
        back.addProperty("px", 300);
        back.addProperty("py", 66);
        back.addProperty("pz", -50);
        back.addProperty("c", 55_200L);
        back.addProperty("far", "190");
        String backWhy = TabletLogic.why(T, tier, TabletLogic.BACK, true, false, cd, 0, stored, 55_200L);
        if (backWhy != null) back.addProperty("why", backWhy);
        o.add("back", back);
        JsonObject here = new JsonObject();
        here.addProperty("d", OW);
        here.addProperty("x", 412);
        here.addProperty("y", 64);
        here.addProperty("z", -96);
        here.addProperty("biome", "minecraft:birch_forest");
        o.add("here", here);
        List<JsonObject> rows = new ArrayList<>();
        for (int k = 0; k < POINTS.length; k++) rows.add(point(POINTS[k], tier, max == 0 || k < max, k == 0, favs, cd, stored));
        if (tab == TabletService.TAB_POINTS) {
            JsonArray lib = new JsonArray();
            List<JsonObject> sorted = new ArrayList<>(rows);
            sorted.sort((a, b) -> a.get("fav").getAsBoolean() != b.get("fav").getAsBoolean() ? (a.get("fav").getAsBoolean() ? -1 : 1)
                    : a.get("n").getAsString().compareToIgnoreCase(b.get("n").getAsString()));
            for (JsonObject r : sorted) lib.add(r);
            o.add("lib", lib);
            o.addProperty("nf", POINTS.length);
            o.addProperty("pg", 0);
        }
        JsonArray wheel = new JsonArray();
        List<JsonObject> act0 = new ArrayList<>();
        for (JsonObject r : rows) if (r.get("act").getAsBoolean()) act0.add(r);
        List<JsonObject> favRows = new ArrayList<>();
        for (JsonObject r : act0) if (r.get("fav").getAsBoolean()) favRows.add(r);
        for (JsonObject r : favRows.isEmpty() ? act0 : favRows) wheel.add(r);
        o.add("wheel", wheel);
        o.add("sel", rows.get(0));
        return o;
    }
}
