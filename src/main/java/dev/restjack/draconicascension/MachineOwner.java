package dev.restjack.draconicascension;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.UUID;

/**
 * Audit L4: the owner of a machine whose settings others should not change (Compact Generator, Mob Grinder). Set by
 * the player who places it and saved with the block (not on its item). A machine with no owner (placed by another
 * machine, or from before 1.8.0) is claimed by the first player who changes a setting, like the Rift Magnet. Edits use
 * the shared rule {@link TeamAccess#mayEdit}: the owner, their team or an op (issue #14). The Trophy Pedestal uses it
 * too (#127), claimed by the first player who puts or takes an item; it saves through {@link ValueOutput}.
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

    /** #546 ({@code /da owner}): hands the machine to another player (the caller saves the block). */
    public void set(UUID id, String playerName) {
        owner = id;
        name = playerName == null ? "" : playerName;
    }

    /** #546: no owner any more; the next player who changes a setting claims it. */
    public void clear() {
        owner = null;
        name = "";
    }

    /**
     * May {@code player} change a setting? Claims an unowned machine for them. Refused: a red action-bar line, and
     * false. {@code changed} runs when the machine was claimed (to save it).
     */
    public boolean edit(ServerPlayer player, Runnable changed) {
        if (!TeamAccess.mayEdit(owner, player)) {
            Feedback.bar(player, TeamAccess.blocked(name));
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

    /** The same keys as {@link #save(CompoundTag)}, for a block entity that saves through {@link ValueOutput} (#127). */
    public void save(ValueOutput out) {
        if (owner != null) out.putString("owner", owner.toString());
        if (!name.isEmpty()) out.putString("owner_name", name);
    }

    public void load(CompoundTag tag) {
        load(tag.getStringOr("owner", ""), tag.getStringOr("owner_name", ""));
    }

    /** No owner saved (an old save, or placed by a machine): stays unowned until someone claims it. */
    public void load(ValueInput in) {
        load(in.getStringOr("owner", ""), in.getStringOr("owner_name", ""));
    }

    private void load(String o, String savedName) {
        try {
            owner = o.isEmpty() ? null : UUID.fromString(o);
        } catch (IllegalArgumentException e) {
            DraconicAscension.LOG.warn("Bad machine owner id {}", o);
            owner = null;
        }
        name = savedName;
    }
}
