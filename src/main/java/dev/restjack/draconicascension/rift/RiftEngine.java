package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.rift.api.RiftApi;
import dev.restjack.draconicascension.rift.api.RiftEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The channel engine (#25): one pass per channel per server tick, after every level ticked, over the loaded members
 * only. Crystals hold a small buffer; the engine plans the tick with {@link RiftLogic#plan} (pure, tested), takes from
 * the senders, gives to the receivers, gives back what a receiver could not take, and keeps the books (flow, fees,
 * history). An unloaded crystal is simply not here: its buffer stays in it (saved with its chunk), so nothing is lost
 * or made when chunks unload. Also the real {@link RiftApi.RiftChannels}.
 */
public final class RiftEngine implements RiftApi.RiftChannels {
    public static final RiftEngine INSTANCE = new RiftEngine();

    private RiftEngine() {}

    private MinecraftServer server;
    private final Map<UUID, Set<RiftNode>> nodes = new HashMap<>();
    private final Map<RiftNode, UUID> nodeChannel = new IdentityHashMap<>();
    private int start;
    private long ticks;
    /** Alert cool-downs: channel + type -> game tick it may fire again. */
    private final Map<String, Long> alertAt = new HashMap<>();

    public static void register(IEventBus bus) {
        bus.addListener((ServerStartedEvent e) -> INSTANCE.server = e.getServer());
        bus.addListener((ServerStoppedEvent e) -> {
            INSTANCE.clear();
            RiftTickets.clear();
        });
        bus.addListener(ServerTickEvent.Post.class, e -> INSTANCE.tick());
        RiftApi.install(INSTANCE);
    }

    private void clear() {
        nodes.clear();
        nodeChannel.clear();
        alertAt.clear();
        server = null;
    }

    public MinecraftServer server() {
        return server;
    }

    public RiftData data() {
        return server == null ? null : RiftData.get(server);
    }

    public RiftChannel channel(UUID id) {
        RiftData d = data();
        return d == null || id == null ? null : d.channels.get(id);
    }

    // ------------------------------------------------------------------ index of loaded members

    /** A node joined, changed channel, loaded (channel may be null = leave). Server thread only. */
    public void index(RiftNode n, UUID channel) {
        if (server == null) server = n.riftTile().getLevel() == null ? null : n.riftTile().getLevel().getServer();
        UUID old = nodeChannel.remove(n);
        if (old != null) {
            Set<RiftNode> s = nodes.get(old);
            if (s != null) {
                s.remove(n);
                if (s.isEmpty()) {
                    nodes.remove(old);
                    // the engine no longer visits this channel, so its last wireless signal would stay (issue #9: a
                    // Chaotic Sensor or Send crystal that was its only loaded member unloads); nothing loaded sends 0
                    RiftChannel och = old.equals(channel) ? null : channel(old);
                    if (och != null && och.signal != 0) {
                        och.signal = 0;
                        NeoForge.EVENT_BUS.post(new RiftEvent.Signal(och.id, och.name, 0));
                    }
                }
            }
        }
        if (channel == null) return;
        nodeChannel.put(n, channel);
        nodes.computeIfAbsent(channel, k -> Collections.newSetFromMap(new IdentityHashMap<>())).add(n);
        RiftChannel ch = channel(channel);
        if (ch != null) ch.idle = 0;
    }

    public void unindex(RiftNode n) {
        index(n, null);
    }

    /**
     * The loaded members, as a read-only view of the live index (audit L12: no copy per call). Callers only read it, and
     * nothing they call joins, leaves or unloads a node while they iterate.
     */
    public Collection<RiftNode> loaded(UUID channel) {
        Set<RiftNode> s = nodes.get(channel);
        return s == null ? List.of() : Collections.unmodifiableSet(s);
    }

    public boolean isLoaded(String dim, long pos) {
        for (RiftNode n : nodeChannel.keySet()) {
            var t = n.riftTile();
            if (t.getLevel() != null && t.getBlockPos().asLong() == pos && t.getLevel().dimension().identifier().toString().equals(dim)) return true;
        }
        return false;
    }

    public RiftNode node(UUID channel, String dim, long pos) {
        Set<RiftNode> s = nodes.get(channel);
        net.minecraft.resources.Identifier id = s == null ? null : net.minecraft.resources.Identifier.tryParse(dim);
        if (id == null) return null;
        for (RiftNode n : s) {
            var t = n.riftTile();
            if (t.getBlockPos().asLong() == pos && t.getLevel() != null && t.getLevel().dimension().identifier().equals(id)) return n;
        }
        return null;
    }

    // ------------------------------------------------------------------ roles

    public RiftLogic.Role role(RiftChannel ch, UUID player) {
        if (ch == null || player == null) return RiftLogic.Role.NONE;
        boolean isOwner = player.equals(ch.owner) && ch.team == null;
        boolean inTeam = ch.team != null && RiftTeams.inTeam(server, player, ch.team);
        if (ch.team != null && player.equals(ch.owner) && inTeam) isOwner = true;
        boolean sameTeam = RiftTeams.same(server, player, ch.owner);
        return RiftLogic.roleOf(isOwner, inTeam, ch.team != null, ch.roles.get(player), ch.visibility, sameTeam);
    }

    /** Admins (game-master permission) may manage any channel (#27). */
    public static boolean admin(ServerPlayer p) {
        return p.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER);
    }

    public RiftLogic.Role roleFor(RiftChannel ch, ServerPlayer p) {
        RiftLogic.Role r = role(ch, p.getUUID());
        return r == RiftLogic.Role.NONE && admin(p) && ch != null ? RiftLogic.Role.MANAGER : r;
    }

    // ------------------------------------------------------------------ the tick

    private void tick() {
        if (server == null) return;
        ticks++;
        RiftLogic.Tuning t = RiftConfig.get();
        RiftData data = data();
        List<UUID> ids = new ArrayList<>(nodes.keySet());
        if (ids.isEmpty()) return;
        int n = ids.size(), work = 0;
        start = Math.floorMod(start, n);
        for (int k = 0; k < n; k++) {
            UUID id = ids.get((start + k) % n);
            Set<RiftNode> set = nodes.get(id);
            if (set == null) continue;
            RiftChannel ch = data.channels.get(id);
            if (ch == null) {
                for (RiftNode node : new ArrayList<>(set)) if (node instanceof RiftCrystalTile c) c.engineNote("channel_gone", 0, 0);
                continue;
            }
            int cost = RiftLogic.workCost(set.size(), ch.pairs);
            if (work > 0 && work + cost > t.workLimit()) {
                start = (start + k) % n; // the rest go first next tick
                break;
            }
            work += cost;
            // each channel keeps its own second, so one the work limit pushed to a later tick still gets it (audit L15)
            boolean second = ticks - ch.lastSecondTick >= 20;
            long t0 = System.nanoTime();
            signal(ch, set);
            if (ch.idle < t.idleTicks() || second) process(ch, set, t);
            ch.nanosAvg = (int) ((ch.nanosAvg * 15L + (System.nanoTime() - t0)) / 16);
            if (second) {
                ch.lastSecondTick = ticks;
                second(ch, set);
            }
        }
    }

    /** Wireless redstone (#60): the strongest sender (Send crystals, sensors) sets the channel's signal; receivers follow the same tick. */
    private void signal(RiftChannel ch, Set<RiftNode> set) {
        int s = 0;
        boolean any = false;
        for (RiftNode n : set) {
            if (n instanceof RiftCrystalTile c && c.wireless() == RiftLogic.WR_SEND) {
                any = true;
                s = Math.max(s, c.signalIn());
            } else if (n instanceof RiftSignalSender ss && n.riftOnline()) { // Chaotic Draconic Sensor (job 09)
                any = true;
                s = Math.max(s, Math.max(0, Math.min(15, ss.riftSignal())));
            }
        }
        if (!any) s = 0;
        if (s == ch.signal) return;
        ch.signal = s;
        for (RiftNode n : set) if (n instanceof RiftCrystalTile c && c.wireless() == RiftLogic.WR_RECV) c.wirelessChanged();
        NeoForge.EVENT_BUS.post(new RiftEvent.Signal(ch.id, ch.name, s));
    }

    private void process(RiftChannel ch, Set<RiftNode> set, RiftLogic.Tuning t) {
        List<RiftCrystalTile> crystals = new ArrayList<>();
        List<RiftStore> cells = new ArrayList<>();
        for (RiftNode node : set) {
            if (!node.riftOnline()) continue;
            if (node instanceof RiftCrystalTile c) crystals.add(c);
            else if (node instanceof RiftStore s) cells.add(s);
        }
        List<RiftLogic.Source> sources = new ArrayList<>();
        List<RiftLogic.Sink> sinks = new ArrayList<>();
        List<RiftCrystalTile> srcTiles = new ArrayList<>(), snkTiles = new ArrayList<>();
        for (int i = 0; i < crystals.size(); i++) {
            RiftCrystalTile c = crystals.get(i);
            RiftLogic.End e = c.end();
            long a = c.available();
            if (c.isSource() && a > 0) {
                sources.add(new RiftLogic.Source(i, e, a));
                srcTiles.add(c);
            }
            long w = c.want();
            if (c.isSink() && w > 0) {
                sinks.add(new RiftLogic.Sink(i, e, w, c.priority(), c.overflow(), c.fill()));
                snkTiles.add(c);
            }
        }
        long have = 0;
        List<RiftLogic.Store> stores = stores(cells, true);
        for (RiftLogic.Store s : stores) have += s.have();
        boolean anySource = crystals.stream().anyMatch(RiftCrystalTile::isSource);
        boolean anySink = crystals.stream().anyMatch(RiftCrystalTile::isSink);
        if (sources.isEmpty() && (sinks.isEmpty() || have == 0)) {
            noteIdle(ch, crystals, anySource, anySink, have);
            return;
        }
        ch.pairs = (long) sources.size() * sinks.size();
        RiftLogic.Fees fees = RiftLogic.fees(t, false);
        RiftLogic.Plan p = RiftLogic.plan(sources, sinks, ch.balance, ch.rr++, stores, fees);

        // take; a source or store giving less than planned (never expected: amounts come from its buffer this same tick) undoes the tick
        long[] took = new long[sources.size()];
        boolean shortfall = false;
        for (int j = 0; j < took.length; j++) {
            took[j] = srcTiles.get(j).riftExtract(p.taken()[j]);
            shortfall |= took[j] != p.taken()[j];
        }
        long[] out = new long[cells.size()];
        for (int k = 0; k < out.length; k++) {
            out[k] = p.storeOut()[k] <= 0 ? 0 : cells.get(k).storeExtract(p.storeOut()[k]);
            shortfall |= out[k] != p.storeOut()[k];
        }
        if (shortfall) {
            for (int j = 0; j < took.length; j++) srcTiles.get(j).riftRefund(took[j]);
            for (int k = 0; k < out.length; k++) if (out[k] > 0) cells.get(k).storeInsert(out[k]);
            DraconicAscension.LOG.warn("Rift channel {}: a source gave less than planned; tick undone", ch.name);
            return;
        }
        // give
        long[] acc = new long[sinks.size()];
        for (int i = 0; i < acc.length; i++) acc[i] = p.received()[i] <= 0 ? 0 : snkTiles.get(i).riftInsert(p.received()[i]);
        long[] in = new long[cells.size()];
        for (int k = 0; k < in.length; k++) in[k] = p.storeIn()[k] <= 0 ? 0 : cells.get(k).storeInsert(p.storeIn()[k]);
        // what a receiver or store could not take (with its fee) goes back where it came from
        RiftLogic.Refund r = RiftLogic.refund(p, sources.size(), acc, in);
        long[] back = r.toSource();
        for (int j = 0; j < back.length; j++) if (back[j] > 0) srcTiles.get(j).riftRefund(back[j]);
        for (int k = 0; k < cells.size(); k++) {
            long ret = r.toStores()[k];
            long left = ret <= 0 ? 0 : ret - cells.get(k).storeInsert(ret);
            if (left > 0) DraconicAscension.LOG.warn("Rift channel {}: {} OP could not be returned to its store", ch.name, left);
        }

        long sent = 0, got = 0;
        for (int j = 0; j < took.length; j++) {
            long s = took[j] - back[j];
            sent += s;
            srcTiles.get(j).engineSent(s);
        }
        for (int i = 0; i < acc.length; i++) {
            got += acc[i];
            snkTiles.get(i).engineGot(acc[i]);
        }
        ch.secIn += sent;
        ch.secOut += got;
        ch.secFee += r.feeKept();
        ch.idle = sent == 0 && got == 0 ? ch.idle + 1 : 0;
        notes(ch, crystals, srcTiles, snkTiles, p, acc, took, anySource, anySink, have, fees);
    }

    /** Status box reasons (#23) for a tick where nothing could move. */
    private void noteIdle(RiftChannel ch, List<RiftCrystalTile> crystals, boolean anySource, boolean anySink, long have) {
        ch.idle++;
        boolean unloaded = ch.members.size() > loaded(ch.id).size();
        for (RiftCrystalTile c : crystals) {
            String why;
            if (c.isSink() && !c.isSource()) why = !anySource && have == 0 ? (unloaded ? "other_unloaded" : "no_input") : c.want() <= 0 ? "full" : "no_power";
            else if (c.isSource() && !c.isSink()) why = !anySink ? (unloaded ? "other_unloaded" : "no_output") : c.available() <= 0 ? "empty" : "outputs_full";
            else why = anySource || anySink ? "balanced" : "alone";
            c.engineNote(why, 0, 0);
        }
    }

    private void notes(RiftChannel ch, List<RiftCrystalTile> crystals, List<RiftCrystalTile> srcTiles, List<RiftCrystalTile> snkTiles,
                       RiftLogic.Plan p, long[] acc, long[] took, boolean anySource, boolean anySink, long have, RiftLogic.Fees fees) {
        boolean unloaded = ch.members.size() > loaded(ch.id).size();
        // index maps, not indexOf per crystal; the pairwise "out of range" test runs once a second (audit #15)
        java.util.Map<RiftCrystalTile, Integer> srcAt = new java.util.IdentityHashMap<>(), snkAt = new java.util.IdentityHashMap<>();
        for (int i = 0; i < srcTiles.size(); i++) srcAt.put(srcTiles.get(i), i);
        for (int i = 0; i < snkTiles.size(); i++) snkAt.put(snkTiles.get(i), i);
        boolean second = ticks % 20 == 0;
        for (RiftCrystalTile c : crystals) {
            int si = srcAt.getOrDefault(c, -1), ki = snkAt.getOrDefault(c, -1);
            long sent = si < 0 ? 0 : took[si], got = ki < 0 ? 0 : acc[ki];
            String why;
            if (sent > 0 || got > 0) why = c.atRate(Math.max(sent, got)) ? "rate_limit" : "running";
            else if (c.isSink() && !c.isSource()) {
                if (!anySource && have == 0) why = unloaded ? "other_unloaded" : "no_input";
                else if (ki < 0) why = "full";
                else if (!second && (c.engineNote().equals("out_of_range") || c.engineNote().equals("no_power"))) why = c.engineNote();
                else why = srcTiles.stream().noneMatch(s -> s != c && fees.reaches(s.end(), c.end())) && have == 0 ? "out_of_range" : "no_power";
            } else if (c.isSource() && !c.isSink()) {
                if (!anySink) why = unloaded ? "other_unloaded" : "no_output";
                else if (si < 0) why = "empty";
                else if (!second && (c.engineNote().equals("out_of_range") || c.engineNote().equals("outputs_full"))) why = c.engineNote();
                else why = snkTiles.stream().noneMatch(s -> s != c && fees.reaches(c.end(), s.end())) && p.toStore() == 0 ? "out_of_range" : "outputs_full";
            } else why = "balanced";
            c.engineNote(why, sent, got);
        }
    }

    /** The stores as the plan sees them: id = index, their own place and tier (audit M3); {@code fill} false = drain only. */
    private static List<RiftLogic.Store> stores(List<RiftStore> cells, boolean fill) {
        List<RiftLogic.Store> out = new ArrayList<>();
        for (int k = 0; k < cells.size(); k++) {
            RiftStore c = cells.get(k);
            out.add(new RiftLogic.Store(k, c.storeEnd(), c.storeStored(), fill ? c.storeRoom() : 0));
        }
        return out;
    }

    // ------------------------------------------------------------------ once a second

    private void second(RiftChannel ch, Set<RiftNode> set) {
        ch.flowIn = ch.secIn / 20;
        ch.flowOut = ch.secOut / 20;
        ch.feesPaid = ch.secFee / 20;
        ch.histIn = RiftLogic.pushSample(ch.histIn, ch.flowIn);
        ch.histOut = RiftLogic.pushSample(ch.histOut, ch.flowOut);
        if (ch.secIn > 0 || ch.secOut > 0) NeoForge.EVENT_BUS.post(new RiftEvent.Flow(ch.id, ch.name, ch.flowIn, ch.flowOut, ch.feesPaid));
        ch.secIn = ch.secOut = ch.secFee = 0;
        boolean source = false, starving = false;
        for (RiftNode n : set) {
            if (!(n instanceof RiftCrystalTile c) || !c.riftOnline()) continue;
            if (c.isSource()) source = true;
            if (c.isSink() && !c.isSource() && c.drySeconds() >= 5) starving = true;
        }
        if (ch.hadSource && !source) {
            alert(ch, RiftLogic.AL_SOURCE, Component.translatable("msg.draconicascension.rift.alert.source", ch.name));
            NeoForge.EVENT_BUS.post(new RiftEvent.ChannelLow(ch.id, ch.name, "source"));
        }
        if (starving && !ch.hadPower) { /* already reported */ } else if (starving) {
            alert(ch, RiftLogic.AL_DRY, Component.translatable("msg.draconicascension.rift.alert.dry", ch.name));
            NeoForge.EVENT_BUS.post(new RiftEvent.ChannelLow(ch.id, ch.name, "dry"));
        }
        ch.hadSource = source;
        ch.hadPower = !starving;
    }

    /** Hover text of the [mute] link: what it is, then the click hint (#104). */
    private static final Component MUTE_HOVER = Component.translatable("msg.draconicascension.rift.alert.mute.info").append("\n")
            .append(KeyHints.of().click("msg.draconicascension.rift.alert.mute.click")
                    .lines((key, a) -> Component.translatable(key, a).withStyle(ChatFormatting.GRAY)).getFirst());

    /** Chat alert (#36) to the channel's owner, managers and (team channel) team who turned it on (off by default); 30 s cool-down per type. */
    public void alert(RiftChannel ch, int type, Component text) {
        if (server == null) return;
        String k = ch.id + "|" + type;
        long now = server.overworld().getGameTime();
        if (alertAt.getOrDefault(k, 0L) > now) return;
        alertAt.put(k, now + 600);
        RiftData d = data();
        Component line = Component.translatable("msg.draconicascension.rift.alert", text).withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(" ").append(Component.translatable("msg.draconicascension.rift.alert.mute").withStyle(st -> st.withColor(ChatFormatting.DARK_GRAY)
                        .withClickEvent(new net.minecraft.network.chat.ClickEvent.RunCommand("/rift alerts off"))
                        .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(MUTE_HOVER))));
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if ((d.mutes(p.getUUID()) & type) != 0) continue;
            RiftLogic.Role r = role(ch, p.getUUID());
            if (r == RiftLogic.Role.OWNER || r == RiftLogic.Role.MANAGER || (ch.team != null && r != RiftLogic.Role.NONE))
                p.sendSystemMessage(line);
        }
    }

    /** A member went offline (unloaded, switched off, lost access): alert + event. */
    public void wentOffline(RiftChannel ch, ServerLevel level, BlockPos pos) {
        alert(ch, RiftLogic.AL_OFFLINE, Component.translatable("msg.draconicascension.rift.alert.offline", ch.name,
                level.dimension().identifier().getPath(), pos.getX(), pos.getY(), pos.getZ()));
        NeoForge.EVENT_BUS.post(new RiftEvent.CrystalState(ch.id, ch.name, level.dimension(), pos, false));
    }

    public void cameOnline(RiftChannel ch, ServerLevel level, BlockPos pos) {
        ch.idle = 0;
        NeoForge.EVENT_BUS.post(new RiftEvent.CrystalState(ch.id, ch.name, level.dimension(), pos, true));
    }

    // ------------------------------------------------------------------ RiftApi

    private static RiftLogic.End endOf(RiftApi.Access a) {
        // the caller's own tier for reach and fees (audit #18); the config can bring back the old "always Chaotic"
        int tier = RiftConfig.drawAsChaotic() ? RiftLogic.CHAOTIC : RiftLogic.clamp(a.tier(), RiftLogic.DRAKE, RiftLogic.CREATIVE);
        return new RiftLogic.End(a.dimension().identifier().toString(), a.pos().getX(), a.pos().getY(), a.pos().getZ(), tier, !RiftConfig.drawAsChaotic() && a.upgrade());
    }

    @Override
    public long draw(UUID channel, long amount, RiftApi.Access access, boolean simulate) {
        RiftChannel ch = channel(channel);
        if (ch == null || amount <= 0 || access == null || !role(ch, access.actor()).receive) return 0;
        RiftLogic.Tuning t = RiftConfig.get();
        List<RiftCrystalTile> src = new ArrayList<>();
        List<RiftStore> cells = new ArrayList<>();
        for (RiftNode n : loaded(channel)) {
            if (!n.riftOnline()) continue;
            if (n instanceof RiftCrystalTile c && c.isSource()) src.add(c);
            else if (n instanceof RiftStore s) cells.add(s);
        }
        List<RiftLogic.Source> sources = new ArrayList<>();
        for (int i = 0; i < src.size(); i++) sources.add(new RiftLogic.Source(i, src.get(i).end(), src.get(i).available()));
        RiftLogic.End at = endOf(access);
        RiftLogic.Sink sink = new RiftLogic.Sink(-1, at, amount, 0, false, 0);
        int purpose = access.purpose() == null ? 0 : access.purpose().ordinal();
        RiftLogic.Fees fees = RiftLogic.fees(t, false, purpose);
        // the stores feed the caller from where they are, as crystals do (audit M3: was a flat base fee, no reach)
        RiftLogic.Plan p = RiftLogic.plan(sources, List.of(sink), RiftLogic.BAL_PRIORITY, 0, stores(cells, false), fees);
        long net = p.totalNet();
        if (simulate || net == 0) return net;
        long[] took = new long[src.size()];
        for (int j = 0; j < src.size(); j++) took[j] = src.get(j).riftExtract(p.taken()[j]);
        long fromStore = 0, shortBy = 0;
        for (int k = 0; k < cells.size(); k++) {
            long o = p.storeOut()[k] <= 0 ? 0 : cells.get(k).storeExtract(p.storeOut()[k]);
            fromStore += o;
            shortBy += p.storeOut()[k] - o;
        }
        for (int j = 0; j < src.size(); j++) shortBy += p.taken()[j] - took[j];
        // a shortfall (should not happen on the server thread) delivers less, never more
        long out = Math.max(0, net - shortBy);
        for (int j = 0; j < src.size(); j++) src.get(j).engineSent(took[j]);
        ch.secIn += Arrays.stream(took).sum() + fromStore;
        ch.secOut += out;
        ch.secFee += p.fees();
        ch.idle = 0;
        return out;
    }

    @Override
    public long feed(UUID channel, long amount, RiftApi.Access access, boolean simulate) {
        RiftChannel ch = channel(channel);
        if (ch == null || amount <= 0 || access == null || !role(ch, access.actor()).send) return 0;
        List<RiftStore> cells = new ArrayList<>();
        List<RiftCrystalTile> snk = new ArrayList<>();
        for (RiftNode n : loaded(channel)) {
            if (!n.riftOnline()) continue;
            if (n instanceof RiftStore s) cells.add(s);
            else if (n instanceof RiftCrystalTile c && c.isSink() && !c.isSource()) snk.add(c);
        }
        List<RiftLogic.Sink> sinks = new ArrayList<>();
        for (int i = 0; i < snk.size(); i++) {
            RiftCrystalTile c = snk.get(i);
            sinks.add(new RiftLogic.Sink(i, c.end(), c.want(), c.priority(), c.overflow(), c.fill()));
        }
        // the caller sends from where it is, as a crystal would: reach, the cross-dimension rule and each pair's fee, for
        // the sinks and the stores alike (was: straight into them, no reach, no fee; the M3 rules for RiftApi.feed)
        RiftLogic.Source from = new RiftLogic.Source(-1, endOf(access), amount);
        int purpose = access.purpose() == null ? 0 : access.purpose().ordinal();
        RiftLogic.Plan p = RiftLogic.plan(List.of(from), sinks, ch.balance, ch.rr, stores(cells, true), RiftLogic.fees(RiftConfig.get(), false, purpose));
        long taken = Math.max(0, p.taken()[0]);
        if (simulate || taken == 0) return taken;
        long[] acc = new long[snk.size()];
        long got = 0;
        for (int i = 0; i < acc.length; i++) {
            acc[i] = p.received()[i] <= 0 ? 0 : snk.get(i).riftInsert(p.received()[i]);
            snk.get(i).engineGot(acc[i]);
            got += acc[i];
        }
        long[] in = new long[cells.size()];
        for (int k = 0; k < in.length; k++) in[k] = p.storeIn()[k] <= 0 ? 0 : cells.get(k).storeInsert(p.storeIn()[k]);
        // what a sink or store could not take after all (with its share of the fee) stays with the caller
        RiftLogic.Refund r = RiftLogic.refund(p, 1, acc, in);
        long done = Math.max(0, taken - r.toSource()[0]);
        ch.secIn += done;
        ch.secOut += got;
        ch.secFee += r.feeKept();
        ch.idle = 0;
        return done;
    }

    @Override
    public Optional<RiftApi.ChannelView> view(UUID channel) {
        RiftChannel ch = channel(channel);
        return ch == null ? Optional.empty() : Optional.of(viewOf(ch));
    }

    public RiftApi.ChannelView viewOf(RiftChannel ch) {
        long stored = 0, cap = 0;
        int online = 0;
        for (RiftNode n : loaded(ch.id)) {
            if (n.riftOnline()) online++;
            if (n instanceof RiftStore s && n.riftOnline()) {
                stored += s.storeStored();
                cap += s.storeStored() + s.storeRoom();
            }
        }
        return new RiftApi.ChannelView(ch.id, ch.name, ch.colour, ch.owner, RiftApi.Visibility.values()[ch.visibility], stored, cap, ch.flowIn, ch.flowOut,
                ch.members.size(), online);
    }

    public long[] store(UUID channel) {
        long stored = 0, cap = 0;
        for (RiftNode n : loaded(channel))
            if (n instanceof RiftStore s && n.riftOnline()) {
                stored += s.storeStored();
                cap += s.storeStored() + s.storeRoom();
            }
        return new long[]{stored, cap};
    }

    @Override
    public List<RiftApi.ChannelView> visibleTo(ServerPlayer player) {
        RiftData d = data();
        if (d == null) return List.of();
        List<RiftApi.ChannelView> out = new ArrayList<>();
        for (RiftChannel ch : d.channels.values()) if (role(ch, player.getUUID()).view) out.add(viewOf(ch));
        return out;
    }

    /** Channels {@code actor} may receive power from (ComputerCraft, players offline included): their role can receive. */
    @Override
    public List<RiftApi.ChannelView> drawableBy(UUID actor) {
        RiftData d = data();
        if (d == null || actor == null) return List.of();
        List<RiftApi.ChannelView> out = new ArrayList<>();
        for (RiftChannel ch : d.channels.values()) if (role(ch, actor).receive) out.add(viewOf(ch));
        return out;
    }

    @Override
    public boolean canDraw(UUID channel, UUID actor) {
        return role(channel(channel), actor).receive;
    }

    @Override
    public boolean canFeed(UUID channel, UUID actor) {
        return role(channel(channel), actor).send;
    }

    @Override
    public java.util.OptionalDouble nearestCrystal(UUID channel, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension, BlockPos pos) {
        double best = Double.MAX_VALUE;
        for (RiftNode n : loaded(channel)) {
            var t = n.riftTile();
            if (!(n instanceof RiftCrystalTile) || !n.riftOnline() || t.getLevel() == null || t.getLevel().dimension() != dimension) continue;
            best = Math.min(best, Math.sqrt(t.getBlockPos().distSqr(pos)));
        }
        return best == Double.MAX_VALUE ? java.util.OptionalDouble.empty() : java.util.OptionalDouble.of(best);
    }

    @Override
    public List<RiftApi.ChannelView> all() {
        RiftData d = data();
        return d == null ? List.of() : d.channels.values().stream().map(this::viewOf).toList();
    }

    @Override
    public int signal(UUID channel) {
        RiftChannel ch = channel(channel);
        return ch == null ? 0 : ch.signal;
    }

    @Override
    public long[][] history(UUID channel) {
        RiftChannel ch = channel(channel);
        return ch == null ? new long[][]{new long[60], new long[60]} : new long[][]{ch.histIn.clone(), ch.histOut.clone()};
    }

    // ------------------------------------------------------------------ channel management (screens + commands)

    /** Make a channel. Returns the channel, or null with the refusal key in {@code why[0]}. */
    public RiftChannel create(ServerPlayer p, String name, boolean forTeam, String[] why) {
        RiftData d = data();
        RiftLogic.Tuning t = RiftConfig.get();
        RiftTeams.Team team = forTeam ? RiftTeams.of(server, p.getUUID()) : null;
        if (forTeam && team == null) {
            why[0] = "no_team";
            return null;
        }
        if (!admin(p)) {
            if (team != null ? d.owned(team.id(), true) >= t.perTeam() : d.owned(p.getUUID(), false) >= t.perPlayer()) {
                why[0] = team != null ? "limit_team" : "limit_player";
                return null;
            }
        }
        RiftChannel ch = new RiftChannel(UUID.randomUUID());
        ch.name = RiftLogic.cleanName(name);
        ch.colour = RiftLogic.COLOURS[Math.floorMod(ch.id.hashCode(), 8)];
        ch.icon = Math.floorMod(ch.id.hashCode() >> 4, RiftLogic.ICONS);
        ch.owner = p.getUUID();
        ch.ownerName = p.getGameProfile().name();
        if (team != null) {
            ch.team = team.id();
            ch.teamName = team.name();
            ch.visibility = RiftLogic.VIS_TEAM;
        }
        ch.created = System.currentTimeMillis();
        ch.log(ch.created, ch.ownerName, "created", t.logSize());
        d.channels.put(ch.id, ch);
        d.changed();
        NeoForge.EVENT_BUS.post(new RiftEvent.ChannelCreated(ch.id, ch.name, p.getUUID()));
        return ch;
    }

    public void delete(RiftChannel ch, String actor) {
        RiftData d = data();
        d.channels.remove(ch.id);
        d.changed();
        DraconicAscension.LOG.info("Rift channel '{}' ({}) deleted by {}", ch.name, ch.id, actor);
        NeoForge.EVENT_BUS.post(new RiftEvent.ChannelRemoved(ch.id, ch.name));
    }

    public void log(RiftChannel ch, String actor, String what) {
        ch.log(System.currentTimeMillis(), actor, what, RiftConfig.get().logSize());
        data().changed();
    }

    /** Server load per channel for /rift stats: [channel, loaded members, avg micros per tick, idle ticks]. */
    public List<Object[]> stats() {
        List<Object[]> out = new ArrayList<>();
        RiftData d = data();
        if (d == null) return out;
        for (var e : nodes.entrySet()) {
            RiftChannel ch = d.channels.get(e.getKey());
            out.add(new Object[]{ch == null ? e.getKey().toString() : ch.name, e.getValue().size(), ch == null ? 0 : ch.nanosAvg / 1000.0, ch == null ? 0 : ch.idle});
        }
        out.sort((a, b) -> Double.compare((double) b[2], (double) a[2]));
        return out;
    }

    public int loadedCount() {
        return nodeChannel.size();
    }
}
