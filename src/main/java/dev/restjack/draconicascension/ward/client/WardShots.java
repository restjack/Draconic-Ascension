package dev.restjack.draconicascension.ward.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SidePanel;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.ward.WardCrystals;
import dev.restjack.draconicascension.ward.WardLife;
import dev.restjack.draconicascension.ward.WardLogic;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.MapColor;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.function.Supplier;

/**
 * Dev screen export (see {@link ScreenExport}): the Ward Crystal screen on a sample Draconic crystal, one shot per page.
 * State goes in through receive() in WardCrystalTile.mapState / screenState / wardList format. The map needs no world:
 * terrain arrives as packed vanilla map colours, so the sample paints its own (river, forest, hills, an unloaded corner).
 */
public final class WardShots {
    private WardShots() {}

    private static final String K = "screen.draconicascension.ward_crystal.";
    private static final String[] TABS = {"map", "spawns", "rules", "stats", "power", "wards", "players"};
    private static final Class<?> VIEW = view();
    private static final BlockPos POS = new BlockPos(120, 64, -340);
    private static final int TIER = 2, VR = WardLogic.viewRadius(WardLogic.Tuning.DEFAULT.range()[TIER]), N = 2 * VR + 1;
    private static final BlockPos TEAM_CRYSTAL = new BlockPos(-24, 68, -260); // chunk offset (-9, 5): just off the map, its wards reach in
    private static final WardLogic.Tuning TU = WardLogic.Tuning.DEFAULT;

    public static List<Shot> shots() {
        Supplier<Screen> make = () -> {
            WardScreen s = new WardScreen(POS);
            s.getModularGui().setGuiTitle(WardCrystals.BLOCK_LIST.get(TIER).get().getName());
            return s;
        };
        List<Shot> list = new ArrayList<>();
        for (int t = 0; t < TABS.length; t++) {
            int tab = t;
            list.add(new Shot("ward_crystal_" + TABS[t], make, s -> page(s, tab)));
        }
        for (String w : new String[]{"settings", "info"}) list.add(new Shot("ward_crystal_" + w, SidePanel.exportOpen(w, make), s -> page(s, 5)));
        // #211: the other states of the flat screen: allow list, the Load tool picked, low power, a long click message
        list.add(new Shot("ward_crystal_spawns_allow", make, s -> {
            page(s, 1);
            state(s).addProperty("list", WardLogic.LIST_ALLOW);
        }));
        list.add(new Shot("ward_crystal_map_load", make, s -> {
            page(s, 0);
            ScreenExport.setField(null, VIEW, "tool", 1);
        }));
        list.add(new Shot("ward_crystal_low", make, s -> {
            page(s, 4);
            state(s).addProperty("st", WardLogic.LOW);
        }));
        list.add(new Shot("ward_crystal_flash", make, s -> {
            page(s, 2);
            flash(s, Component.translatable(K + "msg.painted", Component.translatable(K + "w.warded"), 3, "s", 40, 100, 2, 6, "195.4k")
                    .withColor(com.brandon3055.brandonscore.BCConfig.darkMode ? 0x55E055 : 0x0F6A14));
        }));
        return list;
    }

    private static Class<?> view() {
        try {
            return Class.forName(WardScreen.class.getName() + "$View");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void page(Screen screen, int tab) {
        WardScreen s = (WardScreen) screen;
        ScreenExport.setField(null, VIEW, "tab", tab);
        ScreenExport.setField(null, VIEW, "tool", 0);
        s.receive(mapState());
        if (tab == 5) s.receive(wardsReply());
        Object view = ScreenExport.getField(s, WardScreen.class, "view");
        // map: the hover box describes a warded chunk next to the crystal, as if the mouse were on it
        ScreenExport.setField(view, VIEW, "hover", tab == 0 ? WardLogic.key(2, 1) : Long.MIN_VALUE);
        // #211: a tab click puts no page name in the status box: line 1 shows the state
        ScreenExport.setField(view, VIEW, "flash", null);
        ScreenExport.setField(view, VIEW, "flashUntil", 0L);
    }

    /** The view's state object, to change one key after {@link #page} (list mode, run state). */
    private static com.google.gson.JsonObject state(Screen screen) {
        return (com.google.gson.JsonObject) ScreenExport.getField(ScreenExport.getField(screen, WardScreen.class, "view"), VIEW, "s");
    }

    /** A click's message in the status box (a long one takes both lines). */
    private static void flash(Screen screen, Component c) {
        Object view = ScreenExport.getField(screen, WardScreen.class, "view");
        ScreenExport.setField(view, VIEW, "flash", c);
        ScreenExport.setField(view, VIEW, "flashUntil", ScreenClock.millis() + 60_000);
    }

    // ------------------------------------------------------------------ sample world

    /** Warded chunks: a blob round the crystal plus a farm strip to the south-west. */
    private static boolean warded(int dx, int dz) {
        if (Math.abs(dx) <= 3 && dz >= -3 && dz <= 4 && !(Math.abs(dx) == 3 && Math.abs(dz) >= 3)) return true;
        if (dx == 4 && dz >= -1 && dz <= 2) return true;
        return dx >= -6 && dx <= -4 && dz >= 3 && dz <= 5;
    }

    private static final int[][] LOADED = {{1, 0}, {0, 1}, {-1, 0}, {-5, 4}};

    /** Team claims: own team ("Team A") round the base, the neighbour ("Team B") to the north-east. */
    private static int claim(int dx, int dz) {
        if (dx >= 5 && dx <= 8 && dz >= -8 && dz <= -3) return 2;
        if (dx >= -7 && dx <= 5 && dz >= -5 && dz <= 6) return 1;
        return 0;
    }

    /** The neighbour team's own ward (inside its claim) and the same-team crystal's ward reaching in from the west. */
    private static boolean otherTeamWard(int dx, int dz) {
        return dx >= 6 && dx <= 8 && dz >= -7 && dz <= -4;
    }

    private static boolean teamWard(int dx, int dz) {
        return dx == -8 && dz >= 3 && dz <= 7;
    }

    /** Chunks the server has not loaded (sent as 0 / 255): the far south-east corner. */
    private static boolean unloaded(int dx, int dz) {
        return dx + dz >= 12;
    }

    private static int biome(int dx, int dz) {
        double river = riverAt(dx * 4 + 2, dz * 4 + 2);
        if (river < 1.2) return 1;
        if (dx >= 4 && dz <= -3) return 3;
        if (dx <= -3 && dz <= -2) return 2;
        return 0;
    }

    /** Distance (in samples) from a sample to the river, which runs north-west to south-east past the crystal. */
    private static double riverAt(int sx, int sz) {
        double cx = (sx - VR * 4) / 4.0, cz = (sz - VR * 4) / 4.0;
        double centre = cx * 0.55 + 3.5 + Math.sin(cx * 0.6) * 1.2;
        return Math.abs(cz - centre) * 4;
    }

    private static String terrain() {
        int side = N * 4;
        byte[] out = new byte[side * side];
        double[] prev = new double[side];
        for (int sz = 0; sz < side; sz++)
            for (int sx = 0; sx < side; sx++) {
                int dx = sx / 4 - VR, dz = sz / 4 - VR;
                if (unloaded(dx, dz)) {
                    out[sz * side + sx] = 0;
                    prev[sx] = Double.NaN;
                    continue;
                }
                double h = Math.sin(sx * 0.21) * 2.2 + Math.cos(sz * 0.17 + sx * 0.05) * 2.6 + ((sx * 7 + sz * 13) % 5) * 0.3;
                double r = riverAt(sx, sz);
                MapColor c;
                if (r < 3.2) c = MapColor.WATER;
                else if (r < 4.6) c = MapColor.SAND;
                else if (dx >= 4 && dz <= -3) {
                    c = (sx + sz) % 7 == 0 ? MapColor.DIRT : MapColor.STONE;
                    h += 4;
                } else if (dx <= -3 && dz <= -2) c = (sx * 3 + sz) % 5 == 0 ? MapColor.GRASS : MapColor.PLANT;
                else if (dx >= -6 && dx <= -4 && dz >= 3 && dz <= 5) c = (sz % 2 == 0) ? MapColor.DIRT : MapColor.PLANT; // farm rows
                else if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && (sx + sz) % 3 == 0) c = MapColor.WOOD; // the base
                else c = MapColor.GRASS;
                MapColor.Brightness b;
                if (c == MapColor.WATER) b = ((sx + sz) & 1) == 0 ? MapColor.Brightness.NORMAL : MapColor.Brightness.HIGH;
                else if (Double.isNaN(prev[sx]) || sz == 0) b = MapColor.Brightness.NORMAL;
                else b = h > prev[sx] + 0.4 ? MapColor.Brightness.HIGH : h < prev[sx] - 0.4 ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
                out[sz * side + sx] = c.getPackedId(b);
                prev[sx] = h;
            }
        return Base64.getEncoder().encodeToString(out);
    }

    // ------------------------------------------------------------------ JSON in the server's format

    private static int wardedCount() {
        int n = 0;
        for (int dz = -VR; dz <= VR; dz++) for (int dx = -VR; dx <= VR; dx++) if (warded(dx, dz)) n++;
        return n;
    }

    private static int opts() {
        return WardLogic.DEFAULT_OPTS | WardLogic.SPAWNERS | WardLogic.TP_LEAVE | WardLogic.LOADING | WardLogic.OXYGEN | WardLogic.FOOD;
    }

    private static long draw() {
        return WardLogic.cost(TU, wardedCount(), wardedCount(), opts(), LOADED.length);
    }

    /** Same keys as WardCrystalTile.screenState(viewer). */
    private static JsonObject screenState() {
        JsonObject o = new JsonObject();
        o.addProperty("x", POS.getX());
        o.addProperty("y", POS.getY());
        o.addProperty("z", POS.getZ());
        o.addProperty("t", TIER);
        o.addProperty("cx", POS.getX() >> 4);
        o.addProperty("cz", POS.getZ() >> 4);
        o.addProperty("bx", POS.getX() & 15);
        o.addProperty("bz", POS.getZ() & 15);
        long draw = draw(), max = WardLogic.bufferFor(TU, draw);
        o.addProperty("e", Math.round(max * 0.86));
        o.addProperty("m", max);
        o.addProperty("st", WardLogic.RUN);
        o.addProperty("draw", draw);
        o.addProperty("units", (double) wardedCount());
        o.addProperty("in", Math.round(draw * 1.4));
        o.addProperty("opts", opts());
        o.addProperty("list", WardLogic.LIST_DENY);
        o.addProperty("red", WardLogic.RS_IGNORE);
        o.addProperty("sig", false);
        o.addProperty("share", WardLogic.SHARE_TEAM_EDIT);
        o.addProperty("lock", false);
        o.addProperty("edit", true);
        o.addProperty("owner", "Player");
        o.addProperty("links", 2);
        o.addProperty("srv", 9);
        o.addProperty("refused", 0);
        JsonArray w = new JsonArray();
        for (int dz = -VR; dz <= VR; dz++)
            for (int dx = -VR; dx <= VR; dx++)
                if (warded(dx, dz)) {
                    w.add(dx);
                    w.add(dz);
                }
        o.add("w", w);
        JsonArray ld = new JsonArray();
        for (int[] c : LOADED) {
            ld.add(c[0]);
            ld.add(c[1]);
        }
        o.add("ld", ld);
        JsonArray mobs = new JsonArray();
        mobs.add("minecraft:phantom");
        mobs.add("minecraft:slime");
        o.add("mobs", mobs);
        JsonObject tu = new JsonObject();
        tu.add("range", ints(TU.range()));
        tu.add("budget", ints(TU.budget()));
        tu.add("loaded", ints(TU.extraLoaded()));
        tu.add("pct", ints(new int[]{TU.passivePct(), TU.tpLeavePct(), TU.tpEnterPct(), TU.tpPlayerPct(), TU.griefPickPct(), TU.griefBlastPct()}));
        tu.addProperty("per", TU.perChunk());
        tu.addProperty("own", TU.ownChunkLoad());
        tu.addProperty("extra", TU.extraChunkLoad());
        tu.addProperty("clear", TU.clearPerChunk());
        tu.addProperty("grace", TU.graceSeconds());
        tu.addProperty("restart", TU.restartPercent());
        tu.addProperty("cap", TU.serverLoadedCap());
        tu.addProperty("allowLoad", TU.loadingAllowed());
        tu.addProperty("claims", TU.respectClaims());
        tu.addProperty("plock", TU.playerLockAllowed());
        tu.addProperty("mult", TU.costMultiplier());
        tu.addProperty("overlap", TU.allowOverlap());
        o.add("tu", tu);
        // #110 Players page: Oxygen and Food (same keys as WardCrystalTile.screenState)
        WardLife.Tuning lt = WardLife.Tuning.DEFAULT;
        JsonObject lf = new JsonObject();
        lf.addProperty("oxyok", lt.oxygenAllowed());
        lf.addProperty("foodok", lt.foodAllowed());
        lf.addProperty("oxyop", lt.oxygenOp());
        lf.addProperty("foodop", lt.foodOp());
        lf.addProperty("foodp", 1_180);
        lf.addProperty("foodmax", WardLife.foodCapacity(TIER, lt.foodPerTier()));
        lf.addProperty("aired", 1);
        lf.addProperty("fed", 6);
        o.add("life", lf);
        JsonObject clip = new JsonObject();
        clip.addProperty("n", 25);
        clip.addProperty("t", 1);
        clip.addProperty("x", TEAM_CRYSTAL.getX());
        clip.addProperty("y", TEAM_CRYSTAL.getY());
        clip.addProperty("z", TEAM_CRYSTAL.getZ());
        o.add("clip", clip);
        // stats: blocked / min per chunk (heat) and per mob, both summing to 46
        int[][] cr = {{0, 0, 9}, {1, 1, 7}, {-1, 2, 6}, {2, -1, 5}, {-2, -2, 4}, {3, 2, 4}, {0, 3, 3}, {-5, 4, 3}, {1, -3, 2}, {4, 0, 2}, {-3, 1, 1}};
        JsonArray crA = new JsonArray();
        for (int[] r : cr) crA.add(ints(r));
        o.add("cr", crA);
        Object[][] mr = {{"minecraft:zombie", 14}, {"minecraft:skeleton", 11}, {"minecraft:creeper", 9}, {"minecraft:spider", 7},
                {"minecraft:enderman", 3}, {"minecraft:witch", 1}, {"minecraft:drowned", 1}};
        JsonArray mrA = new JsonArray();
        for (Object[] r : mr) {
            JsonArray a = new JsonArray();
            a.add((String) r[0]);
            a.add((Integer) r[1]);
            mrA.add(a);
        }
        o.add("mr", mrA);
        int[] spark = new int[30];
        for (int i = 0; i < spark.length; i++) spark[i] = (int) Math.round(42 + Math.sin(i / 3.0) * 9 + ((i * 7) % 5) - 2);
        spark[spark.length - 1] = 46;
        o.add("spark", ints(spark));
        o.addProperty("total", 18_420L);
        return o;
    }

    /** Same keys as WardCrystalTile.mapState(viewer): the screen state plus map colours, claims, biomes, other crystals. */
    private static JsonObject mapState() {
        JsonObject o = screenState();
        o.addProperty("vr", VR);
        o.addProperty("map", terrain());
        byte[] cl = new byte[N * N], bi = new byte[N * N];
        for (int z = 0; z < N; z++)
            for (int x = 0; x < N; x++) {
                int dx = x - VR, dz = z - VR;
                int v = claim(dx, dz);
                if (otherTeamWard(dx, dz) || teamWard(dx, dz)) v |= 0x80;
                cl[z * N + x] = (byte) v;
                bi[z * N + x] = (byte) (unloaded(dx, dz) ? 255 : biome(dx, dz));
            }
        o.addProperty("cl", Base64.getEncoder().encodeToString(cl));
        JsonArray names = new JsonArray();
        names.add("");
        names.add("Team A");
        names.add("Team B");
        o.add("cn", names);
        o.addProperty("ot", 1);
        o.addProperty("bi", Base64.getEncoder().encodeToString(bi));
        JsonArray bp = new JsonArray();
        for (String b : new String[]{"minecraft:plains", "minecraft:river", "minecraft:forest", "minecraft:stony_peaks"}) bp.add(b);
        o.add("bp", bp);
        JsonArray oc = new JsonArray();
        JsonObject team = new JsonObject();
        team.addProperty("mine", true);
        team.add("c", chunks(WardShots::teamWard));
        describe(team, TEAM_CRYSTAL, 1, WardLogic.RUN, 3_250, 25);
        oc.add(team);
        JsonObject other = new JsonObject();
        other.addProperty("mine", false); // another team: no position (privacy)
        other.add("c", chunks(WardShots::otherTeamWard));
        oc.add(other);
        o.add("oc", oc);
        return o;
    }

    /** The "wards" action reply: screen state plus WardCrystalTile.wardList(viewer). */
    private static JsonObject wardsReply() {
        JsonObject o = screenState();
        JsonArray l = new JsonArray();
        l.add(row(POS, TIER, WardLogic.RUN, draw(), wardedCount(), true));
        l.add(row(TEAM_CRYSTAL, 1, WardLogic.RUN, 3_250, 25, false));
        l.add(row(new BlockPos(410, 72, -95), 0, WardLogic.LOW, 1_350, 9, false));
        JsonObject wl = new JsonObject();
        wl.add("l", l);
        wl.addProperty("all", 3);
        wl.addProperty("ov", 0);
        o.add("wl", wl);
        return o;
    }

    private static JsonObject row(BlockPos p, int tier, int st, long d, int n, boolean self) {
        JsonObject e = new JsonObject();
        describe(e, p, tier, st, d, n);
        e.addProperty("self", self);
        return e;
    }

    /** Same keys as WardCrystalTile.describe. */
    private static void describe(JsonObject e, BlockPos p, int tier, int st, long d, int n) {
        e.addProperty("x", p.getX());
        e.addProperty("y", p.getY());
        e.addProperty("z", p.getZ());
        e.addProperty("t", tier);
        e.addProperty("o", "Player");
        e.addProperty("st", st);
        e.addProperty("d", d);
        e.addProperty("n", n);
        e.addProperty("b", TU.budget()[tier]);
    }

    private interface Cells {
        boolean in(int dx, int dz);
    }

    private static JsonArray chunks(Cells c) {
        JsonArray a = new JsonArray();
        for (int dz = -VR; dz <= VR; dz++)
            for (int dx = -VR; dx <= VR; dx++)
                if (c.in(dx, dz)) {
                    a.add(dx);
                    a.add(dz);
                }
        return a;
    }

    private static JsonArray ints(int[] v) {
        JsonArray a = new JsonArray();
        for (int i : v) a.add(i);
        return a;
    }
}
