package dev.restjack.draconicascension.laserdrill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.restjack.draconicascension.tank.TankChannels;
import dev.restjack.draconicascension.tank.TankConfig;
import dev.restjack.draconicascension.tank.TankLogic;
import dev.restjack.draconicascension.tank.TankTile;
import dev.restjack.draconicascension.ui.Feedback;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.jetbrains.annotations.Nullable;

/**
 * The Tank Link module's link (#375 part 3b): sneak and use the drill on a Rift Tank to link its channel; again on a tank
 * of the same channel unlinks. While the strip's Tank tile is on, lava and water sources the beam meets are pulled into
 * the channel (a bucket's worth each) instead of being frozen, and with Tank "fluids and XP" and an XP module the mined
 * blocks' XP goes into the channel's XP store (the rest to the player, as without it).
 * <p>
 * Built on the Rift Tank's own channel code, as the Bucket Card is: the channel by its key ({@link TankChannels}), the
 * player's access to it ({@link TankTile#mayUse}), the plain channel handler ({@link TankTile#channelHandler}) and the
 * Remote Range card (a loaded tank on the channel holding one lets the link work from anywhere). Without that card the reach is
 * the Rift Link's, by drill tier (config {@code linkRange}): Drake 64 blocks, Wyvern 256, Draconic the whole dimension,
 * Chaotic any dimension. No energy is taken.
 */
public final class LaserDrillTank {
    private LaserDrillTank() {}

    /** mB one source block gives. */
    public static final int BUCKET = 1000;

    /** A link: the channel's key, the linked tank's dimension and position (for the reach) and the channel's name. */
    public record TankLink(String key, String dimension, long pos, String name) {
        public static final Codec<TankLink> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("key").forGetter(TankLink::key),
                Codec.STRING.fieldOf("dimension").forGetter(TankLink::dimension),
                Codec.LONG.fieldOf("pos").forGetter(TankLink::pos),
                Codec.STRING.optionalFieldOf("name", "").forGetter(TankLink::name)).apply(i, TankLink::new));
        public static final StreamCodec<ByteBuf, TankLink> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, TankLink::key, ByteBufCodecs.STRING_UTF8, TankLink::dimension,
                ByteBufCodecs.VAR_LONG, TankLink::pos, ByteBufCodecs.STRING_UTF8, TankLink::name, TankLink::new);

        public BlockPos blockPos() {
            return BlockPos.of(pos);
        }

        /** "Rift Tank Red Red Blue". */
        public Component describe() {
            return Component.translatable("msg.draconicascension.laser_drill.tank.name", name);
        }
    }

    public static @Nullable TankLink link(ItemStack drill) {
        return drill.get(LaserDrills.TANK.get());
    }

    /**
     * Sneak + use on a Rift Tank with a Tank Link module (server): links its channel, or unlinks when it is the linked
     * one. Returns false when the block is no Rift Tank.
     */
    public static boolean use(ServerPlayer p, ItemStack drill, BlockPos pos) {
        if (!(p.level().getBlockEntity(pos) instanceof TankTile tank)) return false;
        String k = "msg.draconicascension.laser_drill.tank.";
        String key = tank.channelKey();
        if (key == null) {
            Feedback.bar(p, Feedback.Kind.FAIL, k + "no_key");
            return true;
        }
        TankLink old = link(drill);
        if (old != null && old.key().equals(key)) {
            drill.remove(LaserDrills.TANK.get());
            Feedback.bar(p, Feedback.Kind.DONE, k + "unlinked", old.describe());
            return true;
        }
        if (!tank.mayUseChannel(p)) {
            Feedback.bar(p, Feedback.Kind.FAIL, k + "not_allowed");
            return true;
        }
        TankLink l = new TankLink(key, p.level().dimension().identifier().toString(), pos.asLong(), tank.channelName());
        drill.set(LaserDrills.TANK.get(), l);
        Feedback.bar(p, Feedback.Kind.DONE, k + "linked", l.describe());
        return true;
    }

    /** Can the drill use its linked channel now (OK), and if not, why. */
    public enum Status { OK, TOO_FAR, OTHER_DIMENSION, NOT_ALLOWED, GONE, FULL }

    /** The linked channel as the drill reaches it: a handler only when {@link Status#OK}. */
    public record Access(Status status, @Nullable TankChannels.Channel channel, @Nullable ResourceHandler<FluidResource> handler) {
        static Access no(Status s) {
            return new Access(s, null, null);
        }

        public boolean ok() {
            return status == Status.OK;
        }
    }

    /** The drill's linked channel as player {@code p} reaches it with a drill of {@code tier} (server). */
    public static Access access(ServerPlayer p, int tier, TankLink link) {
        ServerLevel level = p.level();
        TankChannels.Channel ch = TankChannels.get(level.getServer()).find(link.key());
        if (ch == null) return Access.no(Status.GONE);
        if (!TankTile.mayUse(p, link.key())) return Access.no(Status.NOT_ALLOWED);
        boolean anywhere = level.getGameTime() - ch.rangeSeen < 100; // a Remote Range card on the channel
        if (!anywhere) {
            boolean same = level.dimension().identifier().toString().equals(link.dimension());
            double dist = same ? p.position().distanceToSqr(link.blockPos().getCenter()) : Double.MAX_VALUE;
            switch (LaserDrillMath.reach(LaserDrillConfig.extras(), tier, false, same, dist)) {
                case TOO_FAR -> {
                    return Access.no(Status.TOO_FAR);
                }
                case OTHER_DIMENSION -> {
                    return Access.no(Status.OTHER_DIMENSION);
                }
                default -> {}
            }
        }
        return new Access(Status.OK, ch, TankTile.channelHandler(ch, level));
    }

    /** Is this block lava or water the Tank Link can pull: a whole source block of a plain fluid block. */
    public static boolean pullable(BlockState state) {
        FluidState f = state.getFluidState();
        return state.getBlock() instanceof LiquidBlock && f.isSource() && (f.is(FluidTags.WATER) || f.is(FluidTags.LAVA));
    }

    /** How a pull went: the source went in, the channel had no room, or the block may not be taken. */
    public enum Pull { PULLED, FULL, REFUSED }

    /**
     * Pulls the source at {@code pos} into the channel: a bucket's worth (1,000 mB), only when the channel takes all of
     * it. As the player breaking it: not in spawn protection, and the block-break event (claims and other mods) may
     * cancel it, as Liquid Void does; then the source stays and nothing goes in.
     */
    public static Pull pull(ServerLevel level, ServerPlayer p, Access a, BlockPos pos, BlockState state) {
        if (!a.ok() || !pullable(state) || !level.mayInteract(p, pos)) return Pull.REFUSED;
        FluidResource r = FluidResource.of(state.getFluidState().getType());
        try (Transaction tx = Transaction.openRoot()) {
            if (a.handler().insert(r, BUCKET, tx) < BUCKET) return Pull.FULL; // not committed: nothing went in
            if (CommonHooks.fireBlockBreak(level, p.gameMode.getGameModeForPlayer(), p, pos, state).isCanceled()) return Pull.REFUSED;
            if (!level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3)) return Pull.REFUSED;
            tx.commit();
        }
        a.channel().changed();
        return Pull.PULLED;
    }

    /** Puts up to {@code points} XP into the channel's XP store; returns how many went in (the rest is the player's). */
    public static int putXp(Access a, int points) {
        if (!a.ok() || points <= 0) return 0;
        TankChannels.Channel ch = a.channel();
        long in = LaserDrillMath.xpToTank(points, ch.xp, TankLogic.xpCap(TankConfig.tuning(), ch.tier));
        if (in <= 0) return 0;
        ch.xp += in;
        ch.changed();
        return (int) in;
    }
}
