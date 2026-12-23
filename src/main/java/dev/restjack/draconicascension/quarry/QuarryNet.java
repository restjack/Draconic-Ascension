package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #511 part 5: the Crystal Quarry's info packets. Up: {@link Ask}, from the overlay (the player looks at the multiblock
 * holding a Quarry Remote or a Shield Gauntlet; the controller must be within {@value QuarryInfo#OVERLAY_RANGE} blocks)
 * or from a held Quarry Remote (its linked quarry, any distance, any dimension). Down: {@link Info}, the
 * {@link QuarryInfo.Readout} (an empty tag: no news, the quarry's chunk is not loaded and it was not seen since the
 * server started). Asked at most once every {@value QuarryInfo#ASK_TICKS} ticks per quarry while shown; nothing is
 * sent otherwise. The details go only to the owner, their team and ops; others get the state alone.
 */
public final class QuarryNet {
    private QuarryNet() {}

    /** Overlay: the controller at {@code pos} in the player's level; remote: the held remote's linked quarry ({@code pos} unused). */
    public record Ask(long pos, boolean remote) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "quarry_ask"));
        static final StreamCodec<RegistryFriendlyByteBuf, Ask> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_LONG, Ask::pos,
                ByteBufCodecs.BOOL, Ask::remote, Ask::new);
        @Override public Type<Ask> type() { return TYPE; }
    }

    /** The readout of the quarry at {@code pos} in {@code dim} ({@link QuarryInfo.Readout#save}; empty: no news). */
    public record Info(String dim, long pos, CompoundTag data) implements CustomPacketPayload {
        public static final Type<Info> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "quarry_info"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Info> CODEC = StreamCodec.composite(ByteBufCodecs.stringUtf8(256), Info::dim,
                ByteBufCodecs.VAR_LONG, Info::pos, ByteBufCodecs.COMPOUND_TAG, Info::data, Info::new);
        @Override public Type<Info> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Info.TYPE, Info.CODEC); // client handler: QuarryClient
        registrar.playToServer(Ask.TYPE, Ask.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!mayAsk(player, payload.remote())) return; // #541: a client that asks too often gets nothing
            Info reply = answer(player, payload);
            if (reply != null && player.connection.hasChannel(Info.TYPE)) PacketDistributor.sendToPlayer(player, reply);
        });
    }

    /** #541: the fewest ticks between two asks of one kind (overlay or remote) from one player; the client asks far less often. */
    public static final int ASK_MIN_TICKS = 5;

    /** #541: the game tick of each player's last overlay ask [0] and remote ask [1]; weak, so a gone player is dropped. */
    private static final Map<ServerPlayer, long[]> LAST_ASK = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    /** #541: may this player ask now? True at most once every {@value #ASK_MIN_TICKS} ticks per kind; records the ask. */
    public static boolean mayAsk(ServerPlayer player, boolean remote) {
        long now = player.level().getGameTime();
        long[] last = LAST_ASK.computeIfAbsent(player, k -> new long[]{Long.MIN_VALUE, Long.MIN_VALUE});
        int i = remote ? 1 : 0;
        synchronized (last) {
            if (last[i] != Long.MIN_VALUE && now >= last[i] && now - last[i] < ASK_MIN_TICKS) return false;
            last[i] = now;
            return true;
        }
    }

    /** The server's answer to an ask (GameTests call it too); null: nothing to say (not a quarry, too far, no remote). */
    public static @Nullable Info answer(ServerPlayer player, Ask ask) {
        if (!ask.remote()) {
            BlockPos pos = BlockPos.of(ask.pos());
            ServerLevel level = player.level();
            if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof QuarryTile t)) return null;
            if (player.distanceToSqr(pos.getCenter()) > QuarryInfo.OVERLAY_RANGE * QuarryInfo.OVERLAY_RANGE) return null;
            return new Info(level.dimension().identifier().toString(), pos.asLong(), t.screen.readout(t.mayUse(player)).save());
        }
        ItemStack remote = held(player);
        QuarryRemoteItem.Link link = remote == null ? null : QuarryRemoteItem.link(remote);
        if (link == null) return null;
        return new Info(link.dim(), link.pos().asLong(), remoteReadout(player, link).map(QuarryInfo.Readout::save).orElseGet(CompoundTag::new));
    }

    /** A linked quarry's readout: live when its chunk is loaded, else the last one seen (aged); empty when neither. */
    public static java.util.Optional<QuarryInfo.Readout> remoteReadout(ServerPlayer player, QuarryRemoteItem.Link link) {
        var server = player.level().getServer();
        Identifier dimId = Identifier.tryParse(link.dim());
        ServerLevel level = dimId == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, dimId));
        if (level != null && level.isLoaded(link.pos()) && level.getBlockEntity(link.pos()) instanceof QuarryTile t)
            return java.util.Optional.of(t.screen.readout(t.mayUse(player)));
        QuarryTile.Seen seen = QuarryTile.seen(link.dim(), link.pos());
        if (seen == null) return java.util.Optional.empty();
        QuarryInfo.Readout r = seen.readout().aged(Math.max(1, (System.currentTimeMillis() - seen.at()) / 1000));
        // #634: the same rule as the live reading (mayUse): the access level, so Owner only keeps teammates to the state
        return java.util.Optional.of(QuarryAccess.allows(TeamAccess.who(seen.owner(), player), seen.access()) ? r : r.limited());
    }

    /** The Quarry Remote in the main hand, else the off hand; null when neither. */
    public static @Nullable ItemStack held(net.minecraft.world.entity.player.Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = player.getItemInHand(hand);
            if (s.getItem() instanceof QuarryRemoteItem) return s;
        }
        return null;
    }

    // ------------------------------------------------------------------ client side (common types only)

    /** What the client last heard of a quarry, and when (client clock, ms). */
    public record Heard(@Nullable QuarryInfo.Readout readout, long at) {}

    private static final Map<String, Heard> HEARD = new ConcurrentHashMap<>();
    private static final Map<String, Long> ASKED = new ConcurrentHashMap<>();

    /** Client: an Info came in. */
    public static void heard(Info info) {
        HEARD.put(QuarryTile.boardKey(info.dim(), BlockPos.of(info.pos())),
                new Heard(info.data().isEmpty() ? null : QuarryInfo.Readout.load(info.data()), System.currentTimeMillis()));
    }

    /** Client: what was heard of this quarry, or null when nothing yet. */
    public static @Nullable Heard heard(String dim, BlockPos pos) {
        return HEARD.get(QuarryTile.boardKey(dim, pos));
    }

    /** Client: asks the server again when the last ask for this quarry is {@value QuarryInfo#ASK_TICKS} ticks old. */
    public static void askIfDue(String dim, BlockPos pos, boolean remote) {
        String key = (remote ? "r|" : "o|") + QuarryTile.boardKey(dim, pos);
        long now = System.currentTimeMillis();
        Long last = ASKED.get(key);
        if (last != null && now - last < QuarryInfo.ASK_TICKS * 50L && now >= last) return;
        ASKED.put(key, now);
        sender.accept(new Ask(pos.asLong(), remote));
    }

    /** Sends an ask to the server (the client sets it, checking the server has the channel; nothing on a server). */
    public static java.util.function.Consumer<Ask> sender = a -> {};

    /** Client: forgets everything (logout). */
    public static void forget() {
        HEARD.clear();
        ASKED.clear();
    }
}
