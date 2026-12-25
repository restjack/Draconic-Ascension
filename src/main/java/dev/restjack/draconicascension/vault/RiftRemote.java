package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.JsonNet;
import dev.restjack.draconicascension.NetLog;
import dev.restjack.draconicascension.rift.RiftTeams;
import dev.restjack.draconicascension.riftcharge.ChargeService;
import dev.restjack.draconicascension.tablet.TabletEnergy;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import dev.restjack.draconicascension.tank.TankChannels;
import dev.restjack.draconicascension.tank.TankLogic;
import dev.restjack.draconicascension.tank.TankTile;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Server side of the Vault Tablet and Vault Terminal (job 19, part 2): pairing, the channel list each screen shows, and
 * the remote open (a vault screen with no vault: rule A hides and refuses every settings change). One JSON message
 * each way, like the other DA screens ({@link JsonNet}).
 * <p>
 * Up: {@code {a: list | open | fav | rename | unpair, t: tablet id}} or, for a terminal, {@code {a, x, y, z}}; {@code c}:
 * a channel id, {@code n}: the channel's new name (shared). Down: the list ({@link #listing}).
 */
public final class RiftRemote {
    private RiftRemote() {}

    public record Up(String json) implements CustomPacketPayload {
        public static final Type<Up> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rift_remote_up"));
        static final StreamCodec<RegistryFriendlyByteBuf, Up> CODEC = ByteBufCodecs.stringUtf8(2_000).map(Up::new, Up::json).cast();
        @Override public Type<Up> type() { return TYPE; }
    }

    public record Down(String json) implements CustomPacketPayload {
        public static final Type<Down> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rift_remote_down"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Down> CODEC = ByteBufCodecs.stringUtf8(400_000).map(Down::new, Down::json).cast();
        @Override public Type<Down> type() { return TYPE; }
    }

    /** Terminal requests: the player must be near it. */
    private static final double TERMINAL_REACH_SQ = TerminalStatus.REACH_SQ;

    static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1").optional();
        r.playToClient(Down.TYPE, Down.CODEC); // client handler: RiftRemoteClient
        r.playToServer(Up.TYPE, Up.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer p) context.enqueueWork(() -> up(p, payload.json()));
        });
    }

    private static void up(ServerPlayer p, String json) {
        JsonObject msg;
        try {
            msg = JsonParser.parseString(json).getAsJsonObject();
        } catch (Exception e) {
            NetLog.bad("Rift remote request", p, json, e);
            return;
        }
        if (msg.has("x")) {
            JsonNet.up(p, json, "Vault Terminal request", TERMINAL_REACH_SQ, (pl, m, pos, a) -> {
                if (pl.level().getBlockEntity(pos) instanceof RiftTerminalTile t) act(pl, m, a, new Source(null, t));
            });
            return;
        }
        try {
            UUID tid = UUID.fromString(msg.get("t").getAsString());
            Held h = find(p, tid);
            if (h != null) act(p, msg, msg.get("a").getAsString(), new Source(h, null));
        } catch (Exception e) {
            NetLog.bad("Vault Tablet request", p, json, e);
        }
    }

    /** Where a request came from: a tablet the player holds or wears, or a terminal. */
    record Source(@Nullable Held tablet, @Nullable RiftTerminalTile terminal) {}

    /** The pins and recent opens for this source: the tablet's pairs, or this player's on this terminal. */
    static RiftTabletData.Tablet prefs(RiftTabletData data, ServerPlayer p, Source src) {
        if (src.tablet != null) return data.tablet(src.tablet.id());
        RiftTerminalTile t = src.terminal;
        return data.terminal(t.getLevel().dimension().identifier().toString(), t.getBlockPos(), p.getUUID());
    }

    /** Pair order by last open, newest first: the "recent" rank of each opened channel (top 5). */
    static java.util.Map<UUID, Integer> recentRanks(RiftTabletData.Tablet tb) {
        List<RiftTabletData.Pair> opened = new ArrayList<>();
        for (RiftTabletData.Pair pr : tb.pairs) if (pr.lastOpen > 0) opened.add(pr);
        opened.sort((x, y) -> Long.compare(y.lastOpen, x.lastOpen));
        java.util.Map<UUID, Integer> out = new java.util.HashMap<>();
        for (int i = 0; i < Math.min(5, opened.size()); i++) out.put(opened.get(i).channel, i);
        return out;
    }

    /** Right-click a Vault Terminal: reopen this player's last channel there; sneaking, or none yet, the list. */
    static void terminalRightClick(ServerPlayer p, RiftTerminalTile term, boolean sneak) {
        Source src = new Source(null, term);
        if (!sneak) {
            List<RiftTabletLogic.Pair<UUID>> pairs = new ArrayList<>();
            for (RiftTabletData.Pair pr : prefs(RiftTabletData.get(p.level().getServer()), p, src).pairs)
                pairs.add(new RiftTabletLogic.Pair<>(pr.channel, pr.favourite, pr.lastOpen, 0));
            UUID last = RiftTabletLogic.last(pairs);
            if (last != null && open(p, last, src)) return;
        }
        JsonNet.send(p, new Down(listing(p, src).toString()));
    }

    static void act(ServerPlayer p, JsonObject msg, String a, Source src) {
        UUID ch = msg.has("c") ? VaultTile.uuid(msg.get("c").getAsString()) : null;
        switch (a) {
            case "list" -> {}
            case "open" -> {
                if (ch != null && open(p, ch, src)) return; // the vault screen replaces the list
            }
            case "rename" -> {
                // The owner, 2026-12-06: a rename from the tablet or terminal names the channel itself, for everyone (the
                // vault's own name field does the same at the block). Same access rule: anyone who may use it.
                VaultData index = VaultNetwork.index(p.level().getServer());
                VaultData.Channel c = ch == null ? null : index.channel(ch);
                if (c == null) break;
                if (!VaultNetwork.mayUse(p, c.key)) {
                    tell(p, "rename_refused", true);
                    break;
                }
                c.name = RiftTabletLogic.cleanLabel(msg.has("n") ? msg.get("n").getAsString() : "");
                index.changed();
                VaultNetwork.renamed(c);
            }
            case "fav", "unpair" -> {
                if (ch == null) return;
                RiftTabletData data = RiftTabletData.get(p.level().getServer());
                RiftTabletData.Tablet tb = prefs(data, p, src);
                // a terminal keeps a pin only for a real channel its list shows this player; a tablet only for its pairs
                boolean add = src.terminal != null && !a.equals("unpair") && tb.pair(ch) == null;
                if (add && !terminalShows(p, ch)) break;
                RiftTabletData.Pair pr = add ? data.pairOrAdd(tb, ch) : tb.pair(ch);
                if (pr == null) {
                    if (add) Feedback.bar(p, Feedback.Kind.FAIL, "vault.draconicascension.tablet.pins_full", RiftTabletLogic.TERMINAL_PAIRS);
                    break;
                }
                switch (a) {
                    case "fav" -> pr.favourite = !pr.favourite;
                    default -> {
                        if (src.tablet == null) return;
                        tb.pairs.remove(pr);
                        tell(p, "unpaired", false);
                    }
                }
                data.changed();
            }
            default -> {
                return;
            }
        }
        JsonNet.send(p, new Down(listing(p, src).toString()));
    }

    // ------------------------------------------------------------------ the tablet in hand or worn

    /** A tablet stack and how to write it back (a Curios slot needs the write to sync). */
    record Held(ItemStack stack, UUID id, Runnable commit) {}

    static @Nullable Held find(ServerPlayer p, UUID id) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(hand);
            if (id.equals(RiftTabletItem.id(s))) return new Held(s, id, () -> {});
        }
        IItemHandlerModifiable h = ChargeService.curios(p);
        if (h != null) for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            int slot = i;
            if (id.equals(RiftTabletItem.id(s))) return new Held(s, id, () -> h.setStackInSlot(slot, s));
        }
        return null;
    }

    static int tier(ItemStack stack) {
        return stack.getItem() instanceof RiftTabletItem t ? t.tier : 0;
    }

    /** Right-click: the tablet gets its id and its world entry names this player (for recovery). */
    static void claim(ServerPlayer p, ItemStack stack, int tier) {
        UUID id = RiftTabletItem.ensureId(stack);
        RiftTabletData data = RiftTabletData.get(p.level().getServer());
        RiftTabletData.Tablet tb = data.tablet(id);
        if (!p.getUUID().equals(tb.owner) || tb.tier != tier) {
            tb.owner = p.getUUID();
            tb.ownerName = p.getGameProfile().name();
            tb.tier = tier;
            data.changed();
        }
    }

    /**
     * Right-click the tablet (the owner, 2026-12-05): reopen the vault it opened last. Sneaking, with none opened yet, or
     * when that open is refused (the refusal shows), the list instead.
     */
    static void rightClick(ServerPlayer p, ItemStack stack, int tier, boolean sneak) {
        claim(p, stack, tier);
        UUID id = RiftTabletItem.id(stack);
        Source src = new Source(new Held(stack, id, () -> {}), null);
        if (!sneak) {
            List<RiftTabletLogic.Pair<UUID>> pairs = new ArrayList<>();
            for (RiftTabletData.Pair pr : RiftTabletData.get(p.level().getServer()).tablet(id).pairs)
                pairs.add(new RiftTabletLogic.Pair<>(pr.channel, pr.favourite, pr.lastOpen, 0));
            UUID last = RiftTabletLogic.last(pairs);
            if (last != null && open(p, last, src)) return;
        }
        JsonNet.send(p, new Down(listing(p, src).toString()));
    }

    /** Shift + right-click on a vault: pair its channel, or say why not. */
    static void pair(ServerPlayer p, ItemStack stack, int tier, VaultTile tile) {
        claim(p, stack, tier);
        UUID chId = tile.channelId();
        VaultKey key = tile.key();
        MinecraftServer s = p.level().getServer();
        VaultData.Channel ch = chId == null ? null : VaultNetwork.index(s).channel(chId);
        if (ch == null || key == null) {
            tell(p, "unknown", true);
            return;
        }
        RiftTabletData data = RiftTabletData.get(s);
        RiftTabletData.Tablet tb = data.tablet(RiftTabletItem.id(stack));
        String why = RiftTabletLogic.pairRefusal(VaultConfig.remote(), tier, VaultNetwork.mayUse(p, key), tb.pair(chId) != null, tb.pairs.size());
        if (why != null) {
            if (why.equals("no_access"))
                Feedback.bar(p, Feedback.Kind.FAIL, "vault.draconicascension.msg.locked." + key.scope().id(), VaultNetwork.ownerName(s, key));
            else Feedback.bar(p, Feedback.Kind.FAIL, "vault.draconicascension.tablet.refused." + why, VaultNetwork.channelName(ch),
                    VaultConfig.remote().pairs(tier));
            return;
        }
        tb.pairs.add(new RiftTabletData.Pair(chId));
        data.changed();
        Feedback.bar(p, Feedback.Kind.DONE, "vault.draconicascension.tablet.paired", VaultNetwork.tierColours(ch.key)
                .append(" ").append(VaultNetwork.channelName(ch)), tb.pairs.size(), VaultConfig.remote().pairs(tier));
    }

    private static void tell(ServerPlayer p, String code, boolean bad) {
        Feedback.bar(p, bad ? Feedback.Kind.FAIL : Feedback.Kind.ROW, "vault.draconicascension.tablet." + code);
    }

    // ------------------------------------------------------------------ where a channel's vaults are

    /** Nearest vault of a channel to the player: same dimension or not, and the distance (blocks) when it is. */
    record Where(boolean anyVault, boolean sameDim, double distance, String dimension) {}

    /** Shift + right-click on a Rift Tank (#11): pair its channel; a tank pair counts toward the same limit. */
    static void pairTank(ServerPlayer p, ItemStack stack, int tier, TankTile tile) {
        claim(p, stack, tier);
        TankChannels.Channel ch = tile.channel();
        VaultKey key = tile.vaultKey();
        if (ch == null || key == null) {
            tell(p, "unknown", true);
            return;
        }
        MinecraftServer s = p.level().getServer();
        RiftTabletData data = RiftTabletData.get(s);
        RiftTabletData.Tablet tb = data.tablet(RiftTabletItem.id(stack));
        String why = RiftTabletLogic.pairRefusal(VaultConfig.remote(), tier, VaultNetwork.mayUse(p, key), tb.pair(ch.id) != null, tb.pairs.size());
        if (why != null) {
            if (why.equals("no_access"))
                Feedback.bar(p, Feedback.Kind.FAIL, "vault.draconicascension.msg.locked." + key.scope().id(), VaultNetwork.ownerName(s, key));
            else Feedback.bar(p, Feedback.Kind.FAIL, "vault.draconicascension.tablet.refused." + why, tile.channelName(), VaultConfig.remote().pairs(tier));
            return;
        }
        tb.pairs.add(new RiftTabletData.Pair(ch.id));
        data.changed();
        Feedback.bar(p, Feedback.Kind.DONE, "vault.draconicascension.tablet.paired", VaultNetwork.tierColours(key)
                .append(" ").append(tile.channelName()), tb.pairs.size(), VaultConfig.remote().pairs(tier));
    }

    /**
     * #12: does a Chaotic Rift Nexus link this vault channel for this player (the vaults of another dimension count as
     * this one's)? Personal and Team channels by their key's owner or team, Public ones by the player.
     */
    static boolean linked(ServerPlayer p, VaultData.Channel ch) {
        return ch != null && dev.restjack.draconicascension.nexus.NexusLinks.coversKey(p.level().getServer(), ch.key, p.getUUID());
    }

    /** #12: the channel's vaults count as in the player's dimension: they are, or a Nexus links them. */
    static boolean near(ServerPlayer p, VaultData.Channel ch, Where w) {
        return w.sameDim() || w.anyVault() && linked(p, ch);
    }

    static Where where(ServerPlayer p, VaultData.Channel ch) {
        return where(p, ch.members);
    }

    /** Where the nearest block of a channel is, from its members ("dimension|x|y|z"). */
    static Where where(ServerPlayer p, java.util.Collection<String> members) {
        String dim = p.level().dimension().identifier().toString();
        boolean same = false;
        double best = Double.MAX_VALUE;
        String first = "";
        for (String m : members) {
            String[] parts = m.split("\\|");
            if (parts.length != 4) continue;
            if (first.isEmpty()) first = parts[0];
            if (!parts[0].equals(dim)) continue;
            try {
                double dx = Integer.parseInt(parts[1]) + 0.5 - p.getX(), dy = Integer.parseInt(parts[2]) + 0.5 - p.getY(),
                        dz = Integer.parseInt(parts[3]) + 0.5 - p.getZ();
                double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (d < best) best = d;
                same = true;
            } catch (NumberFormatException ignored) {}
        }
        return new Where(!members.isEmpty(), same, same ? best : 0, same ? dim : first);
    }

    /** Is a vault of this channel in the terminal's dimension (or has the channel no vault at all, so it is recovery)? */
    static boolean inDimension(VaultData.Channel ch, String dim) {
        if (ch.members.isEmpty()) return true;
        for (String m : ch.members) if (m.startsWith(dim + "|")) return true;
        return false;
    }

    static boolean rangeCard(VaultData.Channel ch) {
        return (ch.cardMask & (1 << VaultCards.Kind.REMOTE_RANGE.ordinal())) != 0;
    }

    /** May this player see a channel on a terminal or in the tablet's lost list: theirs (Personal) or their team's. */
    static boolean listed(MinecraftServer s, ServerPlayer p, VaultKey key) {
        if (key.owner() == null) return false;
        return switch (key.scope()) {
            case PERSONAL -> key.owner().equals(p.getUUID());
            case TEAM -> RiftTeams.inTeam(s, p.getUUID(), key.owner());
            case PUBLIC -> false;
        };
    }

    /** May this player see a channel on a terminal: any Public one, and their own and their team's. */
    static boolean visible(MinecraftServer s, ServerPlayer p, VaultKey key) {
        return key.scope() == VaultKey.Scope.PUBLIC || listed(s, p, key);
    }

    /** Does a terminal's list show this vault channel to this player: one they may see, with a vault or items. */
    static boolean terminalShows(MinecraftServer s, ServerPlayer p, VaultData.Channel ch) {
        return visible(s, p, ch.key) && !(ch.members.isEmpty() && ch.items == 0);
    }

    /** Does a terminal's list show this Rift Tank channel to this player: one they may see, with a tank or contents. */
    static boolean terminalShows(MinecraftServer s, ServerPlayer p, TankChannels.Channel tank) {
        VaultKey k = tank.vaultKey();
        return k != null && visible(s, p, k) && !(tank.members.isEmpty() && tank.store.used() == 0 && tank.xp == 0);
    }

    /** A pin from a terminal: only for a real channel (vault or tank) that the terminal's list shows this player. */
    static boolean terminalShows(ServerPlayer p, UUID id) {
        MinecraftServer s = p.level().getServer();
        VaultData.Channel ch = VaultNetwork.index(s).channel(id);
        if (ch != null) return terminalShows(s, p, ch);
        TankChannels.Channel tank = TankChannels.get(s).byId(id);
        return tank != null && terminalShows(s, p, tank);
    }

    // ------------------------------------------------------------------ the list

    static JsonObject listing(ServerPlayer p, Source src) {
        MinecraftServer s = p.level().getServer();
        RiftTabletLogic.Tuning t = VaultConfig.remote();
        VaultData index = VaultNetwork.index(s);
        JsonObject o = new JsonObject();
        JsonArray rows = new JsonArray();
        if (src.tablet != null) {
            int tier = tier(src.tablet.stack);
            long stored = TabletEnergy.stored(src.tablet.stack);
            o.addProperty("t", src.tablet.id.toString());
            o.addProperty("tier", tier);
            o.addProperty("op", stored);
            o.addProperty("cap", TabletEnergy.capacity(src.tablet.stack));
            o.addProperty("max", t.pairs(tier));
            o.addProperty("cost", RiftTabletLogic.cost(t, true));
            o.addProperty("costx", t.crossDimMultiplier());
            RiftTabletData.Tablet tb = RiftTabletData.get(s).tablet(src.tablet.id);
            var ranks = recentRanks(tb);
            List<RiftTabletLogic.Pair<RiftTabletData.Pair>> pairs = new ArrayList<>();
            for (int i = 0; i < tb.pairs.size(); i++) {
                RiftTabletData.Pair pr = tb.pairs.get(i);
                pairs.add(new RiftTabletLogic.Pair<>(pr, pr.favourite, pr.lastOpen, i));
            }
            o.addProperty("paired", pairs.size());
            List<UUID> shown = new ArrayList<>();
            for (var pr : RiftTabletLogic.ordered(pairs)) {
                VaultData.Channel ch = index.channel(pr.channel().channel);
                shown.add(pr.channel().channel);
                TankChannels.Channel tank = ch == null ? TankChannels.get(s).byId(pr.channel().channel) : null;
                if (tank != null) {
                    JsonObject row = tankRow(p, tank);
                    row.addProperty("fav", pr.favourite());
                    Integer rank = ranks.get(tank.id);
                    if (rank != null) row.addProperty("recent", rank);
                    rows.add(row);
                    continue;
                }
                JsonObject row = row(ch, pr.channel().channel);
                if (ch != null) {
                    Where w = where(p, ch);
                    boolean near = near(p, ch, w); // #12: a Rift Nexus link counts another dimension as this one
                    String why = RiftTabletLogic.tabletRefusal(t, tier, VaultNetwork.mayUse(p, ch.key), w.anyVault(), near, w.sameDim() ? w.distance() : 0, rangeCard(ch), stored);
                    row.addProperty("why", why == null ? "" : why);
                    row.addProperty("cost", RiftTabletLogic.cost(t, near || !w.anyVault()));
                    if (near && !w.sameDim()) row.addProperty("nexus", true);
                    row.addProperty("dim", w.dimension());
                    if (w.sameDim()) row.addProperty("dist", (long) w.distance());
                } else row.addProperty("why", "gone");
                row.addProperty("fav", pr.favourite());
                Integer rank = ranks.get(pr.channel().channel);
                if (rank != null) row.addProperty("recent", rank);
                rows.add(row);
            }
            // recovery: the player's and team's channels with items but no vault, not paired
            JsonArray lost = new JsonArray();
            for (VaultData.Channel ch : index.all()) {
                if (!ch.orphan() || shown.contains(ch.id) || !listed(s, p, ch.key)) continue;
                JsonObject row = row(ch, ch.id);
                String why = RiftTabletLogic.tabletRefusal(t, tier, VaultNetwork.mayUse(p, ch.key), false, false, 0, false, stored);
                row.addProperty("why", why == null ? "" : why);
                row.addProperty("cost", RiftTabletLogic.cost(t, true));
                row.addProperty("lost", true);
                lost.add(row);
            }
            o.add("lost", lost);
        } else if (src.terminal != null) {
            RiftTerminalTile term = src.terminal;
            String dim = term.getLevel().dimension().identifier().toString();
            o.addProperty("x", term.getBlockPos().getX());
            o.addProperty("y", term.getBlockPos().getY());
            o.addProperty("z", term.getBlockPos().getZ());
            o.addProperty("op", term.energy.getOPStored());
            o.addProperty("cap", term.energy.getMaxOPStored());
            o.addProperty("use", t.terminalUse());
            RiftTabletData.Tablet tb = prefs(RiftTabletData.get(s), p, src);
            var ranks = recentRanks(tb);
            for (VaultData.Channel ch : index.all()) {
                if (!terminalShows(s, p, ch)) continue;
                JsonObject row = row(ch, ch.id);
                String why = RiftTabletLogic.terminalRefusal(t, VaultNetwork.mayUse(p, ch.key), inDimension(ch, dim) || linked(p, ch), term.energy.getOPStored());
                row.addProperty("why", why == null ? "" : why);
                Where w = where(p, ch);
                row.addProperty("dim", w.dimension());
                if (w.sameDim()) row.addProperty("dist", (long) w.distance());
                if (ch.members.isEmpty()) row.addProperty("lost", true);
                RiftTabletData.Pair pr = tb.pair(ch.id);
                if (pr != null) {
                    row.addProperty("fav", pr.favourite);
                }
                Integer rank = ranks.get(ch.id);
                if (rank != null) row.addProperty("recent", rank);
                rows.add(row);
            }
            for (TankChannels.Channel tank : TankChannels.get(s).all().values()) {
                if (!terminalShows(s, p, tank)) continue;
                JsonObject row = tankRow(p, tank);
                RiftTabletData.Pair pr = tb.pair(tank.id);
                if (pr != null) row.addProperty("fav", pr.favourite);
                rows.add(row);
            }
        }
        o.add("rows", rows);
        return o;
    }

    /**
     * A Rift Tank channel's row (#11, picks 3 and 17): fill in mB, each slot's fluid and amount, and the last hour's
     * fill per slot. The list shows details for it; it has no remote screen, so it never refuses.
     */
    private static JsonObject tankRow(ServerPlayer p, TankChannels.Channel ch) {
        MinecraftServer s = p.level().getServer();
        VaultKey key = ch.vaultKey();
        JsonObject r = new JsonObject();
        r.addProperty("c", ch.id.toString());
        r.addProperty("tank", true);
        r.addProperty("name", "");
        if (key != null) {
            r.addProperty("c1", key.c1());
            r.addProperty("c2", key.c2());
            r.addProperty("c3", key.c3());
            r.addProperty("scope", key.scope().id());
            r.addProperty("owner", VaultNetwork.ownerName(s, key));
        }
        r.addProperty("tier", ch.tier);
        r.addProperty("used", ch.store.used());
        r.addProperty("slots", ch.store.total());
        r.addProperty("cap", ch.store.capacity());
        r.addProperty("xp", ch.xp);
        r.addProperty("vaults", ch.members.size());
        JsonArray fl = new JsonArray();
        int fluids = 0;
        for (int i = 0; i < ch.store.size(); i++) {
            var slot = ch.store.slot(i);
            JsonArray e = new JsonArray();
            boolean has = slot.raw == null && slot.fluid != null && slot.amount > 0;
            e.add(has ? net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(slot.fluid.getFluid()).toString() : "");
            e.add(has ? slot.amount : 0);
            fl.add(e);
            if (has) fluids++;
        }
        r.add("fl", fl);
        r.addProperty("items", fluids);
        JsonArray hist = new JsonArray();
        for (int i = 0; i < ch.history.length; i++) {
            JsonArray row = new JsonArray();
            for (int j = 0; j < TankLogic.SAMPLES; j++) row.add(ch.history[i][(ch.histAt + j) % TankLogic.SAMPLES]);
            hist.add(row);
        }
        r.add("hist", hist);
        Where w = where(p, ch.members);
        r.addProperty("why", "");
        r.addProperty("dim", w.dimension());
        if (w.sameDim()) r.addProperty("dist", (long) w.distance());
        if (ch.members.isEmpty()) r.addProperty("lost", true);
        return r;
    }

    private static JsonObject row(@Nullable VaultData.Channel ch, UUID id) {
        JsonObject r = new JsonObject();
        r.addProperty("c", id.toString());
        if (ch == null) return r;
        r.addProperty("name", ch.name);
        r.addProperty("c1", ch.key.c1());
        r.addProperty("c2", ch.key.c2());
        r.addProperty("c3", ch.key.c3());
        r.addProperty("tier", ch.key.tier());
        if (VaultNetwork.creativeOn(id)) r.addProperty("creative", true); // #215: the list names the tier Creative
        r.addProperty("scope", ch.key.scope().id());
        r.addProperty("owner", ch.ownerName);
        r.addProperty("used", ch.used);
        r.addProperty("slots", ch.slots);
        r.addProperty("items", ch.items);
        r.addProperty("vaults", ch.members.size());
        return r;
    }

    // ------------------------------------------------------------------ the remote open

    /** Opens a channel's vault screen from afar. False (with a message) when refused. */
    static boolean open(ServerPlayer p, UUID chId, Source src) {
        MinecraftServer s = p.level().getServer();
        RiftTabletLogic.Tuning t = VaultConfig.remote();
        VaultData.Channel ch = VaultNetwork.index(s).channel(chId);
        if (ch == null) {
            tell(p, "unknown", true);
            return false;
        }
        boolean may = VaultNetwork.mayUse(p, ch.key);
        String why;
        long cost = 0;
        if (src.tablet != null) {
            RiftTabletData.Tablet tb = RiftTabletData.get(s).tablet(src.tablet.id);
            if (tb.pair(chId) == null && !(ch.orphan() && listed(s, p, ch.key))) return false;
            Where w = where(p, ch);
            boolean near = near(p, ch, w); // #12
            cost = RiftTabletLogic.cost(t, near || !w.anyVault());
            why = RiftTabletLogic.tabletRefusal(t, tier(src.tablet.stack), may, w.anyVault(), near, w.sameDim() ? w.distance() : 0, rangeCard(ch),
                    TabletEnergy.stored(src.tablet.stack));
        } else if (src.terminal != null) {
            if (!visible(s, p, ch.key)) return false;
            why = RiftTabletLogic.terminalRefusal(t, may, inDimension(ch, src.terminal.getLevel().dimension().identifier().toString()) || linked(p, ch),
                    src.terminal.energy.getOPStored());
        } else return false;
        if (why != null) {
            Feedback.bar(p, Feedback.Kind.FAIL, "vault.draconicascension.tablet.why." + why, NumberFormat.full(cost));
            return false;
        }
        VaultStorage st = VaultNetwork.storage(s, chId);
        if (st == null) {
            Feedback.bar(p, Feedback.Kind.FAIL, "vault.draconicascension.msg.broken");
            return false;
        }
        if (src.tablet != null) {
            if (!TabletEnergy.spend(src.tablet.stack, cost)) return false;
            src.tablet.commit.run();
            RiftTabletData data = RiftTabletData.get(s);
            RiftTabletData.Pair pr = data.tablet(src.tablet.id).pair(chId);
            if (pr != null) {
                pr.lastOpen = s.overworld().getGameTime();
                data.changed();
            }
        }
        if (src.terminal != null) {
            RiftTabletData data = RiftTabletData.get(s);
            RiftTabletData.Pair pr = data.pairOrAdd(prefs(data, p, src), chId); // null: every kept entry is a pin
            if (pr != null) {
                pr.lastOpen = s.overworld().getGameTime();
                data.changed();
            }
        }
        int chTier = ch.tier;
        VaultMenu.View view = VaultMenu.view(p, st, null, chTier);
        UUID tid = src.tablet != null ? src.tablet.id : null;
        RiftTerminalTile term = src.terminal;
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> {
            VaultMenu m = new VaultMenu(id, inv, st, null, false, chTier);
            m.keepOpen = tid != null ? q -> q instanceof ServerPlayer sp && find(sp, tid) != null : q -> term.keeps(q);
            m.via = term;
            return m;
        }, VaultNetwork.channelName(ch)), buf -> VaultMenu.writeOpenData(buf, st, null, false, chTier, view,
                term != null ? term.getBlockPos() : null));
        if (term != null) term.opened(p);
        return true;
    }

    /**
     * #11 (#10 of its picks): opens the vault channel with this key from a Rift Tank's screen, kept open while
     * {@code keep} holds (the player stays near the tank). False (with a message) when there is no such vault or the
     * player has no access.
     */
    public static boolean openFromTank(ServerPlayer p, VaultKey key, java.util.function.Predicate<Player> keep) {
        MinecraftServer s = p.level().getServer();
        VaultData.Channel ch = VaultNetwork.index(s).byKey(key);
        if (ch == null) {
            Feedback.bar(p, Feedback.Kind.FAIL, "msg.draconicascension.rift_tank.no_vault");
            return false;
        }
        if (!VaultNetwork.mayUse(p, ch.key)) {
            Feedback.bar(p, Feedback.Kind.FAIL, "msg.draconicascension.rift_tank.no_access");
            return false;
        }
        VaultStorage st = VaultNetwork.storage(s, ch.id);
        if (st == null) {
            Feedback.bar(p, Feedback.Kind.FAIL, "vault.draconicascension.msg.broken");
            return false;
        }
        int chTier = ch.tier;
        VaultMenu.View view = VaultMenu.view(p, st, null, chTier);
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> {
            VaultMenu m = new VaultMenu(id, inv, st, null, false, chTier);
            m.keepOpen = keep;
            return m;
        }, VaultNetwork.channelName(ch)), buf -> VaultMenu.writeOpenData(buf, st, null, false, chTier, view, null));
        return true;
    }

    /** Is this player's open screen a remote vault screen kept by {@code terminal}? */
    static boolean viewing(Player p, RiftTerminalTile terminal) {
        return p.containerMenu instanceof VaultMenu m && m.via == terminal;
    }
}
