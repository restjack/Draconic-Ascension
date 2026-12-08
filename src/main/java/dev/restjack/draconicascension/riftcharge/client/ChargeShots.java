package dev.restjack.draconicascension.riftcharge.client;

import codechicken.lib.data.MCDataOutput;
import com.brandon3055.draconicevolution.init.DEContent;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import dev.restjack.draconicascension.riftcharge.ChargeLogic.Group;
import dev.restjack.draconicascension.riftcharge.ChargerMenu;
import dev.restjack.draconicascension.riftcharge.ChargerTile;
import dev.restjack.draconicascension.riftcharge.RiftCharge;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Screen export shots (dev only, see {@link ScreenExport}) for Rift charging: the Rift Charger screen per tier (Drake
 * pad, Wyvern area grid, Draconic with 3 paired Link Cards) and the charging page (K),
 * each fed the same JSON the server sends (ChargerTile.screenState, ChargeService.pageState). The Rift Crystal slot
 * screen went with the slots (#95).
 */
public final class ChargeShots {
    private ChargeShots() {}

    private static final BlockPos POS = new BlockPos(212, 70, -96);

    public static List<Shot> shots() {
        return List.of(
                charger("drake", ChargeLogic.DRAKE),
                charger("wyvern", ChargeLogic.WYVERN),
                charger("draconic", ChargeLogic.DRACONIC),
                charger("settings", ChargeLogic.DRACONIC),
                charger("info", ChargeLogic.DRACONIC),
                new Shot("charging_page_main", ChargePageScreen::new, s -> ((ChargePageScreen) s).receive(page(false))),
                new Shot("charging_page_paused", ChargePageScreen::new, s -> ((ChargePageScreen) s).receive(page(true))));
    }

    // ### Rift Charger

    private static Shot charger(String name, int tier) {
        ChargerTile[] made = new ChargerTile[1];
        Supplier<Screen> make = () -> {
            ChargerTile tile = new ChargerTile(POS, RiftCharge.BLOCK_LIST.get(tier).get().defaultBlockState()) {
                @Override
                public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
            };
            tile.opStorage.modifyEnergyStored(tile.opStorage.getMaxOPStored() * 65 / 100);
            tile.items.setStackInSlot(0, new ItemStack(DEContent.CAPACITOR_WYVERN.get()));
            tile.items.setStackInSlot(2, new ItemStack(DEContent.CAPACITOR_DRACONIC.get()));
            made[0] = tile;
            Inventory inv = sampleInventory();
            return new ChargerScreen.Screen(new ChargerMenu(0, inv, tile), inv, tile.getBlockState().getBlock().getName());
        };
        // "settings" / "info": the Draconic charger with that side window open (#86)
        if (name.equals("settings") || name.equals("info")) make = SidePanel.exportOpen(name, make);
        return new Shot("rift_charger_" + name, make, s -> ((ChargerScreen.Screen) s).receive(chargerState(made[0])));
    }

    /** Same keys as ChargerTile.screenState, values from the config defaults for the tier. */
    private static JsonObject chargerState(ChargerTile tile) {
        int t = tile.tier;
        boolean draconic = t >= ChargeLogic.DRACONIC;
        int reach = new int[]{0, 8, 16, 32}[t], rad = t >= ChargeLogic.WYVERN ? Math.min(4, reach) : 0;
        JsonObject o = pos(new JsonObject());
        o.addProperty("t", t);
        o.addProperty("e", tile.opStorage.getOPStored());
        o.addProperty("m", tile.opStorage.getMaxOPStored());
        o.addProperty("name", draconic ? "Base Charger" : "");
        o.addProperty("owner", "Player");
        o.addProperty("edit", true);
        o.addProperty("accept", ChargeLogic.ACCEPT_TEAM);
        o.addProperty("show", draconic);
        o.addProperty("area", t >= ChargeLogic.WYVERN);
        o.add("rad", ints(rad, rad == 0 ? 0 : 2, rad));
        o.add("off", ints(0, rad == 0 ? 0 : 1, 0));
        o.addProperty("rmax", reach);
        o.addProperty("rdef", rad);
        o.addProperty("upk", draconic ? 2_000 : 0);
        o.addProperty("paid", true);
        o.addProperty("sec", new long[]{0, 640_000, 14_400_000, 0}[t]);
        o.addProperty("fee", 10.0);
        o.addProperty("dfee", 15.0);
        o.addProperty("cap", new long[]{32_000, 64_000, 1_000_000, 16_000_000}[t]);
        o.addProperty("thr", new long[]{32_000, 128_000, 4_000_000, 64_000_000}[t]);
        o.addProperty("ccap", new int[]{0, 0, 8, 32}[t]);
        o.addProperty("cupk", new long[]{0, 0, 1_000, 4_000}[t]);
        JsonArray chans = new JsonArray();
        chans.add(channel("Main Grid", 0xC890FF));
        chans.add(channel("Reactor Line", 0x40F0E0));
        o.add("chans", chans);
        o.addProperty("ch", t == ChargeLogic.DRAKE ? "" : uuid("Main Grid").toString());
        o.addProperty("chn", t == ChargeLogic.DRAKE ? "" : "Main Grid");
        o.addProperty("chc", t == ChargeLogic.DRAKE ? 0 : 0xC890FF);
        o.addProperty("api", true);
        JsonArray cards = new JsonArray();
        if (draconic) {
            cards.add(card("Player", true, 0, true, true, true, 9_600_000));
            cards.add(card("Builder", true, 1, true, true, true, 0));
            cards.add(card("Miner", false, 2, true, false, true, 0));
        }
        o.add("cards", cards);
        return o;
    }

    private static JsonObject card(String who, boolean primary, int priority, boolean online, boolean carried, boolean ok, long last) {
        JsonObject c = new JsonObject();
        c.addProperty("u", uuid(who).toString());
        c.addProperty("who", who);
        c.addProperty("code", ChargeLogic.codeText(uuid(who).getLeastSignificantBits()));
        c.addProperty("pri", primary);
        c.addProperty("p", priority);
        c.addProperty("on", online);
        c.addProperty("carried", carried);
        c.addProperty("ok", ok);
        c.addProperty("last", last);
        return c;
    }

    private static JsonObject channel(String name, int colour) {
        JsonObject c = new JsonObject();
        c.addProperty("id", uuid(name).toString());
        c.addProperty("n", name);
        c.addProperty("c", colour);
        return c;
    }

    /** No player, so the hotbar holds a few things to look lived in. */
    private static Inventory sampleInventory() {
        Inventory inv = ScreenExport.noPlayerInventory();
        inv.setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        inv.setItem(1, new ItemStack(Items.DIAMOND_SWORD));
        inv.setItem(2, new ItemStack(Items.TORCH, 48));
        inv.setItem(8, new ItemStack(Items.COOKED_BEEF, 23));
        inv.setItem(9, new ItemStack(Items.REDSTONE, 64));
        return inv;
    }

    // ### Charging page (K)

    /** Same keys as ChargeService.pageState: 3 paired chargers (active, backup with a hidden location, offline). */
    private static JsonObject page(boolean paused) {
        JsonObject o = new JsonObject();
        o.addProperty("s", "page");
        o.addProperty("groups", paused ? ChargeLogic.ALL_GROUPS & ~(1 << Group.OFFHAND.ordinal()) : ChargeLogic.ALL_GROUPS);
        o.addProperty("order", paused ? 2 : 0);
        o.addProperty("below", paused ? 100 : 80);
        o.addProperty("skip", !paused);
        o.addProperty("force", false);
        o.addProperty("paused", paused);
        JsonArray pins = new JsonArray();
        if (paused) {
            pins.add(ChargeLogic.key(Group.ARMOR, 2));
            pins.add(ChargeLogic.key(Group.HOTBAR, 0));
            pins.add(ChargeLogic.key(Group.MAIN, 4));
        }
        o.add("pins", pins);
        o.addProperty("sec", paused ? 0 : 9_600_000);
        o.addProperty("lead", paused ? "" : "Base Charger");
        o.addProperty("leadPrimary", !paused);
        o.addProperty("curios", false);
        JsonArray list = new JsonArray();
        list.add(row("minecraft:overworld", POS, true, "Base Charger", ChargeLogic.DRACONIC, "Player", true, 0, true, paused ? "STANDBY" : "ACTIVE"));
        list.add(row("minecraft:the_nether", new BlockPos(-40, 32, 118), false, "Mine Outpost", ChargeLogic.CHAOTIC, "Miner", false, 2, true, "STANDBY"));
        list.add(row("minecraft:overworld", new BlockPos(-610, 72, 455), true, "", ChargeLogic.DRACONIC, "Builder", true, 1, false, "OFFLINE"));
        o.add("list", list);
        return o;
    }

    private static JsonObject row(String dim, BlockPos p, boolean visible, String name, int tier, String owner, boolean primary, int priority,
                                  boolean loaded, String status) {
        JsonObject r = new JsonObject();
        r.addProperty("at", dim + "|" + p.asLong());
        r.addProperty("dim", dim);
        if (visible) {
            r.addProperty("x", p.getX());
            r.addProperty("y", p.getY());
            r.addProperty("z", p.getZ());
        }
        r.addProperty("name", name);
        r.addProperty("tier", tier);
        r.addProperty("owner", owner);
        r.addProperty("pri", primary);
        r.addProperty("p", priority);
        r.addProperty("loaded", loaded);
        r.addProperty("st", status);
        return r;
    }

    // ### helpers

    private static JsonObject pos(JsonObject o) {
        o.addProperty("x", POS.getX());
        o.addProperty("y", POS.getY());
        o.addProperty("z", POS.getZ());
        return o;
    }

    private static JsonArray ints(int... v) {
        JsonArray a = new JsonArray();
        for (int i : v) a.add(i);
        return a;
    }

    private static UUID uuid(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes());
    }
}
