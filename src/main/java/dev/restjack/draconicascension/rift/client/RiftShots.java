package dev.restjack.draconicascension.rift.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.rift.RiftUi;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Dev tool: Rift screen shots for {@link ScreenExport} (Draconic Rift Crystal, Rift Meter, Creative Rift Crystal in Void and Source mode, #128),
 * one per page. Sample state is fed through {@link RiftScreen#receive} in the exact JSON {@link RiftUi#state} sends;
 * the page is picked by setting the screen's private {@code View.tab}.
 */
public final class RiftShots {
    private RiftShots() {}

    private static final String OW = "minecraft:overworld";
    private static final long T = 1_795_300_000_000L, HOUR = 3_600_000L;
    private static final BlockPos CRYSTAL = new BlockPos(120, 64, -340), METER = new BlockPos(118, 64, -338), VOID = new BlockPos(-24, 70, 512);
    private static final String MAIN = id("Main Base Power"), BENCH = id("Test Bench");

    public static List<ScreenExport.Shot> shots() {
        List<ScreenExport.Shot> list = new ArrayList<>();
        add(list, "rift_crystal_", screen(CRYSTAL, "draconic_rift_crystal"), crystal(),
                new String[]{"link", "sides", "network", "channel", "extras"},
                new int[]{RiftScreen.LINK, RiftScreen.SIDES, RiftScreen.NETWORK, RiftScreen.CHANNEL, RiftScreen.EXTRAS});
        add(list, "rift_meter_", screen(METER, "rift_meter"), meter(),
                new String[]{"link", "device", "network", "channel"},
                new int[]{RiftScreen.LINK, RiftScreen.DEVICE, RiftScreen.NETWORK, RiftScreen.CHANNEL});
        add(list, "rift_void_", screen(VOID, "creative_rift_crystal"), voidCrystal(),
                new String[]{"link", "sides", "network", "channel", "void"},
                new int[]{RiftScreen.LINK, RiftScreen.SIDES, RiftScreen.NETWORK, RiftScreen.CHANNEL, RiftScreen.VOID});
        add(list, "rift_creative_", screen(VOID, "creative_rift_crystal"), sourceCrystal(), new String[]{"source"}, new int[]{RiftScreen.VOID});
        return list;
    }

    private static void add(List<ScreenExport.Shot> list, String prefix, Supplier<Screen> make, JsonObject state, String[] names, int[] tabs) {
        for (int k = 0; k < names.length; k++) list.add(new ScreenExport.Shot(prefix + names[k], make, page(state, tabs[k])));
    }

    /** Offline the screen's title falls back to "Rift network" (no level to read the block from): set the block's name. */
    private static Supplier<Screen> screen(BlockPos pos, String block) {
        return () -> {
            RiftScreen s = new RiftScreen(pos);
            s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension." + block));
            return s;
        };
    }

    /** State first (receive resets a tab the block does not have), then the tab. */
    private static Consumer<Screen> page(JsonObject state, int tab) {
        return s -> {
            RiftScreen r = (RiftScreen) s;
            r.receive(state.deepCopy());
            Object view = ScreenExport.getField(r, RiftScreen.class, "view");
            ScreenExport.setField(view, view.getClass(), "tab", tab);
        };
    }

    // ### the three blocks

    private static JsonObject crystal() {
        JsonObject o = common(CRYSTAL, 0, 2);
        put(o, "st", "running", "on", true, "e", 9_600_000L, "m", 16_000_000L, "rate", 2_450_000L, "lim", 0, "prio", 5, "over", true, "mode", 0,
                "faces", arr(2, 0, 2, 0, 0, 1), "red", 0, "sig", false, "cmp", 1, "load", true, "lc", true, "up", false,
                "beam", true, "res", 20, "emg", 100, "core", arr(1_850_000_000L, 2_500_000_000L),
                "slots", obj("items", arr(obj("id", "draconicevolution:wyvern_capacitor", "n", "Wyvern Capacitor", "e", 41_500_000L, "m", 64_000_000L), obj()),
                        "in", 0, "out", 8_000_000L, "mode", 0, "ch", true, "on", true, "rate", 2_450_000L),
                "surge", 0, "cd", 0, "sent", 2_450_000L, "got", 0, "sfin", 2_450_000L, "sfout", 0, "forb", false, "links", 2, "maxLinks", 4,
                "own", "Player", "cmpOut", 9);
        mainChannel(o);
        return o;
    }

    private static JsonObject meter() {
        JsonObject o = common(METER, 4, 0);
        put(o, "st", "running", "on", true, "red", 0, "fb", 1_000_000L, "cmp", 0, "low", 25, "snd", true, "rso", false, "off", true, "src", false,
                "al", false, "own", "Player", "cmpOut", 4);
        mainChannel(o);
        return o;
    }

    private static JsonObject voidCrystal() {
        JsonObject o = common(VOID, 0, 4);
        put(o, "st", "void", "on", true, "e", 0, "m", Long.MAX_VALUE / 4, "rate", 0, "lim", 0, "prio", 0, "over", false, "mode", 1,
                "faces", arr(0, 0, 0, 0, 0, 2), "red", 0, "sig", false, "cmp", 0, "load", false, "lc", false, "up", false,
                "beam", true, "res", 0, "emg", 100, "slots", obj("items", arr(obj(), obj()), "in", 0, "out", 0, "mode", 1, "ch", true, "on", true, "rate", 0),
                "surge", 0, "cd", 0, "sent", 0, "got", 6_820_000L, "sfin", 410_000L, "sfout", 0, "forb", false, "links", 0, "maxLinks", 8,
                "own", "Player", "cmpOut", 11,
                "void", true, "vcap", 10_000_000L, "vlast", 6_820_000L, "vavg", 6_410_000L, "vpeak", 9_870_000L, "vtotal", 48_300_000_000L);
        bench(o);
        return o;
    }

    /** The same Creative Rift Crystal switched to Source (#128): an input, no void numbers. */
    private static JsonObject sourceCrystal() {
        JsonObject o = voidCrystal();
        for (String k : new String[]{"void", "vcap", "vlast", "vavg", "vpeak", "vtotal"}) o.remove(k);
        put(o, "st", "running", "mode", 0, "sent", 6_820_000L, "got", 0, "cmpOut", 0);
        return o;
    }

    /** Block position, kind, tier, tuning, the channel list, mutes ("Source lost" muted) and the clipboard. */
    private static JsonObject common(BlockPos pos, int kind, int tier) {
        JsonObject o = obj("x", pos.getX(), "y", pos.getY(), "z", pos.getZ(), "kind", kind, "tier", tier, "edit", true, "tu", tuning());
        put(o, "list", arr(
                        chan(MAIN, "Main Base Power", 0xA850FF, 0, "Player", 1, 0, 7),
                        chan(id("Nether Outpost"), "Nether Outpost", 0xFFB020, 3, "Builder", 0, 1, 3),
                        chan(id("Public Grid"), "Public Grid", 0x4FF0E0, 5, "Miner", 2, 2, 9),
                        chan(BENCH, "Test Bench", 0xFF4040, 6, "Player", 0, 0, 3)),
                "mutes", 4, "clip", obj("t", 2, "m", 1, "k", 0));
        return o;
    }

    // ### the two channels

    private static void mainChannel(JsonObject o) {
        put(o, "ch", MAIN, "chn", "Main Base Power", "chc", 0xA850FF, "chi", 0, "cho", "Player", "team", "", "vis", 1, "bal", 0, "role", 0,
                "isOwner", true, "signal", 0, "fin", 2_450_000L, "fout", 2_290_000L, "fees", 160_000L, "cs", 1_240_000_000L, "cc", 4_000_000_000L,
                "members", 7, "online", 5, "chId", MAIN);
        JsonObject store = row(OW, 124, 64, -344, 2, 0, 0, "Player", true, true, true, 0, 0, "running", true);
        store.addProperty("e", 1_240_000_000L);
        put(o, "net", arr(
                row(OW, 120, 64, -340, 0, 2, 0, "Player", true, true, true, 2_450_000L, 0, "running", true),
                row(OW, 98, 70, -310, 0, 1, 1, "Builder", true, true, true, 0, 256_000L, "rate_limit", false),
                row("minecraft:the_nether", 15, 40, -42, 0, 3, 1, "Miner", true, true, true, 0, 2_034_000L, "running", false),
                store,
                row(OW, 118, 64, -338, 4, 0, 0, "Player", true, true, true, 0, 0, "running", true),
                row("minecraft:the_end", 300, 62, -12, 0, 2, 2, "Miner", false, true, false, 0, 0, "disabled", false),
                row(OW, 2210, 71, 904, 0, 0, 1, "Farmer", true, false, false, -1, -1, null, false)));
        long[] seed = {11};
        put(o, "hin", longs(ScreenExport.series(seed, 2_450_000, 500_000)), "hout", longs(ScreenExport.series(seed, 2_290_000, 500_000)));
        put(o, "roles", arr(role("Player", 0), role("Builder", 1), role("Miner", 2), role("Farmer", 2), role("Visitor", 3)));
        put(o, "log", arr(
                log(-150, "Player", "created"),
                log(-149, "Player", "joined|crystal|overworld 120, 64, -340"),
                log(-120, "Player", "role|Builder|manager"),
                log(-119, "Builder", "joined|crystal|overworld 98, 70, -310"),
                log(-96, "Player", "vis|1"),
                log(-72, "Miner", "joined|crystal|the_nether 15, 40, -42"),
                log(-70, "Player", "joined|meter|overworld 118, 64, -338"),
                log(-48, "Player", "role|Miner|member"),
                log(-30, "Miner", "joined|crystal|the_end 300, 62, -12"),
                log(-20, "Farmer", "joined|crystal|overworld 2210, 71, 904"),
                log(-3, "Miner", "disabled|300, 62, -12")));
    }

    private static void bench(JsonObject o) {
        put(o, "ch", BENCH, "chn", "Test Bench", "chc", 0xFF4040, "chi", 6, "cho", "Player", "team", "", "vis", 0, "bal", 2, "role", 0,
                "isOwner", true, "signal", 0, "fin", 6_900_000L, "fout", 6_820_000L, "fees", 0, "cs", 0, "cc", 0,
                "members", 3, "online", 3, "chId", BENCH);
        put(o, "net", arr(
                row(OW, -24, 70, 512, 0, 4, 1, "Player", true, true, true, 0, 6_820_000L, "void", true),
                row(OW, -28, 70, 512, 0, 4, 0, "Player", true, true, true, 6_900_000L, 0, "running", true),
                row(OW, -26, 70, 514, 4, 0, 0, "Builder", true, true, true, 0, 0, "running", false)));
        long[] seed = {23};
        put(o, "hin", longs(ScreenExport.series(seed, 6_900_000, 300_000)), "hout", longs(ScreenExport.series(seed, 6_820_000, 300_000)));
        put(o, "roles", arr(role("Player", 0), role("Builder", 2)));
        put(o, "log", arr(
                log(-30, "Player", "created"),
                log(-29, "Player", "joined|crystal|overworld -28, 70, 512"),
                log(-29, "Player", "joined|crystal|overworld -24, 70, 512"),
                log(-6, "Builder", "joined|meter|overworld -26, 70, 514")));
    }

    // ### rows

    private static JsonObject chan(String id, String name, int colour, int icon, String owner, int vis, int role, int members) {
        return obj("id", id, "n", name, "c", colour, "i", icon, "o", owner, "v", vis, "r", role, "m", members);
    }

    /** One network member as RiftUi.network writes it; in &lt; 0 = unloaded (no in / out / st). */
    private static JsonObject row(String dim, int x, int y, int z, int kind, int tier, int mode, String owner, boolean en, boolean ld, boolean on,
                                  long in, long out, String st, boolean mine) {
        JsonObject e = obj("d", dim, "x", x, "y", y, "z", z, "k", kind, "t", tier, "m", mode, "o", owner, "en", en, "ld", ld, "on", on);
        if (in >= 0) put(e, "in", in, "out", out, "st", st);
        e.addProperty("mine", mine);
        return e;
    }

    private static JsonObject role(String name, int r) {
        return obj("u", id(name).toString(), "n", name, "r", r);
    }

    private static String log(int hours, String actor, String what) {
        return (T + hours * HOUR) + "|" + actor + "|" + what;
    }

    private static String id(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes()).toString();
    }

    /** RiftUi's own tuning block (private), so the sample uses the real config numbers. */
    private static JsonObject tuning() {
        try {
            Method m = RiftUi.class.getDeclaredMethod("tuning");
            m.setAccessible(true);
            return (JsonObject) m.invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("RiftUi.tuning", e);
        }
    }

    // ### JSON shorthand

    private static JsonObject obj(Object... kv) {
        return put(new JsonObject(), kv);
    }

    private static JsonObject put(JsonObject o, Object... kv) {
        for (int k = 0; k < kv.length; k += 2) o.add((String) kv[k], json(kv[k + 1]));
        return o;
    }

    private static JsonArray arr(Object... v) {
        JsonArray a = new JsonArray();
        for (Object x : v) a.add(json(x));
        return a;
    }

    private static JsonArray longs(long[] v) {
        JsonArray a = new JsonArray();
        for (long x : v) a.add(x);
        return a;
    }

    private static JsonElement json(Object v) {
        if (v instanceof JsonElement e) return e;
        if (v instanceof Boolean b) return new com.google.gson.JsonPrimitive(b);
        if (v instanceof Number n) return new com.google.gson.JsonPrimitive(n);
        return v == null ? com.google.gson.JsonNull.INSTANCE : new com.google.gson.JsonPrimitive(String.valueOf(v));
    }
}
