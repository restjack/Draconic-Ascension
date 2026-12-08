package dev.restjack.draconicascension;

import dev.restjack.draconicascension.celestial.CelestialLook;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-client.toml (#72): how some blocks look on this computer. Client only; a server never reads
 * it. Kept outside the block packages because their numbers are server configs only (DistSafetyTest).
 * <p>
 * The Celestial Manipulator's look: the spinning pendant (default) or the older ring-and-orb model, so both can be
 * compared in game. The change shows at once, also on placed blocks.
 */
public final class LookConfig {
    private LookConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.CLIENT;
    private static final ModConfigSpec.EnumValue<CelestialLook.Look> CELESTIAL;

    static {
        B.comment("Celestial Manipulator: how it looks on this computer.", ConfigFiles.LIVE).push("celestialManipulator");
        CELESTIAL = B.comment("PENDANT: a crystal pendant floating over the tier slab, turning with what the block does.",
                        "CLASSIC: the older model, a ring on four posts around a tier orb.")
                .defineEnum("look", CelestialLook.DEFAULT);
        B.pop();
    }

    /** The Celestial Manipulator's look; the default while the file is not loaded. */
    public static CelestialLook.Look celestial() {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? CELESTIAL.get() : CelestialLook.DEFAULT;
        } catch (RuntimeException e) {
            return CelestialLook.DEFAULT;
        }
    }
}
