package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.SidePanel;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.sensor.SensorLogic;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.sensor.SensorLogic.*;

/**
 * Screen export shots (dev only, see {@link ScreenExport}) for the Sensor, one per tier, each on a watch that tier has:
 * Drake on rain, Wyvern counting mobs in its box, Draconic counting with a filter and a "Seen" list, Chaotic counting a
 * whole ward; plus the Wyvern one with its watch list open (#118: the Ward watch greyed, "opens at Chaotic"). State
 * goes in through receive() in SensorTile.screenState's format.
 */
public final class SensorShots {
    private SensorShots() {}

    private static final BlockPos POS = new BlockPos(122, 64, -334);

    public static List<ScreenExport.Shot> shots() {
        List<ScreenExport.Shot> list = new ArrayList<>();
        for (int t = DRAKE; t <= CHAOTIC; t++) {
            int tier = t;
            list.add(new ScreenExport.Shot("sensor_" + TIER_NAMES[t], () -> screen(tier, false), s -> ((GadgetScreen) s).receive(state(tier))));
        }
        list.add(new ScreenExport.Shot("sensor_wyvern_watch_list", () -> screen(WYVERN, true), s -> ((GadgetScreen) s).receive(state(WYVERN))));
        // #213: a higher tier's watch list (more rows usable), the flat Settings and Info windows
        list.add(new ScreenExport.Shot("sensor_draconic_watch_list", () -> screen(DRACONIC, true), s -> ((GadgetScreen) s).receive(state(DRACONIC))));
        list.add(new ScreenExport.Shot("sensor_settings", SidePanel.exportOpen("settings", () -> screen(DRACONIC, false)), s -> ((GadgetScreen) s).receive(state(DRACONIC))));
        list.add(new ScreenExport.Shot("sensor_info", SidePanel.exportOpen("info", () -> screen(DRACONIC, false)), s -> ((GadgetScreen) s).receive(state(DRACONIC))));
        return list;
    }

    /** The title normally comes from the block in the world; there is none here, so set it before init builds the heading. */
    private static Screen screen(int tier, boolean list) {
        SensorView view = new SensorView(POS);
        if (list) view.openWatchList();
        GadgetScreen s = new GadgetScreen(view);
        s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension." + TIER_NAMES[tier] + "_sensor"));
        return s;
    }

    private static JsonObject state(int t) {
        Tuning u = Tuning.DEFAULT;
        int w = switch (t) {
            case DRAKE -> W_RAIN;
            case CHAOTIC -> W_WARD;
            default -> W_BOX;
        };
        int r = range(u, t, defaultRange(u, t)), iv = Math.max(minInterval(u, t, w, r), t == CHAOTIC ? 40 : DEFAULT_INTERVAL);
        long v = switch (t) {
            case DRAKE -> 1;
            case WYVERN -> 6;
            case DRACONIC -> 11;
            default -> 7;
        };
        int con = 1, cfull = 15;
        int out = isOnOff(w) ? (v > 0 ? 15 : 0) : strength(v, con, cfull);
        JsonObject o = new JsonObject();
        o.addProperty("x", POS.getX());
        o.addProperty("y", POS.getY());
        o.addProperty("z", POS.getZ());
        o.addProperty("t", t);
        o.addProperty("w", w);
        o.addProperty("inv", false);
        o.addProperty("from", 6);
        o.addProperty("to", 18);
        o.addProperty("r", r);
        o.addProperty("rmax", maxRange(u, t));
        o.addProperty("iv", iv);
        o.addProperty("ivmin", minInterval(u, t, w, r));
        o.addProperty("next", iv / 2);
        o.addProperty("con", con);
        o.addProperty("cfull", cfull);
        o.addProperty("cats", (t >= DRACONIC ? CAT_HOSTILE | CAT_ITEMS : DEFAULT_CATS) & catMask(t));
        JsonArray filter = new JsonArray(), seen = new JsonArray();
        if (hasFilters(t)) {
            for (String f : new String[]{"e:minecraft:zombie", "e:minecraft:skeleton", "i:minecraft:rotten_flesh", "p:Builder"}) filter.add(f);
            seen.add(seen("entity.minecraft.zombie", false, 2));
            seen.add(seen("item.minecraft.rotten_flesh", false, 4));
            seen.add(seen("entity.minecraft.skeleton", false, 9));
            seen.add(seen("Builder", true, 31));
        }
        o.add("filter", filter);
        o.add("seen", seen);
        o.addProperty("v", v);
        o.addProperty("out", out);
        o.addProperty("cmp", hasComparator(t) ? comparator(w, v) : 0);
        o.addProperty("st", "running");
        o.addProperty("wards", t == CHAOTIC ? 12 : 0);
        o.addProperty("wardt", t == CHAOTIC ? 16 : 0);
        o.addProperty("edit", true);
        o.addProperty("owner", "Player");
        return o;
    }

    private static JsonObject seen(String text, boolean literal, long ago) {
        JsonObject e = new JsonObject();
        e.addProperty("n", text);
        e.addProperty("lit", literal);
        e.addProperty("ago", ago);
        return e;
    }
}
