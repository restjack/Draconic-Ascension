package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.Feedback;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The Vault Terminal (job 19, part 2): a wall panel that lists its user's and their team's vault channels and opens one
 * (a remote screen, rule A). Holds no items. Runs on cable power (OP or FE): {@code terminalUse} OP a tick for each
 * screen it has open; no per-open cost. Opens channels with a vault in its own dimension (or none at all: recovery).
 */
public class RiftTerminalTile extends TileBCore implements IInteractTile {
    public final OPStorage energy;
    /** Server: players with a vault screen this terminal opened. */
    final Set<UUID> viewers = new HashSet<>();

    public RiftTerminalTile(BlockPos pos, BlockState state) {
        super(RiftVaults.TERMINAL_TILE.get(), pos, state);
        long cap = VaultConfig.remote().terminalStore();
        energy = new OPStorage(this, cap, cap, 0);
    }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (energy.getOPStored() <= 0) {
            Feedback.bar(sp, Feedback.Kind.FAIL, "vault.draconicascension.tablet.why.power");
            return InteractionResult.CONSUME;
        }
        RiftRemote.terminalRightClick(sp, this, sp.isShiftKeyDown());
        return InteractionResult.CONSUME;
    }

    void opened(ServerPlayer p) {
        viewers.add(p.getUUID());
    }

    /** May a screen it opened stay open: the terminal is there and powered, the player within 8 blocks. */
    boolean keeps(Player p) {
        return !isRemoved() && energy.getOPStored() > 0 && p.distanceToSqr(worldPosition.getCenter()) <= TerminalStatus.REACH_SQ;
    }

    /** #449: broken, so every player's pins and labels on this terminal go from the save. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel sl) RiftTabletData.get(sl.getServer()).forgetTerminal(sl.dimension().identifier().toString(), pos);
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl) || isRemoved() || viewers.isEmpty()) return;
        int screens = 0;
        for (var it = viewers.iterator(); it.hasNext(); ) {
            ServerPlayer p = sl.getServer().getPlayerList().getPlayer(it.next());
            if (p == null || !RiftRemote.viewing(p, this)) it.remove();
            else screens++;
        }
        long use = RiftTabletLogic.terminalUse(VaultConfig.remote(), screens);
        if (use > 0) energy.modifyEnergyStored(-Math.min(use, energy.getOPStored()));
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("rt_e", energy.serializeNBT());
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("rt_e").ifPresent(energy::deserializeNBT);
        dev.restjack.draconicascension.EnergyStores.clampToCapacity(energy); // terminalStore lowered (#165)
    }
}
