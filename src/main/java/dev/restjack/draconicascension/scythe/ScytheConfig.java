package dev.restjack.draconicascension.scythe;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.neoforge.common.ModConfigSpec;

import static dev.restjack.draconicascension.scythe.ScytheMath.*;

/**
 * Scythe numbers: {@code [scythe]} in the server config ({@code config/draconicascension-server.toml}, #134;
 * NeoForge sends it to the clients, so tooltips match). Every value is read when it is used, so a change applies without a restart.
 */
public final class ScytheConfig {
    private ScytheConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;

    static {
        B.comment("Scythe: a sweeping weapon in every tier from Drake to Chaotic.", ConfigFiles.LIVE).push("scythe");
        B.comment("The sweep: every living thing in an arc in front of you, out to the radius, takes the hit too.").push("sweep");
    }
    public static final ModConfigSpec.DoubleValue[] ARC_DEG = new ModConfigSpec.DoubleValue[4];
    public static final ModConfigSpec.DoubleValue[] RADIUS_BLOCKS = new ModConfigSpec.DoubleValue[4];

    static {
        for (int t = 0; t < 4; t++) {
            String name = Character.toUpperCase(TIERS[t].charAt(0)) + TIERS[t].substring(1);
            ARC_DEG[t] = B.comment(name + " scythe: sweep arc in degrees.").defineInRange(TIERS[t] + "Arc", ARC[t], 0.0, 360.0);
            RADIUS_BLOCKS[t] = B.comment(name + " scythe: sweep radius in blocks.").defineInRange(TIERS[t] + "Radius", RADIUS[t], 0.0, 32.0);
        }
    }
    public static final ModConfigSpec.DoubleValue SWEEP_SHARE = B.comment("Share of the hit each swept target takes (1.0 = all of it).")
            .defineInRange("sweepDamage", SWEEP_DAMAGE, 0.0, 10.0);
    public static final ModConfigSpec.IntValue TARGETS = B.comment("Most targets one swing sweeps, nearest first.")
            .defineInRange("maxTargets", MAX_TARGETS, 0, 1024);

    static {
        B.pop().comment("Who the sweep leaves alone. The target you click is always hit as normal.").push("spare");
    }
    public static final ModConfigSpec.BooleanValue SPARE_PLAYERS = B.comment("Never sweep other players. When false, only where PvP allows.")
            .define("players", true);
    public static final ModConfigSpec.BooleanValue SPARE_PETS = B.comment("Never sweep tamed pets (anyone's) or iron / snow golems a player built.")
            .define("pets", true);
    public static final ModConfigSpec.BooleanValue SPARE_VILLAGERS = B.comment("Never sweep villagers, wandering traders and other NPCs.")
            .define("villagers", true);
    public static final ModConfigSpec.BooleanValue SPARE_NAMED = B.comment("Never sweep mobs with a custom name (name tag).")
            .define("named", true);

    static {
        B.pop().comment("Damage and attack speed: Draconic's tier value times these (Draconic's sword: 7 and 1.6).").push("stats");
    }
    public static final ModConfigSpec.DoubleValue DAMAGE_MULT = B.comment("Damage multiplier (Drake 9, Wyvern 10, Draconic 14, Chaotic 20 with Draconic's default tier values).")
            .defineInRange("damageMultiplier", DAMAGE_MULTIPLIER, 0.0, 1000.0);
    public static final ModConfigSpec.DoubleValue SWING_MULT = B.comment("Attack speed multiplier (Drake 1.13, Wyvern 1.25, Draconic 1.5, Chaotic 2.0). A held scythe picks it up when next equipped.")
            .defineInRange("swingMultiplier", SWING_MULTIPLIER, 0.01, 100.0);
    public static final ModConfigSpec.LongValue DRAKE_CAPACITY = B.comment("OP the Drake scythe holds with no energy module (Wyvern and up: energy modules only).")
            .defineInRange("drakeCapacity", DRAKE_ENERGY, 0L, Long.MAX_VALUE);
    public static final ModConfigSpec.LongValue DRAKE_RECEIVE = B.comment("OP per tick the Drake scythe takes in while charging.")
            .defineInRange("drakeTransfer", DRAKE_TRANSFER, 0L, Long.MAX_VALUE);

    static {
        B.pop(2);
    }


    /** The value, or its default before the config is loaded (registration time, or a client not yet on a server). */
    static double get(ModConfigSpec.DoubleValue v) {
        return ConfigFiles.SERVER.isLoaded() ? v.get() : v.getDefault();
    }

    static long get(ModConfigSpec.LongValue v) {
        return ConfigFiles.SERVER.isLoaded() ? v.get() : v.getDefault();
    }

    static int get(ModConfigSpec.IntValue v) {
        return ConfigFiles.SERVER.isLoaded() ? v.get() : v.getDefault();
    }

    static boolean get(ModConfigSpec.BooleanValue v) {
        return ConfigFiles.SERVER.isLoaded() ? v.get() : v.getDefault();
    }

    static double arc(int tier) {
        return get(ARC_DEG[tier]);
    }

    static double radius(int tier) {
        return get(RADIUS_BLOCKS[tier]);
    }

    static ScytheMath.Rules rules() {
        return new ScytheMath.Rules(get(SPARE_PLAYERS), get(SPARE_PETS), get(SPARE_VILLAGERS), get(SPARE_NAMED));
    }
}
