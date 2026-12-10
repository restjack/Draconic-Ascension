package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.tablet.TabletService;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Screen export shots (dev only, see {@link ScreenExport}) for the Portal Tablet (job 07): the four pages at
 * Draconic, the Points page at Drake (1 active), and the quick wheel at Wyvern, at Draconic (two pages) and with no
 * favourites. Sample state in the format {@code TabletService.state} sends.
 */
public final class TabletShots {
    private TabletShots() {}

    private static final String TID = UUID.nameUUIDFromBytes("tablet".getBytes()).toString();
    private static final String[] TIERS = {"drake", "wyvern", "draconic", "chaotic"};
    private static final int[] ACTIVE = {1, 4, 16, 0};
    private static final String OW = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";

    public static List<ScreenExport.Shot> shots() {
        return List.of(
                page("tablet_points", TabletView.POINTS, 2),
                page("tablet_capture", TabletView.CAPTURE, 2),
                page("tablet_portal", TabletView.PORTAL, 2),
                page("tablet_settings", TabletView.SETTINGS, 2),
                page("tablet_points_drake", TabletView.POINTS, 0),
                wheel("tablet_wheel_wyvern", 1, true),
                wheel("tablet_wheel_draconic", 2, true),
                wheel("tablet_wheel_nofav", 1, false),
                // #214: the Info window, no points at all, and the cooldown running (the #209 lines)
                new ScreenExport.Shot("tablet_info", SidePanel.exportOpen("info", () -> screen(TabletView.POINTS, 2)), s -> fill(s, 2, TabletView.POINTS, o -> {})),
                new ScreenExport.Shot("tablet_points_empty", () -> screen(TabletView.POINTS, 2), s -> fill(s, 2, TabletView.POINTS, TabletShots::empty)),
                new ScreenExport.Shot("tablet_portal_cooldown", () -> screen(TabletView.PORTAL, 3), s -> fill(s, 3, TabletView.PORTAL, o -> o.addProperty("cd", 4800L))),
                new ScreenExport.Shot("tablet_wheel_empty", () -> new GadgetScreen(new TabletWheelView(TID)), s -> {
                    JsonObject o = state(1, TabletService.TAB_WHEEL, true);
                    empty(o);
                    ((GadgetScreen) s).receive(o);
                }));
    }

    private static Screen screen(int tab, int tier) {
        GadgetScreen s = new GadgetScreen(new TabletView(TID, tab));
        s.getModularGui().setGuiTitle(Component.translatable("item.draconicascension." + TIERS[tier] + "_dislocator_tablet"));
        return s;
    }

    private static void fill(Screen screen, int tier, int tab, java.util.function.Consumer<JsonObject> change) {
        TabletView v = (TabletView) ((GadgetScreen) screen).view();
        v.selId = UUID.nameUUIDFromBytes(POINTS[0].name().getBytes()).toString();
        JsonObject o = state(tier, tab == TabletView.POINTS ? TabletService.TAB_POINTS : TabletService.TAB_PORTAL, true);
        change.accept(o);
        ((GadgetScreen) screen).receive(o);
    }

    /** #214: a new tablet: no points, nothing active, no home. */
    private static void empty(JsonObject o) {
        for (String k : new String[]{"lib", "wheel", "sel", "rec", "back", "home"}) o.remove(k);
        o.add("lib", new JsonArray());
        o.add("wheel", new JsonArray());
        o.addProperty("np", 0);
        o.addProperty("nf", 0);
        o.addProperty("act", 0);
    }

    private static ScreenExport.Shot page(String name, int tab, int tier) {
        return new ScreenExport.Shot(name, () -> {
            GadgetScreen s = new GadgetScreen(new TabletView(TID, tab));
            s.getModularGui().setGuiTitle(Component.translatable("item.draconicascension." + TIERS[tier] + "_dislocator_tablet"));
            return s;
        }, s -> {
            TabletView v = (TabletView) ((GadgetScreen) s).view();
            v.selId = UUID.nameUUIDFromBytes(POINTS[0].name().getBytes()).toString();
            ((GadgetScreen) s).receive(state(tier, tab == TabletView.POINTS ? TabletService.TAB_POINTS : TabletService.TAB_PORTAL, true));
        });
    }

    private static ScreenExport.Shot wheel(String name, int tier, boolean favs) {
        return new ScreenExport.Shot(name, () -> new GadgetScreen(new TabletWheelView(TID)),
                s -> ((GadgetScreen) s).receive(state(tier, TabletService.TAB_WHEEL, favs)));
    }

    private record Sample(String name, int x, int y, int z, String dim, long used, boolean fav, String icon) {}

    private static final Sample[] POINTS = {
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

    private static JsonObject point(Sample p, int tier, boolean active, boolean home, boolean favs) {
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
        if (!active) j.addProperty("why", "not_active");
        else if (cross && tier < 2) j.addProperty("why", "no_cross_dim");
        return j;
    }

    private static JsonObject state(int tier, int tab, boolean favs) {
        int max = ACTIVE[tier];
        JsonObject o = new JsonObject();
        o.addProperty("tid", TID);
        o.addProperty("t", tier);
        o.addProperty("e", 21_500_000L);
        o.addProperty("m", new long[]{2_000_000L, 8_000_000L, 32_000_000L, 128_000_000L}[tier]);
        o.addProperty("cd", 0L);
        o.addProperty("cdmax", 300);
        o.addProperty("max", new int[]{1, 1, 2, 3}[tier]);
        o.addProperty("worn", "worn");
        o.addProperty("curios", true);
        o.addProperty("enabled", true);
        o.addProperty("cross", tier >= 2);
        o.addProperty("recall", tier >= 2);
        o.addProperty("party", tier >= 3);
        o.addProperty("secs", 10);
        o.addProperty("psecs", 20);
        o.addProperty("pmult", 2.0);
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
        if (tier < 2) rec.addProperty("why", "no_recall");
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
        o.add("back", back);
        JsonObject here = new JsonObject();
        here.addProperty("d", OW);
        here.addProperty("x", 412);
        here.addProperty("y", 64);
        here.addProperty("z", -96);
        here.addProperty("biome", "minecraft:birch_forest");
        o.add("here", here);
        List<JsonObject> rows = new ArrayList<>();
        for (int k = 0; k < POINTS.length; k++) rows.add(point(POINTS[k], tier, max == 0 || k < max, k == 0, favs));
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
