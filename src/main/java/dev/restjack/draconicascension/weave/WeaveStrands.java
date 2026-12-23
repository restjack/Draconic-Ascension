package dev.restjack.draconicascension.weave;

import com.brandon3055.draconicevolution.api.energy.ICrystalBinder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The channels on each Weave link, worked out on the server (#188). Each network writes its links here when it
 * recomputes ({@link WeaveLinkChannels}); a player holding a Crystal Binder gets the links near them every 10 ticks,
 * only when something changed (a link's channels, the player's world, or a walk of 24 blocks). Putting the Binder
 * away sends one empty list, so the client goes back to the plain beams. Jade reads the same lists.
 * <p>
 * A link is kept as its two crystals in block order (the lower {@link BlockPos#asLong} first); "ab" is the way from
 * the first to the second.
 */
public final class WeaveStrands {
    private WeaveStrands() {}

    /** How far from the player links are sent (blocks). */
    static final int RANGE = 96;
    /** A walk this far (blocks) sends the links again. */
    private static final int RESEND_WALK = 24;
    private static final int EVERY = 10;

    /** One link: its two crystals, lower first. */
    public record Key(long a, long b) {
        public static Key of(BlockPos p, BlockPos q) {
            long x = p.asLong(), y = q.asLong();
            return x < y ? new Key(x, y) : new Key(y, x);
        }
    }

    private static final class Links {
        final Map<Key, int[]> map = new HashMap<>();
        /** #189: each crystal's threads ({@link WeaveTile#threadRows}), by its packed position. */
        final Map<Long, List<int[]>> threads = new HashMap<>();
        /** #659: each crystal's owner (absent: nobody owns it), so a Binder holder only gets the crystals they may see. */
        final Map<Long, UUID> owners = new HashMap<>();
        int version;
    }

    private static final Map<Level, Links> LEVELS = new WeakHashMap<>();

    // ------------------------------------------------------------------ server: what crosses each link

    /** #661: link-channel computations run since the server started (the perf GameTest counts them). */
    private static long computed;

    public static long computed() {
        return computed;
    }

    /** A network recomputed: its links' channels replace what was kept for its crystals. */
    static void update(List<WeaveTile> net) {
        if (net.isEmpty() || !(net.getFirst().getLevel() instanceof ServerLevel level)) return;
        Map<Long, Integer> idx = new HashMap<>();
        for (int i = 0; i < net.size(); i++) idx.put(net.get(i).getBlockPos().asLong(), i);
        List<int[]> pairs = new ArrayList<>();
        for (int i = 0; i < net.size(); i++) {
            WeaveTile t = net.get(i);
            for (BlockPos p : t.links()) {
                Integer j = idx.get(p.asLong());
                if (j == null || j == i || !net.get(j).links().contains(t.getBlockPos())) continue;
                long me = t.getBlockPos().asLong();
                if (me < p.asLong()) pairs.add(new int[]{i, j}); // each link once, lower block first
            }
        }
        List<List<WeaveLinkChannels.End>> ends = new ArrayList<>();
        for (WeaveTile t : net) ends.add(t.channelEnds());
        // #661: the strands follow the members, their links, their ends and their threads only, not redstone levels or
        // the blocks threads touch: when none of these changed since this same network's last pass, nothing is redone
        List<List<Long>> near = new ArrayList<>();
        for (int i = 0; i < net.size(); i++) near.add(new ArrayList<>());
        for (int[] pr : pairs) {
            near.get(pr[0]).add(net.get(pr[1]).getBlockPos().asLong());
            near.get(pr[1]).add(net.get(pr[0]).getBlockPos().asLong());
        }
        Map<Long, List<Object>> sig = new HashMap<>();
        for (int i = 0; i < net.size(); i++) {
            List<Integer> flat = new ArrayList<>();
            for (int[] r : net.get(i).threadRows()) {
                flat.add(r.length);
                for (int v : r) flat.add(v);
            }
            near.get(i).sort(null);
            sig.put(net.get(i).getBlockPos().asLong(), List.of(near.get(i), ends.get(i), flat));
        }
        Object last = net.getFirst().strandSig;
        boolean unchanged = last != null && last.equals(sig);
        for (WeaveTile t : net) unchanged &= t.strandSig == last;
        if (unchanged && sameOwners(level, net)) return;
        for (WeaveTile t : net) t.strandSig = sig;
        computed++;
        List<List<WeaveLinkChannels.Strand>> strands = WeaveLinkChannels.compute(net.size(), pairs.toArray(int[][]::new), ends);
        int[] linkColours = new int[net.size()]; // #565: the colours on each crystal's links, for its jewels
        for (int k = 0; k < pairs.size(); k++)
            for (WeaveLinkChannels.Strand st : strands.get(k)) {
                linkColours[pairs.get(k)[0]] |= 1 << st.colour();
                linkColours[pairs.get(k)[1]] |= 1 << st.colour();
            }
        for (int i = 0; i < net.size(); i++) net.get(i).linkColours(linkColours[i]);
        Map<Key, int[]> fresh = new HashMap<>();
        for (int k = 0; k < pairs.size(); k++)
            fresh.put(Key.of(net.get(pairs.get(k)[0]).getBlockPos(), net.get(pairs.get(k)[1]).getBlockPos()), pack(strands.get(k)));
        synchronized (LEVELS) {
            Links l = LEVELS.computeIfAbsent(level, x -> new Links());
            Map<Key, int[]> old = new HashMap<>();
            l.map.entrySet().removeIf(e -> {
                boolean mine = idx.containsKey(e.getKey().a()) || idx.containsKey(e.getKey().b());
                if (mine) old.put(e.getKey(), e.getValue());
                return mine;
            });
            l.map.putAll(fresh);
            boolean changed = !same(old, fresh);
            for (WeaveTile t : net) { // #189: the threads
                long p = t.getBlockPos().asLong();
                UUID was0 = t.owner == null ? l.owners.remove(p) : l.owners.put(p, t.owner); // #659
                if (!java.util.Objects.equals(was0, t.owner)) changed = true;
                List<int[]> rows = t.threadRows(), was = l.threads.get(p);
                if (!sameRows(was, rows)) changed = true;
                if (rows.isEmpty()) l.threads.remove(p);
                else l.threads.put(p, rows);
            }
            if (changed) l.version++;
        }
    }

    /** #659: the kept owners still match the crystals' (an owner change alone must reach the Binder holders). */
    private static boolean sameOwners(Level level, List<WeaveTile> net) {
        synchronized (LEVELS) {
            Links l = LEVELS.get(level);
            if (l == null) return false;
            for (WeaveTile t : net) if (!java.util.Objects.equals(l.owners.get(t.getBlockPos().asLong()), t.owner)) return false;
            return true;
        }
    }

    /** A crystal went (broken or unloaded): its links go too. */
    static void forget(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel)) return;
        long p = pos.asLong();
        synchronized (LEVELS) {
            Links l = LEVELS.get(level);
            if (l == null) return;
            l.owners.remove(p);
            if (l.map.keySet().removeIf(k -> k.a() == p || k.b() == p) | l.threads.remove(p) != null) l.version++;
        }
    }

    /** The strands on the link between {@code p} and {@code q}, from {@code p}'s view ("ab" = from p to q); empty if unknown. */
    public static List<WeaveLinkChannels.Strand> on(Level level, BlockPos p, BlockPos q) {
        int[] s;
        synchronized (LEVELS) {
            Links l = LEVELS.get(level);
            s = l == null ? null : l.map.get(Key.of(p, q));
        }
        List<WeaveLinkChannels.Strand> out = unpack(s);
        if (p.asLong() < q.asLong()) return out;
        return out.stream().map(x -> new WeaveLinkChannels.Strand(x.type(), x.colour(), x.ba(), x.ab())).toList();
    }

    /** Strands as type, colour, flags triples. */
    public static int[] pack(List<WeaveLinkChannels.Strand> l) {
        int[] o = new int[l.size() * 3];
        for (int i = 0; i < l.size(); i++) {
            o[i * 3] = l.get(i).type();
            o[i * 3 + 1] = l.get(i).colour();
            o[i * 3 + 2] = l.get(i).flags();
        }
        return o;
    }

    public static List<WeaveLinkChannels.Strand> unpack(int[] s) {
        if (s == null) return List.of();
        List<WeaveLinkChannels.Strand> l = new ArrayList<>();
        for (int i = 0; i + 2 < s.length; i += 3) l.add(WeaveLinkChannels.Strand.of(s[i], s[i + 1], s[i + 2]));
        return l;
    }

    private static boolean sameRows(List<int[]> x, List<int[]> y) {
        if (x == null) return y.isEmpty();
        if (x.size() != y.size()) return false;
        for (int i = 0; i < x.size(); i++) if (!Arrays.equals(x.get(i), y.get(i))) return false;
        return true;
    }

    /** #189: the threads of the crystal at {@code io} as {@link WeaveTile#threadRows} gave them (empty if none or unknown). */
    public static List<int[]> threads(Level level, BlockPos io) {
        synchronized (LEVELS) {
            Links l = LEVELS.get(level);
            List<int[]> r = l == null ? null : l.threads.get(io.asLong());
            return r == null ? List.of() : List.copyOf(r);
        }
    }

    private static boolean same(Map<Key, int[]> x, Map<Key, int[]> y) {
        if (!x.keySet().equals(y.keySet())) return false;
        for (Map.Entry<Key, int[]> e : x.entrySet()) if (!Arrays.equals(e.getValue(), y.get(e.getKey()))) return false;
        return true;
    }

    // ------------------------------------------------------------------ sync to Binder holders

    /**
     * #189: the Binder's mouse wheel on a threaded face: step its mode ({@code colour} false) or its colour, by {@code d}.
     * #191: {@code face} {@link #PICKED} + k: on the crystal at {@code pos}, its thread k ({@code d} 0: show it only).
     */
    public record Scroll(BlockPos pos, int face, int d, boolean colour) implements CustomPacketPayload {
        public static final Type<Scroll> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "weave_thread_scroll"));
        static final StreamCodec<RegistryFriendlyByteBuf, Scroll> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Scroll::pos,
                ByteBufCodecs.VAR_INT, Scroll::face, ByteBufCodecs.VAR_INT, Scroll::d, ByteBufCodecs.BOOL, Scroll::colour, Scroll::new);
        @Override public Type<Scroll> type() { return TYPE; }
    }

    public record Down(String json) implements CustomPacketPayload {
        public static final Type<Down> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "weave_strands"));
        static final StreamCodec<RegistryFriendlyByteBuf, Down> CODEC = ByteBufCodecs.stringUtf8(1 << 20).map(Down::new, Down::json).cast();
        @Override public Type<Down> type() { return TYPE; }
    }

    static void registerPayloads(RegisterPayloadHandlersEvent e) {
        var r = e.registrar("1").optional();
        r.playToClient(Down.TYPE, Down.CODEC); // client handler: WeaveStrandsClient
        r.playToServer(Scroll.TYPE, Scroll.CODEC, (s, context) -> {
            if (context.player() instanceof ServerPlayer sp) scroll(sp, s);
        });
    }

    private record Sent(Level level, int version, double x, double z) {}

    private static final Map<UUID, Sent> SENT = new HashMap<>();

    /** Holds a Crystal Binder in either hand. */
    public static boolean holdsBinder(Player p) {
        return p.getMainHandItem().getItem() instanceof ICrystalBinder || p.getOffhandItem().getItem() instanceof ICrystalBinder;
    }

    /** Every 10 ticks per player: send the links near a Binder holder when they changed; clear when the Binder is put away. */
    static void playerTick(ServerPlayer sp) {
        if (sp.tickCount % EVERY != 0 || !sp.connection.hasChannel(Down.TYPE)) return;
        Sent last = SENT.get(sp.getUUID());
        if (!holdsBinder(sp)) {
            if (last != null) {
                SENT.remove(sp.getUUID());
                PacketDistributor.sendToPlayer(sp, new Down("{}"));
            }
            return;
        }
        Level level = sp.level();
        int version;
        synchronized (LEVELS) {
            Links l = LEVELS.get(level);
            version = l == null ? 0 : l.version;
        }
        if (last != null && last.level == level && last.version == version
                && Math.abs(last.x - sp.getX()) < RESEND_WALK && Math.abs(last.z - sp.getZ()) < RESEND_WALK) return;
        SENT.put(sp.getUUID(), new Sent(level, version, sp.getX(), sp.getZ()));
        PacketDistributor.sendToPlayer(sp, new Down(near(level, sp.blockPosition(), sp).toString()));
    }

    /** #191: a {@link Scroll} face of this or more means thread (face - PICKED) of the crystal at its pos. */
    public static final int PICKED = 6;

    /**
     * #189: the scroll from a Binder holder: the first I/O or Tap with a thread on that face, within reach of the player.
     * #191: on a crystal ({@code face} {@link #PICKED} + k): thread k of that crystal, {@code d} 0 only shows it.
     */
    static void scroll(ServerPlayer sp, Scroll s) {
        if (!holdsBinder(sp) || s.face() < 0 || s.face() > PICKED + 256 || !sp.isWithinBlockInteractionRange(s.pos(), 1)) return;
        Level level = sp.level();
        net.minecraft.network.chat.Component line = null;
        if (s.face() >= PICKED) {
            if (level.isLoaded(s.pos()) && level.getBlockEntity(s.pos()) instanceof WeaveTile t)
                line = t.threadOps.scrollPicked(sp, s.face() - PICKED, Integer.signum(s.d()));
        } else for (BlockPos io : WeaveNet.watchers(level, s.pos())) {
            if (!level.isLoaded(io) || !(level.getBlockEntity(io) instanceof WeaveTile t) || t.threadOn(s.pos(), s.face()) == null) continue;
            line = t.threadOps.scrollThread(sp, s.pos(), s.face(), s.d() < 0 ? -1 : 1, s.colour());
            break;
        }
        if (line != null) dev.restjack.draconicascension.ui.Feedback.bar(sp, dev.restjack.draconicascension.ui.Feedback.Kind.ROW,
                "msg.draconicascension.weave.thread.line", line);
    }

    static void forgetPlayer(UUID id) {
        SENT.remove(id);
    }

    /**
     * #659: what {@link #near(Level, BlockPos, java.util.function.Predicate)} sends {@code viewer}: only the crystals
     * they may see ({@link TeamAccess#seesAll}: the owner, the owner's team or an op), the same people the screen and
     * Jade show positions to. Other crystals keep their plain beams and show no thread targets.
     */
    public static JsonObject near(Level level, BlockPos at, ServerPlayer viewer) {
        return near(level, at, owner -> TeamAccess.seesAll(owner, viewer));
    }

    /**
     * {"l": [[ax, ay, az, bx, by, bz, type, colour, flags, ...], ...], "t": [[ix, iy, iz, x, y, z, face, broken, type,
     * colour, flags, ...], ...]}: the links with an end near {@code at}, and (#189) the threads of crystals near it.
     * #659: only links whose two crystals pass {@code sees} (asked with each crystal's owner, null for nobody), and only
     * the threads of crystals that pass it.
     */
    static JsonObject near(Level level, BlockPos at, java.util.function.Predicate<UUID> sees) {
        JsonObject o = new JsonObject();
        JsonArray arr = new JsonArray();
        Set<Key> done = new HashSet<>();
        synchronized (LEVELS) {
            Links l = LEVELS.get(level);
            if (l != null) for (Map.Entry<Key, int[]> e : l.map.entrySet()) {
                BlockPos a = BlockPos.of(e.getKey().a()), b = BlockPos.of(e.getKey().b());
                if (!close(a, at) && !close(b, at) || !done.add(e.getKey())) continue;
                if (!sees.test(l.owners.get(e.getKey().a())) || !sees.test(l.owners.get(e.getKey().b()))) continue; // #659
                JsonArray row = new JsonArray();
                for (int v : new int[]{a.getX(), a.getY(), a.getZ(), b.getX(), b.getY(), b.getZ()}) row.add(v);
                for (int v : e.getValue()) row.add(v);
                arr.add(row);
            }
        }
        o.add("l", arr);
        JsonArray th = new JsonArray();
        synchronized (LEVELS) {
            Links l = LEVELS.get(level);
            if (l != null) for (Map.Entry<Long, List<int[]>> e : l.threads.entrySet()) {
                BlockPos io = BlockPos.of(e.getKey());
                if (!close(io, at) || !sees.test(l.owners.get(e.getKey()))) continue; // #659
                for (int[] r : e.getValue()) {
                    JsonArray row = new JsonArray();
                    row.add(io.getX());
                    row.add(io.getY());
                    row.add(io.getZ());
                    for (int v : r) row.add(v);
                    th.add(row);
                }
            }
        }
        o.add("t", th);
        return o;
    }

    private static boolean close(BlockPos p, BlockPos at) {
        return Math.abs(p.getX() - at.getX()) <= RANGE && Math.abs(p.getZ() - at.getZ()) <= RANGE;
    }
}
