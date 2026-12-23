package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #583: the quarries a player's map mod shows. Only a client with JourneyMap asks ({@link Ask}, at most once every
 * {@value QuarryMapMarks#ASK_TICKS} ticks); the server answers with {@link Marks}: the player's own and their team's
 * quarries whose Show on map switch is on, from a board each quarry updates with its readout board (every 200 ticks,
 * on a chunk unload and when the switch changes). Nothing is sent to anyone who does not ask. Common types only: the
 * JourneyMap plugin sets {@link #listener}; DA never touches JourneyMap classes.
 */
public final class QuarryMapNet {
    private QuarryMapNet() {}

    /** Client to server: send me my quarries. */
    public record Ask() implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "quarry_map_ask"));
        static final StreamCodec<RegistryFriendlyByteBuf, Ask> CODEC = StreamCodec.unit(new Ask());
        @Override public Type<Ask> type() { return TYPE; }
    }

    static final StreamCodec<RegistryFriendlyByteBuf, QuarryMapMarks.Mark> MARK = StreamCodec.of((buf, m) -> {
        buf.writeUtf(m.dim(), 256);
        buf.writeVarLong(m.pos());
        buf.writeVarInt(m.state());
        buf.writeBoolean(m.area() != null);
        if (m.area() != null) for (int v : m.area()) buf.writeVarInt(v);
    }, buf -> {
        String dim = buf.readUtf(256);
        long pos = buf.readVarLong();
        int state = buf.readVarInt();
        int[] area = buf.readBoolean() ? new int[]{buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt()} : null;
        return new QuarryMapMarks.Mark(dim, pos, state, area);
    });

    /** Server to client: the quarries to show (all of them; the client drops what is not in the list). */
    public record Marks(List<QuarryMapMarks.Mark> marks) implements CustomPacketPayload {
        public static final Type<Marks> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "quarry_map"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Marks> CODEC = StreamCodec.composite(
                MARK.apply(ByteBufCodecs.list(QuarryMapMarks.MAX)), Marks::marks, Marks::new);
        @Override public Type<Marks> type() { return TYPE; }
    }

    /** The fewest ticks between two asks from one player (the client asks every {@value QuarryMapMarks#ASK_TICKS}). */
    public static final int ASK_MIN_TICKS = 40;

    private static final Map<ServerPlayer, Long> LAST_ASK = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Marks.TYPE, Marks.CODEC); // client handler: QuarryClient
        registrar.playToServer(Ask.TYPE, Ask.CODEC, (payload, context) -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (!mayAsk(player)) return;
            if (player.connection.hasChannel(Marks.TYPE)) PacketDistributor.sendToPlayer(player, answer(player));
        });
    }

    static boolean mayAsk(ServerPlayer player) {
        long now = player.level().getGameTime();
        Long last = LAST_ASK.get(player);
        if (last != null && now >= last && now - last < ASK_MIN_TICKS) return false;
        LAST_ASK.put(player, now);
        return true;
    }

    // ------------------------------------------------------------------ the server's board (not saved)

    private static final Map<String, QuarryMapMarks.Entry> BOARD = new ConcurrentHashMap<>();

    /** A quarry's latest look (from {@code QuarryTile.toBoard}). */
    public static void put(QuarryMapMarks.Entry e) {
        BOARD.put(e.mark().key(), e);
    }

    /** The quarry at this board key is gone. */
    public static void remove(String key) {
        BOARD.remove(key);
    }

    public static void clear() {
        BOARD.clear();
    }

    /**
     * What the server tells this player (GameTests call it too): the owner's and the team's quarries, and (#634) of
     * those only the ones whose access level lets this player use them (Owner only: the owner alone, or an op).
     */
    public static Marks answer(ServerPlayer player) {
        List<QuarryMapMarks.Entry> mine = BOARD.values().stream()
                .filter(e -> QuarryAccess.allows(TeamAccess.who(e.owner(), player), e.access())).toList();
        return new Marks(QuarryMapMarks.visible(mine, owner -> TeamAccess.mayEdit(owner, player)));
    }

    // ------------------------------------------------------------------ client side (common types only)

    private static volatile List<QuarryMapMarks.Mark> heard = List.of();

    /** Client: the list came in; the map plugin hears it at once. */
    public static void heard(Marks m) {
        heard = List.copyOf(new ArrayList<>(m.marks()));
        listener.accept(heard);
    }

    /** Client: the last list heard (empty before any). */
    public static List<QuarryMapMarks.Mark> heard() {
        return heard;
    }

    /** Client: forgets the list (logout); the plugin clears its map. */
    public static void forget() {
        heard = List.of();
        listener.accept(heard);
    }

    /** Set by the JourneyMap plugin (only when JourneyMap is loaded); nothing listens otherwise. */
    public static volatile Consumer<List<QuarryMapMarks.Mark>> listener = l -> {};

    /** Sends an ask (the client sets it, checking the server has the channel). */
    public static volatile Runnable sender = () -> {};
}
