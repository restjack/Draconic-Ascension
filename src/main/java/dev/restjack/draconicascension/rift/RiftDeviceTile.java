package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.UiSounds;
import com.brandon3055.brandonscore.blocks.TileBCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.List;
import java.util.UUID;

/**
 * #107: the Rift Meter merged into the Monitor. This tile only lives until its chunk loads: {@code LoadMigrations} swaps
 * the block for a Monitor and {@link #handOver} gives the Monitor its channel, alarms, redstone and owner. The rest of
 * this class is the Meter as it was, so an old save still loads it.
 * <p>
 * The Rift Meter (#38): flow, store and crystal count, comparator out, plus the alarm (#37, it replaced the Rift Alarm):
 * redstone and an optional bell when the channel store runs low, a member goes offline, no source is left or the flow
 * drops below a set amount. The Relay and Alarm blocks of the first 1.4.0 builds load as Meters.
 */
public class RiftDeviceTile extends TileBCore implements RiftNode, com.brandon3055.brandonscore.lib.IInteractTile, com.brandon3055.brandonscore.lib.ITilePlaceListener, dev.restjack.draconicascension.team.Owned,
        dev.restjack.draconicascension.LoadMigrations.HandsOver {
    private UUID channel, owner;
    private String ownerName = "";
    private int redstone = RiftLogic.RS_IGNORE, cmpMode;
    private int lowPct = RiftConfig.get().alarmDefaultPct();
    /** Alarm off by default on a new Meter: each condition is switched on in the screen. Flow below: 0 = off. */
    private boolean sound, rsOut = true, onOffline, onSource;
    private long flowBelow;

    private boolean online, alarming;
    private String status = "no_channel";
    private int timer, beep;

    public RiftDeviceTile(BlockPos pos, BlockState state) {
        super(RiftContent.DEVICE_TILE.get(), pos, state);
        timer = Math.floorMod(pos.hashCode(), 20);
    }

    public int kind() {
        return RiftLogic.KIND_METER;
    }

    @Override public UUID riftChannel() { return channel; }
    @Override public UUID riftOwner() { return owner; }

    // issue #14: the shared owner model (settings: RiftUi.canEdit, which adds channel managers)
    @Override public UUID accessOwner() { return owner; }
    @Override public String accessOwnerName() { return ownerName; }
    @Override public boolean allowsEdit(ServerPlayer p) { return RiftUi.canEdit(this, p); }
    @Override public int riftKind() { return kind(); }
    @Override public int riftTier() { return 0; }
    @Override public int riftMode() { return 0; }
    @Override public boolean riftOnline() { return online; }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl) || ++timer < 20) return;
        timer = 0;
        RiftEngine eng = RiftEngine.INSTANCE;
        RiftChannel ch = eng.channel(channel);
        boolean was = online;
        String wasStatus = status;
        RiftChannel.Member m = ch == null ? null : ch.members.get(RiftChannel.key(sl.dimension().identifier().toString(), worldPosition.asLong()));
        RiftLogic.Role r = eng.role(ch, owner);
        boolean access = r.view;
        if (channel == null) status = "no_channel";
        else if (ch == null) status = "channel_gone";
        else if (!access) status = "no_access";
        else if (m != null && !m.enabled) status = "disabled";
        else if (!RiftLogic.redstoneAllows(redstone, sl.hasNeighborSignal(worldPosition))) status = "redstone";
        else status = "running";
        online = status.equals("running");
        if (ch != null && m == null && channel != null) RiftMembers.join(this, sl, null);
        if (m != null) {
            m.lastSeen = sl.getGameTime();
            m.kind = RiftLogic.KIND_METER; // a Relay / Alarm of the first builds, now a Meter
        }
        if (was != online && ch != null) {
            if (online) eng.cameOnline(ch, sl, worldPosition);
            else eng.wentOffline(ch, sl, worldPosition);
        }
        boolean al = online && alarmNow(ch);
        if (al != alarming) {
            alarming = al;
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
            updateBlock();
        }
        if (alarming && sound && ++beep % (UiSounds.ALARM_GAP_TICKS / 20) == 0) UiSounds.alarmAt(sl, worldPosition); // #140: the one alarm bell
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        if (was != online || !status.equals(wasStatus)) updateBlock(); // the Draconic HUD reads the client copy
    }

    /** #37: channel store below the threshold, a member offline, no source left, or the flow below the set amount. */
    private boolean alarmNow(RiftChannel ch) {
        long[] st = RiftEngine.INSTANCE.store(ch.id);
        if (lowPct > 0 && RiftLogic.belowPct(st[0], st[1], lowPct)) return true;
        if (flowBelow > 0 && ch.flowOut < flowBelow) return true;
        if (onSource && !ch.hadSource && ch.members.size() > 1) return true;
        if (onOffline) {
            int loaded = 0;
            for (RiftNode n : RiftEngine.INSTANCE.loaded(ch.id)) if (n.riftOnline()) loaded++;
            return loaded < ch.members.size();
        }
        return false;
    }

    public int signal() {
        return RiftLogic.alarmSignal(RiftLogic.alarmOutput(rsOut), alarming); // #148: the shared redstone output
    }

    public int comparator() {
        RiftChannel ch = RiftEngine.INSTANCE.channel(channel);
        if (ch == null) return 0;
        return switch (cmpMode) {
            case 1 -> ch.flowOut <= 0 ? 0 : RiftLogic.clamp(1 + (int) (Math.log10(ch.flowOut) * 14 / 9), 1, 15);
            case 2 -> RiftLogic.comparator(onlineCount(ch), Math.max(1, ch.members.size()));
            default -> {
                long[] s = RiftEngine.INSTANCE.store(ch.id);
                yield RiftLogic.comparator(s[0], s[1]);
            }
        };
    }

    static int onlineCount(RiftChannel ch) {
        int n = 0;
        for (RiftNode x : RiftEngine.INSTANCE.loaded(ch.id)) if (x.riftOnline()) n++;
        return n;
    }

    // ------------------------------------------------------------------ lifecycle

    private ServerPlayer placer;

    @Override
    public void onTilePlaced(BlockPlaceContext context, BlockState state) {
        if (context.getPlayer() != null) {
            owner = context.getPlayer().getUUID();
            ownerName = context.getPlayer().getGameProfile().name();
            if (context.getPlayer() instanceof ServerPlayer sp) placer = sp;
        }
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl && !(getBlockState().getBlock() instanceof RiftDeviceBlock)) {
            // A Rift Cell from a pre-rework save: the block id now aliases to a Wyvern Compact Core, but the saved block
            // entity is still this type. Swap in a real core (outside chunk loading) that keeps the Cell's energy,
            // channel and owner, and drop the Cell's old member entry (audit #12).
            sl.getServer().execute(this::becomeCore);
            return;
        }
        if (level instanceof ServerLevel && channel != null) RiftEngine.INSTANCE.index(this, channel);
        // #107: a Meter placed after its chunk loaded (a command, a structure) becomes a Monitor at once too
        if (level instanceof ServerLevel sl) sl.getServer().execute(() -> {
            if (!isRemoved() && sl.getBlockEntity(worldPosition) == this) dev.restjack.draconicascension.LoadMigrations.convertNow(sl, worldPosition);
        });
    }

    /**
     * #107: what the Monitor that replaces this Meter keeps, in the Meter's own keys ("rd_set" as saved, plus the owner).
     * The Monitor reads them ({@code TileCoreMonitor.takeOver}). Leaving the channel's member list happens after this,
     * in {@link #preRemoveSideEffects} (a Monitor watches a channel; it is not a member).
     */
    @Override
    public CompoundTag handOver() {
        CompoundTag t = new CompoundTag();
        t.put("rd_set", settingsTag());
        if (owner != null) t.putString("rd_owner", owner.toString());
        t.putString("rd_owner_name", ownerName);
        return t;
    }

    /** Removed by anything (player, explosion, /setblock, machines; not chunk unload): see {@link #onBroken} (audit #8). */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        onBroken();
        super.preRemoveSideEffects(pos, state);
    }

    /** Energy a pre-rework Rift Cell held ("rd_energy"); only read to hand it to the core that replaces it. */
    private long legacyEnergy;

    private void becomeCore() {
        if (!(level instanceof ServerLevel sl) || isRemoved() || sl.getBlockEntity(worldPosition) != this) return;
        if (!(getBlockState().getBlock() instanceof net.minecraft.world.level.block.EntityBlock eb)
                || !(eb.newBlockEntity(worldPosition, getBlockState()) instanceof dev.restjack.draconicascension.compactcore.CompactCoreTile core)) return;
        if (channel != null) {
            RiftChannel ch = RiftEngine.INSTANCE.channel(channel);
            if (ch != null && ch.members.remove(RiftChannel.key(sl.dimension().identifier().toString(), worldPosition.asLong())) != null) RiftEngine.INSTANCE.data().changed();
            RiftEngine.INSTANCE.unindex(this);
        }
        CompoundTag t = new CompoundTag();
        t.putLong("e", legacyEnergy);
        t.putBoolean("store", channel != null);
        if (channel != null) t.putString("chan", channel.toString());
        if (owner != null) t.putString("own", owner.toString());
        t.putString("ownn", ownerName);
        sl.setBlockEntity(core);
        core.adoptLegacy(t);
        dev.restjack.draconicascension.DraconicAscension.LOG.info("Old Rift Cell at {} became a Compact Energy Core ({} OP kept)", worldPosition, legacyEnergy);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        RiftEngine.INSTANCE.unindex(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel) RiftEngine.INSTANCE.unindex(this);
    }

    void onBroken() {
        if (level instanceof ServerLevel sl) RiftMembers.leave(this, sl, null);
    }

    public void setChannel(UUID id, ServerPlayer actor) {
        if (!(level instanceof ServerLevel sl)) return;
        if (channel != null && !channel.equals(id)) RiftMembers.leave(this, sl, actor);
        channel = id;
        if (id != null) RiftMembers.join(this, sl, actor);
        timer = 19;
        changed();
    }

    private void changed() {
        updateBlock();
        setChanged();
    }

    public UUID channel() { return channel; }
    public UUID owner() { return owner; }

    @Override
    public void riftClaim(net.minecraft.server.level.ServerPlayer p) {
        owner = p.getUUID();
        ownerName = p.getGameProfile().name();
        setChanged();
    }
    public String ownerName() { return ownerName; }
    public String status() { return status; }
    public boolean online() { return online; }
    public boolean alarming() { return alarming; }
    public int redstone() { return redstone; }
    public int cmpMode() { return cmpMode; }
    public int lowPct() { return lowPct; }
    public boolean sound() { return sound; }
    public boolean rsOut() { return rsOut; }
    public boolean onOffline() { return onOffline; }
    public boolean onSource() { return onSource; }
    public long flowBelow() { return flowBelow; }

    public void setRedstone(int v) { redstone = RedstoneControl.STANDARD.load(v); changed(); }
    public void setCmpMode(int v) { cmpMode = Math.floorMod(v, 3); changed(); }
    public void setLowPct(int v) { lowPct = RiftLogic.clamp(v, 0, 100); changed(); }
    public void setSound(boolean v) { sound = v; changed(); }
    public void setRsOut(boolean v) { rsOut = v; changed(); level.updateNeighborsAt(worldPosition, getBlockState().getBlock()); }
    public void setOnOffline(boolean v) { onOffline = v; changed(); }
    public void setOnSource(boolean v) { onSource = v; changed(); }
    public void setFlowBelow(long v) { flowBelow = Math.max(0, v); changed(); }

    // ------------------------------------------------------------------ settings + energy travel with the item

    public CompoundTag settingsTag() {
        CompoundTag t = new CompoundTag();
        if (channel != null) t.putString("ch", channel.toString());
        t.putInt("red", redstone);
        t.putInt("cmp", cmpMode);
        t.putInt("low", lowPct);
        t.putBoolean("snd", sound);
        t.putBoolean("rso", rsOut);
        t.putBoolean("off", onOffline);
        t.putBoolean("src", onSource);
        t.putLong("fb", flowBelow);
        return t;
    }

    public void applySettings(CompoundTag t) {
        redstone = RedstoneControl.STANDARD.load(t.getIntOr("red", redstone));
        cmpMode = RiftLogic.clamp(t.getIntOr("cmp", cmpMode), 0, 2);
        lowPct = RiftLogic.clamp(t.getIntOr("low", lowPct), 0, 100);
        sound = t.getBooleanOr("snd", sound);
        rsOut = t.getBooleanOr("rso", rsOut);
        onOffline = t.getBooleanOr("off", onOffline);
        onSource = t.getBooleanOr("src", onSource);
        flowBelow = Math.max(0, t.getLongOr("fb", flowBelow));
        changed();
    }

    public void resetSettings() {
        redstone = 0;
        cmpMode = 0;
        lowPct = RiftConfig.get().alarmDefaultPct();
        rsOut = true;
        sound = onOffline = onSource = false;
        flowBelow = 0;
        changed();
    }

    /** Settings as {@link #resetSettings()} leaves them, and no channel. */
    boolean isDefault() {
        return channel == null && redstone == 0 && cmpMode == 0 && lowPct == RiftConfig.get().alarmDefaultPct() && rsOut && !sound
                && !onOffline && !onSource && flowBelow == 0;
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(RiftContent.SETTINGS.get(), CustomData.of(settingsTag())); // #106: untouched meters stack
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(RiftContent.SETTINGS.get());
        ServerPlayer p = placer;
        placer = null;
        if (d == null) return;
        CompoundTag t = d.copyTag();
        if (!(level instanceof ServerLevel)) return;
        applySettings(t);
        RiftChannel c = RiftEngine.INSTANCE.channel(RiftChannel.uuid(t.getStringOr("ch", "")));
        if (c != null && p != null && RiftEngine.INSTANCE.roleFor(c, p).view) setChannel(c.id, p);
    }

    /**
     * #172: no screen any more (the Meter's screen went with it, #107). The block normally turns into its new form the
     * moment it loads; a click before that swaps it at once, and the next click opens the new block's screen.
     */
    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel sl && !isRemoved()) {
            if (getBlockState().getBlock() instanceof RiftDeviceBlock) dev.restjack.draconicascension.LoadMigrations.convertNow(sl, worldPosition);
            else becomeCore();
        }
        return InteractionResult.SUCCESS;
    }

    public void addDisplayData(List<Component> l) {
        // #490: a redstone stop says what the Control panel says ("Off (Always off)", "Waiting for redstone (...)")
        l.add(Component.translatable(RiftLogic.statusKey(status, redstone)).withStyle(online ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED));
        if (alarming) l.add(Component.translatable("hud.draconicascension.rift.alarm").withStyle(ChatFormatting.RED));
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("rd_set", settingsTag());
        if (owner != null) tag.putString("rd_owner", owner.toString());
        tag.putString("rd_owner_name", ownerName);
        tag.putBoolean("rd_on", online);
        tag.putString("rd_st", status);
        tag.putBoolean("rd_al", alarming);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        CompoundTag s = tag.getCompoundOrEmpty("rd_set");
        UUID old = channel;
        if (!s.isEmpty()) {
            channel = RiftChannel.uuid(s.getStringOr("ch", ""));
            redstone = RedstoneControl.STANDARD.load(s.getIntOr("red", redstone));
            cmpMode = RiftLogic.clamp(s.getIntOr("cmp", cmpMode), 0, 2);
            lowPct = RiftLogic.clamp(s.getIntOr("low", lowPct), 0, 100);
            sound = s.getBooleanOr("snd", sound);
            rsOut = s.getBooleanOr("rso", rsOut);
            onOffline = s.getBooleanOr("off", onOffline);
            onSource = s.getBooleanOr("src", onSource);
            flowBelow = Math.max(0, s.getLongOr("fb", flowBelow));
        }
        UUID o = RiftChannel.uuid(tag.getStringOr("rd_owner", ""));
        if (o != null) owner = o;
        ownerName = tag.getStringOr("rd_owner_name", ownerName);
        online = tag.getBooleanOr("rd_on", online);
        status = tag.getStringOr("rd_st", status);
        alarming = tag.getBooleanOr("rd_al", alarming);
        legacyEnergy = Math.max(0, tag.getLongOr("rd_energy", 0L));
        if (level instanceof ServerLevel && !isRemoved() && channel != null && !channel.equals(old)) RiftEngine.INSTANCE.index(this, channel);
    }
}
