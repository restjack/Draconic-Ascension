package dev.restjack.draconicascension.rift;

import com.brandon3055.brandonscore.blocks.TileBCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
 * The Rift add-on devices, one class with a kind: Relay (#32, cuts long-distance fees while online), Cell (#33, the
 * channel's own store; its energy stays in the block, and in the item when broken), Alarm (#37, sound / redstone when
 * the channel runs low or a member goes offline) and Meter (#38, flow, store and crystal count, comparator out).
 */
public class RiftDeviceTile extends TileBCore implements RiftNode, com.brandon3055.brandonscore.lib.IInteractTile, com.brandon3055.brandonscore.lib.ITilePlaceListener {
    private UUID channel, owner;
    private String ownerName = "";
    private int redstone = RiftLogic.RS_IGNORE, cmpMode;
    private int lowPct = RiftConfig.get().alarmDefaultPct();
    private boolean sound = true, rsOut = true, onOffline = true, onSource = true;
    private long energy;

    private boolean online, alarming;
    private String status = "no_channel";
    private int timer, beep;

    public RiftDeviceTile(BlockPos pos, BlockState state) {
        super(RiftContent.DEVICE_TILE.get(), pos, state);
        timer = Math.floorMod(pos.hashCode(), 20);
    }

    public int kind() {
        return getBlockState().getBlock() instanceof RiftDeviceBlock b ? b.kind : RiftLogic.KIND_RELAY;
    }

    @Override public UUID riftChannel() { return channel; }
    @Override public UUID riftOwner() { return owner; }
    @Override public int riftKind() { return kind(); }
    @Override public int riftTier() { return 0; }
    @Override public int riftMode() { return 0; }
    @Override public boolean riftOnline() { return online; }

    // ------------------------------------------------------------------ cell store (#33)

    public long cellCap() {
        return kind() == RiftLogic.KIND_CELL ? RiftConfig.get().cellCapacity() : 0;
    }

    public long cellStored() {
        return kind() == RiftLogic.KIND_CELL ? energy : 0;
    }

    public long cellRoom() {
        return Math.max(0, cellCap() - cellStored());
    }

    public long cellExtract(long x) {
        long t = Math.max(0, Math.min(x, cellStored()));
        energy -= t;
        if (t > 0) setChanged();
        return t;
    }

    public long cellInsert(long x) {
        long t = Math.max(0, Math.min(x, cellRoom()));
        energy += t;
        if (t > 0) setChanged();
        return t;
    }

    // ------------------------------------------------------------------ ticking

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl) || ++timer < 20) return;
        timer = 0;
        RiftEngine eng = RiftEngine.INSTANCE;
        RiftChannel ch = eng.channel(channel);
        boolean was = online;
        RiftChannel.Member m = ch == null ? null : ch.members.get(RiftChannel.key(sl.dimension().identifier().toString(), worldPosition.asLong()));
        RiftLogic.Role r = eng.role(ch, owner);
        boolean access = kind() == RiftLogic.KIND_CELL ? r.send || r.receive : r.view;
        if (channel == null) status = "no_channel";
        else if (ch == null) status = "channel_gone";
        else if (!access) status = "no_access";
        else if (m != null && !m.enabled) status = "disabled";
        else if (!RiftLogic.redstoneAllows(redstone, sl.hasNeighborSignal(worldPosition))) status = "redstone";
        else status = "running";
        online = status.equals("running");
        if (ch != null && m == null && channel != null) RiftMembers.join(this, sl, null);
        if (m != null) m.lastSeen = sl.getGameTime();
        if (was != online && ch != null) {
            if (online) eng.cameOnline(ch, sl, worldPosition);
            else eng.wentOffline(ch, sl, worldPosition);
        }
        boolean al = online && kind() == RiftLogic.KIND_ALARM && alarmNow(ch);
        if (al != alarming) {
            alarming = al;
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
            updateBlock();
        }
        if (alarming && sound && ++beep % 2 == 0)
            sl.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.BLOCKS, 1.5F, 0.6F);
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        if (was != online) updateBlock();
    }

    /** #37: channel store below the threshold, a member offline, or no source left. */
    private boolean alarmNow(RiftChannel ch) {
        long[] st = RiftEngine.INSTANCE.store(ch.id);
        if (st[1] > 0 && st[0] * 100 < st[1] * (long) lowPct) return true;
        if (onSource && !ch.hadSource && ch.members.size() > 1) return true;
        if (onOffline) {
            int loaded = 0;
            for (RiftNode n : RiftEngine.INSTANCE.loaded(ch.id)) if (n.riftOnline()) loaded++;
            return loaded < ch.members.size();
        }
        return false;
    }

    public int signal() {
        return kind() == RiftLogic.KIND_ALARM && alarming && rsOut ? 15 : 0;
    }

    public int comparator() {
        RiftChannel ch = RiftEngine.INSTANCE.channel(channel);
        return switch (kind()) {
            case RiftLogic.KIND_CELL -> RiftLogic.comparator(energy, cellCap());
            case RiftLogic.KIND_ALARM -> alarming ? 15 : 0;
            case RiftLogic.KIND_METER -> {
                if (ch == null) yield 0;
                yield switch (cmpMode) {
                    case 1 -> ch.flowOut <= 0 ? 0 : RiftLogic.clamp(1 + (int) (Math.log10(ch.flowOut) * 14 / 9), 1, 15);
                    case 2 -> RiftLogic.comparator(onlineCount(ch), Math.max(1, ch.members.size()));
                    default -> {
                        long[] s = RiftEngine.INSTANCE.store(ch.id);
                        yield RiftLogic.comparator(s[0], s[1]);
                    }
                };
            }
            default -> online ? 15 : 0;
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
        if (level instanceof ServerLevel && channel != null) RiftEngine.INSTANCE.index(this, channel);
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
    public long energy() { return energy; }

    public void setRedstone(int v) { redstone = Math.floorMod(v, 3); changed(); }
    public void setCmpMode(int v) { cmpMode = Math.floorMod(v, 3); changed(); }
    public void setLowPct(int v) { lowPct = RiftLogic.clamp(v, 0, 100); changed(); }
    public void setSound(boolean v) { sound = v; changed(); }
    public void setRsOut(boolean v) { rsOut = v; changed(); level.updateNeighborsAt(worldPosition, getBlockState().getBlock()); }
    public void setOnOffline(boolean v) { onOffline = v; changed(); }
    public void setOnSource(boolean v) { onSource = v; changed(); }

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
        return t;
    }

    public void applySettings(CompoundTag t) {
        redstone = RiftLogic.clamp(t.getIntOr("red", redstone), 0, 2);
        cmpMode = RiftLogic.clamp(t.getIntOr("cmp", cmpMode), 0, 2);
        lowPct = RiftLogic.clamp(t.getIntOr("low", lowPct), 0, 100);
        sound = t.getBooleanOr("snd", sound);
        rsOut = t.getBooleanOr("rso", rsOut);
        onOffline = t.getBooleanOr("off", onOffline);
        onSource = t.getBooleanOr("src", onSource);
        changed();
    }

    public void resetSettings() {
        redstone = 0;
        cmpMode = 0;
        lowPct = RiftConfig.get().alarmDefaultPct();
        sound = rsOut = onOffline = onSource = true;
        changed();
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        CompoundTag t = settingsTag();
        if (energy > 0) t.putLong("energy", energy);
        components.set(RiftContent.SETTINGS.get(), CustomData.of(t));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(RiftContent.SETTINGS.get());
        ServerPlayer p = placer;
        placer = null;
        if (d == null) return;
        CompoundTag t = d.copyTag();
        energy = Math.max(0, t.getLongOr("energy", 0));
        if (!(level instanceof ServerLevel)) return;
        applySettings(t);
        RiftChannel c = RiftEngine.INSTANCE.channel(RiftChannel.uuid(t.getStringOr("ch", "")));
        if (c != null && p != null && RiftEngine.INSTANCE.roleFor(c, p).view) setChannel(c.id, p);
    }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide() && hand == InteractionHand.MAIN_HAND) RiftContent.openScreen.accept(worldPosition);
        return InteractionResult.SUCCESS;
    }

    public void addDisplayData(List<Component> l) {
        l.add(Component.translatable("hud.draconicascension.rift.status." + status).withStyle(online ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.RED));
        if (kind() == RiftLogic.KIND_CELL)
            l.add(Component.literal(RiftLogic.shortNumber(energy) + " / " + RiftLogic.shortNumber(cellCap()) + " OP").withStyle(ChatFormatting.GOLD));
        if (kind() == RiftLogic.KIND_ALARM && alarming) l.add(Component.translatable("hud.draconicascension.rift.alarm").withStyle(ChatFormatting.RED));
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("rd_set", settingsTag());
        if (owner != null) tag.putString("rd_owner", owner.toString());
        tag.putString("rd_owner_name", ownerName);
        tag.putLong("rd_energy", energy);
        tag.putBoolean("rd_on", online);
        tag.putBoolean("rd_al", alarming);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        CompoundTag s = tag.getCompoundOrEmpty("rd_set");
        UUID old = channel;
        if (!s.isEmpty()) {
            channel = RiftChannel.uuid(s.getStringOr("ch", ""));
            redstone = RiftLogic.clamp(s.getIntOr("red", redstone), 0, 2);
            cmpMode = RiftLogic.clamp(s.getIntOr("cmp", cmpMode), 0, 2);
            lowPct = RiftLogic.clamp(s.getIntOr("low", lowPct), 0, 100);
            sound = s.getBooleanOr("snd", sound);
            rsOut = s.getBooleanOr("rso", rsOut);
            onOffline = s.getBooleanOr("off", onOffline);
            onSource = s.getBooleanOr("src", onSource);
        }
        UUID o = RiftChannel.uuid(tag.getStringOr("rd_owner", ""));
        if (o != null) owner = o;
        ownerName = tag.getStringOr("rd_owner_name", ownerName);
        energy = Math.max(0, tag.getLongOr("rd_energy", energy));
        online = tag.getBooleanOr("rd_on", online);
        alarming = tag.getBooleanOr("rd_al", alarming);
        if (level instanceof ServerLevel && !isRemoved() && channel != null && !channel.equals(old)) RiftEngine.INSTANCE.index(this, channel);
    }
}
