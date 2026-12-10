package dev.restjack.draconicascension;

import dev.restjack.draconicascension.ui.EnergyUnit;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * {@code config/draconicascension-client.toml}, section {@code [units]} (#301): how DA's own text names energy on this
 * computer. {@code energyUnit}: RF (default) or OP, the same energy at 1:1. Screens, tooltips, Jade, chat and JEI's info
 * pages follow it; Draconic Evolution's own screens keep OP. A CLIENT config: a server never reads it, and server
 * messages carry the number and a unit token that each player's game fills in ({@link EnergyUnit}).
 * <p>
 * The client's {@code client.EnergyLanguage} reads it every tick and swaps the unit at once when it changes. The Mods
 * list's Config screen shows the comment as the tooltip: there is no {@code .tooltip} lang key, since lang values never
 * write a unit name (#301, {@code EnergyUnitTest}).
 */
public final class UnitConfig {
    private UnitConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.CLIENT;
    private static final ModConfigSpec.EnumValue<EnergyUnit> ENERGY_UNIT;

    static {
        B.comment("Draconic Ascension text: units on this computer.", ConfigFiles.LIVE).push("units");
        ENERGY_UNIT = B.comment("RF (default): DA's own text shows energy as RF, RF/t and RF/s. OP: as OP, OP/t and OP/s.",
                        "The same energy at 1:1; only the name changes. Screens, tooltips, Jade and chat change at once, JEI's info",
                        "pages on the next world join. Draconic Evolution's own screens keep OP.")
                .defineEnum("energyUnit", EnergyUnit.DEFAULT);
        B.pop();
    }

    /** The energy unit; the default while the file is not loaded (and on a server, which never loads it). */
    public static EnergyUnit energyUnit() {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? ENERGY_UNIT.get() : EnergyUnit.DEFAULT;
        } catch (RuntimeException e) {
            return EnergyUnit.DEFAULT;
        }
    }
}
