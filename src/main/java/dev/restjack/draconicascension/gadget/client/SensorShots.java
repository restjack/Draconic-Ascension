package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.sensor.SensorLogic;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static dev.restjack.draconicascension.sensor.SensorLogic.*;

/**
 * Screen export shots (dev only, see {@link ScreenExport}) for the Draconic Sensor, one per tier, each on a watch that
 * tier has: Drake on rain, Wyvern counting mobs in its box, Draconic counting with a filter and a "Seen" list, Chaotic
 * on an energy core feeding a Rift channel. State goes in through receive() in SensorTile.screenState's format.
 */
public final class SensorShots {
    private SensorShots() {}

    private static final BlockPos POS = new BlockPos(122, 64, -334);
    private static final String MAIN = UUID.nameUUIDFromBytes("Main Base".getBytes()).toString(),
            FARM = UUID.nameUUIDFromBytes("Farm".getBytes()).toString();

    public static List<ScreenExport.Shot> shots() {
        List<ScreenExport.Shot> list = new ArrayList<>();
        for (int t = DRAKE; t <= CHAOTIC; t++) {
            int tier = t;
            list.add(new ScreenExport.Shot("sensor_" + TIER_NAMES[t], () -> screen(tier), s -> ((GadgetScreen) s).receive(state(tier))));
        }
        return list;
    }

    /** The title normally comes from the block in the world; there is none here, so set it before init builds the heading. */
    private static Screen screen(int tier) {
        GadgetScreen s = new GadgetScreen(new SensorView(POS));
        s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension." + TIER_NAMES[tier] + "_sensor"));
        return s;
    }

    private static JsonObject state(int t) {
        Tuning u = Tuning.DEFAULT;
        int w = switch (t) {
            case DRAKE -> W_RAIN;
            case CHAOTIC -> W_ENERGY;
            default -> W_BOX;
        };
        int r = range(u, t, defaultRange(u, t)), iv = Math.max(minInterval(u, t, w, r), t == CHAOTIC ? 40 : DEFAULT_INTERVAL);
        long v = switch (t) {
            case DRAKE -> 1;
            case WYVERN -> 6;
            case DRACONIC -> 11;
            default -> 67;
        };
        int con = 1, cfull = 15, pon = 20, pfull = 90;
        int out = isOnOff(w) ? (v > 0 ? 15 : 0) : w == W_ENERGY ? strength(v, pon, pfull) : strength(v, con, cfull);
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
        o.addProperty("pon", pon);
        o.addProperty("pfull", pfull);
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
        o.addProperty("wards", 0);
        o.addProperty("wardt", 0);
        o.addProperty("src", SRC_CORE);
        o.addProperty("core", t == CHAOTIC ? "120, 60, -344" : "");
        o.addProperty("cdim", t == CHAOTIC ? "(overworld)" : "");
        o.addProperty("edit", true);
        o.addProperty("owner", "Player");
        o.addProperty("hand", "");
        JsonArray chans = new JsonArray();
        if (hasRift(t)) {
            o.addProperty("chan", MAIN);
            o.addProperty("son", true);
            o.addProperty("chn", "Main Base");
            o.addProperty("chc", 0x3FA9F5);
            o.addProperty("chsig", out);
            chans.add(chan(MAIN, "Main Base", 0x3FA9F5));
            chans.add(chan(FARM, "Farm", 0x6CC24A));
        } else {
            o.addProperty("chan", "");
            o.addProperty("son", false);
        }
        o.add("chans", chans);
        return o;
    }

    private static JsonObject seen(String text, boolean literal, long ago) {
        JsonObject e = new JsonObject();
        e.addProperty("n", text);
        e.addProperty("lit", literal);
        e.addProperty("ago", ago);
        return e;
    }

    private static JsonObject chan(String id, String name, int colour) {
        JsonObject c = new JsonObject();
        c.addProperty("id", id);
        c.addProperty("n", name);
        c.addProperty("c", colour);
        return c;
    }
}
