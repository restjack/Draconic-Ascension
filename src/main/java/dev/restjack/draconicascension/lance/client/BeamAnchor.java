package dev.restjack.draconicascension.lance.client;

import com.brandon3055.brandonscore.lib.Vec3D;
import com.brandon3055.draconicevolution.api.energy.ICrystalLink;
import com.brandon3055.draconicevolution.api.energy.IENetEffectTile;
import com.brandon3055.draconicevolution.blocks.energynet.rendering.ENetFXHandler;
import com.brandon3055.draconicevolution.client.render.effect.CrystalFXBase;
import dev.restjack.draconicascension.rift.RiftContent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.LinkedList;
import java.util.List;

/**
 * #374: the stand-in tile a Chaos Lance beam hangs on. Draconic's beam effect ({@code CrystalFXBase}, which the Rift
 * beam renderer {@code RiftBeamFX} builds on) needs a crystal tile to belong to; a shot has none. This one is never
 * placed in a level and does nothing: it carries the Rift Crystal's block entity type only so the base class accepts
 * its block state. One per client level. #426: the Rift Crystals' beam batch ({@code RiftBeamFX}) hangs on one too.
 */
public final class BeamAnchor extends BlockEntity implements IENetEffectTile {
    public BeamAnchor() {
        super(RiftContent.CRYSTAL_TILE.get(), BlockPos.ZERO, RiftContent.CRYSTALS.get(0).get().defaultBlockState());
    }

    @Override public ENetFXHandler createServerFXHandler() { return null; }
    @Override public ENetFXHandler createClientFXHandler() { return null; }
    @Override public CrystalFXBase createStaticFX() { return null; }
    @Override public LinkedList<Byte> getFlowRates() { return new LinkedList<>(); }
    @Override public int getTier() { return 0; }
    @Override public int getIDHash() { return 0; }
    @Override public boolean hasStaticFX() { return false; }
    @Override public List<BlockPos> getLinks() { return List.of(); }
    @Override public boolean binderUsed(Player player, BlockPos pos, Direction side) { return false; }
    @Override public boolean createLink(ICrystalLink other) { return false; }
    @Override public void breakLink(BlockPos pos) {}
    @Override public int balanceMode() { return 0; }
    @Override public int maxLinks() { return 0; }
    @Override public int maxLinkRange() { return 0; }
    @Override public long getEnergyStored() { return 0; }
    @Override public long getMaxEnergyStored() { return 0; }
    @Override public void modifyEnergyStored(long amount) {}
    @Override public Vec3D getBeamLinkPos(BlockPos pos) { return null; }
    @Override public boolean renderBeamTermination() { return false; }
}
