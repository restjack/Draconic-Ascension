package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveSides;

/**
 * #296: the sample state of the Weave I/O screen export shots ({@code weave_io_items}, {@code weave_io_redstone},
 * {@code weave_io_energy} from #327), in the format {@code WeaveTile.screenState} sends. A Draconic I/O with a Chest on
 * its north side sending items in on red, a Redstone Lamp on its top taking the blue channel's power, and a Draconic
 * Compact Energy Core on its south side sending energy in on magenta (the Draconic rate, "1,280,000 RF/10 ticks", the
 * longest a non-Creative I/O shows); the other three sides touch air. Further away on the network a Furnace takes the
 * red items, a Lever gives the blue power and a Wyvern Compact Energy Core takes the energy. No threads, so the side
 * list shows its "Threads 0/8" footer (#285). No Minecraft classes, so it is unit tested.
 */
final class WeaveIoShotData {
    private WeaveIoShotData() {}

    static final int TIER = 2, X = 128, Y = 64, Z = -330;
    /** Sides in {@code Direction} order: down, up, north, south, west, east. */
    static final int DOWN = 0, UP = 1, NORTH = 2, SOUTH = 3;
    /** Dyes: red, blue and magenta, the first three colours a crystal gets ({@link WeaveLogic#ORDER}). */
    static final int RED = 14, BLUE = 11, MAGENTA = 13;
    static final String CHEST = "block.minecraft.chest", LAMP = "block.minecraft.redstone_lamp",
            FURNACE = "block.minecraft.furnace", LEVER = "block.minecraft.lever",
            CORE = "block.draconicascension.draconic_compact_energy_core", TAKER = "block.draconicascension.wyvern_compact_energy_core";
    /** The power on the blue channel (the Lever gives 15; the lamp side passes it on as it is). */
    static final int POWER = 15;
    /** Items the Chest side moved in the last second. */
    static final int MOVED = 16;
    /** #327: energy the core side moved in the last second (two moves at the Draconic rate). */
    static final int ENERGY_MOVED = WeaveLogic.ENERGY_PER_MOVE[TIER] * WeaveSides.MOVES_PER_SECOND;

    static JsonObject state() {
        WeaveLogic.Tuning u = WeaveLogic.DEFAULT;
        JsonObject o = new JsonObject();
        o.addProperty("x", X);
        o.addProperty("y", Y);
        o.addProperty("z", Z);
        o.addProperty("t", TIER);
        o.addProperty("io", true);
        o.addProperty("tap", -1);
        o.addProperty("edit", true);
        o.addProperty("lock", false);
        o.addProperty("own", true);
        o.addProperty("owner", "Player");
        o.addProperty("all", true);
        o.addProperty("name", "Sorting room");
        o.addProperty("links", 1);
        o.addProperty("pair", false);
        o.addProperty("lmax", u.links()[TIER]);
        o.addProperty("range", u.range()[TIER]);
        o.addProperty("net", 3);
        o.addProperty("cols", u.colours()[TIER]);
        o.addProperty("rmax", u.remotes()[TIER]);
        o.addProperty("rrange", u.remoteRange()[TIER]);
        o.addProperty("cmp", RED);
        o.addProperty("epm", WeaveLogic.energyPerMove(WeaveLogic.ENERGY_PER_MOVE, TIER, false));
        o.add("lk", new JsonArray());
        o.add("cards", new JsonArray());
        JsonArray sd = new JsonArray();
        for (int i = 0; i < 6; i++) {
            JsonObject side = new JsonObject();
            String block = i == NORTH ? CHEST : i == UP ? LAMP : i == SOUTH ? CORE : "";
            side.addProperty("b", block);
            // what the block can take part in (WeaveTile.canBits): a Chest items; the core energy; a lamp (a solid block)
            // and air redstone
            side.addProperty("can", i == NORTH ? 1 << WeaveSides.ITEMS : i == SOUTH ? 1 << WeaveSides.ENERGY : 1 << WeaveSides.REDSTONE);
            JsonArray types = new JsonArray();
            for (int t = 0; t < WeaveSides.TYPES; t++) {
                boolean items = i == NORTH && t == WeaveSides.ITEMS, red = i == UP && t == WeaveSides.REDSTONE,
                        energy = i == SOUTH && t == WeaveSides.ENERGY;
                JsonObject ty = new JsonObject();
                ty.addProperty("m", items || energy ? WeaveSides.MODE_IN : red ? WeaveSides.MODE_OUT : WeaveSides.OFF);
                ty.addProperty("set", items || red || energy);
                ty.addProperty("face", i ^ 1); // the face the side touches
                ty.add("in", dir(items || energy, energy ? MAGENTA : RED, t != WeaveSides.REDSTONE, items ? MOVED : energy ? ENERGY_MOVED : 0));
                ty.add("out", dir(red, BLUE, t != WeaveSides.REDSTONE, red ? POWER : 0));
                types.add(ty);
            }
            side.add("t", types);
            sd.add(side);
        }
        o.add("sd", sd);
        o.addProperty("tspeed", u.threadSpeed());
        JsonArray use = new JsonArray();
        use.add(use(RED, false, "item", CHEST, true, MOVED));
        use.add(use(RED, true, "item", FURNACE, false, 0)); // a taking end shows no number, as in WeaveTile
        use.add(use(BLUE, true, "redstone", LAMP, true, POWER));
        use.add(use(BLUE, false, "redstone", LEVER, false, POWER));
        use.add(use(MAGENTA, false, "energy", CORE, true, ENERGY_MOVED));
        use.add(use(MAGENTA, true, "energy", TAKER, false, 0));
        o.add("use", use);
        JsonArray ch = new JsonArray(), cn = new JsonArray();
        for (int i = 0; i < 16; i++) {
            ch.add(i == BLUE ? POWER : 0);
            cn.add(i == RED ? "Ore to smelt" : i == BLUE ? "Lights" : i == MAGENTA ? "Spare power" : "");
        }
        o.add("ch", ch);
        o.add("cn", cn);
        o.addProperty("bind", false);
        return o;
    }

    /**
     * #351: the saved designs on the viewer's Crystal Binder ({@code weave_io_settings_designs},
     * {@code weave_io_saved_designs}): name, block, sides, threads. Five of eight; the second name is the longest a name
     * may be ({@code WeaveDesignCard.NAME_MAX}), so a cut would show.
     */
    static final Object[][] DESIGNS = {
            {"Ore smelting", "block.draconicascension.draconic_weave_io", 3, 0},
            {"Nether ore sorting floor", "block.draconicascension.draconic_weave_io", 4, 2},
            {"Mob farm drop-off", "block.draconicascension.wyvern_weave_io", 2, 1},
            {"Lights and power", "block.draconicascension.draconic_weave_tap", 1, 0},
            {"Furnace bank", "block.draconicascension.draconic_weave_io", 6, 4}};
    /** #351: the row the Saved designs shot picks (the longest name, in the name box too). */
    static final int PICKED = 1;

    /**
     * #351: {@link #state()} for a viewer with a Crystal Binder that holds a copy of the first saved design ("Ore
     * smelting", the Design row's line) and the {@link #DESIGNS} list, carrying a blank and a written Weave Design Card
     * (so To card and From card are usable), as {@code WeaveTile.screenState} sends it.
     */
    static JsonObject designState() {
        JsonObject o = state();
        o.addProperty("bind", true);
        JsonObject dz = new JsonObject();
        dz.addProperty("n", (String) DESIGNS[0][0]);
        dz.addProperty("card", false);
        dz.addProperty("b", (String) DESIGNS[0][1]);
        dz.addProperty("ns", (int) DESIGNS[0][2]);
        dz.addProperty("nt", (int) DESIGNS[0][3]);
        dz.addProperty("keep", false);
        o.add("dz", dz);
        JsonArray dl = new JsonArray();
        for (Object[] d : DESIGNS) {
            JsonObject r = new JsonObject();
            r.addProperty("dn", (String) d[0]);
            r.addProperty("b", (String) d[1]);
            r.addProperty("ns", (int) d[2]);
            r.addProperty("nt", (int) d[3]);
            dl.add(r);
        }
        o.add("dl", dl);
        o.addProperty("cw", true);
        o.addProperty("cb", true);
        return o;
    }

    /**
     * #491: the Weave Tap shot ({@code weave_tap}): the same Draconic crystal as a Tap facing the Chest (north), so only
     * that side is set; the lamp and the energy core are not there. A Tap sends {@code "io": true} like an I/O (so it has
     * the Control tab) and its facing side as {@code "tap"}. The network's far ends (the Furnace) stay.
     */
    static JsonObject tapState() {
        JsonObject o = state();
        o.addProperty("tap", NORTH);
        o.addProperty("name", "Furnace stack");
        JsonArray sd = o.getAsJsonArray("sd");
        for (int i = 0; i < 6; i++) {
            if (i == NORTH) continue;
            JsonObject side = sd.get(i).getAsJsonObject();
            side.addProperty("b", "");
            side.addProperty("can", 1 << WeaveSides.REDSTONE);
            for (var e : side.getAsJsonArray("t")) {
                JsonObject ty = e.getAsJsonObject();
                ty.addProperty("m", WeaveSides.OFF);
                ty.addProperty("set", false);
                for (String d : new String[]{"in", "out"}) {
                    ty.getAsJsonObject(d).addProperty("on", false);
                    ty.getAsJsonObject(d).addProperty("v", 0);
                }
            }
        }
        JsonArray use = new JsonArray();
        for (var e : o.getAsJsonArray("use"))
            if (e.getAsJsonObject().get("c").getAsInt() == RED) use.add(e);
        o.add("use", use);
        return o;
    }

    /** One direction of a side's type, as {@code WeaveTile.dirJson} writes it. */
    private static JsonObject dir(boolean on, int colour, boolean moves, int value) {
        JsonObject c = new JsonObject();
        c.addProperty("on", on);
        c.addProperty("c", colour);
        c.addProperty("inv", false);
        c.addProperty("th", 0);
        c.addProperty("tog", false);
        c.addProperty("pu", 0);
        c.addProperty("de", 0);
        c.addProperty("pw", WeaveSides.POWER_SAME);
        c.addProperty("sp", WeaveSides.MAX);
        c.addProperty("v", on ? value : 0);
        c.addProperty("held", false);
        c.addProperty("broken", false);
        c.addProperty("prot", false);
        c.addProperty("lone", false);
        c.addProperty("vblock", false);
        if (moves) {
            c.addProperty("pr", 0);
            c.addProperty("rr", false);
            c.addProperty("keep", false);
            c.addProperty("sk", 64);
            c.addProperty("fmo", 0);
            c.add("fl", new JsonArray());
        }
        return c;
    }

    /** One end on the network ({@code WeaveTile.screenState}'s "use" list). */
    private static JsonObject use(int colour, boolean out, String kind, String block, boolean here, int value) {
        JsonObject e = new JsonObject();
        e.addProperty("c", colour);
        e.addProperty("o", out);
        e.addProperty("k", kind);
        e.addProperty("b", block);
        e.addProperty("h", here);
        e.addProperty("w", false);
        e.addProperty("v", value);
        e.addProperty("bad", false);
        return e;
    }
}
