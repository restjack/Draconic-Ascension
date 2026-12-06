package dev.restjack.draconicascension.vault;

import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.IInteractTile;
import dev.restjack.draconicascension.rift.RiftTeams;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * A placed Rift Vault (job 19). It holds a key, never items: the items are in its channel's {@link VaultStorage}.
 * It also holds its owner (who placed it; pipes act as this player), side I/O and the pipe filter. Run 2f: the sides
 * are saved relative to the latch ({@link VaultSides}: Front, Back, Left, Right, Top, Bottom), the export switch is
 * gone (the sides alone decide) and the insert whitelist became an Allow/Block {@link VaultFilter}; older saves are
 * migrated when read. Breaking it drops a vault that keeps the key, the channel, the sides, the filter and its anvil
 * name; the channel keeps its items.
 * <p>
 * Membership: it joins its channel when placed or loaded, and leaves it only in {@link #preRemoveSideEffects} (not in
 * setRemoved, which a chunk unload also calls). Any re-key invalidates its capabilities, so pipes look again.
 */
public class VaultTile extends TileBCore implements IInteractTile {
    private final int tier;
    private @Nullable VaultKey key;
    private @Nullable UUID channelId;
    private @Nullable UUID owner;
    private String ownerName = "";
    /** Side modes by relative side ({@link VaultSides}: Front, Back, Left, Right, Top, Bottom). */
    private final int[] sides = new int[VaultSides.COUNT];
    /** The pipe filter (run 2f). */
    private VaultFilter filter = VaultFilter.EMPTY;
    /** The vault's own name, from an anvil (shown in the "Vaults on this channel" list). */
    private String vaultName = "";
    /** The channel's name, kept for the client (Jade, item tooltip). */
    private String channelName = "";
    private int comparator = -1;
    private boolean attached;
    private long accessTick = -1;
    private boolean accessOk;
    private final VaultSideHandler[] handlers = new VaultSideHandler[7];

    /** Block events for the look (run 2b). */
    static final int EV_LID = 1, EV_VIEWERS = 2, EV_BURST = 3, EV_REMOTE = 4;
    /** Server: screens opened at this vault (they open its lid). */
    private int openers;
    // client: the look's state, from block events and the update tag
    private boolean lidOpen;
    private float lidFrom;
    private long lidAt = Long.MIN_VALUE / 2, burstAt = Long.MIN_VALUE / 2, remoteAt = Long.MIN_VALUE / 2;
    private int viewers;

    public VaultTile(BlockPos pos, BlockState state) {
        super(RiftVaults.TILE.get(), pos, state);
        tier = state.getBlock() instanceof VaultBlock b ? b.tier : VaultLogic.DRAKE;
        Arrays.fill(sides, VaultLogic.defaultMode(VaultKey.Scope.PERSONAL));
    }

    public int tier() {
        return tier;
    }

    public @Nullable VaultKey key() {
        return key;
    }

    public @Nullable UUID channelId() {
        return channelId;
    }

    public @Nullable UUID owner() {
        return owner;
    }

    public String ownerName() {
        return ownerName;
    }

    /** Side modes by relative side ({@link VaultSides}). */
    public int[] sides() {
        return sides.clone();
    }

    /** The latch's side (the block's facing) as a 3D data value. */
    public int facing() {
        BlockState st = getBlockState();
        return st.hasProperty(VaultBlock.FACING) ? st.getValue(VaultBlock.FACING).get3DDataValue() : VaultSides.NORTH;
    }

    /** The mode of a world side. */
    public int sideMode(Direction side) {
        return VaultLogic.mode(sides[VaultSides.relative(side.get3DDataValue(), facing())]);
    }

    public VaultFilter filter() {
        return filter;
    }

    public String vaultName() {
        return vaultName;
    }

    public String channelName() {
        return channelName;
    }

    private @Nullable MinecraftServer server() {
        return level instanceof ServerLevel sl ? sl.getServer() : null;
    }

    String member() {
        return VaultNetwork.member(level, worldPosition);
    }

    // ------------------------------------------------------------------ channel membership

    @Override
    public void onLoad() {
        super.onLoad();
        attach();
    }

    /** An Upgrade Kit replaced the block: take the old vault's settings and join the channel at the new tier. */
    void upgradedFrom(CompoundTag data) {
        readData(data, false);
        attach();
        afterChange();
    }

    /** Server: find the channel (by id; by key if it is gone), take its current key, join it. */
    private void attach() {
        MinecraftServer s = server();
        if (s == null || key == null || isRemoved()) return;
        VaultData data = VaultNetwork.index(s);
        VaultData.Channel ch = channelId == null ? null : data.channel(channelId);
        if (ch == null) ch = VaultNetwork.obtain(s, key, tier);
        else if (!ch.key.equals(key)) key = ch.key; // re-keyed by an op while this vault was unloaded
        if (attached && channelId != null && !channelId.equals(ch.id)) VaultNetwork.unloaded(this, channelId);
        channelId = ch.id;
        channelName = ch.name;
        VaultNetwork.join(s, ch.id, member(), tier);
        VaultNetwork.loaded(this, ch.id);
        attached = true;
        setChanged();
    }

    /** Placed by a player: they own it. A fresh vault (no key on the item) starts on their Personal white channel. */
    void placedBy(@Nullable Player placer) {
        if (placer != null) {
            owner = placer.getUUID();
            ownerName = placer.getGameProfile().name();
        }
        if (key == null) {
            key = owner != null ? new VaultKey(VaultKey.Scope.PERSONAL, owner, 0, 0, 0) : VaultKey.ofPublic(0, 0, 0);
            channelId = null;
            System.arraycopy(VaultSides.defaults(key.scope()), 0, sides, 0, VaultSides.COUNT);
        }
        attach();
        afterChange();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        MinecraftServer s = server();
        if (s != null && attached && channelId != null) {
            VaultNetwork.unloaded(this, channelId);
            VaultNetwork.leave(s, channelId, member());
            attached = false;
        }
        super.preRemoveSideEffects(pos, state);
    }

    /** Server only (run 2d, audit finding 10): in singleplayer the client's copy must not touch the server's lists. */
    @Override
    public void setRemoved() {
        if (level instanceof ServerLevel && channelId != null) VaultNetwork.unloaded(this, channelId);
        super.setRemoved();
    }

    @Override
    public void onChunkUnloaded() {
        if (level instanceof ServerLevel && channelId != null) VaultNetwork.unloaded(this, channelId);
        super.onChunkUnloaded();
    }

    /** Re-key: this vault leaves its channel and joins {@code target}. No items move. */
    void moveTo(VaultData.Channel target) {
        MinecraftServer s = server();
        if (s == null) return;
        if (target.id.equals(channelId)) {
            key = target.key;
            afterChange();
            return;
        }
        String m = member();
        if (channelId != null) {
            VaultNetwork.unloaded(this, channelId);
            VaultNetwork.leave(s, channelId, m);
        }
        channelId = target.id;
        key = target.key;
        channelName = target.name;
        VaultNetwork.join(s, target.id, m, tier);
        VaultNetwork.loaded(this, target.id);
        attached = true;
        afterChange();
    }

    /** An op re-keyed this vault's channel: follow it. */
    void followChannel(VaultData.Channel ch) {
        key = ch.key;
        channelName = ch.name;
        afterChange();
    }

    /** The channel was renamed. */
    void renamed(String name) {
        channelName = name;
        afterChange();
    }

    /** Saved, sent to clients, pipes look again, comparator rechecked. */
    private void afterChange() {
        setChanged();
        accessTick = -1;
        if (level != null) {
            level.invalidateCapabilities(worldPosition);
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        updateComparator();
    }

    // ------------------------------------------------------------------ comparator and automation

    /** Comparator: share of the channel's slots in use. */
    public int comparator() {
        if (comparator < 0) comparator = computeComparator();
        return comparator;
    }

    private int computeComparator() {
        MinecraftServer s = server();
        VaultStorage st = s == null ? null : VaultNetwork.storage(s, channelId);
        return st == null ? 0 : VaultLogic.comparator(st.usedSlots(), st.size());
    }

    void updateComparator() {
        if (level == null || level.isClientSide()) return;
        int v = computeComparator();
        if (v != comparator) {
            comparator = v;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /** The handler pipes get on {@code side} (null: read only, for mods that look without a side). Null on the client. */
    public @Nullable ResourceHandler<ItemResource> handler(@Nullable Direction side) {
        if (level == null || level.isClientSide()) return null;
        int i = side == null ? 6 : side.get3DDataValue();
        if (handlers[i] == null) handlers[i] = new VaultSideHandler(this, side);
        return handlers[i];
    }

    /**
     * The storage pipes may use: none when removed, or when the vault's owner may not use the key (the team-leave rule:
     * pipes act as the owner). Checked once a tick.
     */
    @Nullable VaultStorage storageForAutomation() {
        MinecraftServer s = server();
        if (s == null || isRemoved() || channelId == null || key == null) return null;
        long now = level.getGameTime();
        if (now != accessTick) {
            accessTick = now;
            accessOk = VaultNetwork.ownerMayUse(s, owner, key);
        }
        return accessOk ? VaultNetwork.storage(s, channelId) : null;
    }

    /**
     * Pipes may insert this item: the filter (run 2f) by item id, tag or mod. It never looks at components: a listed
     * sword lets in every sword, worn or enchanted (run 2d, audit finding 12).
     */
    boolean filterAllows(ItemResource r) {
        if (filter.isEmpty()) return true;
        var id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(r.getItem());
        Iterable<String> tags = filter.usesTags() ? r.typeHolder().tags().map(t -> t.location().toString()).toList() : List.of();
        return filter.allows(id.toString(), id.getNamespace(), tags);
    }

    /** A new filter from the screen; the menu has checked rule A and access. Saved, sent, pipes look again. */
    void setFilter(VaultFilter f) {
        filter = f == null ? VaultFilter.EMPTY : f;
        afterChange();
    }

    /** Paste: sides and filter copied from another vault (never colours, scope or name). */
    void paste(int[] relSides, VaultFilter f) {
        int[] c = VaultSides.clean(relSides);
        System.arraycopy(c, 0, sides, 0, VaultSides.COUNT);
        setFilter(f);
    }

    /** Reset to defaults: sides by scope, an empty Allow filter. Colours, scope, name, items (and, later, cards) stay. */
    void resetSettings() {
        System.arraycopy(VaultSides.defaults(key == null ? VaultKey.Scope.PERSONAL : key.scope()), 0, sides, 0, VaultSides.COUNT);
        setFilter(VaultFilter.EMPTY);
    }

    // ------------------------------------------------------------------ the look (run 2b): lid, viewers, burst, remote shimmer

    /** Server: a screen was opened at this vault. The first one opens the lid, with the open sound and the rift whoosh. */
    void viewerOpened() {
        if (level == null || level.isClientSide() || isRemoved()) return;
        if (openers++ == 0) {
            level.playSound(null, worldPosition, RiftVaults.SOUND_OPEN.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.5F, 0.75F);
            level.playSound(null, worldPosition, RiftVaults.SOUND_WHOOSH.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.25F, 0.6F);
        }
        level.blockEvent(worldPosition, getBlockState().getBlock(), EV_LID, openers);
    }

    /** Server: a screen opened here closed. The last one closes the lid, with a thunk and a soft crystal ring. */
    void viewerClosed() {
        if (level == null || level.isClientSide() || isRemoved() || openers <= 0) return;
        if (--openers == 0) {
            level.playSound(null, worldPosition, RiftVaults.SOUND_CLOSE.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.5F, 0.7F);
            level.playSound(null, worldPosition, RiftVaults.SOUND_CHIME.get(), net.minecraft.sounds.SoundSource.BLOCKS, 0.4F, 0.6F);
        }
        level.blockEvent(worldPosition, getBlockState().getBlock(), EV_LID, openers);
    }

    /** Server: how many screens are open on this vault's channel changed (the inlays pulse for the others). */
    void viewersChanged(int n) {
        if (level != null && !level.isClientSide() && !isRemoved()) level.blockEvent(worldPosition, getBlockState().getBlock(), EV_VIEWERS, n);
    }

    /** Server: shimmer at this vault (its channel was opened from afar), or the kit burst. */
    void lookEvent(int event) {
        if (level != null && !level.isClientSide() && !isRemoved()) level.blockEvent(worldPosition, getBlockState().getBlock(), event, 0);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id < EV_LID || id > EV_REMOTE) return super.triggerEvent(id, param);
        if (level != null && level.isClientSide()) {
            long now = level.getGameTime();
            switch (id) {
                case EV_LID -> setLid(param > 0, now);
                case EV_VIEWERS -> viewers = Math.max(0, param);
                case EV_BURST -> {
                    burstAt = now;
                    VaultEffects.burst(level, worldPosition, tier);
                }
                default -> {
                    remoteAt = now;
                    VaultEffects.shimmer(level, worldPosition, tier);
                }
            }
        }
        return true;
    }

    private void setLid(boolean open, long now) {
        if (open == lidOpen) return;
        lidFrom = VaultLogic.lid(lidOpen, lidFrom, VaultLogic.since(now, lidAt, 0));
        lidAt = now;
        lidOpen = open;
    }

    /**
     * Client: the lid's openness (0-1) at game time {@code now} plus {@code partial}, the kit burst included. The times
     * are subtracted in long first (run 2d, audit finding 11): a float of a big game time is off by whole ticks.
     */
    public float lidOpenness(long now, float partial) {
        return Math.max(VaultLogic.lid(lidOpen, lidFrom, VaultLogic.since(now, lidAt, partial)), VaultLogic.burst(VaultLogic.since(now, burstAt, partial)));
    }

    /** Client: screens open on this vault's channel (anywhere). */
    public int viewers() {
        return viewers;
    }

    /** Client: ticks since the last remote-open shimmer. */
    public float sinceRemote(long now, float partial) {
        return VaultLogic.since(now, remoteAt, partial);
    }

    // ------------------------------------------------------------------ interaction

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        open(sp);
        return InteractionResult.CONSUME;
    }

    /** Opens the screen at the vault (rule A: atBlock). */
    void open(ServerPlayer p) {
        MinecraftServer s = p.level().getServer();
        if (key == null || channelId == null) attach();
        if (key == null || channelId == null) return;
        if (!VaultNetwork.mayUse(p, key)) {
            p.level().playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.CHEST_LOCKED, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 1F);
            p.sendOverlayMessage(Component.translatable("vault.draconicascension.msg.locked." + key.scope().id(),
                    VaultNetwork.ownerName(s, key)).withStyle(ChatFormatting.RED));
            return;
        }
        VaultStorage st = VaultNetwork.storage(s, channelId);
        if (st == null) {
            p.sendOverlayMessage(Component.translatable("vault.draconicascension.msg.broken").withStyle(ChatFormatting.RED));
            return;
        }
        VaultData.Channel ch = VaultNetwork.index(s).channel(channelId);
        int chTier = ch != null ? ch.tier : tier;
        VaultMenu.View view = VaultMenu.view(p, st, this, chTier);
        Component title = VaultNetwork.channelName(ch);
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new VaultMenu(id, inv, st, this, true, chTier), title),
                buf -> VaultMenu.writeOpenData(buf, st, this, true, chTier, view));
    }

    /** Right-click on the top with a colour key: inlay {@code inlay} (0-2) takes {@code colour}. */
    void colourFromKey(ServerPlayer p, int inlay, int colour) {
        if (key == null) return;
        String why = VaultLogic.refusal(VaultLogic.Change.COLOURS, true, VaultNetwork.mayUse(p, key), p.getUUID().equals(owner), VaultNetwork.op(p));
        if (why != null) {
            VaultNetwork.tell(p, why);
            return;
        }
        if (key.colour(inlay) == colour) {
            VaultNetwork.tell(p, "same_key");
            return;
        }
        VaultNetwork.requestRekey(p, this, key.withColour(inlay, colour), VaultNetwork.Via.KEY, colour);
    }

    /**
     * A settings change from the screen; the menu has already checked rule A, access and ownership. Returns the status
     * line's message, or null when a confirm step or the re-key itself answers.
     */
    @Nullable Component change(ServerPlayer p, VaultLogic.Change kind, int a, int b, String name) {
        MinecraftServer s = p.level().getServer();
        String k = "vault.draconicascension.msg.";
        switch (kind) {
            case SIDE -> {
                if (a < 0 || a >= VaultSides.COUNT) return null;
                sides[a] = VaultLogic.mode(b);
                afterChange();
                return Component.translatable(k + "side", Component.translatable("vault.draconicascension.side." + VaultSides.NAMES[a]),
                        Component.translatable("vault.draconicascension.mode." + VaultLogic.MODE_NAMES[sides[a]]));
            }
            case NAME -> {
                String clean = cleanName(name);
                VaultData.Channel ch = VaultNetwork.index(s).channel(channelId);
                if (ch == null) return Component.translatable(k + "broken");
                ch.name = clean;
                VaultNetwork.index(s).changed();
                VaultNetwork.renamed(ch);
                return clean.isEmpty() ? Component.translatable(k + "name_cleared") : Component.translatable(k + "named", clean);
            }
            case COLOURS -> {
                if (a < 0 || a > 2 || !VaultKey.validColour(b) || key == null) return null;
                if (key.colour(a) == b) return null;
                VaultNetwork.requestRekey(p, this, key.withColour(a, b), VaultNetwork.Via.SCREEN, -1);
                return null;
            }
            case SCOPE -> {
                if (key == null) return null;
                VaultKey.Scope scope = VaultKey.Scope.of(a);
                UUID who = owner != null ? owner : p.getUUID();
                VaultKey to;
                if (scope == VaultKey.Scope.TEAM) {
                    RiftTeams.Team team = RiftTeams.of(s, who);
                    if (team == null) return Component.translatable(k + "no_team");
                    VaultNetwork.teamName(team.id(), team.name());
                    to = key.withScope(scope, team.id());
                } else to = key.withScope(scope, who);
                if (to.equals(key)) return null;
                VaultNetwork.requestRekey(p, this, to, VaultNetwork.Via.SCREEN, -1);
                return null;
            }
            case TAKE_OVER -> {
                if (key == null || key.scope() != VaultKey.Scope.TEAM) return Component.translatable(k + "no_take_over");
                boolean inTeam = RiftTeams.inTeam(s, p.getUUID(), key.owner());
                boolean ownerIn = VaultNetwork.ownerMayUse(s, owner, key);
                if (!VaultLogic.mayTakeOver(key.scope(), inTeam, ownerIn, p.getUUID().equals(owner))) return Component.translatable(k + "no_take_over");
                owner = p.getUUID();
                ownerName = p.getGameProfile().name();
                afterChange();
                return Component.translatable(k + "took_over");
            }
            default -> {
                return null;
            }
        }
    }

    /** All three inlays at once from the settings page (one re-key, so the screen opens again only once). */
    @Nullable Component rekeyColours(ServerPlayer p, int[] c) {
        if (key == null || c == null || c.length != 3) return null;
        VaultKey to = key;
        for (int i = 0; i < 3; i++) {
            if (!VaultKey.validColour(c[i])) return null;
            to = to.withColour(i, c[i]);
        }
        if (to.equals(key)) return null;
        VaultNetwork.requestRekey(p, this, to, VaultNetwork.Via.SCREEN, -1);
        return null;
    }

    /** A channel name: printable, no formatting codes, at most 32 characters. */
    static String cleanName(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (char c : s.toCharArray()) if (c >= ' ' && c != '§' && c != 127) b.append(c);
        String t = b.toString().trim();
        return t.length() > VaultMenu.NAME_MAX ? t.substring(0, VaultMenu.NAME_MAX) : t;
    }

    // ------------------------------------------------------------------ save, sync and the item

    private HolderLookup.Provider registries() {
        return level != null ? level.registryAccess() : null;
    }

    /** The vault's settings; {@code forItem} leaves out the owner (whoever places it owns it). */
    CompoundTag data(boolean forItem) {
        CompoundTag t = new CompoundTag();
        if (key != null) t.putString("key", key.asString());
        if (channelId != null) t.putString("channel", channelId.toString());
        // run 2f: sides by relative side (Front, Back, Left, Right, Top, Bottom); "sides" and "export" are the old format
        t.put("rsides", new IntArrayTag(sides.clone()));
        if (!filter.isEmpty()) t.put("filter", filterTag(filter));
        if (!vaultName.isEmpty()) t.putString("vault_name", vaultName);
        if (!channelName.isEmpty()) t.putString("name", channelName);
        t.putInt("tier", tier);
        if (!forItem) {
            if (owner != null) t.putString("owner", owner.toString());
            t.putString("owner_name", ownerName);
        }
        return t;
    }

    void readData(CompoundTag t, boolean fromItem) {
        VaultKey k = VaultKey.parse(t.getStringOr("key", ""));
        if (k != null) key = k;
        channelId = uuid(t.getStringOr("channel", ""));
        VaultKey.Scope scope = key == null ? VaultKey.Scope.PERSONAL : key.scope();
        int[] rel = t.getIntArray("rsides").orElse(null);
        int[] side;
        if (rel != null) side = VaultSides.clean(rel);
        else if (t.contains("sides"))
            side = VaultSides.migrate(t.getIntArray("sides").orElse(new int[0]), t.getBooleanOr("export", VaultLogic.oldExportDefault(scope)), facing());
        else side = VaultSides.defaults(scope);
        System.arraycopy(side, 0, sides, 0, VaultSides.COUNT);
        if (t.contains("filter")) filter = readFilter(t.getCompoundOrEmpty("filter"));
        else if (t.contains("whitelist")) filter = VaultFilter.fromWhitelist(whitelistIds(t.getList("whitelist").orElseGet(ListTag::new)));
        else filter = VaultFilter.EMPTY;
        vaultName = t.getStringOr("vault_name", vaultName);
        channelName = t.getStringOr("name", "");
        if (!fromItem) {
            owner = uuid(t.getStringOr("owner", ""));
            ownerName = t.getStringOr("owner_name", "");
        }
    }

    static CompoundTag filterTag(VaultFilter f) {
        CompoundTag t = new CompoundTag();
        t.putBoolean("block", f.block);
        ListTag items = new ListTag();
        for (String id : f.items) items.add(net.minecraft.nbt.StringTag.valueOf(id));
        t.put("items", items);
        ListTag chips = new ListTag();
        for (String c : f.chips) chips.add(net.minecraft.nbt.StringTag.valueOf(c));
        t.put("chips", chips);
        return t;
    }

    static VaultFilter readFilter(CompoundTag t) {
        List<String> items = new ArrayList<>(), chips = new ArrayList<>();
        for (Tag e : t.getList("items").orElseGet(ListTag::new)) e.asString().ifPresent(items::add);
        for (Tag e : t.getList("chips").orElseGet(ListTag::new)) e.asString().ifPresent(chips::add);
        return new VaultFilter(t.getBooleanOr("block", false), items, chips);
    }

    /**
     * The item ids of a whitelist saved before run 2f (ItemResource entries: a compound with an "id", or a bare id
     * string). No registry is needed: an id whose mod is gone stays on the list and matches nothing.
     */
    static List<String> whitelistIds(ListTag list) {
        List<String> out = new ArrayList<>();
        for (Tag e : list) {
            String id = e instanceof CompoundTag c ? c.getStringOr("id", "") : e.asString().orElse("");
            if (!id.isEmpty()) out.add(id);
        }
        return out;
    }

    static @Nullable UUID uuid(String s) {
        if (s == null || s.isEmpty()) return null;
        try {
            return UUID.fromString(s);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("rv", data(false));
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("rv").ifPresent(t -> readData(t, false));
        // the look's live state, only ever in the update tag (never saved)
        if (level != null && level.isClientSide() && tag.contains("rv_live")) {
            int[] live = tag.getIntArray("rv_live").orElse(new int[2]);
            if (live.length >= 2) {
                setLid(live[0] > 0, level.getGameTime());
                viewers = Math.max(0, live[1]);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider provider) {
        CompoundTag t = super.getUpdateTag(provider);
        t.putIntArray("rv_live", new int[]{openers, channelId == null ? 0 : VaultNetwork.viewers(channelId)});
        return t;
    }

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component (collectImplicitComponents)
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (key != null) components.set(RiftVaults.VAULT_DATA.get(), CustomData.of(data(true)));
        if (!vaultName.isEmpty()) components.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal(vaultName));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        Component custom = components.get(net.minecraft.core.component.DataComponents.CUSTOM_NAME);
        if (custom != null) vaultName = cleanName(custom.getString());
        CustomData d = components.get(RiftVaults.VAULT_DATA.get());
        if (d != null) readData(d.copyTag(), true);
    }
}
