package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Screen export shots (dev only, see {@link ScreenExport}) for the Portal Pedestal (job 06): the five pages
 * at Wyvern, the wheel at Drake, Draconic and Chaotic, the wheel in One portal mode, and an empty Wyvern pedestal's
 * Portals page and wheel (#84), and the Info window (#214). Sample state in the format
 * {@code PedestalTile.screenState} sends.
 */
public final class PedestalShots {
    private PedestalShots() {}

    private static final BlockPos AT = new BlockPos(116, 64, -330);
    private static final String[] TIERS = {"drake", "wyvern", "draconic", "chaotic"};
    private static final int[] SPOTS = {1, 4, 8, 10};
    private static final String OW = "minecraft:overworld", NETHER = "minecraft:the_nether", END = "minecraft:the_end";

    public static List<ScreenExport.Shot> shots() {
        return List.of(
                page("pedestal_portals", PedestalView.PORTALS),
                page("pedestal_points", PedestalView.POINTS),
                page("pedestal_add", PedestalView.ADD),
                page("pedestal_power", PedestalView.POWER),
                page("pedestal_settings", PedestalView.SETTINGS),
                wheel("pedestal_wheel_drake", 0, false),
                wheel("pedestal_wheel_draconic", 2, false),
                wheel("pedestal_wheel_chaotic", 3, false),
                wheel("pedestal_wheel_one", 1, true),
                empty("pedestal_portals_empty", true),
                empty("pedestal_wheel_empty", false),
                // #214: the Info window (the computer functions moved there from Settings)
                new ScreenExport.Shot("pedestal_info", SidePanel.exportOpen("info", () -> screen(PedestalView.PORTALS)),
                        s -> ((GadgetScreen) s).receive(state(1, false, PedestalView.PORTALS))));
    }

    private static Screen screen(int tab) {
        GadgetScreen s = new GadgetScreen(new PedestalView(AT, tab));
        s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension.wyvern_dislocator_pedestal"));
        return s;
    }

    /** #84: a fresh Wyvern pedestal with no point, on the Portals page or the wheel ("Right-click me with a Dislocator ..."). */
    private static ScreenExport.Shot empty(String name, boolean page) {
        return new ScreenExport.Shot(name, () -> {
            GadgetScreen s = new GadgetScreen(page ? new PedestalView(AT, PedestalView.PORTALS) : new PedestalWheelView(AT));
            s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension.wyvern_dislocator_pedestal"));
            return s;
        }, s -> {
            JsonObject o = state(1, false, page ? PedestalView.PORTALS : -1);
            o.addProperty("np", 0);
            JsonArray slots = new JsonArray(), sp = new JsonArray();
            for (int i = 0; i < SPOTS[1]; i++) {
                slots.add(new JsonObject());
                JsonObject spot = new JsonObject();
                spot.addProperty("p", "");
                spot.addProperty("st", -1);
                spot.addProperty("ret", false);
                spot.addProperty("bk", false);
                spot.addProperty("left", 0);
                spot.addProperty("warn", false);
                sp.add(spot);
            }
            o.add("slots", slots);
            o.add("spots", sp);
            ((GadgetScreen) s).receive(o);
        });
    }

    private static ScreenExport.Shot page(String name, int tab) {
        return new ScreenExport.Shot(name, () -> screen(tab), s -> ((GadgetScreen) s).receive(state(1, false, tab)));
    }

    private static ScreenExport.Shot wheel(String name, int tier, boolean one) {
        return new ScreenExport.Shot(name, () -> {
            GadgetScreen s = new GadgetScreen(new PedestalWheelView(AT));
            s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension." + TIERS[tier] + "_dislocator_pedestal"));
            return s;
        }, s -> ((GadgetScreen) s).receive(state(tier, one, -1)));
    }

    private record Sample(String name, int x, int y, int z, String dim, long used, boolean fav, boolean ped, String icon) {}

    private static final Sample[] POINTS = {
            new Sample("Main Base", 420, 70, -120, OW, 3_600_000L, true, false, ""),
            new Sample("Farm", 900, 64, 300, OW, 86_400_000L, false, false, "minecraft:wheat"),
            new Sample("Nether Hub", 60, 70, -40, NETHER, 7_200_000L, false, false, ""),
            new Sample("Mine", -1500, 12, 800, OW, -1, false, false, "minecraft:diamond_pickaxe"),
            new Sample("Team pedestal", 2300, 80, -2100, OW, 600_000L, false, true, ""),
            new Sample("End City", 1200, 90, 400, END, 3 * 86_400_000L, false, false, ""),
            new Sample("Village", -300, 68, -900, OW, -1, false, false, "minecraft:bell"),
            new Sample("Ocean Monument", 4100, 40, 2200, OW, 14 * 86_400_000L, false, false, ""),
            new Sample("Spawner", 120, 30, -510, OW, 120_000L, true, false, "minecraft:spawner"),
            new Sample("Bastion", -400, 50, 700, NETHER, -1, false, false, ""),
            new Sample("Witch Hut", 2800, 63, 3100, OW, -1, false, false, ""),
    };

    private static JsonObject point(int k, Sample p, int spot, int tier, long stored) {
        boolean cross = !p.dim().equals(OW);
        long dist = cross ? -1 : Math.round(Math.hypot(p.x() - AT.getX(), p.z() - AT.getZ()));
        long cost = (50_000 + 25 * Math.max(0, dist < 0 ? Math.round(Math.hypot(p.x(), p.z())) : dist)) * (cross ? 4 : 1);
        JsonObject j = new JsonObject();
        j.addProperty("id", UUID.nameUUIDFromBytes(p.name().getBytes()).toString());
        j.addProperty("n", p.name());
        j.addProperty("d", p.dim());
        j.addProperty("px", p.x());
        j.addProperty("py", p.y());
        j.addProperty("pz", p.z());
        j.addProperty("c", cost);
        j.addProperty("eta", cost <= stored ? 0 : 40);
        j.addProperty("ped", p.ped());
        j.addProperty("fav", p.fav());
        j.addProperty("ic", p.icon().isEmpty() ? PedestalList.defaultIcon(p.dim(), p.ped() ? 2 : -1) : p.icon());
        j.addProperty("ica", p.icon().isEmpty());
        j.addProperty("u", p.used());
        j.addProperty("dist", dist);
        j.addProperty("far", PedestalList.far(OW, AT.getX(), AT.getZ(), p.dim(), p.x(), p.z(), Math.max(0, dist)));
        j.addProperty("s", spot);
        if (cross && tier < 2) j.addProperty("why", "no_cross_dim");
        return j;
    }

    /** Tier t, the first points on its spots, spot 2 open (spot 1 loading at Chaotic). {@code tab} -1 = the wheel. */
    private static JsonObject state(int tier, boolean one, int tab) {
        long stored = 6_400_000L;
        JsonObject o = new JsonObject();
        o.addProperty("x", AT.getX());
        o.addProperty("y", AT.getY());
        o.addProperty("z", AT.getZ());
        o.addProperty("t", tier);
        o.addProperty("e", stored);
        o.addProperty("m", 10_000_000L);
        o.addProperty("in", 96_000L);
        o.addProperty("inr", 64_000L);
        o.addProperty("inc", 0L);
        o.addProperty("pid", UUID.nameUUIDFromBytes("pedestal".getBytes()).toString());
        o.addProperty("name", "Hall");
        o.addProperty("owner", "Player");
        o.addProperty("edit", true);
        o.addProperty("use", true);
        o.addProperty("access", 1);
        o.addProperty("listed", true);
        o.addProperty("hold", false);
        o.addProperty("one", one);
        o.addProperty("pets", true);
        o.addProperty("petsok", true);
        o.addProperty("holdcost", 20_000L);
        o.addProperty("base", 50_000L);
        o.addProperty("pb", 25L);
        o.addProperty("xm", 4.0);
        o.addProperty("secs", 10);
        o.addProperty("cross", tier >= 2);
        o.addProperty("np", POINTS.length);
        o.addProperty("dim", OW);
        o.addProperty("cap", true);
        JsonObject cap = new JsonObject();
        cap.addProperty("id", "draconicevolution:wyvern_capacitor");
        cap.addProperty("n", "Wyvern Flux Capacitor");
        cap.addProperty("e", 41_000_000L);
        cap.addProperty("m", 80_000_000L);
        o.add("capi", cap);
        int spots = SPOTS[tier];
        JsonArray slots = new JsonArray();
        for (int i = 0; i < spots; i++) slots.add(i < POINTS.length && i != spots - 1 || spots == 1 ? point(i, POINTS[i], i, tier, stored) : new JsonObject());
        o.add("slots", slots);
        JsonArray sp = new JsonArray();
        for (int i = 0; i < (one ? 1 : spots); i++) {
            JsonObject s = new JsonObject();
            boolean open = one ? true : i == Math.min(1, spots - 1);
            boolean loading = !one && tier == 3 && i == 0;
            s.addProperty("p", i < slots.size() && slots.get(i).getAsJsonObject().has("id") ? slots.get(i).getAsJsonObject().get("id").getAsString() : "");
            s.addProperty("st", loading ? 0 : open ? 1 : -1);
            s.addProperty("ret", false);
            s.addProperty("bk", false);
            s.addProperty("left", open ? 7 : 0);
            s.addProperty("warn", false);
            sp.add(s);
        }
        o.add("spots", sp);
        JsonObject back = new JsonObject();
        back.addProperty("d", OW);
        back.addProperty("px", 300);
        back.addProperty("py", 66);
        back.addProperty("pz", -50);
        back.addProperty("c", 55_200L);
        back.addProperty("eta", 0L);
        back.addProperty("far", "190");
        o.add("back", back);
        if (tab == PedestalView.POINTS) {
            JsonArray lib = new JsonArray();
            List<Sample> sorted = new ArrayList<>(List.of(POINTS));
            sorted.sort((a, b) -> a.fav() != b.fav() ? (a.fav() ? -1 : 1) : a.name().compareToIgnoreCase(b.name()));
            for (Sample p : sorted) {
                int k = List.of(POINTS).indexOf(p);
                lib.add(point(k, p, k < spots - 1 ? k : -1, tier, stored));
            }
            o.add("lib", lib);
            o.addProperty("nf", POINTS.length);
            o.addProperty("pg", 0);
        }
        if (tab == PedestalView.ADD) {
            JsonArray dis = new JsonArray();
            JsonObject d = new JsonObject();
            d.addProperty("inv", 3);
            d.addProperty("id", "draconicevolution:dislocator_advanced");
            d.addProperty("n", "Advanced Dislocator");
            d.addProperty("adv", true);
            dis.add(d);
            o.add("dis", dis);
            JsonArray dl = new JsonArray();
            String[] names = {"Main Base", "Desert Temple", "Jungle Base", "Nether Hub", "Snow Village", "Mesa Mine", "Swamp", "Mushroom Island"};
            for (int k = 0; k < names.length; k++) {
                JsonObject j = new JsonObject();
                j.addProperty("n", names[k]);
                j.addProperty("d", k == 3 ? NETHER : OW);
                j.addProperty("px", 200 * k - 700);
                j.addProperty("py", 64 + k);
                j.addProperty("pz", 1300 - 330 * k);
                j.addProperty("c", 50_000L + 25L * 300 * (k + 1));
                j.addProperty("dup", k == 0 || k == 3);
                dl.add(j);
            }
            o.add("dl", dl);
            o.addProperty("dh", "sample");
            o.addProperty("dinv", 3);
        }
        if (tab == PedestalView.POWER) {
            JsonArray hi = new JsonArray(), hp = new JsonArray();
            for (int k = 0; k < 60; k++) {
                hi.add(k < 20 ? 64_000L : k < 35 ? 160_000L : 96_000L);
                hp.add(Math.min(100, 30 + k));
            }
            o.add("hi", hi);
            o.add("hp", hp);
            o.addProperty("hn", 60);
        }
        JsonArray chans = new JsonArray();
        JsonObject c = new JsonObject();
        c.addProperty("id", UUID.nameUUIDFromBytes("Main Base".getBytes()).toString());
        c.addProperty("n", "Main Base");
        c.addProperty("c", 0x3FA9F5);
        chans.add(c);
        o.add("chans", chans);
        o.addProperty("ch", c.get("id").getAsString());
        o.addProperty("chn", "Main Base");
        o.addProperty("links", 2);
        return o;
    }
}
