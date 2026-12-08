package dev.restjack.draconicascension.ui;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import org.jetbrains.annotations.Nullable;

/**
 * XP tanks on the server (#125): the shared Take / Store request and liquid XP, the same on every block with an XP
 * tank (Mob Grinder, Rift Magnet). The maths is {@link XpMath}; the screen part is {@link XpPanel}.
 * <p>
 * The block checks who may use its tank first; this clamps the level count again (the client picks it) and never
 * moves more than the tank holds or has room for.
 */
public final class XpTanks {
    private XpTanks() {}

    private static Fluid fluid;

    /**
     * Take ({@link XpMath#TAKE}) or store ({@link XpMath#STORE}) {@code levels} levels (0 = all) between the player and
     * a tank holding {@code stored} of {@code tank} points. Returns the tank's new amount (unchanged when nothing moved).
     */
    public static int request(ServerPlayer player, int op, int levels, int stored, int tank) {
        int n = XpMath.clampLevels(levels);
        if (op == XpMath.TAKE) {
            int give = (int) XpMath.takeLevels(player.experienceLevel, player.experienceProgress, n, stored);
            if (give <= 0) return stored;
            player.giveExperiencePoints(give);
            return stored - give;
        }
        if (op == XpMath.STORE) {
            long move = XpMath.storeLevels(player.experienceLevel, player.experienceProgress, n, (long) tank - stored);
            if (move <= 0) return stored;
            XpMath.After after = XpMath.afterStore(player.experienceLevel, player.experienceProgress, move);
            player.experienceProgress = after.progress();
            player.totalExperience = (int) Math.max(0, player.totalExperience - move);
            player.setExperienceLevels(after.level()); // also re-syncs the XP bar
            return (int) (stored + move);
        }
        return stored;
    }

    /** The first source fluid in c:experience, or null when no mod adds one (liquid XP then is off). */
    public static @Nullable Fluid fluid() {
        if (fluid == null) {
            for (var h : BuiltInRegistries.FLUID.getTagOrEmpty(Tags.Fluids.EXPERIENCE)) {
                if (h.value().isSource(h.value().defaultFluidState())) {
                    fluid = h.value();
                    break;
                }
            }
        }
        return fluid;
    }

    /** True when a mod adds liquid XP, so pumps and pipes can drain the tank. */
    public static boolean liquid() {
        return fluid() != null;
    }

    /** Any c:experience fluid may be drained (pumps ask for their own mod's liquid XP). */
    public static boolean isXp(FluidResource r) {
        return !r.isEmpty() && r.getFluid().builtInRegistryHolder().is(Tags.Fluids.EXPERIENCE);
    }

    /** Points a drain of {@code mb} of {@code r} takes from a tank holding {@code stored} (whole points only). */
    public static int drainPoints(int stored, FluidResource r, int mb) {
        if (!isXp(r) || mb < XpMath.MB_PER_POINT) return 0;
        return (int) Math.min(stored, XpMath.pointsIn(mb));
    }
}
