package dev.restjack.draconicascension.gadget;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.lib.ChatHelper;
import com.brandon3055.brandonscore.lib.Vec3D;
import com.brandon3055.draconicevolution.api.energy.ICrystalLink;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * Lets a DA block that is not a crystal (Charger, Magnet) take Crystal Binder links straight from Draconic relay,
 * wireless and I/O crystals (owner 2026-11-28). Fill mode: linked crystals push into the block's own buffer until it
 * is full; it never sends anything back. The crystal on the other end does the range / limit checks and draws the beam.
 */
public final class CrystalPort {
    public static final int MAX_LINKS = 4, RANGE = 32;
    private final BlockEntity tile;
    private final OPStorage storage;
    private final double beamY;
    private final List<BlockPos> links = new ArrayList<>();
    private int timer;

    public CrystalPort(BlockEntity tile, OPStorage storage, double beamY) {
        this.tile = tile;
        this.storage = storage;
        this.beamY = beamY;
    }

    public List<BlockPos> links() {
        return links;
    }

    /** A binder saved to this block was used on another block: let that crystal make (or break) the link. */
    public boolean binderUsed(Player player, BlockPos target, Direction side) {
        if (tile.getLevel().getBlockEntity(target) instanceof TileCrystalBase crystal) return crystal.binderUsed(player, tile.getBlockPos(), side);
        ChatHelper.sendDeDupeIndexed(player, Component.translatable("gui.draconicevolution.energy_net.device_invalid").withStyle(ChatFormatting.RED), TileCrystalBase.MSG_ID);
        return false;
    }

    public boolean createLink(ICrystalLink other) {
        BlockPos p = ((BlockEntity) other).getBlockPos();
        if (!links.contains(p)) links.add(p);
        changed();
        return true;
    }

    public void breakLink(BlockPos p) {
        if (links.remove(p)) changed();
    }

    /** Once a second (server): drop links whose crystal is gone or no longer lists us (e.g. a link saved on a moved block). */
    public void tick() {
        if (tile.getLevel() == null || tile.getLevel().isClientSide() || ++timer < 20) return;
        timer = 0;
        for (BlockPos p : new ArrayList<>(links)) {
            if (!tile.getLevel().isLoaded(p)) continue;
            if (!(tile.getLevel().getBlockEntity(p) instanceof ICrystalLink l) || !l.getLinks().contains(tile.getBlockPos())) breakLink(p);
        }
    }

    public long stored() {
        return storage.getOPStored();
    }

    public long capacity() {
        return Math.max(1, storage.getMaxOPStored());
    }

    public void receive(long op) {
        storage.modifyEnergyStored(Math.max(-storage.getOPStored(), Math.min(op, storage.getMaxOPStored() - storage.getOPStored())));
    }

    public Vec3D beamPos() {
        BlockPos p = tile.getBlockPos();
        return new Vec3D(p.getX() + 0.5, p.getY() + beamY, p.getZ() + 0.5);
    }

    public void save(CompoundTag tag) {
        tag.putLongArray("da_links", links.stream().mapToLong(BlockPos::asLong).toArray());
    }

    public void load(CompoundTag tag) {
        links.clear();
        tag.getLongArray("da_links").ifPresent(a -> {
            for (long l : a) links.add(BlockPos.of(l));
        });
    }

    private void changed() {
        tile.setChanged();
        if (tile instanceof com.brandon3055.brandonscore.blocks.TileBCore t) t.updateBlock();
    }
}
