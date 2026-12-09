package dev.restjack.draconicascension.spawner;

import com.brandon3055.draconicevolution.blocks.tileentity.TileStabilizedSpawner;
import com.brandon3055.draconicevolution.init.DEContent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/**
 * What a Draconic Evolution Stabilized Spawner holds (#16), read through its public members only, never changed: the
 * core tier (DE's {@code SpawnerTier} ordinal: 0 Basic, 1 Wyvern, 2 Draconic, 3 Chaotic), a copy of the soul, the
 * redstone state DE keeps (a signal stops it) and the ticks to the next spawn. The kit uses it to carry the soul over.
 *
 * @param tier    DE's spawner tier ordinal
 * @param soul    a copy of the Mob Soul inside (empty when none)
 * @param powered DE's redstone flag: true while a signal reaches it
 * @param delay   ticks to DE's next spawn
 */
public record DeSpawnerRead(int tier, ItemStack soul, boolean powered, int delay) {

    /** Is this block Draconic Evolution's Stabilized Spawner? */
    public static boolean isDeSpawner(Block block) {
        return block == DEContent.STABILIZED_SPAWNER.get();
    }

    /** The spawner's contents, or null when this is not DE's spawner tile. */
    public static @Nullable DeSpawnerRead of(@Nullable BlockEntity be) {
        if (!(be instanceof TileStabilizedSpawner t)) return null;
        return new DeSpawnerRead(t.spawnerTier.get().ordinal(), t.mobSoul.get().copy(), t.isPowered.get(), t.spawnDelay.get());
    }

    public boolean hasSoul() {
        return !soul.isEmpty();
    }
}
