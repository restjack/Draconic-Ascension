package dev.restjack.draconicascension.vault;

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
    /** Pinged vaults and the server tick their shimmer stops (run 2f). */
    private static final Map<VaultTile, Integer> PINGS = new HashMap<>();
    /** How long a ping shimmers, and how often it sends one shimmer. */
    static final int PING_TICKS = 200, PING_EVERY = 20;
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
        BROKEN.clear();
        LOADED.clear();
        CHANGED.clear();
        PENDING.clear();
        TEAM_NAMES.clear();
        VIEWERS.clear();
        PINGS.clear();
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
        fitSize(ch, st);
        return st;
    }

    public static boolean broken(UUID id) {
        return BROKEN.contains(id);
    }

    /** Slots = max(stored, the tier's config), multiplier from the tier; the channel and the storage only grow. */
    private static void fitSize(VaultData.Channel ch, VaultStorage st) {
        VaultConfig.Tuning u = VaultConfig.tuning();
        int slots = Math.max(VaultLogic.effectiveSlots(ch.slots, ch.tier, u.slots()), st.size());
        st.resize(slots, u.multiplier(ch.tier), u.channelBytes(), u.itemBytes());
        if (ch.slots != st.size()) {
            ch.slots = st.size();
            index.changed();
        }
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
        if (!PINGS.isEmpty() && s.getTickCount() % PING_EVERY == 0) {
            int now = s.getTickCount();
            PINGS.entrySet().removeIf(e -> e.getKey().isRemoved() || now >= e.getValue());
            for (VaultTile t : List.copyOf(PINGS.keySet())) t.lookEvent(VaultTile.EV_REMOTE);
        }
        if (!PENDING.isEmpty() && s.getTickCount() % 100 == 0)
            PENDING.values().removeIf(p -> !VaultLogic.confirmValid(p.askedTick, s.getTickCount()));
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

    /** The channel for a key, made (empty) when there is none yet. */
    static VaultData.Channel obtain(MinecraftServer s, VaultKey key, int tier) {
        VaultData data = index(s);
        VaultData.Channel ch = data.byKey(key);
        if (ch != null) return ch;
        VaultConfig.Tuning u = VaultConfig.tuning();
        return data.create(key, tier, u.slots(tier), ownerName(s, key), s.overworld().getGameTime());
    }

    /** A placed vault joins its channel: listed as a member, the channel's tier and size grow to the vault's. */
    static void join(MinecraftServer s, UUID id, String member, int tier) {
        VaultData data = index(s);
        VaultData.Channel ch = data.channel(id);
        if (ch == null) return;
        boolean dirty = ch.members.add(member);
        int t = VaultLogic.joinedTier(ch.tier, tier);
        if (t != ch.tier) {
            ch.tier = t;
            dirty = true;
        }
        int slots = VaultLogic.effectiveSlots(ch.slots, ch.tier, VaultConfig.tuning().slots());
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
            if (st != null && st.totalItems() == 0 && st.usedSlots() == 0) {
                st.kill();
                STORAGES.remove(id);
                data.remove(ch);
            }
        }
    }

    static void loaded(VaultTile tile, UUID id) {
        if (id != null) LOADED.computeIfAbsent(id, k -> new HashSet<>()).add(tile);
    }

    static void unloaded(VaultTile tile, UUID id) {
        if (id == null) return;
        Set<VaultTile> set = LOADED.get(id);
        if (set != null) {
            set.remove(tile);
            if (set.isEmpty()) LOADED.remove(id);
        }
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
     * ({@code hasPos} false): a stranger's base is not shown to everyone (Eli, 2026-12-05).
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
     * Ping: the vault shimmers for 10 s so it can be found. Only a vault of the player's own channel; the position is
     * never sent back. Returns the screen's message.
     */
    static Component ping(ServerPlayer p, UUID id, String member) {
        VaultData.Channel ch = index == null || id == null ? null : index.channel(id);
        if (ch == null || !ch.members.contains(member)) return Component.translatable("vault.draconicascension.msg.ping_gone");
        Set<VaultTile> tiles = LOADED.get(id);
        if (tiles != null) for (VaultTile t : tiles) if (t.getLevel() != null && t.member().equals(member)) {
            PINGS.put(t, server.getTickCount() + PING_TICKS);
            t.lookEvent(VaultTile.EV_REMOTE);
            return Component.translatable("vault.draconicascension.msg.ping");
        }
        return Component.translatable("vault.draconicascension.msg.ping_unloaded");
    }

    /**
     * The channel was opened away from its vaults (the Rift Tablet, part 2): every loaded vault of it shimmers. The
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
                    channelName(old), VaultLogic.num(oldItems))).append("\n");
        if (target != null && newItems > 0)
            body.append(Component.translatable("vault.draconicascension.confirm.join", channelName(target), VaultLogic.num(newItems))).append("\n");
        body.append(Component.translatable("vault.draconicascension.confirm.safe"));
        p.closeContainer();
        VaultNet.ask(p, nonce, Component.translatable("vault.draconicascension.confirm.title", colours(to), scopeName(to.scope())), body);
    }

    private static long itemsOf(MinecraftServer s, VaultData.Channel ch) {
        VaultStorage st = storage(s, ch.id);
        return st != null ? st.totalItems() : ch.items;
    }

    /** The player's answer: checked again (same vault, still there, in reach, still allowed, key still in hand). */
    static void answer(ServerPlayer p, int nonce, boolean yes) {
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
        VaultData.Channel target = obtain(s, to, tile.tier());
        boolean screenOpen = p.containerMenu instanceof VaultMenu m && m.tile() == tile;
        tile.moveTo(target);
        if (tile.getLevel() != null)
            tile.getLevel().playSound(null, tile.getBlockPos(), RiftVaults.SOUND_COLOUR.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.6F,
                    0.8F + 0.05F * to.c1());
        if (screenOpen) tile.open(p); // the old screen points at the old channel: open the new one in its place
        p.sendOverlayMessage(Component.translatable("vault.draconicascension.msg.rekeyed", channelName(target), colours(to), scopeName(to.scope()))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    static void tell(ServerPlayer p, String code) {
        p.sendOverlayMessage(Component.translatable("vault.draconicascension.msg." + code).withStyle(ChatFormatting.GOLD));
    }

    // ------------------------------------------------------------------ admin

    /** Re-keys a whole channel (admin). Refused when another channel has the key. Loaded vaults follow at once, the others when they load. */
    static boolean move(MinecraftServer s, VaultData.Channel ch, VaultKey to) {
        VaultData data = index(s);
        if (!data.rekey(ch, to)) return false;
        ch.ownerName = ownerName(s, to);
        data.changed();
        Set<VaultTile> tiles = LOADED.get(ch.id);
        if (tiles != null) for (VaultTile t : List.copyOf(tiles)) t.followChannel(ch);
        return true;
    }

    static void logBroken(UUID id) {
        DraconicAscension.LOG.error("Rift Vault channel {} is locked: its file could not be read", id);
    }
}
