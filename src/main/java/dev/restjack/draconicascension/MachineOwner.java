package dev.restjack.draconicascension;

import dev.restjack.draconicascension.rift.RiftTeams;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/**
 * Audit L4: the owner of a machine whose settings others should not change (Compact Generator, Mob Grinder). Set by
 * the player who places it and saved with the block (not on its item). A machine with no owner (placed by another
 * machine, or from before 1.8.0) is claimed by the first player who changes a setting, like the Rift Magnet. Edits use
 * the shared rule {@link RiftTeams#mayEdit}: the owner, their team or an op.
 */
public final class MachineOwner {
    private UUID owner;
    private String name = "";

    public UUID get() {
        return owner;
    }

    public String name() {
        return name;
    }

    public void placed(Player player) {
        if (player == null) return;
        owner = player.getUUID();
        name = player.getGameProfile().name();
    }

    /**
     * May {@code player} change a setting? Claims an unowned machine for them. Refused: a red action-bar line, and
     * false. {@code changed} runs when the machine was claimed (to save it).
     */
    public boolean edit(ServerPlayer player, Runnable changed) {
        if (!RiftTeams.mayEdit(owner, player)) {
            player.sendOverlayMessage(Component.translatable("msg.draconicascension.machine.not_owner", name).withStyle(ChatFormatting.RED));
            return false;
        }
        if (owner == null) {
            placed(player);
            changed.run();
        }
        return true;
    }

    public void save(CompoundTag tag) {
        if (owner != null) tag.putString("owner", owner.toString());
        if (!name.isEmpty()) tag.putString("owner_name", name);
    }

    public void load(CompoundTag tag) {
        String o = tag.getStringOr("owner", "");
        try {
            owner = o.isEmpty() ? null : UUID.fromString(o);
        } catch (IllegalArgumentException e) {
            DraconicAscension.LOG.warn("Bad machine owner id {}", o);
            owner = null;
        }
        name = tag.getStringOr("owner_name", "");
    }
}
