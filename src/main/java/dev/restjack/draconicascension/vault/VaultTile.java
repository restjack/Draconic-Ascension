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
import net.minecraft.nbt.NbtOps;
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
 * It also holds its owner (who placed it; pipes act as this player), side I/O, the export switch and the insert
 * whitelist. Breaking it drops a vault that keeps the key, the channel, the sides and the whitelist; the channel keeps
 * its items.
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
    private final int[] sides = new int[6];
    /** Off by default for Personal and Team vaults (run 2d, audit finding 6): a hopper under one can't empty it. */
    private boolean export = false;
    /** The insert whitelist as saved (decoded on use: it needs the level's registries). */
    private ListTag whitelistTag = new ListTag();
    private @Nullable List<ItemResource> whitelist;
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
        Arrays.fill(sides, VaultLogic.DEFAULT_MODE);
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

    public int[] sides() {
        return sides.clone();
    }

    public int sideMode(Direction side) {
        return VaultLogic.mode(sides[side.get3DDataValue()]);
    }

    public boolean export() {
        return export;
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
            export = exportDefault(key);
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

    /** Export's default: on for a Public vault, off for Personal and Team (run 2d, audit finding 6). */
    static boolean exportDefault(@Nullable VaultKey key) {
        return VaultLogic.exportDefault(key == null ? VaultKey.Scope.PUBLIC : key.scope());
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
     * Pipes may insert this item (the whitelist: empty lets everything in). It matches by item, never by components
     * (run 2d, audit finding 12): a whitelisted sword lets in every sword, worn or enchanted.
     */
    boolean whitelistAllows(ItemResource r) {
        List<ItemResource> wl = whitelist();
        return VaultLogic.whitelistAllows(wl.isEmpty(), onWhitelist(wl, r));
    }

    private static boolean onWhitelist(List<ItemResource> wl, ItemResource r) {
        for (ItemResource w : wl) if (w.getItem() == r.getItem()) return true;
        return false;
    }

    /**
     * The whitelist: bare items (no components), each once. An entry saved with components (before run 2d) loses them
     * here, so whitelist entries cost a few bytes each in the data sent to the screen (audit finding 4).
     */
    List<ItemResource> whitelist() {
        if (whitelist != null) return whitelist;
        if (whitelistTag.isEmpty()) return whitelist = List.of();
        if (level == null) return List.of();
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        List<ItemResource> out = new ArrayList<>();
        for (Tag t : whitelistTag) {
            ItemResource r = ItemResource.CODEC.parse(ops, t).result().orElse(null);
            if (r != null && !r.isEmpty() && !onWhitelist(out, r) && out.size() < VaultLogic.WHITELIST_MAX) out.add(ItemResource.of(r.getItem()));
        }
        return whitelist = List.copyOf(out);
    }

    /**
     * Sets whitelist entry {@code index} to {@code r}, or clears it (null). The menu has checked rule A and access. An
     * item already on the list is not added twice. Returns the status line's message.
     */
    Component setWhitelist(int index, @Nullable ItemResource r) {
        String k = "vault.draconicascension.msg.";
        if (level == null || index < 0 || index >= VaultLogic.WHITELIST_MAX) return Component.translatable(k + "busy");
        List<ItemResource> list = new ArrayList<>(whitelist());
        if (r != null) r = ItemResource.of(r.getItem());
        if (r != null && onWhitelist(list, r)) return Component.translatable(k + "whitelist_have", r.toStack(1).getHoverName());
        if (r == null) {
            if (index >= list.size()) return Component.translatable(k + "whitelist_empty");
            ItemResource gone = list.remove(index);
            writeWhitelist(list);
            return Component.translatable(k + "whitelist_removed", gone.toStack(1).getHoverName());
        }
        if (index < list.size()) list.set(index, r);
        else if (list.size() < VaultLogic.WHITELIST_MAX) list.add(r);
        else return Component.translatable(k + "whitelist_full", VaultLogic.WHITELIST_MAX);
        writeWhitelist(list);
        return Component.translatable(k + "whitelist_added", r.toStack(1).getHoverName(), list.size(), VaultLogic.WHITELIST_MAX);
    }

    private void writeWhitelist(List<ItemResource> list) {
        var ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        ListTag t = new ListTag();
        for (ItemResource r : list) ItemResource.CODEC.encodeStart(ops, r).result().ifPresent(t::add);
        whitelistTag = t;
        whitelist = null;
        afterChange();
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
                if (a < 0 || a >= 6) return null;
                sides[a] = VaultLogic.mode(b);
                afterChange();
                return Component.translatable(k + "side", Component.translatable("vault.draconicascension.side." + Direction.from3DDataValue(a).getName()),
                        Component.translatable("vault.draconicascension.mode." + VaultLogic.MODE_NAMES[sides[a]]));
            }
            case EXPORT -> {
                export = a != 0;
                afterChange();
                return Component.translatable(k + (export ? "export_on" : "export_off"));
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
        t.put("sides", new IntArrayTag(sides.clone()));
        t.putBoolean("export", export);
        if (!whitelistTag.isEmpty()) t.put("whitelist", whitelistTag.copy());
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
        int[] s = t.getIntArray("sides").orElse(new int[0]);
        for (int i = 0; i < 6; i++) sides[i] = i < s.length ? VaultLogic.mode(s[i]) : VaultLogic.DEFAULT_MODE;
        export = t.getBooleanOr("export", exportDefault(key));
        whitelistTag = t.getList("whitelist").map(ListTag::copy).orElseGet(ListTag::new);
        whitelist = null;
        channelName = t.getStringOr("name", "");
        if (!fromItem) {
            owner = uuid(t.getStringOr("owner", ""));
            ownerName = t.getStringOr("owner_name", "");
        }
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
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(RiftVaults.VAULT_DATA.get());
        if (d != null) readData(d.copyTag(), true);
    }
}
