package dev.restjack.draconicascension.deco;

import dev.restjack.draconicascension.LoadMigrations;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/**
 * #361: Decorative Crystals saved before #361 with the still look have no block entity (the still look was a baked
 * model then). Since #361 the renderer draws every look, so when such a crystal's chunk loads it gets its block entity
 * ({@link LoadMigrations.BlockFix}), and the client is told (the tile's update packet makes it there too). The block
 * id and every saved property stay as they were.
 */
public final class DecoCrystalUpgrade {
    private DecoCrystalUpgrade() {}

    public static final LoadMigrations.BlockFix FIX = new LoadMigrations.BlockFix("old Decorative Crystals given their block entity (#361)",
            DecoCrystalUpgrade::wants, DecoCrystalUpgrade::fix);

    static boolean wants(BlockState state) {
        return state.getBlock() instanceof DecoCrystalBlock;
    }

    /** Gives the crystal at {@code pos} its block entity if it has none; true when it was missing. */
    public static boolean fix(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!wants(state) || level.getChunkAt(pos).getBlockEntities().containsKey(pos)) return false;
        level.getBlockEntity(pos); // on the server thread this makes the missing block entity (the chunk's IMMEDIATE path)
        level.sendBlockUpdated(pos, state, state, 3); // and sends its update packet to players who have the chunk
        return true;
    }

}
