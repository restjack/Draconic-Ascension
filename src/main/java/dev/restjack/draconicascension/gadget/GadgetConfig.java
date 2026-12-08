package dev.restjack.draconicascension.gadget;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import net.neoforged.neoforge.common.ModConfigSpec;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * config/draconicascension-common.toml (DA 1.4.0): Compact Energy Core, Rift Magnet, the Field Crystal's box limits and
 * the Ward Crystal's Oxygen and Food toggles (#110). Every number is a starting value the owner may tune; changes
 * apply when the file is saved, also while the server runs, except the Rift Magnet's energyBuffer (world restart, #77).
 * The server sends its values to each player for tooltips (TuningSync, #165); {@link #get} reads them.
 */
public final class GadgetConfig {
    private GadgetConfig() {}

    /**
     * Rift Magnet tiers on the DA scale (#121): 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic. The tier is never saved as a
     * number (it is in the block id), so adding Drake below Wyvern moved no saved data (MIGRATIONS.md).
     */
    public static final String[] MAGNET_TIERS = dev.restjack.draconicascension.riftmagnet.MagnetLogic.TIER_NAMES.toArray(String[]::new);
    /**
     * Compact Energy Core tiers on the DA scale (#116): 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic. The tier is never
     * saved as a number (it is in the block id), so adding Drake below Wyvern moved no saved data (MIGRATIONS.md).
     */
    public static final String[] CORE_TIERS = dev.restjack.draconicascension.compactcore.CompactCoreLogic.TIER_NAMES.toArray(String[]::new);

    private static final ModConfigSpec.Builder B = ConfigBuilders.COMMON;

    // ------------------------------------------------------------------ Compact Energy Core (#65)
    public static final ModConfigSpec.LongValue[] CORE_CAPACITY = new ModConfigSpec.LongValue[4], CORE_RATE = new ModConfigSpec.LongValue[4];

    // ------------------------------------------------------------------ Rift Magnet (#54)
    public static final ModConfigSpec.IntValue[] MAGNET_RANGE = new ModConfigSpec.IntValue[4], MAGNET_XP_TANK = new ModConfigSpec.IntValue[4];
    public static final ModConfigSpec.LongValue[] MAGNET_BUFFER = new ModConfigSpec.LongValue[4];
    public static final ModConfigSpec.LongValue MAGNET_UPKEEP, MAGNET_PER_ITEM, MAGNET_PER_XP;
    public static final ModConfigSpec.IntValue MAGNET_THROW_TICKS, MAGNET_INTERVAL;
    public static final ModConfigSpec.BooleanValue MAGNET_CLAIMS;

    // ------------------------------------------------------------------ Field Crystal box limits
    public static final ModConfigSpec.IntValue[] FIELD_RADIUS = new ModConfigSpec.IntValue[4];

    // ------------------------------------------------------------------ Ward Crystal Oxygen / Food (#64; moved from the Field Crystal in #110)
    public static final ModConfigSpec.LongValue WARD_OXYGEN_OP, WARD_FOOD_OP;
    public static final ModConfigSpec.IntValue WARD_FOOD_BUFFER;
    public static final ModConfigSpec.BooleanValue WARD_OXYGEN, WARD_FOOD;

    static {
        // Drake (#116): x16 capacity and x8 rate per tier up the ladder
        long[] cap = {4_000_000L, 64_000_000L, 1_000_000_000L, 16_000_000_000L}, rate = {64_000L, 512_000L, 4_000_000L, 32_000_000L};
        B.comment("Compact Energy Core: one block, no stabilizers. Each tier holds less than the Draconic Energy Core one step up",
                "(core tiers 1, 2, 3 and 5 hold about 45M, 273M, 1.6G and 59G). Fusion-upgrading keeps the stored energy.", ConfigFiles.LIVE).push("compactEnergyCore");
        for (int t = 0; t < CORE_TIERS.length; t++) {
            B.push(CORE_TIERS[t]);
            CORE_CAPACITY[t] = B.comment("OP it stores.").defineInRange("capacity", cap[t], 1L, Long.MAX_VALUE / 4);
            CORE_RATE[t] = B.comment("Most OP per tick in and out (each, shared by all sides).").defineInRange("ratePerTick", rate[t], 1L, Long.MAX_VALUE / 4);
            B.pop();
        }
        B.pop();

        // Drake (#121): reach 4, XP tank 10,000; buffer a quarter of Wyvern's, like each step up
        int[] range = {4, 8, 16, 32}, tank = {10_000, 50_000, 250_000, 1_500_000};
        long[] buffer = {250_000L, 1_000_000L, 4_000_000L, 16_000_000L};
        B.comment("Rift Magnet: pulls item drops and XP orbs into its buffer, paid in OP from a Rift channel or a cable.", ConfigFiles.LIVE).push("riftMagnet");
        for (int t = 0; t < MAGNET_TIERS.length; t++) {
            B.push(MAGNET_TIERS[t]);
            MAGNET_RANGE[t] = B.comment("Reach: no edge of the pull box may be more than this many blocks from the magnet. The default box is the full cube.",
                    "A placed magnet's box is fitted to a new reach when its box is edited or its chunk loads.").defineInRange("range", range[t], 1, 64);
            MAGNET_XP_TANK[t] = B.comment("XP points it can hold.").defineInRange("xpTank", tank[t], 0, Integer.MAX_VALUE / 32);
            MAGNET_BUFFER[t] = B.comment("OP it can hold.", ConfigFiles.WORLD_RESTART).worldRestart().defineInRange("energyBuffer", buffer[t], 1000L, Long.MAX_VALUE / 4);
            B.pop();
        }
        MAGNET_UPKEEP = B.comment("OP per tick while switched on with the full box, times the tier (Drake 1/2, Wyvern 1, Draconic 2, Chaotic 3) and the reach / 8 (at least 1). A smaller box pays its share of the full cube's volume (at least 1 OP/t).")
                .defineInRange("upkeepPerTick", 256L, 0L, 1_000_000_000L);
        MAGNET_PER_ITEM = B.comment("OP for every item pulled in (per item, not per stack).").defineInRange("opPerItem", 200L, 0L, 1_000_000_000L);
        MAGNET_PER_XP = B.comment("OP for every XP point pulled in.").defineInRange("opPerXp", 100L, 0L, 1_000_000_000L);
        MAGNET_THROW_TICKS = B.comment("Ticks after a player throws an item before the magnet may take it (60 = 3 s).").defineInRange("throwDelayTicks", 60, 0, 1200);
        MAGNET_INTERVAL = B.comment("Ticks between pulls (a lower number reacts faster but costs more server time).").defineInRange("pullIntervalTicks", 5, 1, 100);
        MAGNET_CLAIMS = B.comment("Rift Magnets leave items and XP alone in another team's FTB Chunks claim or active Ward Crystal area, and an unowned magnet in any claimed or warded chunk. Always enforced when true; there is no per-magnet switch.").define("respectClaims", true);
        B.pop();

        B.comment("Field Crystal: box size limits.", ConfigFiles.LIVE).push("fieldCrystal");
        String[] fieldTiers = {"drake", "wyvern", "draconic", "chaotic"};
        for (int t = 0; t < 4; t++)
            FIELD_RADIUS[t] = B.comment("Largest box radius in blocks on each axis for the " + fieldTiers[t] + " Field Crystal (box width = 2 x radius + 1).",
                            "A placed crystal's box is fitted to a new limit when its box is edited or its chunk loads.")
                    .defineInRange(fieldTiers[t] + "MaxRadius", dev.restjack.draconicascension.fieldcrystal.FieldLogic.RADIUS_MAX[t], 1, 64);
        B.pop();

        // Ward Crystal Oxygen and Food: in the same [wardCrystal] section as the rest of its numbers (Config), whose
        // section comment covers them; each option says what it does (#134)
        B.push("wardCrystal");
        WARD_OXYGEN = B.comment("Allow the Oxygen toggle.").define("allowOxygen", true);
        WARD_OXYGEN_OP = B.comment("OP per tick for each player in a warded chunk who is out of air (under water, in a space dimension).")
                .defineInRange("oxygenOpPerPlayerTick", 2_000L, 0L, 1_000_000_000L);
        WARD_FOOD = B.comment("Allow the Food toggle and the food store.").define("allowFood", true);
        WARD_FOOD_OP = B.comment("OP for every food point (half a drumstick) given to a player.").defineInRange("foodOpPerPoint", 20_000L, 0L, 1_000_000_000L);
        WARD_FOOD_BUFFER = B.comment("Food points a crystal stores, times the tier (Drake 1 .. Chaotic 4). 20 = a full hunger bar.")
                .defineInRange("foodBufferPerTier", 640, 20, 1_000_000);
        B.pop();
    }

    // ------------------------------------------------------------------ the server's numbers on a client (#165)

    /** Every value in this class by its path in the file ("riftMagnet.wyvern.range"), in file order: what TuningSync sends. */
    private static final Map<String, ModConfigSpec.ConfigValue<?>> SYNCED = new LinkedHashMap<>();

    static {
        List<ModConfigSpec.ConfigValue<?>> all = new ArrayList<>();
        for (int t = 0; t < CORE_TIERS.length; t++) all.addAll(List.of(CORE_CAPACITY[t], CORE_RATE[t]));
        for (int t = 0; t < MAGNET_TIERS.length; t++) all.addAll(List.of(MAGNET_RANGE[t], MAGNET_XP_TANK[t], MAGNET_BUFFER[t]));
        all.addAll(List.of(MAGNET_UPKEEP, MAGNET_PER_ITEM, MAGNET_PER_XP, MAGNET_THROW_TICKS, MAGNET_INTERVAL, MAGNET_CLAIMS));
        all.addAll(List.of(FIELD_RADIUS));
        all.addAll(List.of(WARD_OXYGEN, WARD_OXYGEN_OP, WARD_FOOD, WARD_FOOD_OP, WARD_FOOD_BUFFER));
        for (ModConfigSpec.ConfigValue<?> v : all) SYNCED.put(String.join(".", v.getPath()), v);
    }

    /** The server's values on a client playing on another server (TuningSync); empty = use our own. */
    private static volatile Map<ModConfigSpec.ConfigValue<?>, Object> server = Map.of();

    /** This game's own values, read from its own file, as JSON by path (what TuningSync sends). */
    public static JsonObject ownToJson() {
        JsonObject o = new JsonObject();
        for (var e : SYNCED.entrySet()) {
            Object v = ConfigFiles.COMMON.isLoaded() ? e.getValue().get() : e.getValue().getDefault();
            if (v instanceof Number n) o.addProperty(e.getKey(), n);
            else if (v instanceof Boolean b) o.addProperty(e.getKey(), b);
        }
        return o;
    }

    /**
     * TuningSync: the server's values ({@link #ownToJson} from the server), or null to go back to our own (on
     * disconnect). A missing or unreadable key keeps our own value, so an older or newer server never breaks the client.
     */
    public static void useServer(@Nullable JsonObject o) {
        if (o == null) {
            server = Map.of();
            return;
        }
        Map<ModConfigSpec.ConfigValue<?>, Object> m = new HashMap<>();
        for (var e : SYNCED.entrySet()) {
            if (!(o.get(e.getKey()) instanceof JsonPrimitive j)) continue;
            Object d = e.getValue().getDefault();
            try {
                if (d instanceof Boolean && j.isBoolean()) m.put(e.getValue(), j.getAsBoolean());
                else if (d instanceof Long && j.isNumber()) m.put(e.getValue(), j.getAsLong());
                else if (d instanceof Integer && j.isNumber()) m.put(e.getValue(), j.getAsInt());
            } catch (RuntimeException ignored) {
                // keep our own value
            }
        }
        server = Map.copyOf(m);
    }


    /**
     * The value to use: the server's on a client playing on another server (#165), else this game's own. Config values
     * throw before the file is loaded (item tooltips during start-up); fall back to the default then.
     */
    public static long get(ModConfigSpec.LongValue v) {
        if (server.get(v) instanceof Long l) return l;
        return ConfigFiles.COMMON.isLoaded() ? v.get() : v.getDefault();
    }

    public static int get(ModConfigSpec.IntValue v) {
        if (server.get(v) instanceof Integer i) return i;
        return ConfigFiles.COMMON.isLoaded() ? v.get() : v.getDefault();
    }

    public static boolean get(ModConfigSpec.BooleanValue v) {
        if (server.get(v) instanceof Boolean b) return b;
        return ConfigFiles.COMMON.isLoaded() ? v.get() : v.getDefault();
    }

    /** The Ward Crystal's Oxygen and Food numbers (#110). */
    public static dev.restjack.draconicascension.ward.WardLife.Tuning wardLife() {
        return new dev.restjack.draconicascension.ward.WardLife.Tuning(get(WARD_OXYGEN), get(WARD_OXYGEN_OP), get(WARD_FOOD),
                get(WARD_FOOD_OP), get(WARD_FOOD_BUFFER));
    }
}
