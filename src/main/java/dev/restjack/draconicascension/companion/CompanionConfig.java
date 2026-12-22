package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-server.toml, section [crystalCompanion] (#613): how many Crystal Companions one player may
 * have out at once (read when a player places one), the Fighter and Guard numbers (read on each bite and every
 * second), the Companion Charger's regrow and heal costs (part 3, read each tick), and the Farmer and Collector's
 * farming switch and work radius (part 4, read on each scan), so none needs a restart.
 */
public final class CompanionConfig {
    private CompanionConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.IntValue MAX_PER_PLAYER;
    public static final ModConfigSpec.DoubleValue DAMAGE;
    public static final ModConfigSpec.IntValue GUARD_RADIUS;
    public static final ModConfigSpec.LongValue REGROW_ENERGY, HEAL_ENERGY;
    public static final ModConfigSpec.IntValue REGROW_SECONDS;
    public static final ModConfigSpec.BooleanValue FARMING;
    public static final ModConfigSpec.IntValue WORK_RADIUS;

    /** The default limit. */
    public static final int DEFAULT_MAX = 3;

    static {
        B.comment("Crystal Companion: a crystal creature that follows its owner like a tamed wolf.", ConfigFiles.LIVE).push("crystalCompanion");
        MAX_PER_PLAYER = B.comment("Most Crystal Companions one player may have out in the world at once (0 = no limit). Counted from the world's list of companions, so companions in unloaded chunks count too.")
                .defineInRange("maxPerPlayer", DEFAULT_MAX, 0, 64);
        DAMAGE = B.comment("Damage of one bite when fighting, at the first tier (a tamed wolf deals 4).")
                .defineInRange("damage", CompanionRules.BASE_DAMAGE, 0.5, 100.0);
        GUARD_RADIUS = B.comment("Guard area: how far (blocks) a guarding companion wanders from its guard point and looks for hostile mobs.")
                .defineInRange("guardRadius", CompanionRules.GUARD_RADIUS, 2, 16);
        REGROW_ENERGY = B.comment("Companion Charger: energy (OP) to regrow a Draconium companion from its seed. Each higher tier costs 4 times the one below.")
                .defineInRange("regrowEnergy", CompanionRules.REGROW_ENERGY, 0L, Long.MAX_VALUE / 1024);
        REGROW_SECONDS = B.comment("Companion Charger: seconds a seed takes to regrow, while the charger has power.")
                .defineInRange("regrowSeconds", CompanionRules.REGROW_SECONDS, 1, 3600);
        HEAL_ENERGY = B.comment("Companion Charger: energy (OP) for each health point it heals a companion nearby (8 blocks, slowly) or on top of it (fast).")
                .defineInRange("healEnergy", CompanionRules.HEAL_ENERGY, 0L, Long.MAX_VALUE / 1024);
        FARMING = B.comment("Farmer companions harvest, replant and bonemeal crops. False turns farming off on this server (Farmers then wait at their chest).")
                .define("farming", true);
        WORK_RADIUS = B.comment("Farmer and Collector: how far (blocks) around its linked chest a companion works.")
                .defineInRange("workRadius", CompanionRules.WORK_RADIUS, 2, 16);
        B.pop();
    }

    /** The limit, or the default before the file is loaded. */
    public static int maxPerPlayer() {
        return ConfigFiles.SERVER.isLoaded() ? MAX_PER_PLAYER.get() : DEFAULT_MAX;
    }

    /** One bite's damage, or the default before the file is loaded. */
    public static double damage() {
        return ConfigFiles.SERVER.isLoaded() ? DAMAGE.get() : CompanionRules.BASE_DAMAGE;
    }

    /** Energy to regrow a Draconium seed, or the default before the file is loaded. */
    public static long regrowEnergy() {
        return ConfigFiles.SERVER.isLoaded() ? REGROW_ENERGY.get() : CompanionRules.REGROW_ENERGY;
    }

    /** Seconds a regrowth takes, or the default before the file is loaded. */
    public static int regrowSeconds() {
        return ConfigFiles.SERVER.isLoaded() ? REGROW_SECONDS.get() : CompanionRules.REGROW_SECONDS;
    }

    /** Energy per health point healed by a charger, or the default before the file is loaded. */
    public static long healEnergy() {
        return ConfigFiles.SERVER.isLoaded() ? HEAL_ENERGY.get() : CompanionRules.HEAL_ENERGY;
    }

    /** The guard radius, or the default before the file is loaded. */
    public static int guardRadius() {
        return ConfigFiles.SERVER.isLoaded() ? GUARD_RADIUS.get() : CompanionRules.GUARD_RADIUS;
    }

    /** True when Farmers may farm on this server (default on), or the default before the file is loaded. */
    public static boolean farming() {
        return !ConfigFiles.SERVER.isLoaded() || FARMING.get();
    }

    /** The Farmer and Collector's work radius, or the default before the file is loaded. */
    public static int workRadius() {
        return ConfigFiles.SERVER.isLoaded() ? WORK_RADIUS.get() : CompanionRules.WORK_RADIUS;
    }
}
