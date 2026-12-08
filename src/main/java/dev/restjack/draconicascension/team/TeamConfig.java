package dev.restjack.draconicascension.team;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-teams.toml (issue #14): how owned DA blocks treat other players. Everything here defaults to
 * the behaviour from before issue #14, so nothing changes for a server that leaves the file alone.
 */
public final class TeamConfig {
    private TeamConfig() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue PROTECT_BREAKING;

    static {
        B.comment("Owner and team rules shared by every owned Draconic Ascension block.").push("teams");
        PROTECT_BREAKING = B.comment("Only the owner, the owner's team or an operator may break an owned Draconic Ascension block",
                        "(Ward, Field, Solar and Rift crystals, Rift Meters, chargers, pedestals, Celestial Manipulators, Mob Grinders,",
                        "Compact Generators, sensors, magnets, Compact Cores, Catalysts, Fusion Conductors, Core Monitors).",
                        "Vaults and the Vault Terminal follow their channel's scope instead.",
                        "Off (the default): anyone may break them, and claim or protection mods decide, as before.")
                .define("protectOwnedBlocks", false);
        B.pop();
    }

    public static final ModConfigSpec SPEC = B.build();

    public static boolean protectBreaking() {
        return SPEC.isLoaded() && PROTECT_BREAKING.get();
    }
}
