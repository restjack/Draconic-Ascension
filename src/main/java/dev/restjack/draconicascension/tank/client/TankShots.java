package dev.restjack.draconicascension.tank.client;

import codechicken.lib.data.MCDataOutput;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.tank.TankLogic;
import dev.restjack.draconicascension.tank.TankMenu;
import dev.restjack.draconicascension.tank.TankTile;
import dev.restjack.draconicascension.tank.Tanks;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Screen export shots (dev only, see {@link ScreenExport}) for the Rift Tank (#210): its three pages, a tank on no
 * channel, and the Settings and Info windows. Each is fed a view in the same shape as TankTile.buildView.
 */
public final class TankShots {
    private TankShots() {}

    private static final BlockPos POS = new BlockPos(-148, 66, 302);

    public static List<Shot> shots() {
        return List.of(
                shot("fluids", 0, true),
                shot("channel", 1, true),
                shot("filter", 2, true),
                shot("not_linked", 0, false),
                shot("settings", 0, true),
                shot("info", 0, true));
    }

    private static Shot shot(String name, int page, boolean linked) {
        TankTile[] made = new TankTile[1];
        Supplier<Screen> make = () -> {
            TankTile tile = new TankTile(POS, Tanks.block(2).defaultBlockState()) {
                @Override
                public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
            };
            tile.view.set(view(linked).toString());
            made[0] = tile;
            Inventory inv = ScreenExport.noPlayerInventory();
            return new TankScreen.Screen(new TankMenu(0, inv, tile), inv, tile.getBlockState().getBlock().getName());
        };
        if (name.equals("settings") || name.equals("info")) make = SidePanel.exportOpen(name, make);
        return new Shot("rift_tank_" + name, make, s -> ((TankScreen.Screen) s).exportPage(page));
    }

    /** Same keys as TankTile.buildView: a Draconic tank on "Main Store", three fluids, a filter card. */
    static JsonObject view(boolean linked) {
        JsonObject o = new JsonObject();
        o.add("key", ints(14, 4, 11));
        o.addProperty("sc", 1);
        o.addProperty("tier", 2);
        o.addProperty("own", "Player");
        o.addProperty("name", linked ? "Main Store" : "");
        o.addProperty("lk", linked);
        o.addProperty("st", linked ? TankLogic.ST_READY : TankLogic.ST_NOT_LINKED);
        o.addProperty("op", 640_000);
        o.addProperty("opcap", 1_000_000);
        o.addProperty("mode", 0);
        o.addProperty("cmp", 0);
        o.addProperty("show", 0);
        o.addProperty("sig", 9);
        o.addProperty("unit", TankLogic.UNIT_B);
        o.addProperty("pick", 1);
        o.addProperty("slosh", true);
        o.addProperty("beam", false);
        o.addProperty("crosses", true);
        o.addProperty("cost", 2);
        o.addProperty("cards", 3);
        o.addProperty("maxrate", 8_000);
        o.addProperty("msg", "");
        o.add("sides", ints(1, 2, 0, 0, 3, 0));
        o.add("rates", ints(1_000, 1_000, 0, 0, 500, 0));
        JsonArray sfl = new JsonArray();
        for (int i = 0; i < 6; i++) sfl.add(i == 1 ? "minecraft:lava" : "");
        o.add("sfl", sfl);
        JsonArray kinds = new JsonArray();
        kinds.add("filter");
        kinds.add("");
        kinds.add("");
        kinds.add("");
        o.add("kinds", kinds);
        JsonObject filter = new JsonObject();
        filter.addProperty("allow", true);
        JsonArray list = new JsonArray();
        list.add("minecraft:water");
        list.add("minecraft:lava");
        filter.add("list", list);
        o.add("filter", filter);
        if (!linked) return o;
        o.addProperty("cap", 256_000);
        o.addProperty("away", 0);
        o.addProperty("home", true);
        o.addProperty("members", 3);
        o.addProperty("xp", 1_250);
        o.addProperty("xpcap", 10_000);
        o.addProperty("xpl", false);
        JsonArray slots = new JsonArray();
        slots.add(slot("minecraft:water", 182_000, null, 0, 40));
        slots.add(slot("minecraft:lava", 96_500, "minecraft:lava", 1, -20));
        slots.add(slot(null, 0, null, 2, 0));
        slots.add(slot(null, 0, null, 0, 0));
        o.add("slots", slots);
        o.add("spill", ints(14, -1, -1));
        o.addProperty("al", true);
        o.addProperty("ab", true);
        o.addProperty("apct", 90);
        JsonArray hist = new JsonArray();
        int[][] start = {{50, 71}, {60, 38}, {0, 0}, {0, 0}};
        for (int[] s : start) {
            JsonArray row = new JsonArray();
            for (int j = 0; j < TankLogic.SAMPLES; j++) row.add(s[0] + (s[1] - s[0]) * j / (TankLogic.SAMPLES - 1));
            hist.add(row);
        }
        o.add("hist", hist);
        return o;
    }

    private static JsonObject slot(String fluid, long amount, String lock, int overflow, long rate) {
        JsonObject r = new JsonObject();
        if (fluid != null && amount > 0) r.addProperty("f", fluid);
        r.addProperty("a", amount);
        if (lock != null) r.addProperty("lk", lock);
        r.addProperty("of", overflow);
        r.addProperty("r", rate);
        return r;
    }

    private static JsonArray ints(int... v) {
        JsonArray a = new JsonArray();
        for (int i : v) a.add(i);
        return a;
    }
}
