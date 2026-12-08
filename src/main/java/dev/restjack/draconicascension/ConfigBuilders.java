package dev.restjack.draconicascension;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The three shared config builders (#134): every DA config class adds its own section to one of these, and
 * {@link ConfigFiles} builds them into the three files. This class holds nothing else, so a config class can add to a
 * builder while {@link ConfigFiles} is still loading the config classes (no class-load loop).
 */
public final class ConfigBuilders {
    private ConfigBuilders() {}

    /** config/draconicascension-common.toml: the same on every side, not sent to players. */
    public static final ModConfigSpec.Builder COMMON = new ModConfigSpec.Builder();
    /** config/draconicascension-server.toml: the server's numbers, sent to players on join. */
    public static final ModConfigSpec.Builder SERVER = new ModConfigSpec.Builder();
    /** config/draconicascension-client.toml: this computer only. */
    public static final ModConfigSpec.Builder CLIENT = new ModConfigSpec.Builder();
}
