package dev.restjack.draconicascension.client;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.UnitConfig;
import dev.restjack.draconicascension.ui.EnergyUnit;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.UnitLanguage;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.locale.Language;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.lang.reflect.Field;

/**
 * #301, client side of the energy unit: once a client tick, sets {@link NumberFormat}'s unit from the player's option
 * ({@link UnitConfig}) and keeps the game's language wrapped ({@link UnitLanguage}). After a resource reload (a new
 * language) it wraps the new one; when the option changes it wraps again, so the new unit shows at once. JEI builds its
 * info pages when it loads (on joining a world), so those follow a change on the next join.
 */
public final class EnergyLanguage {
    private EnergyLanguage() {}

    private static boolean warned;

    /** Registers the tick check. */
    public static void register() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Pre e) -> update());
    }

    /** Applies the option now. */
    public static void update() {
        EnergyUnit want = UnitConfig.energyUnit();
        NumberFormat.setUnit(want);
        Language wrapped = UnitLanguage.apply(want);
        if (wrapped != null) setI18n(wrapped);
    }

    /** I18n keeps its own copy of the language (set only by Minecraft's language manager): point it at ours too. */
    private static void setI18n(Language language) {
        try {
            Field f = I18n.class.getDeclaredField("language");
            f.setAccessible(true);
            f.set(null, language);
        } catch (ReflectiveOperationException | RuntimeException e) {
            if (!warned) DraconicAscension.LOG.warn("Energy unit (#301): could not update I18n; some DA screen text may show unit tokens", e);
            warned = true;
        }
    }
}
