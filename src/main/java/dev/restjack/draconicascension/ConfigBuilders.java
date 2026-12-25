package dev.restjack.draconicascension;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * The three shared config builders (#134): every DA config class adds its own section to one of these, and
 * {@link ConfigFiles} builds them into the three files. This class holds nothing else but {@link #versionMark}, so a
 * config class can add to a builder while {@link ConfigFiles} is still loading the config classes (no class-load loop).
 */
public final class ConfigBuilders {
    private ConfigBuilders() {}

    /** config/draconicascension-common.toml: the same on every side, not sent to players. */
    public static final ModConfigSpec.Builder COMMON = new ModConfigSpec.Builder();
    /** config/draconicascension-server.toml: the server's numbers, sent to players on join. */
    public static final ModConfigSpec.Builder SERVER = new ModConfigSpec.Builder();
    /** config/draconicascension-client.toml: this computer only. */
    public static final ModConfigSpec.Builder CLIENT = new ModConfigSpec.Builder();

    /**
     * #673: a {@code configVersion} mark of the one-time config updates (call after {@code comment(...)}). Its default
     * is the current version, so the config screen's Reset puts back the value a file already has after its updates
     * and never runs them again. A missing key is allowed and left out by NeoForge's correction (it does not add it
     * with the default), so the update code still sees a file from before the mark as old (0); it then writes the
     * mark itself.
     */
    public static ModConfigSpec.ConfigValue<Integer> versionMark(ModConfigSpec.Builder b, String key, int current) {
        return b.define(java.util.List.of(key), () -> current, v -> v == null || v instanceof Integer i && i >= 0 && i <= 1000, Integer.class);
    }
}
