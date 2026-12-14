package dev.restjack.draconicascension.quarry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The formed look of a Crystal Quarry's parts (#514), kept by its controller. The casings' and the crystal's
 * {@link QuarryPartBlock#FORMED} follow the multiblock (set when it forms or breaks, and once after loading, so an
 * older save lights up); the crystal's {@link QuarryCrystalBlock#STATUS} follows what the quarry does
 * ({@link QuarryMath#glow}). A block state is only written when it differs, and the status at most once every
 * {@link #GAP} ticks, so a quarry on the edge of its power does not flicker or send a block update every tick.
 * Block states only: the glow and the pulse are in the models and textures, nothing is drawn per frame.
 */
final class QuarryLook {
    /** Ticks between two crystal status changes. */
    static final int GAP = 20;

    /** The status the crystal was last set to (-1: not yet, so the next one goes at once), and when. */
    private int shown = -1;
    private long shownAt;
    /** False until the parts are looked at once after loading. */
    private boolean checked;

    /** The multiblock formed or broke: the casings and the crystal follow at once (the status on the next tick). */
    void formed(ServerLevel sl, BlockPos controller, boolean formed) {
        checked = true;
        shown = -1;
        parts(sl, controller, formed);
    }

    /** Each tick: the parts once after loading, then the crystal's status when it changed (at most every {@link #GAP} ticks). */
    void tick(ServerLevel sl, BlockPos controller, boolean formed, QuarryMath.State st) {
        if (!checked) {
            checked = true;
            parts(sl, controller, formed);
        }
        if (!formed) return;
        int want = QuarryMath.glow(st);
        if (want == shown) return;
        long now = sl.getGameTime();
        if (shown >= 0 && now - shownAt < GAP) return;
        shown = want;
        shownAt = now;
        BlockPos at = controller.above();
        BlockState s = sl.getBlockState(at);
        if (!s.is(Quarries.CRYSTAL.get())) return;
        QuarryCrystalBlock.Status status = QuarryCrystalBlock.Status.of(want);
        if (s.getValue(QuarryCrystalBlock.STATUS) != status) sl.setBlock(at, s.setValue(QuarryCrystalBlock.STATUS, status), Block.UPDATE_CLIENTS);
    }

    /** The controller is broken: its parts go dark (a casing another formed quarry still holds stays lit). */
    void removed(ServerLevel sl, BlockPos controller) {
        parts(sl, controller, false);
    }

    private static void parts(ServerLevel sl, BlockPos controller, boolean formed) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos p = controller.offset(dx, 0, dz);
                set(sl, p, Quarries.CASING.get(), formed || heldByOther(sl, p, controller));
            }
        set(sl, controller.above(), Quarries.CRYSTAL.get(), formed);
    }

    private static void set(ServerLevel sl, BlockPos p, Block part, boolean formed) {
        if (!sl.isLoaded(p)) return;
        BlockState s = sl.getBlockState(p);
        if (!s.is(part) || s.getValue(QuarryPartBlock.FORMED) == formed) return;
        BlockState to = s.setValue(QuarryPartBlock.FORMED, formed);
        if (!formed && to.hasProperty(QuarryCrystalBlock.STATUS)) to = to.setValue(QuarryCrystalBlock.STATUS, QuarryCrystalBlock.Status.IDLE);
        sl.setBlock(p, to, Block.UPDATE_CLIENTS);
    }

    /** A casing that is also in the ring of another formed quarry (two quarries side by side may share one). */
    private static boolean heldByOther(ServerLevel sl, BlockPos casing, BlockPos self) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos c = casing.offset(dx, 0, dz);
                if (!c.equals(self) && sl.isLoaded(c) && sl.getBlockEntity(c) instanceof QuarryTile t && t.isFormed()) return true;
            }
        return false;
    }
}
