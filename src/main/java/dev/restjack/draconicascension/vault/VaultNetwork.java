package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.rift.RiftTeams;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The live side of Rift Vault channels (job 19), server thread only: the index, one {@link VaultStorage} per loaded
 * channel, the loaded vaults of each channel (for comparators), membership, re-keys and their confirm step.
 * <p>
 * Safety rules kept here: items live only in a channel's storage; a re-key moves the vault, never items; a channel
 * keeps its items when its last vault goes (an orphan, for /rift vault); an empty channel with no vaults is removed.
 */
public final class VaultNetwork {
    private VaultNetwork() {}

    private static MinecraftServer server;
    private static VaultData index;
    private static VaultItems.Items itemInfo;
    private static final Map<UUID, VaultStorage> STORAGES = new HashMap<>();
    /** Channels whose file is there but could not be read: locked until a restart. */
    private static final Set<UUID> BROKEN = new HashSet<>();
    private static final Map<UUID, Set<VaultTile>> LOADED = new HashMap<>();
    private static final Set<UUID> CHANGED = new LinkedHashSet<>();
    private static final Map<UUID, Pending> PENDING = new HashMap<>();
    private static final Map<UUID, String> TEAM_NAMES = new HashMap<>();
    /** Open screens per channel (run 2b: the inlays pulse while someone else has the channel open). */
    /** Open screens per channel: player id to name (run 2f: the screen shows who else is viewing). */
    private static final Map<UUID, Map<UUID, String>> VIEWERS = new HashMap<>();
    /** Located vaults and the server tick their shimmer stops (run 2f; Locate since #91). */
    private static final Map<VaultTile, Integer> LOCATES = new HashMap<>();
    /** How long a Locate shimmers (the shared Locate time, #91), and how often it sends one shimmer. */
    static final int LOCATE_TICKS = dev.restjack.draconicascension.ui.LocateWaypoint.TICKS, LOCATE_EVERY = 20;
    private static int nonces;

    static void register() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> clear());
    }

    private static void clear() {
        server = null;
        index = null;
        itemInfo = null;
        STORAGES.clear();
        VaultCompacting.clear();
        BROKEN.clear();
        LOADED.clear();
        CHANGED.clear();
        PENDING.clear();
        UP.clear();
        TEAM_NAMES.clear();
        VIEWERS.clear();
        LOCATES.clear();
    }

    static VaultData index(MinecraftServer s) {
        if (server != s) {
            clear();
            server = s;
        }
        if (index == null) index = VaultData.get(s);
        return index;
    }

    public static VaultData index() {
        return server == null ? null : index(server);
    }

    /** #12: the channel index of this server (the Rift Nexus counts the channels it covers). */
    public static VaultData indexOf(MinecraftServer s) {
        return index(s);
    }

    public static MinecraftServer server() {
        return server;
    }

    // ------------------------------------------------------------------ storages

    /** The channel's live inventory, loading its file on first use; null when the channel is unknown or its file broken. */
    public static VaultStorage storage(MinecraftServer s, UUID id) {
        if (id == null || s == null) return null;
        VaultData data = index(s);
        VaultStorage st = STORAGES.get(id);
        if (st != null) return st;
        VaultData.Channel ch = data.channel(id);
        if (ch == null || BROKEN.contains(id)) return null;
        if (!s.isSameThread()) return null;
        if (itemInfo == null) itemInfo = new VaultItems.Items(s.registryAccess());
        VaultItems items = VaultItems.load(s, id, itemInfo);
        if (items == null) {
            BROKEN.add(id);
            return null;
        }
        st = new VaultStorage(id, items, s);
        STORAGES.put(id, st);
        if (ch.freeCardCheck) freeCard(ch, st);
        fitSize(ch, st);
        return st;
    }

    /**
     * Run 2g migration (the owner, 2026-12-05): a channel from before the cards that is not Public and has a slot over one
     * stack gets a free stack card of its tier in its first socket, so nothing it held is over capacity. Once per channel.
     */
    private static void freeCard(VaultData.Channel ch, VaultStorage st) {
        ch.freeCardCheck = false;
        index.changed();
        VaultCards.Card[] cards = st.cardKinds();
        boolean hasStack = false;
        for (VaultCards.Card c : cards) if (c != null && c.isStack()) hasStack = true;
        boolean over = st.model().overCapacity(1) >= 0;
        if (!VaultCards.freeCard(ch.key.scope(), over, hasStack)) return;
        int socket = -1;
        for (int i = 0; i < VaultLogic.MAX_CARDS; i++) if (st.card(i).isEmpty() && !st.cardLocked(i)) {
            socket = i;
            break;
        }
        if (socket < 0) {
            DraconicAscension.LOG.warn("Rift Vault channel {}: no free card slot for its free stack card", ch.id);
            return;
        }
        st.setCard(socket, new net.minecraft.world.item.ItemStack(RiftVaults.cardItem(VaultCards.Card.stack(ch.key.tier()))));
        DraconicAscension.LOG.info("Rift Vault channel {} ({}): a slot held more than one stack, so it got a free {} stack card (run 2g)", ch.id,
                ch.key, VaultLogic.TIER_NAMES[ch.key.tier()]);
    }

    public static boolean broken(UUID id) {
        return BROKEN.contains(id);
    }

    /**
     * Slots = max(stored, the tier's config, doubled for a double vault); stacks per slot from the channel's stack card
     * (run 2g; 1 without). The channel and the storage only grow. Also keeps the index's card summary.
     */
    private static void fitSize(VaultData.Channel ch, VaultStorage st) {
        VaultConfig.Tuning u = VaultConfig.tuning();
        int slots = Math.max(VaultLogic.effectiveSlots(ch.slots, ch.key.tier(), u.slots(), ch.doubled), st.size());
        VaultCards.Card[] cards = st.cardKinds();
        int sockets = sockets(ch);
        int mult = VaultCards.multiplier(cards, sockets, u.stackCard());
        if (creativeOn(ch.id)) mult = Math.max(mult, VaultLogic.CREATIVE_MULT); // #181
        st.resize(slots, mult, u.channelBytes(), u.itemBytes());
        int mask = 0;
        for (int i = 0; i < Math.min(sockets, cards.length); i++) if (cards[i] != null) mask |= 1 << cards[i].kind().ordinal();
        if (ch.slots != st.size() || ch.cardMultiplier != mult || ch.cardMask != mask) {
            ch.slots = st.size();
            ch.cardMultiplier = mult;
            ch.cardMask = mask;
            index.changed();
        }
    }

    /** Card slots of a channel: by its tier, none on Public. */
    static int sockets(VaultData.Channel ch) {
        return VaultCards.sockets(ch.key.tier(), ch.key.scope() == VaultKey.Scope.PUBLIC, VaultConfig.tuning().cardSlots());
    }

    /** A channel's cards changed (in, out, or a setup): new stack size, and its vaults look again (power port, Jade). */
    static void cardsChanged(UUID id) {
        VaultData.Channel ch = index == null ? null : index.channel(id);
        VaultStorage st = STORAGES.get(id);
        if (ch != null && st != null) fitSize(ch, st);
        Set<VaultTile> tiles = LOADED.get(id);
        if (tiles != null) for (VaultTile t : List.copyOf(tiles)) t.cardsChanged();
    }

    /** A double vault joined on this channel: twice the tier's slots, for good (run 2g). */
    static void doubled(MinecraftServer s, UUID id) {
        VaultData data = index(s);
        VaultData.Channel ch = data.channel(id);
        if (ch == null || ch.doubled) return;
        ch.doubled = true;
        data.changed();
        VaultStorage st = STORAGES.get(id);
        if (st != null) fitSize(ch, st);
    }

    /** A config reload: every loaded channel takes the new numbers (growing only). */
    static void configChanged() {
        MinecraftServer s = server;
        if (s == null) return;
        s.execute(() -> {
            if (server != s || index == null) return;
            for (VaultStorage st : STORAGES.values()) {
                VaultData.Channel ch = index.channel(st.id);
                if (ch != null) fitSize(ch, st);
            }
        });
    }

    /** A storage changed (called from its root commit or a menu click): counts and comparators update at tick end. */
    static void changed(UUID id) {
        CHANGED.add(id);
    }

    private static void tick(MinecraftServer s) {
        if (s != server || index == null) return;
        if (!CHANGED.isEmpty()) {
            List<UUID> ids = new ArrayList<>(CHANGED);
            CHANGED.clear();
            for (UUID id : ids) {
                VaultStorage st = STORAGES.get(id);
                VaultData.Channel ch = index.channel(id);
                if (st == null || ch == null) continue;
                long items = st.totalItems();
                int used = st.usedSlots();
                if (items != ch.items || used != ch.used) {
                    ch.items = items;
                    ch.used = used;
                    index.changed();
                }
                Set<VaultTile> tiles = LOADED.get(id);
                if (tiles != null) for (VaultTile t : List.copyOf(tiles)) t.updateComparator();
            }
        }
        // run 2g: the Compacting card, on every loaded channel that has one
        int every = Math.max(1, VaultConfig.tuning().compactTicks());
        if (s.getTickCount() % every == 0 && !STORAGES.isEmpty()) {
            for (VaultStorage st : List.copyOf(STORAGES.values())) {
                VaultData.Channel ch = index.channel(st.id);
                if (ch == null || st.dead() || st.activeCard(VaultCards.Kind.COMPACTING, sockets(ch)).isEmpty()) continue;
                VaultCompacting.run(s.overworld(), st);
            }
        }
        if (!LOCATES.isEmpty() && s.getTickCount() % LOCATE_EVERY == 0) {
            int now = s.getTickCount();
            LOCATES.entrySet().removeIf(e -> e.getKey().isRemoved() || now >= e.getValue());
            for (VaultTile t : List.copyOf(LOCATES.keySet())) t.lookEvent(VaultTile.EV_REMOTE);
        }
        if (!PENDING.isEmpty() && s.getTickCount() % 100 == 0)
            PENDING.values().removeIf(p -> !VaultLogic.confirmValid(p.askedTick, s.getTickCount()));
        if (!UP.isEmpty() && s.getTickCount() % 100 == 0)
            UP.values().removeIf(p -> !VaultLogic.confirmValid(p.askedTick(), s.getTickCount()));
    }

    // ------------------------------------------------------------------ channels and members

    public static String member(Level level, BlockPos pos) {
        return level.dimension().identifier() + "|" + pos.getX() + "|" + pos.getY() + "|" + pos.getZ();
    }

    /** "dimension|x|y|z" back to a level and position, or null. */
    public static Object[] parseMember(MinecraftServer s, String member) {
        String[] p = member.split("\\|");
        if (p.length != 4) return null;
        try {
            ServerLevel level = s.getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(p[0])));
            return level == null ? null : new Object[]{level, new BlockPos(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]))};
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The channel for a key (its tier included, run 2g), made (empty) when there is none yet. */
    static VaultData.Channel obtain(MinecraftServer s, VaultKey key) {
        VaultData data = index(s);
        VaultData.Channel ch = data.byKey(key);
        if (ch != null) return ch;
        VaultConfig.Tuning u = VaultConfig.tuning();
        return data.create(key, u.slots(key.tier()), ownerName(s, key), s.overworld().getGameTime());
    }

    /** A placed vault joins its channel (always of its own tier, run 2g): listed as a member, the size fits the tier. */
    static void join(MinecraftServer s, UUID id, String member) {
        VaultData data = index(s);
        VaultData.Channel ch = data.channel(id);
        if (ch == null) return;
        boolean dirty = ch.members.add(member);
        int slots = VaultLogic.effectiveSlots(ch.slots, ch.key.tier(), VaultConfig.tuning().slots(), ch.doubled);
        if (slots != ch.slots) {
            ch.slots = slots;
            dirty = true;
        }
        if (dirty) data.changed();
        VaultStorage st = STORAGES.get(id);
        if (st != null) fitSize(ch, st);
    }

    /** A vault was removed (broken, re-keyed): it leaves the member list. An empty channel with no vaults goes away. */
    static void leave(MinecraftServer s, UUID id, String member) {
        VaultData data = index(s);
        VaultData.Channel ch = data.channel(id);
        if (ch == null) return;
        if (ch.members.remove(member)) data.changed();
        if (ch.members.isEmpty() && !BROKEN.contains(id)) {
            VaultStorage st = storage(s, id);
            if (st != null && st.totalItems() == 0 && st.usedSlots() == 0 && !st.hasCards()) {
                st.kill();
                STORAGES.remove(id);
                data.remove(ch);
                RiftTabletData.get(s).forgetChannel(id); // #449: tablet and terminal pairs naming it go too
            }
        }
    }

    static void loaded(VaultTile tile, UUID id) {
        if (id == null) return;
        boolean added = LOADED.computeIfAbsent(id, k -> new HashSet<>()).add(tile);
        if (added && tile.creative()) refit(id); // #181: the channel goes endless
    }

    static void unloaded(VaultTile tile, UUID id) {
        if (id == null) return;
        Set<VaultTile> set = LOADED.get(id);
        if (set != null) {
            boolean removed = set.remove(tile);
            if (set.isEmpty()) LOADED.remove(id);
            if (removed && tile.creative()) refit(id); // #181: back to its cards; counts over that stay, as with a card taken out
        }
    }

    /** Creative Vault (#181): a Creative Vault is loaded on this channel, so its slots hold an endless count. */
    public static boolean creativeOn(UUID id) {
        Set<VaultTile> set = id == null ? null : LOADED.get(id);
        if (set != null) for (VaultTile t : set) if (t.creative()) return true;
        return false;
    }

    /** New stack size for a channel (#181: a Creative Vault came or went). */
    private static void refit(UUID id) {
        VaultData.Channel ch = index == null ? null : index.channel(id);
        VaultStorage st = STORAGES.get(id);
        if (ch != null && st != null) fitSize(ch, st);
    }

    public static int loadedVaults(UUID id) {
        Set<VaultTile> set = LOADED.get(id);
        return set == null ? 0 : set.size();
    }

    // ------------------------------------------------------------------ viewers (run 2b)

    public static int viewers(UUID id) {
        Map<UUID, String> m = id == null ? null : VIEWERS.get(id);
        return m == null ? 0 : m.size();
    }

    /** A player with the channel's screen open. */
    public record Viewer(UUID id, String name) {}

    /** Everyone else with channel {@code id} open (by name), for the heads in the screen's header. */
    static List<Viewer> viewerList(UUID id, UUID me) {
        Map<UUID, String> m = id == null ? null : VIEWERS.get(id);
        if (m == null) return List.of();
        List<Viewer> out = new ArrayList<>();
        m.forEach((k, v) -> {
            if (!k.equals(me)) out.add(new Viewer(k, v));
        });
        out.sort(java.util.Comparator.comparing(Viewer::name));
        return out;
    }

    /** A screen on channel {@code id} opened or closed: every loaded vault of the channel is told the new count. */
    static void viewerChange(UUID id, net.minecraft.world.entity.player.Player p, boolean open) {
        if (id == null || p == null) return;
        Map<UUID, String> m = VIEWERS.computeIfAbsent(id, k -> new java.util.LinkedHashMap<>());
        if (open) m.put(p.getUUID(), p.getGameProfile().name());
        else m.remove(p.getUUID());
        int n = m.size();
        if (n == 0) VIEWERS.remove(id);
        Set<VaultTile> tiles = LOADED.get(id);
        if (tiles != null) for (VaultTile t : List.copyOf(tiles)) t.viewersChanged(n);
    }

    // ------------------------------------------------------------------ the vaults on a channel (run 2f)

    /**
     * One row of the settings page's "Vaults on this channel": the vault's anvil name ("" when it has none or is not
     * loaded), dimension and position. On a Public channel the position of a vault the viewer doesn't own is hidden
     * ({@code hasPos} false): a stranger's base is not shown to everyone (the owner, 2026-12-05).
     */
    public record VaultEntry(String member, String name, String dimension, boolean hasPos, int x, int y, int z, boolean loaded) {
        void write(net.minecraft.network.RegistryFriendlyByteBuf b) {
            b.writeUtf(member, 512).writeUtf(name, 64).writeUtf(dimension, 256).writeBoolean(hasPos);
            if (hasPos) b.writeVarInt(x).writeVarInt(y).writeVarInt(z);
            b.writeBoolean(loaded);
        }

        static VaultEntry read(net.minecraft.network.RegistryFriendlyByteBuf b) {
            String member = b.readUtf(512), name = b.readUtf(64), dim = b.readUtf(256);
            boolean has = b.readBoolean();
            int x = has ? b.readVarInt() : 0, y = has ? b.readVarInt() : 0, z = has ? b.readVarInt() : 0;
            return new VaultEntry(member, name, dim, has, x, y, z, b.readBoolean());
        }
    }

    static List<VaultEntry> vaultsOn(ServerPlayer viewer, UUID id) {
        VaultData.Channel ch = index == null || id == null ? null : index.channel(id);
        if (ch == null) return List.of();
        Map<String, VaultTile> loaded = new HashMap<>();
        Set<VaultTile> tiles = LOADED.get(id);
        if (tiles != null) for (VaultTile t : tiles) if (t.getLevel() != null) loaded.put(t.member(), t);
        boolean pub = ch.key.scope() == VaultKey.Scope.PUBLIC;
        List<VaultEntry> out = new ArrayList<>();
        for (String m : ch.members) {
            String[] p = m.split("\\|");
            if (p.length != 4) continue;
            VaultTile t = loaded.get(m);
            boolean mine = t != null && viewer.getUUID().equals(t.owner());
            boolean show = !pub || mine || op(viewer);
            int x = 0, y = 0, z = 0;
            try {
                x = Integer.parseInt(p[1]);
                y = Integer.parseInt(p[2]);
                z = Integer.parseInt(p[3]);
            } catch (NumberFormatException e) {
                show = false;
            }
            out.add(new VaultEntry(m, t == null ? "" : t.vaultName(), p[0], show, show ? x : 0, show ? y : 0, show ? z : 0, t != null));
        }
        return out;
    }

    /**
     * Locate (was Ping): the vault shimmers for 30 s so it can be found; asked again while it shimmers, it stops (#91).
     * Only a vault of the player's own channel; the position is never sent back. Returns the screen's message.
     */
    static Component locate(ServerPlayer p, UUID id, String member) {
        VaultData.Channel ch = index == null || id == null ? null : index.channel(id);
        if (ch == null || !ch.members.contains(member)) return Component.translatable("vault.draconicascension.msg.locate_gone");
        Set<VaultTile> tiles = LOADED.get(id);
        if (tiles != null) for (VaultTile t : tiles) if (t.getLevel() != null && t.member().equals(member)) {
            if (LOCATES.remove(t) != null) return Component.translatable("vault.draconicascension.msg.locate_off");
            LOCATES.put(t, server.getTickCount() + LOCATE_TICKS);
            t.lookEvent(VaultTile.EV_REMOTE);
            return Component.translatable("vault.draconicascension.msg.locate");
        }
        return Component.translatable("vault.draconicascension.msg.locate_unloaded");
    }

    /**
     * The channel was opened away from its vaults (the Vault Tablet, part 2): every loaded vault of it shimmers. The
     * hook is wired in {@link VaultMenu}; nothing opens remotely before part 2.
     */
    static void remoteOpened(UUID id) {
        Set<VaultTile> tiles = id == null ? null : LOADED.get(id);
        if (tiles != null) for (VaultTile t : List.copyOf(tiles)) t.lookEvent(VaultTile.EV_REMOTE);
    }

    // ------------------------------------------------------------------ access

    public static boolean op(ServerPlayer p) {
        return RiftEngine.admin(p);
    }

    /** May this player use a channel with this key? */
    public static boolean mayUse(ServerPlayer p, VaultKey key) {
        if (key == null) return false;
        MinecraftServer s = p.level().getServer();
        return VaultLogic.mayUse(key.scope(), p.getUUID().equals(key.owner()),
                key.scope() == VaultKey.Scope.TEAM && RiftTeams.inTeam(s, p.getUUID(), key.owner()), op(p));
    }

    /** May a vault owned by {@code owner} move items for pipes (the team-leave rule)? */
    public static boolean ownerMayUse(MinecraftServer s, UUID owner, VaultKey key) {
        if (key == null) return false;
        if (key.scope() == VaultKey.Scope.PUBLIC) return true;
        if (owner == null) return false;
        return VaultLogic.automationAllowed(key.scope(), owner.equals(key.owner()),
                key.scope() == VaultKey.Scope.TEAM && RiftTeams.inTeam(s, owner, key.owner()));
    }

    /** The player's or team's name for a key ("" for Public). */
    static String ownerName(MinecraftServer s, VaultKey key) {
        if (key.owner() == null) return "";
        if (key.scope() == VaultKey.Scope.PERSONAL) {
            var p = s.getPlayerList().getPlayer(key.owner());
            if (p != null) return p.getGameProfile().name();
            try {
                return s.services().nameToIdCache().get(key.owner()).map(net.minecraft.server.players.NameAndId::name).orElse("");
            } catch (RuntimeException e) {
                return "";
            }
        }
        String team = TEAM_NAMES.get(key.owner());
        if (team != null) return team;
        VaultData.Channel ch = index(s).byKey(key);
        return ch != null ? ch.ownerName : "";
    }

    /** Remembers a team's name (from the player who set Team scope) for lists of its channels. */
    static void teamName(UUID team, String name) {
        if (team != null && name != null && !name.isEmpty()) TEAM_NAMES.put(team, name);
    }

    /** A channel was renamed: its loaded vaults pass the name on to clients (Jade). */
    static void renamed(VaultData.Channel ch) {
        Set<VaultTile> tiles = LOADED.get(ch.id);
        if (tiles != null) for (VaultTile t : List.copyOf(tiles)) t.renamed(ch.name);
    }

    // ------------------------------------------------------------------ text

    public static MutableComponent colourName(int c) {
        return Component.translatable("color.minecraft." + VaultLogic.COLOUR_NAMES[Math.max(0, Math.min(15, c))]);
    }

    public static MutableComponent colours(VaultKey key) {
        return colourName(key.c1()).append("/").append(colourName(key.c2())).append("/").append(colourName(key.c3()));
    }

    public static MutableComponent scopeName(VaultKey.Scope scope) {
        return Component.translatable("vault.draconicascension.scope." + scope.id());
    }

    /** A channel's name, or its colours when it has none. */
    public static MutableComponent channelName(VaultData.Channel ch) {
        if (ch == null) return Component.translatable("vault.draconicascension.no_channel");
        return ch.name.isEmpty() ? colours(ch.key) : Component.literal(ch.name);
    }

    /** The tier with the colours, for labels everywhere (run 2g): "Drake Red/Red/Blue". */
    public static MutableComponent tierColours(VaultKey key) {
        return tierColours(key, false);
    }

    /** #193: as {@link #tierColours(VaultKey)}, with "Creative" for the tier when {@code creative} (a Creative Vault on it). */
    public static MutableComponent tierColours(VaultKey key, boolean creative) {
        return Component.translatable("vault.draconicascension.tier_colours",
                dev.restjack.draconicascension.ui.CreativeTier.tierName(creative, RiftVaults.tierName(key.tier())), colours(key));
    }

    // ------------------------------------------------------------------ re-key with a confirm step

    /** Why a re-key was asked: the answer is checked again with the same rules. */
    enum Via {KEY, SCREEN}

    record Pending(int nonce, ResourceKey<Level> dim, BlockPos pos, UUID fromChannel, VaultKey to, Via via, int colourInHand, long askedTick) {}

    /**
     * Moves a vault to another key (colours or scope). Only the vault moves, never items. When the vault leaves a
     * channel with items or joins one that has items, the player is asked first (see {@link VaultNet}).
     */
    static void requestRekey(ServerPlayer p, VaultTile tile, VaultKey to, Via via, int colourInHand) {
        MinecraftServer s = p.level().getServer();
        VaultData data = index(s);
        VaultKey from = tile.key();
        if (from == null || to.equals(from)) {
            tell(p, "same_key");
            return;
        }
        VaultData.Channel old = data.channel(tile.channelId());
        VaultData.Channel target = data.byKey(to);
        long oldItems = old == null ? 0 : itemsOf(s, old);
        long newItems = target == null ? 0 : itemsOf(s, target);
        boolean leavingLast = old != null && old.members.size() <= 1;
        if (!VaultLogic.needsConfirm(oldItems, newItems, old != null && target != null && old.id.equals(target.id))) {
            applyRekey(p, tile, to);
            return;
        }
        int nonce = ++nonces;
        PENDING.put(p.getUUID(), new Pending(nonce, tile.getLevel().dimension(), tile.getBlockPos(), old == null ? null : old.id, to, via, colourInHand,
                s.getTickCount()));
        MutableComponent body = Component.empty();
        if (old != null && oldItems > 0)
            body.append(Component.translatable(leavingLast ? "vault.draconicascension.confirm.leave_last" : "vault.draconicascension.confirm.leave",
                    channelName(old), NumberFormat.full(oldItems))).append("\n");
        if (target != null && newItems > 0)
            body.append(Component.translatable("vault.draconicascension.confirm.join", channelName(target), NumberFormat.full(newItems))).append("\n");
        body.append(Component.translatable("vault.draconicascension.confirm.safe"));
        p.closeContainer();
        VaultNet.ask(p, nonce, Component.translatable("vault.draconicascension.confirm.title", colours(to), scopeName(to.scope())), body);
    }

    private static long itemsOf(MinecraftServer s, VaultData.Channel ch) {
        VaultStorage st = storage(s, ch.id);
        return st != null ? st.totalItems() : ch.items;
    }

    // ------------------------------------------------------------------ run 2g: moving a channel up a tier

    /**
     * Why upgrading moves nothing, as a message, or null when the move can go ahead: the lower channel's file is
     * broken, it holds an unreadable item or card, or its items don't all fit the higher channel.
     */
    static @org.jetbrains.annotations.Nullable Component upgradeRefusal(MinecraftServer s, VaultData.Channel low, VaultKey highKey) {
        VaultStorage ls = storage(s, low.id);
        if (ls == null) return Component.translatable("vault.draconicascension.msg.broken");
        if (!ls.mayClick()) return Component.translatable("vault.draconicascension.msg.busy");
        for (int i = 0; i < VaultLogic.MAX_CARDS; i++) if (ls.cardLocked(i)) return Component.translatable("vault.draconicascension.msg.upgrade_unreadable");
        if (ls.totalItems() == 0 && ls.usedSlots() == 0) return null;
        VaultData.Channel high = index(s).byKey(highKey);
        VaultConfig.Tuning u = VaultConfig.tuning();
        // what the higher channel would be: its tier's slots (doubled when either is), the stronger stack card
        int slots = VaultLogic.effectiveSlots(high == null ? 0 : high.slots, highKey.tier(), u.slots(), low.doubled || high != null && high.doubled);
        VaultStorage hs = high == null ? null : storage(s, high.id);
        if (high != null && hs == null) return Component.translatable("vault.draconicascension.msg.broken");
        if (hs != null && !hs.mayClick()) return Component.translatable("vault.draconicascension.msg.busy");
        int mult = mergedMultiplier(ls, hs, highKey);
        VaultModel<net.neoforged.neoforge.transfer.item.ItemResource> into = new VaultModel<>(itemInfo, Math.max(slots, hs == null ? 0 : hs.size()), mult,
                u.channelBytes(), u.itemBytes());
        if (hs != null) for (int i = 0; i < hs.size(); i++) {
            var k = hs.key(i);
            if (k != null) into.set(i, k, hs.count(i));
            else if (hs.model().isLocked(i)) into.lock(i, hs.count(i), 0);
        }
        String why = VaultUpgrade.refusal(into, ls.model());
        if (why == null) return null;
        return Component.translatable(why.equals("full") ? "vault.draconicascension.msg.upgrade_full" : "vault.draconicascension.msg.upgrade_unreadable",
                tierColours(highKey));
    }

    /** Stacks per slot the higher channel will have after the cards merge. */
    private static int mergedMultiplier(VaultStorage ls, @org.jetbrains.annotations.Nullable VaultStorage hs, VaultKey highKey) {
        VaultConfig.Tuning u = VaultConfig.tuning();
        int sockets = VaultCards.sockets(highKey.tier(), highKey.scope() == VaultKey.Scope.PUBLIC, u.cardSlots());
        var m = VaultCards.merge(java.util.Arrays.asList(ls.cardKinds()), hs == null ? List.of() : java.util.Arrays.asList(hs.cardKinds()), sockets, c -> c);
        return VaultCards.multiplier(m.sockets().toArray(new VaultCards.Card[0]), sockets, u.stackCard());
    }

    /**
     * Moves the lower channel's items and cards into the channel of {@code highKey} (made when there is none). The
     * cards merge (the stronger stack card stays, extras go to the player, listed in the message); then every item moves,
     * all or nothing. Returns the message to show, or null when it was refused (the player was told why).
     */
    static @org.jetbrains.annotations.Nullable Component moveUp(ServerPlayer p, VaultData.Channel low, VaultKey highKey) {
        MinecraftServer s = p.level().getServer();
        Component why = upgradeRefusal(s, low, highKey);
        if (why != null) {
            Feedback.bar(p, Feedback.line(Feedback.Kind.FAIL, why));
            return null;
        }
        VaultStorage ls = storage(s, low.id);
        VaultData.Channel high = obtain(s, highKey);
        VaultStorage hs = storage(s, high.id);
        if (ls == null || hs == null) {
            tell(p, "broken");
            return null;
        }
        long items = ls.totalItems();
        if (low.doubled && !high.doubled) {
            high.doubled = true;
            index.changed();
        }
        // cards first, so the higher channel has its stack card before the items come
        int sockets = sockets(high);
        List<net.minecraft.world.item.ItemStack> lowCards = new ArrayList<>(), highCards = new ArrayList<>();
        for (int i = 0; i < VaultLogic.MAX_CARDS; i++) {
            lowCards.add(ls.card(i).isEmpty() ? null : ls.card(i).copy());
            highCards.add(hs.card(i).isEmpty() ? null : hs.card(i).copy());
        }
        var merge = VaultCards.merge(lowCards, highCards, sockets, VaultCardItem::card);
        int moved = 0;
        for (var c : lowCards) if (c != null) moved++;
        for (int i = 0; i < VaultLogic.MAX_CARDS; i++) {
            ls.setCard(i, net.minecraft.world.item.ItemStack.EMPTY);
            if (!hs.cardLocked(i)) hs.setCard(i, merge.sockets().get(i) == null ? net.minecraft.world.item.ItemStack.EMPTY : merge.sockets().get(i));
        }
        fitSize(high, hs);
        if (!VaultUpgrade.move(hs.model(), ls.model())) {
            // checked just before; should not happen. Nothing moved: put the cards back as they were
            for (int i = 0; i < VaultLogic.MAX_CARDS; i++) {
                ls.setCard(i, lowCards.get(i) == null ? net.minecraft.world.item.ItemStack.EMPTY : lowCards.get(i));
                if (!hs.cardLocked(i)) hs.setCard(i, highCards.get(i) == null ? net.minecraft.world.item.ItemStack.EMPTY : highCards.get(i));
            }
            DraconicAscension.LOG.error("Rift Vault: moving channel {} up to {} failed after its check; nothing moved", low.id, highKey);
            tell(p, "busy");
            return null;
        }
        ls.changed();
        hs.changed();
        MutableComponent extras = Component.empty();
        for (var c : merge.extras()) {
            if (!extras.getSiblings().isEmpty()) extras.append(", ");
            extras.append(c.getHoverName());
            if (!p.getInventory().add(c.copy())) p.drop(c.copy(), false);
        }
        MutableComponent msg = Component.translatable("vault.draconicascension.msg.moved_up", NumberFormat.full(items), moved - merge.extras().size(),
                tierColours(low.key), tierColours(highKey));
        if (!merge.extras().isEmpty()) msg.append(" ").append(Component.translatable("vault.draconicascension.msg.moved_up_extras", extras));
        DraconicAscension.LOG.info("Rift Vault: channel {} ({}) moved {} items up to channel {} ({})", low.id, low.key, items, high.id, highKey);
        return msg;
    }

    /** A kit or fusion upgrade waiting for the player's yes: the vault, the channel it moves from, and how. */
    record UpPending(int nonce, ResourceKey<Level> dim, BlockPos pos, UUID fromChannel, VaultKey to, boolean kit,
                     net.minecraft.world.InteractionHand hand, int kits, long askedTick) {}

    private static final Map<UUID, UpPending> UP = new HashMap<>();

    /**
     * Asks before an upgrade moves items or cards up a tier (run 2g): "Move 840 items and 1 card from Drake Red/Red/Blue
     * to Wyvern Red/Red/Blue?". With nothing to move it just runs. {@code kit}: an Upgrade Kit in {@code hand} (the
     * block is replaced on yes, {@code kits} kits are used); else a fusion-upgraded vault already placed.
     */
    static void requestUpgrade(ServerPlayer p, VaultTile tile, VaultData.Channel low, VaultKey to, boolean kit,
                               net.minecraft.world.InteractionHand hand, int kits) {
        MinecraftServer s = p.level().getServer();
        Component why = upgradeRefusal(s, low, to);
        if (why != null) {
            Feedback.bar(p, Feedback.line(Feedback.Kind.FAIL, why));
            return;
        }
        VaultStorage ls = storage(s, low.id);
        long n = ls == null ? 0 : ls.totalItems();
        int cards = 0;
        if (ls != null) for (int i = 0; i < VaultLogic.MAX_CARDS; i++) if (!ls.card(i).isEmpty()) cards++;
        if (n == 0 && cards == 0) {
            finishUpgrade(p, tile, low, to, kit, hand, kits);
            return;
        }
        int nonce = ++nonces;
        UP.put(p.getUUID(), new UpPending(nonce, tile.getLevel().dimension(), tile.getBlockPos(), low.id, to, kit, hand, kits, s.getTickCount()));
        MutableComponent body = Component.translatable("vault.draconicascension.confirm.up_moves", NumberFormat.full(n), cards, tierColours(low.key), tierColours(to))
                .append("\n");
        VaultData.Channel high = index(s).byKey(to);
        long have = high == null ? 0 : itemsOf(s, high);
        if (have > 0) body.append(Component.translatable("vault.draconicascension.confirm.up_merge", tierColours(to), NumberFormat.full(have))).append("\n");
        if (low.members.size() > (tile.partner() != null ? 2 : 1))
            body.append(Component.translatable("vault.draconicascension.confirm.up_others", tierColours(low.key))).append("\n");
        body.append(Component.translatable("vault.draconicascension.confirm.safe"));
        p.closeContainer();
        VaultNet.ask(p, nonce, Component.translatable("vault.draconicascension.confirm.up_title", RiftVaults.tierName(to.tier())), body);
    }

    /** Runs an upgrade: the kit replaces the block(s), then the items and cards move up. */
    static void finishUpgrade(ServerPlayer p, VaultTile tile, VaultData.Channel low, VaultKey to, boolean kit,
                                      net.minecraft.world.InteractionHand hand, int kits) {
        Component msg;
        if (kit) {
            if (!VaultKitItem.upgrade(p, tile, hand, kits)) return;
            msg = null;
        } else msg = Component.translatable("vault.draconicascension.msg.fusion_done", RiftVaults.tierName(to.tier()));
        if (low.members.isEmpty() && index(p.level().getServer()).channel(low.id) == null) {
            if (msg != null) Feedback.bar(p, Feedback.line(Feedback.Kind.DONE, msg));
            return;
        }
        Component moved = moveUp(p, low, to);
        if (moved != null) Feedback.chat(p, tile.getBlockState().getBlock().getName(), Feedback.line(Feedback.Kind.DONE, moved));
        else if (msg != null) Feedback.bar(p, Feedback.line(Feedback.Kind.DONE, msg));
        // a lower channel left empty with no vaults goes away, as when its last vault leaves
        leave(p.level().getServer(), low.id, "");
    }

    private static boolean answerUpgrade(ServerPlayer p, int nonce, boolean yes) {
        UpPending pend = UP.get(p.getUUID());
        if (pend == null || pend.nonce() != nonce) return false;
        UP.remove(p.getUUID());
        if (!yes) {
            tell(p, "cancelled");
            return true;
        }
        MinecraftServer s = p.level().getServer();
        if (!VaultLogic.confirmValid(pend.askedTick(), s.getTickCount())) {
            tell(p, "too_late");
            return true;
        }
        if (!p.level().dimension().equals(pend.dim()) || p.distanceToSqr(pend.pos().getCenter()) > 64
                || !(p.level().getBlockEntity(pend.pos()) instanceof VaultTile tile) || !p.level().isLoaded(pend.pos())) {
            tell(p, "moved_away");
            return true;
        }
        VaultData.Channel low = index(s).channel(pend.fromChannel());
        if (low == null || tile.key() == null) {
            tell(p, "changed_meanwhile");
            return true;
        }
        if (pend.kit() ? !pend.fromChannel().equals(tile.channelId()) : !pend.to().equals(tile.key())) {
            tell(p, "changed_meanwhile");
            return true;
        }
        if (!mayUse(p, low.key)) {
            tell(p, "no_access");
            return true;
        }
        finishUpgrade(p, tile, low, pend.to(), pend.kit(), pend.hand(), pend.kits());
        return true;
    }

    /** The player's answer: checked again (same vault, still there, in reach, still allowed, key still in hand). */
    static void answer(ServerPlayer p, int nonce, boolean yes) {
        if (answerUpgrade(p, nonce, yes)) return;
        Pending pend = PENDING.remove(p.getUUID());
        if (pend == null || pend.nonce() != nonce) return;
        if (!yes) {
            tell(p, "cancelled");
            return;
        }
        MinecraftServer s = p.level().getServer();
        if (!VaultLogic.confirmValid(pend.askedTick(), s.getTickCount())) {
            tell(p, "too_late");
            return;
        }
        if (!p.level().dimension().equals(pend.dim()) || p.distanceToSqr(pend.pos().getCenter()) > 64
                || !(p.level().getBlockEntity(pend.pos()) instanceof VaultTile tile) || !p.level().isLoaded(pend.pos())) {
            tell(p, "moved_away");
            return;
        }
        if (pend.fromChannel() != null && !pend.fromChannel().equals(tile.channelId())) {
            tell(p, "changed_meanwhile");
            return;
        }
        if (pend.via() == Via.KEY && ColourKeyItem.heldColour(p) != pend.colourInHand()) {
            tell(p, "key_gone");
            return;
        }
        VaultLogic.Change change = pend.to().scope() != tile.key().scope() || !java.util.Objects.equals(pend.to().owner(), tile.key().owner())
                ? VaultLogic.Change.SCOPE : VaultLogic.Change.COLOURS;
        String why = VaultLogic.refusal(change, true, mayUse(p, tile.key()), p.getUUID().equals(tile.owner()), op(p));
        if (why != null) {
            tell(p, why);
            return;
        }
        applyRekey(p, tile, pend.to());
    }

    /** Moves the vault: leave the old channel, join (or make) the new one. Items stay where they are. */
    static void applyRekey(ServerPlayer p, VaultTile tile, VaultKey to) {
        MinecraftServer s = p.level().getServer();
        VaultData.Channel target = obtain(s, to);
        boolean screenOpen = p.containerMenu instanceof VaultMenu m && m.tile() == tile;
        tile.moveTo(target);
        if (tile.getLevel() != null)
            tile.getLevel().playSound(null, tile.getBlockPos(), RiftVaults.SOUND_COLOUR.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.6F,
                    0.8F + 0.05F * to.c1());
        if (screenOpen) tile.open(p); // the old screen points at the old channel: open the new one in its place
        Feedback.bar(p, Feedback.Kind.DONE, "vault.draconicascension.msg.rekeyed", channelName(target), colours(to), scopeName(to.scope()));
        lowerTierHint(p, to);
    }

    /**
     * Run 2g: each tier is its own channel. When the same colours have items on a lower tier, the player is told how to
     * bring them: "Your Drake Red/Red/Blue has 840 items: upgrade a Drake vault to bring them." Null when none has.
     */
    static @org.jetbrains.annotations.Nullable Component lowerTierItems(MinecraftServer s, VaultKey key) {
        VaultData data = index(s);
        for (int t = key.tier() - 1; t >= 0; t--) {
            VaultData.Channel low = data.byKey(key.withTier(t));
            if (low == null) continue;
            long n = itemsOf(s, low);
            if (n > 0) return Component.translatable("vault.draconicascension.msg.lower_tier", RiftVaults.tierName(t), colours(key), NumberFormat.full(n));
        }
        return null;
    }

    static void lowerTierHint(ServerPlayer p, VaultKey key) {
        Component c = lowerTierItems(p.level().getServer(), key);
        if (c != null) Feedback.chat(p, Feedback.from("rift_vault"), Feedback.line(Feedback.Kind.NOTICE, c));
    }

    static void tell(ServerPlayer p, String code) {
        Feedback.bar(p, Feedback.Kind.NOTICE, "vault.draconicascension.msg." + code);
    }

    // ------------------------------------------------------------------ admin

    /**
     * Why an admin move of {@code ch} to {@code to} is refused, or null: "key_used" (another channel has the key) or
     * "cards" (its cards would not be allowed there: Public holds none, a lower tier has fewer card slots or is below a
     * stack card's tier). Run 2g: an admin move to Public refuses while the channel holds cards; take them out first.
     */
    static String moveRefusal(MinecraftServer s, VaultData.Channel ch, VaultKey to) {
        VaultData data = index(s);
        VaultData.Channel other = data.byKey(to);
        if (other != null && other != ch) return "key_used";
        VaultStorage st = storage(s, ch.id);
        if (st == null) return null;
        VaultCards.Card[] cards = st.cardKinds();
        int sockets = VaultCards.sockets(to.tier(), to.scope() == VaultKey.Scope.PUBLIC, VaultConfig.tuning().cardSlots());
        for (int i = 0; i < VaultLogic.MAX_CARDS; i++) {
            if (cards[i] == null && !st.cardLocked(i)) continue;
            if (i >= sockets) return "cards";
            if (cards[i] != null && cards[i].isStack() && cards[i].tier() > to.tier()) return "cards";
        }
        return null;
    }

    /** Re-keys a whole channel (admin). Refused when another channel has the key. Loaded vaults follow at once, the others when they load. */
    static boolean move(MinecraftServer s, VaultData.Channel ch, VaultKey to) {
        VaultData data = index(s);
        if (moveRefusal(s, ch, to) != null) return false;
        if (!data.rekey(ch, to)) return false;
        ch.ownerName = ownerName(s, to);
        data.changed();
        VaultStorage st = STORAGES.get(ch.id);
        if (st != null) fitSize(ch, st);
        Set<VaultTile> tiles = LOADED.get(ch.id);
        if (tiles != null) for (VaultTile t : List.copyOf(tiles)) t.followChannel(ch);
        return true;
    }

    static void logBroken(UUID id) {
        DraconicAscension.LOG.error("Rift Vault channel {} is locked: its file could not be read", id);
    }
}
