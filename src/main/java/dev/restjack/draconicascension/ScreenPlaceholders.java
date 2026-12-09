package dev.restjack.draconicascension;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.riftmagnet.MagnetLogic;
import dev.restjack.draconicascension.ward.WardLogic;

/**
 * #172: the stand-in states screens show until the server's first reply. A screen's hover and paint code may run
 * before that reply, so each stand-in holds every key that code reads without a {@code has} check (the Ward Crystal
 * map crashed on a hover because its stand-in had no {@code cx} / {@code cz}). Plain Java (Gson only), so
 * {@code ScreenPlaceholdersTest} can build each one and check it against the keys its screen reads.
 */
public final class ScreenPlaceholders {
    private ScreenPlaceholders() {}

    /** Ward Crystal: chunk and block offset from the block's position, so the map hover has a centre. */
    public static JsonObject ward(int tier, int x, int z) {
        JsonObject o = new JsonObject();
        o.addProperty("t", tier);
        for (String k : new String[]{"e", "m", "draw", "total", "srv", "links", "in"}) o.addProperty(k, 0L);
        o.addProperty("st", WardLogic.RUN);
        o.addProperty("opts", WardLogic.DEFAULT_OPTS);
        for (String k : new String[]{"list", "red", "share", "refused"}) o.addProperty(k, 0);
        o.addProperty("units", 1.0);
        o.addProperty("sig", false);
        o.addProperty("lock", false);
        o.addProperty("edit", false);
        o.addProperty("owner", "");
        o.addProperty("cx", x >> 4);
        o.addProperty("cz", z >> 4);
        o.addProperty("bx", x & 15);
        o.addProperty("bz", z & 15);
        for (String k : new String[]{"w", "ld", "mobs", "cr", "mr", "spark"}) o.add(k, new JsonArray());
        JsonObject lf = new JsonObject();
        for (String k : new String[]{"oxyok", "foodok"}) lf.addProperty(k, true);
        for (String k : new String[]{"oxyop", "foodop", "foodp", "foodmax", "aired", "fed"}) lf.addProperty(k, 0L);
        o.add("life", lf);
        return o;
    }

    /** Field Crystal; controls stay inert until the first reply. */
    public static JsonObject fieldCrystal(int tier) {
        JsonObject o = new JsonObject();
        o.addProperty("t", tier);
        o.addProperty("e", 0L);
        o.addProperty("m", FieldLogic.capacity(tier));
        o.add("rad", zeros(3));
        o.add("off", zeros(3));
        o.addProperty("mode", 0);
        o.addProperty("def", FieldLogic.perMachineMax(tier));
        o.addProperty("red", 0);
        o.addProperty("sig", false);
        o.addProperty("area", false);
        o.addProperty("arcs", false);
        o.addProperty("links", 0);
        o.addProperty("found", 0);
        o.addProperty("powered", 0);
        o.addProperty("tkn", 0);
        o.addProperty("tkmax", 0);
        o.addProperty("owner", ""); // #172: the "locked" status line reads it
        o.add("list", new JsonArray());
        return o;
    }

    /** Compact Energy Core: six sides (the side picker reads them by face). */
    public static JsonObject compactCore() {
        JsonObject o = new JsonObject();
        o.addProperty("t", 0);
        o.addProperty("e", 0L);
        o.addProperty("m", 1L);
        o.add("sides", zeros(6));
        o.add("near", blanks(6));
        o.add("chans", new JsonArray());
        o.addProperty("edit", true);
        return o;
    }

    /** Rift Magnet: six push sides, the area boxes. */
    public static JsonObject magnet() {
        JsonObject o = new JsonObject();
        o.addProperty("t", MagnetLogic.WYVERN);
        o.addProperty("m", 1L);
        o.add("rad", zeros(3));
        o.add("off", zeros(3));
        o.addProperty("rmax", 8);
        o.addProperty("state", "off");
        JsonArray push = new JsonArray();
        for (int i = 0; i < 6; i++) push.add(false);
        o.add("push", push);
        o.add("near", blanks(6));
        o.add("filter", new JsonArray());
        o.add("chans", new JsonArray());
        return o;
    }

    /** Dislocator Pedestal (every page and the wheel). */
    public static JsonObject pedestal() {
        JsonObject o = new JsonObject();
        o.addProperty("e", 0L);
        o.addProperty("m", 1L);
        o.add("slots", new JsonArray());
        o.add("spots", new JsonArray());
        o.add("chans", new JsonArray());
        o.addProperty("edit", true);
        o.addProperty("use", true);
        o.addProperty("access", 1);
        o.addProperty("pets", true);
        return o;
    }

    /** Rift Sensor. */
    public static JsonObject sensor() {
        JsonObject o = new JsonObject();
        o.addProperty("t", 0);
        o.addProperty("w", 0);
        o.addProperty("r", 8);
        o.addProperty("rmax", 8);
        o.addProperty("iv", 20);
        o.addProperty("ivmin", 20);
        o.addProperty("from", 6);
        o.addProperty("to", 18);
        o.addProperty("con", 1);
        o.addProperty("cfull", 15);
        o.addProperty("st", "running");
        o.add("filter", new JsonArray());
        o.add("seen", new JsonArray());
        o.addProperty("edit", true);
        o.addProperty("all", true);
        return o;
    }

    /** Dislocator Tablet (every page and the wheel). */
    public static JsonObject tablet() {
        JsonObject o = new JsonObject();
        o.addProperty("e", 0L);
        o.addProperty("m", 1L);
        o.add("open", new JsonArray());
        o.addProperty("autosync", true);
        o.addProperty("confirm", true);
        o.addProperty("pets", true);
        o.addProperty("petsok", true);
        o.addProperty("max", 1);
        return o;
    }

    /**
     * Crystal Weave: 16 dye channels; {@code compare} is the dye the compare view starts on. #187: the six sides ("sd")
     * and the wireless cards come with the first reply (the screen checks them).
     */
    public static JsonObject weave(int compare) {
        JsonObject o = new JsonObject();
        o.add("sd", new JsonArray());
        o.add("cards", new JsonArray());
        o.add("lk", new JsonArray());
        o.add("use", new JsonArray());
        o.add("ch", zeros(16));
        o.add("cn", blanks(16));
        o.addProperty("cols", 4);
        o.addProperty("rmax", 2);
        o.addProperty("edit", true);
        o.addProperty("cmp", compare);
        return o;
    }

    /**
     * #173: Rift Crystal screen. Empty on purpose: every read in {@code RiftScreen} goes
     * through a helper that checks the key first ({@code l}, {@code i}, {@code b}, {@code t}, {@code a}, {@code tu}),
     * and its kind and tier come from the block until the first reply.
     */
    public static JsonObject rift() {
        return new JsonObject();
    }

    private static JsonArray zeros(int n) {
        JsonArray a = new JsonArray();
        for (int i = 0; i < n; i++) a.add(0);
        return a;
    }

    private static JsonArray blanks(int n) {
        JsonArray a = new JsonArray();
        for (int i = 0; i < n; i++) a.add("");
        return a;
    }
}
