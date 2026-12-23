package dev.restjack.draconicascension.monitor;

import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyPylon;
import com.brandon3055.draconicevolution.lib.LoadedLookup;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * #657 (split from {@link TileCoreMonitor}): the linked Energy Core's pylon set. Draconic does not save it (#652), so
 * a panel fills an empty set from the loaded pylons bound to the core, and drops pylons that went.
 */
final class MonitorPylons {
    /** How far a pylon reaches for its core on each axis (its search box: 18 blocks past its glass, 18 each way). */
    static final int PYLON_REACH = 36;
    /** #652: the core whose empty pylon set this panel last filled (a new core object after a chunk reload is filled again). */
    private @Nullable WeakReference<TileEnergyCore> pylonsFilled;

    /**
     * #652: Draconic does not save a core's pylon set, and a pylon adds itself only while the core is on, so after a
     * restart or chunk reload a core that is off has none: 0 pylons, an empty Pylons page and no flip. When the set is
     * empty, fill it from the loaded pylons around the core that are bound to it: once per core object, or
     * {@code again} (the Pylons page asks while the core is off, so a pylon whose chunk loaded later is found too).
     */
    void fill(TileEnergyCore core, boolean again) {
        if (!core.pylons.isEmpty()) return;
        if (!again && pylonsFilled != null && pylonsFilled.get() == core) return;
        pylonsFilled = new WeakReference<>(core);
        core.pylons.addAll(bound(core));
    }

    /** The pylons in loaded chunks near {@code core} that are bound to it; never loads a chunk. */
    static List<BlockPos> bound(TileEnergyCore core) {
        List<BlockPos> out = new ArrayList<>();
        if (!(core.getLevel() instanceof ServerLevel sl)) return out;
        BlockPos c = core.getBlockPos();
        for (int cx = (c.getX() - PYLON_REACH) >> 4; cx <= (c.getX() + PYLON_REACH) >> 4; cx++) {
            for (int cz = (c.getZ() - PYLON_REACH) >> 4; cz <= (c.getZ() + PYLON_REACH) >> 4; cz++) {
                LevelChunk chunk = sl.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                // a copy: getCore() may make a block entity, which would change the map while it is walked
                for (BlockEntity be : List.copyOf(chunk.getBlockEntities().values())) {
                    if (be instanceof TileEnergyPylon p && !p.isRemoved() && Math.abs(p.getBlockPos().getY() - c.getY()) <= PYLON_REACH
                            && Math.abs(p.getBlockPos().getX() - c.getX()) <= PYLON_REACH && Math.abs(p.getBlockPos().getZ() - c.getZ()) <= PYLON_REACH
                            && p.getCore() == core)
                        out.add(p.getBlockPos().immutable());
                }
            }
        }
        return out;
    }

    /** Drops the pylons that are not loaded or no longer bound to {@code core}. */
    static void prune(TileEnergyCore core) {
        Level cl = core.getLevel();
        core.pylons.removeIf(pos -> !(LoadedLookup.isLoaded(cl, pos)
                && LoadedLookup.blockEntity(cl, pos) instanceof TileEnergyPylon p && p.getCore() == core));
    }
}
