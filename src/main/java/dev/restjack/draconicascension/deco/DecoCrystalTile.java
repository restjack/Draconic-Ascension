package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * #224: a moving Decorative Crystal's block entity. It holds nothing and saves nothing (every choice is in the block
 * state); it only exists so the client can draw the spin or bob ({@code DecoCrystalRenderer}). No ticker. A still
 * crystal has none ({@link DecoCrystalBlock#newBlockEntity}).
 */
public class DecoCrystalTile extends BlockEntity {
    public DecoCrystalTile(BlockPos pos, BlockState state) {
        super(Deco.CRYSTAL_TILE.get(), pos, state);
    }

    /** Client time offset so a row of crystals does not move in step: from the position, worked out once. */
    public final float phase = (float) Math.floorMod(getBlockPos().asLong() * 0x9E3779B97F4A7C15L >>> 40, 1000) / 1000F;
}
