package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * #224 / #361 / #365: an Animated Decorative Crystal's block entity. It holds nothing and saves nothing (every choice is
 * in the block state); it only exists so the client draws the crystal's moving look ({@code DecoCrystalRenderer}). No
 * ticker. A Still crystal has none (#365: its look is in the chunk mesh); one saved by #361 with a block entity loses it
 * when its chunk loads ({@link DecoCrystalUpgrade}).
 */
public class DecoCrystalTile extends BlockEntity {
    public DecoCrystalTile(BlockPos pos, BlockState state) {
        super(Deco.CRYSTAL_TILE.get(), pos, state);
    }

    /** Client time offset so a row of crystals does not move in step: from the position, worked out once. */
    public final float phase = (float) Math.floorMod(getBlockPos().asLong() * 0x9E3779B97F4A7C15L >>> 40, 1000) / 1000F;

    /**
     * #361: an (empty) update packet, so a block entity the server adds to a crystal after its chunk was sent also
     * appears on the client (the client makes the block entity when the packet comes).
     */
    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
