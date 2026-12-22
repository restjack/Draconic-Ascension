package dev.restjack.draconicascension.laserdrill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.restjack.draconicascension.team.Owned;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.vault.VaultData;
import dev.restjack.draconicascension.vault.VaultNetwork;
import dev.restjack.draconicascension.vault.VaultStorage;
import dev.restjack.draconicascension.vault.VaultTile;
import dev.restjack.draconicascension.ward.WardFtb;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The Rift Link module's link (#375 part 3): sneak and use the drill on a container (a chest, a barrel, a drawer
 * controller, a Rift Vault: anything with an item handler) to link it; while Chest is on in the strip, the drops go
 * there. Sneak and use on the linked container again to unlink.
 * <p>
 * Reach by drill tier (#608 round 2, config {@code linkDimensions}): no distance limit; Drake and Wyvern their own
 * dimension, Draconic any dimension for {@code crossDimensionFee} OP an item when crossing, Chaotic any dimension for no
 * fee. A server may still set a distance limit ({@code linkRange} above 0). A plain container's area must be loaded
 * (the link never loads a chunk). A Rift Vault is linked by its channel, so a drill reaches it
 * anywhere, for no fee (#608: every tier, config {@code linkVaultAnywhere}; Wyvern and up before). Only a container the player may still use takes drops: spawn protection, an owned DA
 * block's team rule, an FTB Chunks claim, a Vault channel's scope. Whatever the container doesn't take goes on through
 * the drill's other routes (the inventory, then the floor), with a note on the action bar ({@link LaserLinkInfo}).
 */
public final class LaserDrillLink {
    private LaserDrillLink() {}

    /**
     * A link: the container's dimension and position, the Vault channel ("" for a plain container) and the block's name
     * key for the tooltip and the bar.
     */
    public record Link(String dimension, long pos, String vault, String name) {
        public static final Codec<Link> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("dimension").forGetter(Link::dimension),
                Codec.LONG.fieldOf("pos").forGetter(Link::pos),
                Codec.STRING.optionalFieldOf("vault", "").forGetter(Link::vault),
                Codec.STRING.optionalFieldOf("name", "").forGetter(Link::name)).apply(i, Link::new));
        public static final StreamCodec<ByteBuf, Link> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Link::dimension, ByteBufCodecs.VAR_LONG, Link::pos,
                ByteBufCodecs.STRING_UTF8, Link::vault, ByteBufCodecs.STRING_UTF8, Link::name, Link::new);

        public BlockPos blockPos() {
            return BlockPos.of(pos);
        }

        public boolean isVault() {
            return !vault.isEmpty();
        }

        @Nullable UUID vaultId() {
            try {
                return vault.isEmpty() ? null : UUID.fromString(vault);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }

        /** "Chest at 12 64 -3" (and the dimension when it is not the player's). */
        /** #402: just the linked container's name ("Chest"), for the short summary line. */
        public Component shortName() {
            return name.isEmpty() ? Component.translatable("msg.draconicascension.laser_drill.link.container") : Component.translatable(name);
        }

        public Component describe(@Nullable String playerDimension) {
            BlockPos p = blockPos();
            Component what = name.isEmpty() ? Component.translatable("msg.draconicascension.laser_drill.link.container") : Component.translatable(name);
            if (dimension.equals(playerDimension)) return Component.translatable("msg.draconicascension.laser_drill.link.at", what, p.getX(), p.getY(), p.getZ());
            return Component.translatable("msg.draconicascension.laser_drill.link.at_dim", what, p.getX(), p.getY(), p.getZ(), dimension);
        }
    }

    public static @Nullable Link link(ItemStack drill) {
        return drill.get(LaserDrills.LINK.get());
    }

    /** Does the block at {@code pos} hold items (an item handler from any side)? */
    public static boolean isContainer(Level level, BlockPos pos, @Nullable Direction face) {
        return level.getCapability(Capabilities.Item.BLOCK, pos, face) != null || level.getCapability(Capabilities.Item.BLOCK, pos, null) != null;
    }

    /**
     * Sneak + use on a container with a Rift Link module (server): links it, or unlinks it when it is the linked one.
     * Returns false when the block holds no items (the drill then fires as usual).
     */
    public static boolean use(ServerPlayer p, ItemStack drill, BlockPos pos, Direction face) {
        ServerLevel level = p.level();
        if (!isContainer(level, pos, face)) return false;
        String dim = level.dimension().identifier().toString();
        Link old = link(drill);
        String k = "msg.draconicascension.laser_drill.link.";
        if (old != null && old.dimension().equals(dim) && old.pos() == pos.asLong()) {
            drill.remove(LaserDrills.LINK.get());
            Feedback.bar(p, Feedback.Kind.DONE, k + "unlinked", old.describe(dim));
            return true;
        }
        if (!mayUse(p, level, pos)) {
            Feedback.bar(p, Feedback.Kind.FAIL, k + "not_allowed");
            return true;
        }
        String vault = "";
        if (level.getBlockEntity(pos) instanceof VaultTile v && v.channelId() != null && v.key() != null) {
            if (!VaultNetwork.mayUse(p, v.key())) {
                Feedback.bar(p, Feedback.Kind.FAIL, k + "not_allowed");
                return true;
            }
            vault = v.channelId().toString();
        }
        Link l = new Link(dim, pos.asLong(), vault, level.getBlockState(pos).getBlock().getDescriptionId());
        drill.set(LaserDrills.LINK.get(), l);
        Feedback.bar(p, Feedback.Kind.DONE, k + "linked", l.describe(dim));
        return true;
    }

    /**
     * May the player put items into the block at {@code pos}: not spawn protected, an owned DA block only for someone
     * who may change it, and with FTB Chunks only in no claim or a claim of their team or an allied one.
     */
    static boolean mayUse(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (!level.mayInteract(p, pos)) return false;
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof Owned o && o.accessOwner() != null && !TeamAccess.mayEdit(o.accessOwner(), p)) return false;
        var claim = WardFtb.claim(level, pos.getX() >> 4, pos.getZ() >> 4);
        if (claim.isEmpty()) return true;
        UUID team = claim.get().team();
        return team.equals(WardFtb.teamOf(p.getUUID())) || team.equals(p.getUUID()) || WardFtb.allied(team, p.getUUID());
    }

    /** Why a delivery did not take everything (SENT: all of it went in). */
    public enum Status { SENT, FULL, TOO_FAR, OTHER_DIMENSION, UNLOADED, NOT_ALLOWED, GONE, NO_POWER }

    /** What a delivery left behind and why. */
    public record Result(List<ItemStack> left, Status status) {}

    /**
     * Sends {@code stacks} to the drill's linked container (server). Pays the cross-dimension fee from the drill for
     * what goes in (free in creative); returns what is left and why.
     */
    public static Result deliver(ServerPlayer p, ItemStack drill, int tier, Link link, List<ItemStack> stacks, boolean creative) {
        if (stacks.isEmpty()) return new Result(stacks, Status.SENT);
        String here = p.level().dimension().identifier().toString();
        boolean same = here.equals(link.dimension());
        LaserDrillMath.Extras x = LaserDrillConfig.extras(p);
        Target t = target(p, tier, link);
        if (t.handler() == null) return new Result(stacks, t.status());
        ResourceHandler<ItemResource> target = t.handler();
        long feePer = creative ? 0 : LaserDrillMath.linkFee(x, tier, link.isVault(), same, 1);
        LaserDrillItem drillItem = (LaserDrillItem) drill.getItem();
        List<ItemStack> left = new ArrayList<>();
        boolean full = false, broke = false;
        for (ItemStack s : stacks) {
            if (s.isEmpty()) continue;
            int want = s.getCount();
            if (feePer > 0) want = (int) Math.min(want, drillItem.getEnergyStored(drill) / feePer);
            int moved = want <= 0 ? 0 : ResourceHandlerUtil.insertStacking(target, ItemResource.of(s), want, null);
            if (moved > 0 && feePer > 0) drillItem.extractEnergy(p, drill, feePer * moved);
            if (moved < s.getCount()) {
                left.add(s.copyWithCount(s.getCount() - moved));
                if (moved < want) full = true;
                else broke = true;
            }
        }
        return new Result(left, left.isEmpty() ? Status.SENT : full ? Status.FULL : broke ? Status.NO_POWER : Status.FULL);
    }

    /** The linked container's items and why there are none (SENT: reachable and allowed). */
    record Target(@Nullable ResourceHandler<ItemResource> handler, Status status) {}

    /**
     * The linked container as {@code p} may use it now: within the tier's reach, loaded, allowed (claims, owned blocks,
     * a Vault channel's scope). #418: the undo takes items from it too, under the same rules.
     */
    static Target target(ServerPlayer p, int tier, Link link) {
        MinecraftServer server = p.level().getServer();
        String here = p.level().dimension().identifier().toString();
        boolean same = here.equals(link.dimension());
        double dist = same ? p.position().distanceToSqr(link.blockPos().getCenter()) : Double.MAX_VALUE;
        LaserDrillMath.Extras x = LaserDrillConfig.extras(p);
        if (link.isVault()) {
            UUID id = link.vaultId();
            VaultData.Channel ch = id == null ? null : VaultNetwork.indexOf(server).channel(id);
            if (ch == null) return new Target(null, Status.GONE);
            Status reach = reach(x, tier, true, same, dist);
            if (reach != Status.SENT) return new Target(null, reach);
            if (!VaultNetwork.mayUse(p, ch.key)) return new Target(null, Status.NOT_ALLOWED);
            VaultStorage st = VaultNetwork.storage(server, id);
            if (st == null) return new Target(null, Status.GONE);
            return new Target(st, Status.SENT);
        }
        Status reach = reach(x, tier, false, same, dist);
        if (reach != Status.SENT) return new Target(null, reach);
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(link.dimension())));
        if (level == null) return new Target(null, Status.GONE);
        BlockPos pos = link.blockPos();
        if (!level.isLoaded(pos)) return new Target(null, Status.UNLOADED);
        if (!mayUse(p, level, pos)) return new Target(null, Status.NOT_ALLOWED);
        ResourceHandler<ItemResource> h = level.getCapability(Capabilities.Item.BLOCK, pos, null);
        return h == null ? new Target(null, Status.GONE) : new Target(h, Status.SENT);
    }

    /**
     * #476: the link Restore may take filler from: a Rift Vault (not a plain container), with the Rift Link module on
     * and Chest on in the strip; null when there is none. Reach and access are then {@link #target}'s, as for drops.
     */
    static @Nullable Link restoreVault(ItemStack drill) {
        Link l = link(drill);
        if (l == null || !l.isVault() || !LaserModules.active(drill).riftLink() || !LaserDrills.settings(drill).chest()) return null;
        return l;
    }

    /**
     * #476: the Vault channel {@code channel} as {@code p} may use it now, for Undo to give Restore's filler back to;
     * null when the channel is gone or its scope no longer lets the player in. No reach rule: the items go back where
     * they came from. Never loads a chunk (a channel is not a block).
     */
    static @Nullable VaultStorage vaultBack(ServerPlayer p, String channel) {
        UUID id;
        try {
            id = UUID.fromString(channel);
        } catch (IllegalArgumentException e) {
            return null;
        }
        MinecraftServer server = p.level().getServer();
        VaultData.Channel ch = VaultNetwork.indexOf(server).channel(id);
        if (ch == null || !VaultNetwork.mayUse(p, ch.key)) return null;
        return VaultNetwork.storage(server, id);
    }

    private static Status reach(LaserDrillMath.Extras x, int tier, boolean vault, boolean same, double dist) {
        return switch (LaserDrillMath.reach(x, tier, vault, same, dist)) {
            case OK -> Status.SENT;
            case TOO_FAR -> Status.TOO_FAR;
            case OTHER_DIMENSION -> Status.OTHER_DIMENSION;
        };
    }
}
