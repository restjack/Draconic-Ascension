package dev.restjack.draconicascension.riftcharge;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-rift-charging.toml? No: a SERVER config (world/serverconfig/draconicascension-rift-charging.toml),
 * so a server can tune or force these per world and clients get the values the server uses. Every number is a starting
 * value (design: "all numbers live in the server config"). Own file, so the shared Config.java stays untouched.
 */
public final class ChargeConfig {
    private ChargeConfig() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    private static final String[] T = ChargeLogic.TIER_NAMES;

    public static final ModConfigSpec.IntValue WYVERN_RANGE;
    public static final ModConfigSpec.LongValue[] BUFFER = new ModConfigSpec.LongValue[3], THROUGHPUT = new ModConfigSpec.LongValue[3],
            CARD_RATE = new ModConfigSpec.LongValue[3], SLOT_RATE = new ModConfigSpec.LongValue[3];
    public static final ModConfigSpec.DoubleValue FEE, DIM_FEE;
    public static final ModConfigSpec.LongValue UPKEEP;
    public static final ModConfigSpec.BooleanValue FORCE_SKIP_BATTERIES, ALERT_OWNER;
    public static final ModConfigSpec.IntValue BIND_TIMEOUT;
    // Rift Link module (#52)
    public static final ModConfigSpec.IntValue LINK_RANGE;
    public static final ModConfigSpec.LongValue[] LINK_RATE = new ModConfigSpec.LongValue[3];
    public static final ModConfigSpec.DoubleValue[] LINK_FEE = new ModConfigSpec.DoubleValue[3];
    public static final ModConfigSpec.LongValue LINK_UPKEEP;

    static {
        B.comment("Rift Charger, Binding Cards and the Rift Link module (Draconic Ascension 1.4.0).").push("riftCharging");
        WYVERN_RANGE = B.comment("Wyvern charger reach in blocks (same dimension). Draconic: the whole dimension. Chaotic: anywhere.")
                .defineInRange("wyvernRange", 32, 1, 100_000);
        long[] buffer = {4_000_000L, 64_000_000L, 1_000_000_000L}, through = {128_000L, 4_000_000L, 64_000_000L},
                card = {64_000L, 1_000_000L, 16_000_000L}, slot = {64_000L, 1_000_000L, 16_000_000L};
        for (int i = 0; i < 3; i++) {
            B.push(T[i]);
            BUFFER[i] = B.comment("OP the charger holds (fed by cables next to it, or its discharge slot).").defineInRange("buffer", buffer[i], 1L, Long.MAX_VALUE / 4);
            THROUGHPUT[i] = B.comment("Most OP per tick the charger sends to all players together.").defineInRange("throughput", through[i], 1L, Long.MAX_VALUE / 4);
            CARD_RATE[i] = B.comment("Most OP per tick one card gets (the owner can set a lower limit per slot).").defineInRange("perCardRate", card[i], 1L, Long.MAX_VALUE / 4);
            SLOT_RATE[i] = B.comment("OP per tick in or out of the charge / discharge item slots.").defineInRange("itemSlotRate", slot[i], 1L, Long.MAX_VALUE / 4);
            B.pop();
        }
        FEE = B.comment("Charging fee, percent of what a player receives (block-to-block Rift transfer is about 2%).",
                "Applies to power from the charger's own buffer; power drawn live from a channel pays the channel's own fee instead",
                "(Purpose PLAYER_CHARGE in the Rift engine), never both.").defineInRange("chargeFeePercent", 10.0, 0.0, 1000.0);
        DIM_FEE = B.comment("Extra percent when a Dimensional card is charged from another dimension.").defineInRange("dimensionalFeePercent", 15.0, 0.0, 1000.0);
        UPKEEP = B.comment("OP per tick per active card (bound, valid, owner online), even when nothing needs charging.").defineInRange("upkeepPerCard", 64L, 0L, 1_000_000_000L);
        FORCE_SKIP_BATTERIES = B.comment("Never charge batteries / capacitors in players' inventories, whatever their page says.",
                "Stops players using the charger to carry power across dimensions.").define("forceSkipBatteries", false);
        ALERT_OWNER = B.comment("Also tell the charger's owner when someone's charging fails over to or from their charger.").define("alertChargerOwner", true);
        BIND_TIMEOUT = B.comment("Seconds a 'bind this card to you?' request stays open.").defineInRange("bindRequestSeconds", 60, 5, 3600);

        B.comment("Rift Link: chestpiece module that charges you straight from a Rift channel, no charger or card needed.").push("riftLink");
        LINK_RANGE = B.comment("Wyvern module reach in blocks from the channel's nearest crystal. Draconic: whole dimension. Chaotic: any dimension.")
                .defineInRange("wyvernRange", 256, 1, 1_000_000);
        long[] lrate = {32_000L, 512_000L, 8_000_000L};
        double[] lfee = {20.0, 12.0, 6.0};
        for (int i = 0; i < 3; i++) {
            B.push(T[i]);
            LINK_RATE[i] = B.comment("Most OP per tick the module delivers.").defineInRange("rate", lrate[i], 1L, Long.MAX_VALUE / 4);
            LINK_FEE[i] = B.comment("Module overhead, percent on top of what the channel charges (higher tier: lower overhead).").defineInRange("feePercent", lfee[i], 0.0, 1000.0);
            B.pop();
        }
        LINK_UPKEEP = B.comment("OP per tick while the module is linked to a channel.").defineInRange("upkeep", 128L, 0L, 1_000_000_000L);
        B.pop();
        B.pop();
    }

    public static final ModConfigSpec SPEC = B.build();

    /** Safe read: the spec is only loaded on a running server / world; screens and tooltips may ask before that. */
    static long get(ModConfigSpec.LongValue v) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }

    static double get(ModConfigSpec.DoubleValue v) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }

    static int get(ModConfigSpec.IntValue v) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }

    static boolean get(ModConfigSpec.BooleanValue v) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }
}
