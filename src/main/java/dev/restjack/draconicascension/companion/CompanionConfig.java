package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-server.toml, section [crystalCompanion] (#613): how many Crystal Companions one player may
 * have out at once. Read when a player places one, so it needs no restart.
 */
public final class CompanionConfig {
    private CompanionConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    public static final ModConfigSpec.IntValue MAX_PER_PLAYER;

    /** The default limit. */
    public static final int DEFAULT_MAX = 3;

    static {
        B.comment("Crystal Companion: a crystal creature that follows its owner like a tamed wolf.", ConfigFiles.LIVE).push("crystalCompanion");
        MAX_PER_PLAYER = B.comment("Most Crystal Companions one player may have out in the world at once (0 = no limit). Until the companion's core arrives, only companions in loaded chunks are counted.")
                .defineInRange("maxPerPlayer", DEFAULT_MAX, 0, 64);
        B.pop();
    }

    /** The limit, or the default before the file is loaded. */
    public static int maxPerPlayer() {
        return ConfigFiles.SERVER.isLoaded() ? MAX_PER_PLAYER.get() : DEFAULT_MAX;
    }
}
