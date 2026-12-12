package dev.restjack.draconicascension.laserdrill;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * #423: how the Laser Drill's look finds the block it aims at. Every place that traces the drill's look goes through
 * {@link #clip}, so what the server digs and what the client draws always agree: the dig ({@link LaserDrillItem}, which
 * also places the dig area, Vein, Tunnel and the sneak lock), the beam and its sparks and outline ({@code DrillBeams},
 * {@code DrillMarks}), and Ore Locate's "aimed at nothing" ({@link LaserDrillPing}).
 * <ul>
 *   <li>Laser Shears module on: by outline ({@link ClipContext.Block#OUTLINE}). Cobwebs, vines, grass, ferns and
 *       flowers have no collision box but do have an outline, so the beam stops on them and they can be cut on purpose.</li>
 *   <li>Otherwise: by collision box ({@link ClipContext.Block#COLLIDER}), as before. Grass and flowers in front of stone,
 *       a one-high snow layer, torches and rails are passed through, so the drill still digs the stone behind them.</li>
 *   <li>Fluids are never hit ({@link #FLUID}): the beam goes through water and lava as before.</li>
 * </ul>
 */
public final class LaserDrillAim {
    private LaserDrillAim() {}

    /** The beam never stops on a fluid ({@link LaserDrillMath#AIM_HITS_FLUIDS}). */
    public static final ClipContext.Fluid FLUID = LaserDrillMath.AIM_HITS_FLUIDS ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE;

    /** Which shape the look stops on ({@link LaserDrillMath#aimShape}): the outline while the Shears module is on, else the collision box. */
    public static ClipContext.Block shape(boolean shears) {
        return switch (LaserDrillMath.aimShape(shears)) {
            case OUTLINE -> ClipContext.Block.OUTLINE;
            case COLLIDER -> ClipContext.Block.COLLIDER;
        };
    }

    /** The drill's look from {@code from} to {@code to} for {@code who}; {@code shears}: the Shears module is on. */
    public static BlockHitResult clip(Level level, Entity who, Vec3 from, Vec3 to, boolean shears) {
        return level.clip(new ClipContext(from, to, shape(shears), FLUID, who));
    }
}
