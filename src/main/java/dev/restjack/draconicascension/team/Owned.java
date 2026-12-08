package dev.restjack.draconicascension.team;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Issue #14: a block entity with an owner. Every owned DA block says who owns it the same way, so the break switch
 * ({@link TeamProtection}) and the GameTests can treat them alike. {@link #allowsEdit} is the block's settings rule; a
 * block with its own extra rule (the Ward Crystal's sharing and owner lock) overrides it.
 */
public interface Owned {
    /** The owner's player id, or null when nobody owns it yet. */
    @Nullable
    UUID accessOwner();

    /** The owner's name as saved with the block ("" when unknown). */
    default String accessOwnerName() {
        return "";
    }

    /** May this player change the block's settings? Default: {@link TeamAccess#mayEdit(UUID, ServerPlayer)}. */
    default boolean allowsEdit(ServerPlayer p) {
        return TeamAccess.mayEdit(accessOwner(), p);
    }

    /** The line shown to a player this block refuses (#161: also on a refused break). A block with its own lock overrides it. */
    default Component refusal() {
        return TeamAccess.blocked(accessOwnerName());
    }
}
