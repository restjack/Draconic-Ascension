package dev.restjack.draconicascension.riftcharge;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * A SERVER config (config/draconicascension-server.toml), so a server can tune or force these per
 * world and clients get the values the server uses. Every number is a starting value (design: "all numbers live in
 * the server config"). Per-tier arrays hold null for a tier the setting doesn't apply to (area: Wyvern up; cards:
 * Draconic up). The buffer waits for a world restart (#77): a charger sizes its store when it loads.
 */
public final class ChargeConfig {
    private ChargeConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    private static final String[] T = ChargeLogic.TIER_NAMES;
    private static final int N = T.length;

    public static final ModConfigSpec.LongValue[] BUFFER = new ModConfigSpec.LongValue[N], THROUGHPUT = new ModConfigSpec.LongValue[N],
            PLAYER_RATE = new ModConfigSpec.LongValue[N], SLOT_RATE = new ModConfigSpec.LongValue[N], CARD_UPKEEP = new ModConfigSpec.LongValue[N];
    public static final ModConfigSpec.IntValue[] AREA_REACH = new ModConfigSpec.IntValue[N], CARD_CAP = new ModConfigSpec.IntValue[N];
    public static final ModConfigSpec.DoubleValue FEE, DIM_FEE;
    public static final ModConfigSpec.BooleanValue FORCE_SKIP_BATTERIES, ALERT_OWNER;
    /** #108: RIFT = one fee rule with the Rift channels (ChargeLogic.FEE_RIFT); FLAT = the old chargeFeePercent / dimensionalFeePercent. */
    public enum FeeModel { RIFT, FLAT }
    public static final ModConfigSpec.EnumValue<FeeModel> FEE_MODEL;

    static {
        B.comment("Rift charging: Rift Chargers and Link Cards.", ConfigFiles.LIVE).push("riftCharging");
        long[] buffer = {1_000_000L, 4_000_000L, 64_000_000L, 1_000_000_000L}, through = {32_000L, 128_000L, 4_000_000L, 64_000_000L},
                player = {32_000L, 64_000L, 1_000_000L, 16_000_000L}, slot = {32_000L, 64_000L, 1_000_000L, 16_000_000L},
                upkeep = {0, 0, 1_000L, 4_000L};
        int[] reach = {0, 8, 16, 32}, cap = {0, 0, 8, 32};
        for (int i = 0; i < N; i++) {
            B.push(T[i]);
            BUFFER[i] = B.comment("OP the charger holds (fed by cables next to it, or its discharge slot).", ConfigFiles.WORLD_RESTART)
                    .worldRestart().defineInRange("buffer", buffer[i], 1L, Long.MAX_VALUE / 4);
            THROUGHPUT[i] = B.comment("Most OP per tick the charger sends to all players together.").defineInRange("throughput", through[i], 1L, Long.MAX_VALUE / 4);
            PLAYER_RATE[i] = B.comment("Most OP per tick one player gets from this charger (the owner can set a lower limit per paired card).")
                    .defineInRange("perPlayerRate", player[i], 1L, Long.MAX_VALUE / 4);
            SLOT_RATE[i] = B.comment("OP per tick in or out of each of the four item slots (each set to charge or discharge).").defineInRange("itemSlotRate", slot[i], 1L, Long.MAX_VALUE / 4);
            if (i >= ChargeLogic.WYVERN)
                AREA_REACH[i] = B.comment("Largest distance in blocks the charging area may reach from the charger on each axis (radius + offset).")
                        .defineInRange("areaReach", reach[i], 0, 256);
            if (i >= ChargeLogic.DRACONIC) {
                CARD_CAP[i] = B.comment("Most Link Cards one charger can pair.").defineInRange("cardCap", cap[i], 0, 1024);
                CARD_UPKEEP[i] = B.comment("OP per tick per paired Link Card, only while its owner is online.").defineInRange("cardUpkeep", upkeep[i], 0L, 1_000_000_000L);
            }
            B.pop();
        }
        FEE_MODEL = B.comment("How charging fees work.",
                "RIFT: the same fee rule as Rift channels (draconicascension-common.toml [rift.fee], times playerCharge under purposeMultiplier).",
                "  Power from the charger's own buffer pays one hop from the charger to the player, at the charger's tier;",
                "  a player in another dimension pays the cross-dimension hop instead. Power drawn live from a channel pays the",
                "  channel's own fee, plus the cross-dimension hop for a player in another dimension.",
                "FLAT: the old fixed fees below (chargeFeePercent, dimensionalFeePercent).").defineEnum("feeModel", FeeModel.RIFT);
        FEE = B.comment("FLAT fee model only. Charging fee, percent of what a player receives (block-to-block Rift transfer is about 2%).",
                "Applies to power from the charger's own buffer; power drawn live from a channel pays the channel's own fee instead",
                "(times playerCharge under [rift.fee.purposeMultiplier] in draconicascension-common.toml), never both.").defineInRange("chargeFeePercent", 10.0, 0.0, 1000.0);
        DIM_FEE = B.comment("FLAT fee model only. Extra percent when a Chaotic charger charges a Link Card's player in another dimension.").defineInRange("dimensionalFeePercent", 15.0, 0.0, 1000.0);
        FORCE_SKIP_BATTERIES = B.comment("Never charge batteries / capacitors in players' inventories, whatever their page says.",
                "Stops players using the charger to carry power across dimensions.").define("forceSkipBatteries", false);
        ALERT_OWNER = B.comment("Also tell the charger's owner when someone's charging fails over to or from their charger.",
                "Off: nothing reaches other players.").define("alertChargerOwner", false);
        B.pop();
    }


    static int areaReach(int tier) {
        return AREA_REACH[tier] == null ? 0 : get(AREA_REACH[tier]);
    }

    static int cardCap(int tier) {
        return CARD_CAP[tier] == null ? 0 : get(CARD_CAP[tier]);
    }

    static long cardUpkeep(int tier) {
        return CARD_UPKEEP[tier] == null ? 0 : get(CARD_UPKEEP[tier]);
    }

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

    static int feeModel() {
        FeeModel m;
        try {
            m = FEE_MODEL.get();
        } catch (IllegalStateException e) {
            m = FEE_MODEL.getDefault();
        }
        return m == FeeModel.FLAT ? ChargeLogic.FEE_FLAT : ChargeLogic.FEE_RIFT;
    }

    static boolean get(ModConfigSpec.BooleanValue v) {
        try {
            return v.get();
        } catch (IllegalStateException e) {
            return v.getDefault();
        }
    }
}
