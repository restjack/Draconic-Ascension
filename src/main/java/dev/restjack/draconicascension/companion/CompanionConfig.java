package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-server.toml, section [crystalCompanion] (#613): how many Crystal Companions one player may
 * have out at once (read when a player places one), and the Fighter and Guard numbers (read on each bite and every
 * second), so none needs a restart.
 */
public final class CompanionConfig {
    private CompanionConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.IntValue MAX_PER_PLAYER;
    public static final ModConfigSpec.DoubleValue DAMAGE;
    public static final ModConfigSpec.IntValue GUARD_RADIUS;

    /** The default limit. */
    public static final int DEFAULT_MAX = 3;

    static {
        B.comment("Crystal Companion: a crystal creature that follows its owner like a tamed wolf.", ConfigFiles.LIVE).push("crystalCompanion");
        MAX_PER_PLAYER = B.comment("Most Crystal Companions one player may have out in the world at once (0 = no limit). Until the companion's core arrives, only companions in loaded chunks are counted.")
                .defineInRange("maxPerPlayer", DEFAULT_MAX, 0, 64);
        DAMAGE = B.comment("Damage of one bite when fighting, at the first tier (a tamed wolf deals 4).")
                .defineInRange("damage", CompanionRules.BASE_DAMAGE, 0.5, 100.0);
        GUARD_RADIUS = B.comment("Guard area: how far (blocks) a guarding companion wanders from its guard point and looks for hostile mobs.")
                .defineInRange("guardRadius", CompanionRules.GUARD_RADIUS, 2, 16);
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

    /** The guard radius, or the default before the file is loaded. */
    public static int guardRadius() {
        return ConfigFiles.SERVER.isLoaded() ? GUARD_RADIUS.get() : CompanionRules.GUARD_RADIUS;
    }
}
