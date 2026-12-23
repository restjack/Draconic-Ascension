package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.SidePanel;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.riftmagnet.MagnetLogic;
import dev.restjack.draconicascension.weave.WeaveSides;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

/**
 * Screen export shots (dev only, see {@link ScreenExport}) for the Compact Energy Core and the Rift Magnet. Each screen
 * has one page; the sample state is fed through {@code receive} in the format the tiles' {@code screenState} sends.
 */
public final class GadgetShots {
    private GadgetShots() {}

    private static final BlockPos CORE = new BlockPos(120, 64, -330), MAGNET = new BlockPos(118, 64, -330);
    private static final String MAIN = UUID.nameUUIDFromBytes("Main Base".getBytes()).toString(),
            FARM = UUID.nameUUIDFromBytes("Farm".getBytes()).toString(),
            NETHER = UUID.nameUUIDFromBytes("Nether Hub".getBytes()).toString();

    public static List<ScreenExport.Shot> shots() {
        return List.of(
                new ScreenExport.Shot("compact_core_main", GadgetShots::core, s -> ((GadgetScreen) s).receive(coreState())),
                new ScreenExport.Shot("rift_magnet_main", GadgetShots::magnet, s -> ((GadgetScreen) s).receive(magnetState())),
                new ScreenExport.Shot("rift_magnet_settings", SidePanel.exportOpen("settings", GadgetShots::magnet), s -> ((GadgetScreen) s).receive(magnetState())),
                new ScreenExport.Shot("rift_magnet_info", SidePanel.exportOpen("info", GadgetShots::magnet), s -> ((GadgetScreen) s).receive(magnetState())),
                new ScreenExport.Shot("compact_core_info", SidePanel.exportOpen("info", GadgetShots::core), s -> ((GadgetScreen) s).receive(coreState())),
                // #212: the flat Settings window
                new ScreenExport.Shot("compact_core_settings", SidePanel.exportOpen("settings", GadgetShots::core), s -> ((GadgetScreen) s).receive(coreState())),
                // #214: the Weave Relay's flat page (its links), with no links, and its windows
                new ScreenExport.Shot("weave_relay_main", GadgetShots::relay, s -> ((GadgetScreen) s).receive(relayState(true))),
                new ScreenExport.Shot("weave_relay_empty", GadgetShots::relay, s -> ((GadgetScreen) s).receive(relayState(false))),
                new ScreenExport.Shot("weave_relay_settings", SidePanel.exportOpen("settings", GadgetShots::relay), s -> ((GadgetScreen) s).receive(relayState(true))),
                new ScreenExport.Shot("weave_relay_info", SidePanel.exportOpen("info", GadgetShots::relay), s -> ((GadgetScreen) s).receive(relayState(true))),
                // #296 (asked by #285): the Weave I/O on its Items tab (the Chest side picked) and its Redstone tab (the lamp side)
                new ScreenExport.Shot("weave_io_items", () -> io(WeaveSides.ITEMS, WeaveIoShotData.NORTH), s -> ((GadgetScreen) s).receive(WeaveIoShotData.state())),
                new ScreenExport.Shot("weave_io_redstone", () -> io(WeaveSides.REDSTONE, WeaveIoShotData.UP), s -> ((GadgetScreen) s).receive(WeaveIoShotData.state())),
                // #327: the Energy tab (no Filter: Speed, More and the rate sit one slot left), the core side picked with the long Draconic rate
                new ScreenExport.Shot("weave_io_energy", () -> io(WeaveSides.ENERGY, WeaveIoShotData.SOUTH), s -> ((GadgetScreen) s).receive(WeaveIoShotData.state())),
                // #351 (from #318): the Settings window down to its Saved designs row (a Binder with five designs), and the Saved
                // designs window over it, the longest name picked
                new ScreenExport.Shot("weave_io_settings_designs", SidePanel.exportOpen("settings", () -> io(WeaveSides.ITEMS, WeaveIoShotData.NORTH)),
                        s -> ((GadgetScreen) s).receive(WeaveIoShotData.designState())),
                new ScreenExport.Shot("weave_io_saved_designs", SidePanel.exportOpen("settings", () -> io(WeaveSides.ITEMS, WeaveIoShotData.NORTH)), s -> {
                    ((GadgetScreen) s).receive(WeaveIoShotData.designState());
                    ((WeaveView) ((GadgetScreen) s).view()).designList.exportList(WeaveIoShotData.PICKED);
                }),
                // #491: the Weave Tap (facing a Chest) on its Items tab, with the Control tab (#487) in its side column
                new ScreenExport.Shot("weave_tap", GadgetShots::tap, s -> ((GadgetScreen) s).receive(WeaveIoShotData.tapState())));
    }

    /** #296: a Draconic Weave I/O screen on tab {@code tab} with side {@code row} picked; the state comes on the page step. */
    private static Screen io(int tab, int row) {
        WeaveView v = new WeaveView(new BlockPos(WeaveIoShotData.X, WeaveIoShotData.Y, WeaveIoShotData.Z));
        v.exportPick(tab, row);
        GadgetScreen s = new GadgetScreen(v);
        s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension.draconic_weave_io"));
        return s;
    }

    /** #491: a Draconic Weave Tap facing north (a Chest there) on its Items tab; the facing is given, as there is no block. */
    private static Screen tap() {
        WeaveView v = new WeaveView(new BlockPos(WeaveIoShotData.X, WeaveIoShotData.Y, WeaveIoShotData.Z), WeaveIoShotData.NORTH);
        v.exportPick(WeaveSides.ITEMS, WeaveIoShotData.NORTH);
        GadgetScreen s = new GadgetScreen(v);
        s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension.draconic_weave_tap"));
        return s;
    }

    private static final BlockPos RELAY = new BlockPos(122, 64, -330);

    private static Screen relay() {
        GadgetScreen s = new GadgetScreen(new WeaveView(RELAY));
        s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension.draconic_weave_relay"));
        return s;
    }

    /** #214: a Draconic Relay with six links (one not loaded, one to a crystal that is gone) or none, in {@code WeaveTile.screenState}'s format. */
    private static JsonObject relayState(boolean links) {
        JsonObject o = dev.restjack.draconicascension.ScreenPlaceholders.weave(0);
        o.addProperty("x", RELAY.getX());
        o.addProperty("y", RELAY.getY());
        o.addProperty("z", RELAY.getZ());
        o.addProperty("t", 2);
        o.addProperty("io", false);
        o.addProperty("own", true);
        o.addProperty("all", true);
        o.addProperty("owner", "Player");
        o.addProperty("name", "Base wiring");
        o.addProperty("lmax", 8);
        o.addProperty("range", 64);
        o.addProperty("net", links ? 6 : 1);
        JsonArray lk = new JsonArray();
        if (links) {
            lk.add(link(12, true, true, "block.draconicascension.draconic_weave_io", "Sorting room", "128, 64, -330"));
            lk.add(link(20, true, true, "block.draconicascension.draconic_weave_io", "", "102, 64, -330"));
            lk.add(link(31, true, true, "block.draconicascension.wyvern_weave_relay", "Farm line", "122, 70, -299"));
            lk.add(link(48, true, true, "block.draconicascension.draconic_weave_tap", "Furnace stack", "122, 60, -378"));
            lk.add(link(60, true, false, "", "", "182, 64, -330")); // not loaded
            lk.add(link(9, false, true, "", "", "122, 64, -321")); // the crystal is gone
        }
        o.add("lk", lk);
        o.addProperty("links", lk.size());
        return o;
    }

    private static JsonObject link(int d, boolean ok, boolean loaded, String block, String name, String pos) {
        JsonObject l = new JsonObject();
        l.addProperty("d", d);
        l.addProperty("ok", ok);
        l.addProperty("loaded", loaded);
        l.addProperty("b", block);
        l.addProperty("n", name);
        l.addProperty("p", pos);
        return l;
    }

    /** The title normally comes from the block in the world; there is none here, so set it before init builds the heading. */
    private static Screen core() {
        GadgetScreen s = new GadgetScreen(new CompactCoreView(CORE));
        s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension.draconic_compact_energy_core"));
        return s;
    }

    private static Screen magnet() {
        GadgetScreen s = new GadgetScreen(new MagnetView(MAGNET));
        s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension.draconic_rift_magnet"));
        return s;
    }

    private static JsonObject at(BlockPos p) {
        JsonObject o = new JsonObject();
        o.addProperty("x", p.getX());
        o.addProperty("y", p.getY());
        o.addProperty("z", p.getZ());
        return o;
    }

    private static JsonObject channel(String id, String name, int colour, long stored, long cap, long in, int online) {
        JsonObject c = new JsonObject();
        c.addProperty("id", id);
        c.addProperty("n", name);
        c.addProperty("c", colour);
        c.addProperty("st", stored);
        c.addProperty("cap", cap);
        c.addProperty("in", in);
        c.addProperty("on", online);
        return c;
    }

    private static JsonArray strings(String... v) {
        JsonArray a = new JsonArray();
        for (String s : v) a.add(s);
        return a;
    }

    private static JsonArray ints(int... v) {
        JsonArray a = new JsonArray();
        for (int i : v) a.add(i);
        return a;
    }

    /** Draconic tier (t=2 since #116, default config: 1G OP, 4M OP/t), 60% full, charging, storing on "Main Base". */
    private static JsonObject coreState() {
        JsonObject o = at(CORE);
        o.addProperty("t", 2);
        o.addProperty("e", 600_000_000L);
        o.addProperty("m", 1_000_000_000L);
        o.addProperty("rate", 4_000_000L);
        o.addProperty("in", 48_000L);
        o.addProperty("out", 12_500L);
        o.addProperty("red", 0);
        o.addProperty("sig", false);
        // DOWN, UP, NORTH, SOUTH, WEST, EAST: 0 in, 1 out, 2 off
        o.add("sides", ints(0, 1, 0, 1, 2, 2));
        o.add("near", strings("block.draconicevolution.energy_pylon", "block.minecraft.chest", "block.draconicevolution.energy_pylon", "", "", ""));
        o.addProperty("edit", true);
        o.addProperty("store", true);
        o.addProperty("son", true);
        o.addProperty("sowner", "Player");
        o.addProperty("chan", MAIN);
        o.addProperty("chn", "Main Base");
        o.addProperty("chc", 0x3FA9F5);
        JsonArray chans = new JsonArray();
        for (JsonObject c : new JsonObject[]{chId(MAIN, "Main Base", 0x3FA9F5), chId(FARM, "Farm", 0x6CC24A)}) chans.add(c);
        o.add("chans", chans);
        return o;
    }

    private static JsonObject chId(String id, String name, int colour) {
        JsonObject c = new JsonObject();
        c.addProperty("id", id);
        c.addProperty("n", name);
        c.addProperty("c", colour);
        return c;
    }

    /** Draconic tier (t=2 since #121, default config: reach 16, 4M OP buffer, 250k XP tank), running on "Main Base" with a deny filter. */
    private static JsonObject magnetState() {
        int[] rad = {12, 6, 12};
        JsonObject o = at(MAGNET);
        o.addProperty("t", 2);
        o.addProperty("e", 2_650_000L);
        o.addProperty("m", 4_000_000L);
        o.add("rad", ints(rad));
        o.add("off", ints(0, 4, 0));
        o.addProperty("vol", MagnetLogic.volume(rad));
        o.addProperty("rmax", 16);
        o.addProperty("on", true);
        o.addProperty("items", true);
        o.addProperty("xpon", true);
        o.addProperty("claimsok", true);
        o.addProperty("area", true);
        o.addProperty("red", 0);
        o.addProperty("sig", false);
        o.addProperty("fmode", MagnetLogic.FILTER_DENY);
        o.add("filter", strings("minecraft:rotten_flesh", "minecraft:cobblestone", "minecraft:gravel", "#c:seeds", "minecraft:poisonous_potato"));
        // DOWN, UP, NORTH, SOUTH, WEST, EAST
        JsonArray push = new JsonArray();
        for (boolean b : new boolean[]{true, false, false, false, true, false}) push.add(b);
        o.add("push", push);
        o.add("near", strings("block.minecraft.chest", "", "", "", "block.minecraft.hopper", ""));
        o.addProperty("xp", 96_420L);
        o.addProperty("xpmax", 250_000L);
        o.addProperty("used", 7);
        o.addProperty("slots", 18);
        o.addProperty("count", 291);
        o.addProperty("state", "running");
        o.addProperty("upkeep", MagnetLogic.upkeep(256, 1, 16, rad));
        o.addProperty("upfull", MagnetLogic.upkeep(256, 1, 16));
        o.addProperty("pitem", 200L);
        o.addProperty("pxp", 100L);
        o.addProperty("pulled", 18_734L);
        o.addProperty("pulledxp", 412_060L);
        o.addProperty("edit", true);
        o.addProperty("owner", "Player");
        o.addProperty("chan", MAIN);
        JsonObject main = channel(MAIN, "Main Base", 0x3FA9F5, 412_000_000L, 1_000_000_000L, 48_000L, 3);
        o.add("cview", main);
        JsonArray chans = new JsonArray();
        chans.add(main.deepCopy());
        chans.add(channel(FARM, "Farm", 0x6CC24A, 18_000_000L, 64_000_000L, 2_000L, 1));
        chans.add(channel(NETHER, "Nether Hub", 0xE0603A, 0L, 0L, 0L, 0));
        o.add("chans", chans);
        return o;
    }
}
