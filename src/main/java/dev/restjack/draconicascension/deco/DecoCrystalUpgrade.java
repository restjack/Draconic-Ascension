package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.LoadMigrations;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * #361 / #365: a Decorative Crystal has a block entity exactly when its look is Animated. Saves made by #361 gave every
 * crystal one (the renderer drew the Still look then); since #365 a Still crystal is in the chunk mesh and needs none.
 * When a chunk loads ({@link LoadMigrations.BlockFix}) a Still crystal's left-over block entity is removed (it holds
 * nothing), and an Animated crystal that lacks one gets it (the client is told; the tile's update packet makes it there
 * too). The block id and every saved property stay as they were.
 */
public final class DecoCrystalUpgrade {
    private DecoCrystalUpgrade() {}

    public static final LoadMigrations.BlockFix FIX = new LoadMigrations.BlockFix("Decorative Crystals' block entities matched to their look (#361, #365)",
            DecoCrystalUpgrade::wants, DecoCrystalUpgrade::fix);

    static boolean wants(BlockState state) {
        return state.getBlock() instanceof DecoCrystalBlock;
    }

    /** Gives the crystal at {@code pos} its block entity, or takes it away, as its look needs; true when it changed one. */
    public static boolean fix(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!wants(state)) return false;
        boolean has = level.getChunkAt(pos).getBlockEntities().containsKey(pos), animated = state.getValue(DecoCrystalBlock.MOTION).animated();
        if (animated == has) return false;
        if (animated) level.getBlockEntity(pos); // on the server thread this makes the missing block entity (the chunk's IMMEDIATE path)
        else level.removeBlockEntity(pos);
        level.sendBlockUpdated(pos, state, state, 3); // and sends the block to players who have the chunk
        return true;
    }
}
