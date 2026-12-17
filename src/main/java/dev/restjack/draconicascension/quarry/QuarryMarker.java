package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

/**
 * #511 part 2: marking a Crystal Quarry's box with the Laser Drill. Sneak + use the drill on a Quarry Controller links
 * the drill to it; then sneak + use on a block marks the first corner, and on a second block the opposite corner: the
 * box between them becomes that quarry's setup (Box mode) and the link ends. Sneak + use on the same controller again
 * cancels. Only while linked does sneak + use on a block mark (the drill fires as usual otherwise). #537: with the
 * quarry set to Tunnel, the first block is the tunnel's start and the second sets its way ({@link QuarryTile#markTunnel}).
 * <p>
 * The link and the first corner are kept on the drill ({@code quarry_marker}: dimension, controller, corner), so the
 * client knows too (it must not start the beam). Plain data, no screen.
 */
public final class QuarryMarker {
    private QuarryMarker() {}

    private static final String K = "msg.draconicascension.quarry.mark.";

    /** What a sneak + use did. */
    public enum Mark { LINKED, CANCELLED, FIRST, SET, REFUSED, LOST }

    /** Is the drill linked to a quarry for marking (both sides ask it)? */
    public static boolean active(ItemStack stack) {
        return stack.has(Quarries.MARKER.get());
    }

    private static CompoundTag tag(ItemStack stack) {
        CustomData d = stack.get(Quarries.MARKER.get());
        return d == null ? new CompoundTag() : d.copyTag();
    }

    private static String dim(ServerLevel level) {
        return level.dimension().identifier().toString();
    }

    /** Sneak + use on a Quarry Controller: links the drill to it, or cancels when it is the linked one. */
    public static Mark link(ServerPlayer p, ItemStack stack, BlockPos controller) {
        CompoundTag t = tag(stack);
        if (active(stack) && t.getLongOr("ctrl", 0L) == controller.asLong() && dim(p.level()).equals(t.getStringOr("dim", ""))) {
            stack.remove(Quarries.MARKER.get());
            Feedback.bar(p, Feedback.Kind.NOTICE, K + "cancelled");
            return Mark.CANCELLED;
        }
        CompoundTag n = new CompoundTag();
        n.putString("dim", dim(p.level()));
        n.putLong("ctrl", controller.asLong());
        stack.set(Quarries.MARKER.get(), CustomData.of(n));
        Feedback.bar(p, Feedback.Kind.DONE, K + (tunnel(p.level(), controller) ? "linked.tunnel" : "linked"));
        return Mark.LINKED;
    }

    /** Sneak + use on a block while linked: the first corner, or the second (the box goes to the quarry). */
    public static Mark mark(ServerPlayer p, ItemStack stack, BlockPos pos) {
        CompoundTag t = tag(stack);
        ServerLevel level = p.level();
        BlockPos ctrl = BlockPos.of(t.getLongOr("ctrl", 0L));
        if (!dim(level).equals(t.getStringOr("dim", "")) || !level.isLoaded(ctrl) || !(level.getBlockEntity(ctrl) instanceof QuarryTile tile)) {
            stack.remove(Quarries.MARKER.get());
            Feedback.bar(p, Feedback.Kind.FAIL, K + "lost");
            return Mark.LOST;
        }
        if (!t.contains("a")) {
            t.putLong("a", pos.asLong());
            stack.set(Quarries.MARKER.get(), CustomData.of(t));
            Feedback.bar(p, Feedback.Kind.DONE, K + (tile.mode.get() == QuarryMath.TUNNEL ? "first.tunnel" : "first"), pos.getX(), pos.getY(), pos.getZ());
            return Mark.FIRST;
        }
        BlockPos a = BlockPos.of(t.getLongOr("a", 0L));
        @Nullable String no = tile.mode.get() == QuarryMath.TUNNEL ? tile.markTunnel(p, a, pos) : tile.markBox(p, a, pos);
        if (no != null) {
            // the second corner is refused (too wide, a job set, not yours): the first stays, so another second corner may be tried
            Feedback.bar(p, Feedback.line(Feedback.Kind.FAIL, tile.status.get()));
            return Mark.REFUSED;
        }
        stack.remove(Quarries.MARKER.get());
        Feedback.bar(p, Feedback.line(Feedback.Kind.DONE, tile.status.get()));
        return Mark.SET;
    }

    /** #537: the quarry at {@code controller} is set to Tunnel (its marking is a start and a way, not two corners). */
    private static boolean tunnel(ServerLevel level, BlockPos controller) {
        return level.isLoaded(controller) && level.getBlockEntity(controller) instanceof QuarryTile t && t.mode.get() == QuarryMath.TUNNEL;
    }

    /** The first corner marked on the drill, or null (the preview shows it). */
    public static @Nullable BlockPos first(ItemStack stack) {
        CompoundTag t = tag(stack);
        return t.contains("a") ? BlockPos.of(t.getLongOr("a", 0L)) : null;
    }
}
