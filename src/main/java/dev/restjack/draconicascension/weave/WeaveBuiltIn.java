package dev.restjack.draconicascension.weave;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

/**
 * #669: a block with a built-in crystal that joins the Crystal Weave without a Weave I/O. The Crystal Binder links it to
 * a Weave Relay (one of the Relay's link slots); the Relay shows it as a node with the block's fixed ports
 * ({@link WeaveBuiltIns.Kind}), and the player turns each port on and picks its colour in the Relay's screen. A port
 * only reaches the block's own contents, never the blocks around it.
 * <p>
 * The block keeps the Relay's position ({@link #weaveRelay}) and the Relay keeps the block's (both ends list each
 * other, as for crystal links, #658). A new block type only implements this (or, when the block that holds the state
 * is not the crystal block, adds a finder in {@link WeaveBuiltIns#register}) and names its ports in a {@link WeaveBuiltIns.Kind}.
 */
public interface WeaveBuiltIn {
    /** The block's fixed ports. */
    WeaveBuiltIns.Kind weaveKind();

    /** The block's tier (0 Drake to 3 Chaotic; higher counts as Chaotic): the link's range is the lower of this and the Relay's. */
    int weaveTier();

    /** The Relay this block is linked to (saved on the block), or null. */
    @Nullable BlockPos weaveRelay();

    /** Saves the Relay this block is linked to ({@code null}: none). */
    void setWeaveRelay(@Nullable BlockPos relay);

    /** May {@code p} link or unlink this block (its owner, team and lock rules)? */
    boolean weaveMayEdit(ServerPlayer p);

    /** The owner's name, for the refusal line. */
    String weaveOwnerName();

    /** A redstone port that goes into the Weave ({@link WeaveSides#IN}): the power the block gives now (0 to 15). */
    default int weaveSignal(int port) {
        return 0;
    }

    /** A redstone port that comes from the Weave ({@link WeaveSides#OUT}): the power on its colour now (0 when off or not linked). */
    default void weavePower(int port, int power) {}

    /**
     * #683: true when the block saves what its Relay gave it and keeps it while the Relay is not loaded (an unloading
     * Relay then gives it no 0; the Relay gives it again when it loads, and a broken Relay or an unlink still ends it).
     */
    default boolean weaveKeepsPower() {
        return false;
    }

    /** An item port: the block's own store for it (In: the Weave takes from it, Out: the Weave puts into it), or null. */
    default @Nullable ResourceHandler<ItemResource> weaveItems(int port) {
        return null;
    }
}
