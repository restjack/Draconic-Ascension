package dev.restjack.draconicascension.catalyst.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.catalyst.CatalystLogic;
import dev.restjack.draconicascension.catalyst.NetworkMap;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Dev screen export (see {@link ScreenExport}): the Network Map (#10) on sample data built by the real summary code
 * ({@link NetworkMap#summary}). Four Monitors: the Monitor screen's sample network in the Overworld (one relay moved
 * out past its range, so the link warning shows; two Ward chunks), a second Overworld Monitor not linked, one in the
 * Nether before its first reading, and a stranger-style limited one in the End.
 */
public final class NetworkMapShots {
    private NetworkMapShots() {}

    private static final String OW = "minecraft:overworld";
    private static final Class<?> VIEW = NetworkMapScreen.View.class;

    public static List<Shot> shots() {
        Supplier<Screen> make = () -> new NetworkMapScreen(null);
        List<Shot> list = new ArrayList<>();
        list.add(new Shot("network_map", make, s -> show(s, 0, -1, sample())));
        list.add(new Shot("network_map_crystal", make, s -> show(s, 0, 1, sample())));
        list.add(new Shot("network_map_warnings", make, s -> show(s, 1, -1, sample())));
        list.add(new Shot("network_map_empty", make, s -> show(s, 0, -1, NetworkMap.summary(List.of(), viewer(), null, 0, 0, 0))));
        JsonObject err = new JsonObject();
        err.addProperty("err", "no_tablet");
        list.add(new Shot("network_map_no_tablet", make, s -> show(s, 0, -1, err)));
        list.add(new Shot("network_map_settings", SidePanel.exportOpen("settings", make), s -> show(s, 0, -1, sample())));
        list.add(new Shot("network_map_info", SidePanel.exportOpen("info", make), s -> show(s, 0, -1, sample())));
        return list;
    }

    private static void show(Screen s, int tab, int node, JsonObject msg) {
        ScreenExport.setField(null, VIEW, "tab", tab);
        ScreenExport.setField(null, VIEW, "pickDim", null);
        ScreenExport.setField(null, VIEW, "pickPos", null);
        Object view = ScreenExport.getField(s, NetworkMapScreen.class, "view");
        ScreenExport.setField(view, VIEW, "fittedTo", "");
        ((NetworkMapScreen) s).receive(msg.deepCopy());
        ScreenExport.setField(view, VIEW, "node", node);
        ScreenExport.setField(view, VIEW, "flash", null);
    }

    private static NetworkMap.Viewer viewer() {
        return new NetworkMap.Viewer(OW, 150, 70, 60);
    }

    private static JsonObject sample() {
        JsonObject net = CatalystShots.snapshot();
        // the Drake relay (7) moved far east: its link from the hub is now longer than either crystal's range
        CatalystLogic.node(net, 7).add("p", xyz(290, 68, 70));
        JsonObject lone = CatalystShots.snapshot();
        JsonArray only = new JsonArray();
        JsonObject cat = CatalystLogic.node(lone, 0).deepCopy();
        cat.addProperty("links", 0);
        only.add(cat);
        lone.add("n", only);
        lone.add("l", new JsonArray());
        lone.add("fl", new JsonArray());
        lone.add("mach", new JsonArray());
        List<NetworkMap.Entry> e = List.of(
                new NetworkMap.Entry(OW, 140, 66, 52, net),
                new NetworkMap.Entry(OW, -420, 71, 318, lone),
                new NetworkMap.Entry("minecraft:the_nether", 18, 40, -7, null),
                new NetworkMap.Entry("minecraft:the_end", 1002, 60, 40, CatalystLogic.limited(CatalystShots.snapshot())));
        JsonObject o = NetworkMap.summary(e, viewer(), OW, 140, 66, 52);
        // two Ward chunks, as NetworkMapService adds them from the Ward index
        JsonArray wc = new JsonArray();
        for (int v : new int[]{8, 2, 8, 3}) wc.add(v);
        o.getAsJsonArray("mons").get(o.get("sel").getAsInt()).getAsJsonObject().add("wc", wc);
        return o;
    }

    private static JsonArray xyz(int x, int y, int z) {
        JsonArray a = new JsonArray();
        a.add(x);
        a.add(y);
        a.add(z);
        return a;
    }
}
