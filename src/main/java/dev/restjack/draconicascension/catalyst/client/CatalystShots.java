package dev.restjack.draconicascension.catalyst.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.catalyst.CatalystLogic;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.function.Supplier;

import static dev.restjack.draconicascension.catalyst.CatalystLogic.*;

/**
 * Dev screen export (see {@link ScreenExport}): the Crystal Catalyst screen on a sample network, one shot per tab.
 * The snapshot is built in CatalystWalk's format plus the keys CatalystTile.screenState and CatalystNet add.
 * Network: a core feeding an input I/O crystal, a Draconic relay hub, a Wyvern relay to an output I/O and a Field Crystal,
 * a Drake wireless crystal (32k OP/t per receiver) with three receivers, a Drake relay whose far link sits in an unloaded chunk.
 * Alerts that follow from it: Field Crystal over its machine limit, 2 of 3 wireless receivers capped, one unloaded node.
 */
public final class CatalystShots {
    private CatalystShots() {}

    private static final BlockPos POS = new BlockPos(140, 66, 52);
    private static final Class<?> VIEW = view();
    private static final String[] TABS = {"graph", "nodes", "machines", "alerts"};

    public static List<Shot> shots() {
        Supplier<Screen> make = () -> new CatalystScreen(POS);
        List<Shot> list = new java.util.ArrayList<>();
        for (int t = 0; t < TABS.length; t++) {
            int tab = t;
            list.add(new Shot("crystal_catalyst_" + TABS[t], make, s -> show(s, tab, false, tab == 1 ? 6 : -1))); // Crystals tab: Field Crystal picked
        }
        // #211: the graph with a crystal picked (the details box shows it), Only problems on, the Settings and Info windows
        list.add(new Shot("crystal_catalyst_graph_picked", make, s -> show(s, 0, false, 2)));
        list.add(new Shot("crystal_catalyst_problems", make, s -> show(s, 1, true, -1)));
        list.add(new Shot("crystal_catalyst_settings", SidePanel.exportOpen("settings", make), s -> show(s, 0, false, -1)));
        list.add(new Shot("crystal_catalyst_info", SidePanel.exportOpen("info", make), s -> show(s, 0, false, -1)));
        return list;
    }

    private static void show(Screen s, int tab, boolean problems, int selected) {
        ScreenExport.setField(null, VIEW, "tab", tab);
        ScreenExport.setField(null, VIEW, "problemsOnly", problems);
        ((CatalystScreen) s).receive(POS, snapshot()); // re-runs refreshList for the tab
        Object view = ScreenExport.getField(s, CatalystScreen.class, "view");
        ScreenExport.setField(view, VIEW, "selected", selected);
        ScreenExport.setField(view, VIEW, "flash", null);
    }

    static JsonObject snapshot() { // also the Network Map's sample (NetworkMapShots, #10)
        JsonObject s = new JsonObject();
        s.addProperty("cap", 256);
        s.addProperty("trunc", false);
        JsonArray n = new JsonArray();
        n.add(crystal(CAT, "block.draconicascension.crystal_catalyst", 1, 0, 1, 1, 1, 64, 140, 66, 52));                            // 0
        n.add(crystal(RELAY, "block.draconicevolution.draconic_relay_crystal", 2, 51_800_000, 64_000_000, 6, 32, 127, 144, 70, 48)); // 1 hub
        JsonObject in = crystal(IO, "block.draconicevolution.wyvern_io_crystal", 1, 15_900_000, 16_000_000, 1, 3, 64, 150, 64, 40); // 2
        in.addProperty("out", false);
        in.addProperty("on", "block.draconicevolution.energy_pylon");
        in.addProperty("core", 9);
        in.addProperty("ext", 82_000);
        n.add(in);
        n.add(crystal(RELAY, "block.draconicevolution.wyvern_relay_crystal", 1, 11_200_000, 16_000_000, 3, 16, 64, 132, 70, 60));     // 3
        JsonObject out = crystal(IO, "block.draconicevolution.wyvern_io_crystal", 1, 9_600_000, 16_000_000, 1, 3, 64, 126, 66, 64); // 4
        out.addProperty("out", true);
        out.addProperty("on", "block.draconicevolution.crafting_core");
        out.addProperty("ext", -1_800);
        n.add(out);
        n.add(crystal(WIRELESS, "block.draconicevolution.basic_wireless_crystal", 0, 2_900_000, 4_000_000, 1, 4, 32, 150, 72, 58)); // 5
        JsonObject field = crystal(FIELD, "block.draconicascension.draconic_field_crystal", 2, 22_700_000, 64_000_000, 1, 2, 127, 124, 70, 72); // 6
        field.addProperty("found", 70);
        field.addProperty("powered", 64);
        field.addProperty("limit", 64);
        field.addProperty("per", 128_000);
        n.add(field);
        n.add(crystal(RELAY, "block.draconicevolution.basic_relay_crystal", 0, 1_600_000, 4_000_000, 2, 8, 32, 160, 68, 70));          // 7
        JsonObject unl = new JsonObject();                                                                                              // 8
        unl.add("p", xyz(188, 68, 96));
        unl.addProperty("k", UNLOADED);
        n.add(unl);
        JsonObject core = new JsonObject();                                                                                             // 9
        core.add("p", xyz(156, 60, 32));
        core.addProperty("k", CORE);
        core.addProperty("tier", 5);
        core.addProperty("unlimited", false);
        core.addProperty("e", 14_200_000_000L);
        core.addProperty("m", 23_350_000_000L);
        n.add(core);
        s.add("n", n);

        JsonArray l = new JsonArray();
        l.add(link(0, 1, 0));
        l.add(link(2, 1, 82_000));
        l.add(link(1, 3, 8_500));
        l.add(link(1, 5, 73_000));
        l.add(link(1, 7, 500));
        l.add(link(3, 4, 1_800));
        l.add(link(3, 6, 2_200));
        l.add(link(7, 8, 0));
        s.add("l", l);
        JsonArray fl = new JsonArray();
        fl.add(link(2, 9));
        s.add("fl", fl);

        JsonArray m = new JsonArray();
        m.add(machine(5, "block.draconicevolution.energy_transfuser", 152, 72, 63, 32_000, 32_000, CAPPED));
        m.add(machine(5, "block.draconicevolution.grinder", 147, 71, 62, 31_800, 32_000, CAPPED));
        m.add(machine(5, "block.draconicevolution.disenchanter", 154, 70, 55, 9_200, 32_000, OK));
        m.add(machine(6, "block.draconicevolution.crafting_core", 125, 70, 75, 1_400, 32_000, OK));
        m.add(machine(6, "block.draconicevolution.reactor_injector", 121, 69, 70, 800, 32_000, OK));
        m.add(machine(6, "block.draconicevolution.stabilized_spawner", 128, 70, 69, 0, 32_000, UNPOWERED));
        s.add("mach", m);

        // CatalystTile.screenState + CatalystNet
        s.addProperty("rs", RS_ALERT);
        s.addProperty("sig", true);
        s.addProperty("cmp", CatalystLogic.comparator(CatalystLogic.totals(s).stored(), CatalystLogic.totals(s).capacity()));
        s.addProperty("age", 4);
        s.addProperty("x", POS.getX());
        s.addProperty("y", POS.getY());
        s.addProperty("z", POS.getZ());
        s.addProperty("edit", true);
        s.addProperty("owner", "Player");
        return s;
    }

    private static JsonObject crystal(String kind, String name, int tier, long e, long m, int links, int max, int range, int x, int y, int z) {
        JsonObject o = new JsonObject();
        o.add("p", xyz(x, y, z));
        o.addProperty("k", kind);
        o.addProperty("tier", tier);
        o.addProperty("e", e);
        o.addProperty("m", m);
        o.addProperty("links", links);
        o.addProperty("max", max);
        o.addProperty("range", range);
        o.addProperty("name", name);
        return o;
    }

    private static JsonObject machine(int via, String k, int x, int y, int z, long f, long cap, int state) {
        JsonObject o = new JsonObject();
        o.addProperty("via", via);
        o.add("p", xyz(x, y, z));
        o.addProperty("cap", cap);
        o.addProperty("k", k);
        o.addProperty("f", f);
        o.addProperty("s", state);
        return o;
    }

    private static JsonArray link(long... v) {
        JsonArray a = new JsonArray();
        for (long i : v) a.add(i);
        return a;
    }

    private static JsonArray xyz(int x, int y, int z) {
        JsonArray a = new JsonArray();
        a.add(x);
        a.add(y);
        a.add(z);
        return a;
    }

    private static Class<?> view() {
        try {
            return Class.forName(CatalystScreen.class.getName() + "$View");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
