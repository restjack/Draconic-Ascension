package dev.restjack.draconicascension.monitor;

import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.lib.ChatHelper;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.IRedstoneEmitter;
import com.brandon3055.brandonscore.lib.ITilePlaceListener;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedDouble;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.datamanager.ManagedPos;
import com.brandon3055.brandonscore.lib.datamanager.ManagedString;
import com.brandon3055.brandonscore.lib.datamanager.ManagedUUID;
import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.api.ICoreBinderTarget;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.lib.LoadedLookup;
import com.google.gson.JsonArray;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.LoadMigrations;
import dev.restjack.draconicascension.SendOnChange;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import dev.restjack.draconicascension.rift.RiftConfig;
import dev.restjack.draconicascension.rift.RiftContent;
import dev.restjack.draconicascension.team.Owned;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Alerts;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * #107: the Monitor (was the Core Monitor; the Rift Meter merged in). What it watches is {@link #watchKind}: an Energy
 * Core, a Compact Energy Core or a Rift channel. Every kind fills the same synced numbers (stored, capacity, in, out),
 * so the wall screen, Jade, the peripheral and the redstone output work for all of them. Old Rift Meters become
 * Monitors set to Rift through {@link #takeOver} (LoadMigrations).
 * <p>
 * eli.8: Core Monitor panel. Every second the server copies the linked core's numbers into synced fields, so clients
 * near the monitor see them even when the core is in another dimension. If the core's chunk is not loaded the last
 * values stay and {@link #loaded} goes false; the monitor never loads chunks itself.
 */
public class TileCoreMonitor extends TileBCore implements IInteractTile, ITilePlaceListener, MenuProvider, IRedstoneEmitter, ICoreBinderTarget, Owned,
        LoadMigrations.TakesOver {
    public static final int MAX_SIZE = 4;

    public final ManagedString linkDim = register(new ManagedString("link_dim", "", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedPos linkPos = register(new ManagedPos("link_pos", (BlockPos) null, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedLong stored = register(new ManagedLong("stored", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedLong capacity = register(new ManagedLong("capacity", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedLong input = register(new ManagedLong("input", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedLong output = register(new ManagedLong("output", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte tier = register(new ManagedByte("tier", DataFlags.SAVE_NBT_SYNC_TILE));
    /** #193: the linked Compact Core is the Creative one, so the screen says Creative, not Chaotic (old saves: false). */
    public final ManagedBool creativeCore = register(new ManagedBool("creative_core", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool coreActive = register(new ManagedBool("core_active", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool stabilizersOk = register(new ManagedBool("stabilizers_ok", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool unlimited = register(new ManagedBool("unlimited", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool loaded = register(new ManagedBool("loaded", DataFlags.SAVE_NBT_SYNC_TILE));
    /** #175: the linked spot's chunk is loaded (so a core that is not {@link #loaded} is not built there, not far away). */
    public final ManagedBool chunkLoaded = register(new ManagedBool("chunk_loaded", DataFlags.SAVE_NBT_SYNC_TILE));
    /** When the watched core was last read (saved, not sent: it moves every second while the core is loaded, #448). */
    public final ManagedLong lastSeen = register(new ManagedLong("last_seen", DataFlags.SAVE_NBT));
    /** #448: {@link #lastSeen} as the screen shows it ("last seen 5 min ago"): copied only while not loaded, so it is sent once. */
    public final ManagedLong seenShown = register(new ManagedLong("seen_shown", DataFlags.SYNC_TILE));
    // Round B: copies of the core's limits, the player who linked it, and which lines the screen shows.
    public final ManagedLong limIn = register(new ManagedLong("lim_in", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedLong limOut = register(new ManagedLong("lim_out", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte limReserve = register(new ManagedByte("lim_reserve", DataFlags.SAVE_NBT_SYNC_TILE));
    /**
     * #649: this screen set the linked core's rate limits, so they go when it does ({@link CoreLimits}). {@code limitsChecked}:
     * a panel saved before #649 looked once whether its core already had limits (then they count as this screen's).
     */
    public final ManagedBool limitsSet = register(new ManagedBool("lim_set", DataFlags.SAVE_NBT));
    public final ManagedBool limitsChecked = register(new ManagedBool("lim_chk", DataFlags.SAVE_NBT));
    public final ManagedUUID owner = register(new ManagedUUID("owner", (UUID) null, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedString ownerName = register(new ManagedString("owner_name", "", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedInt show = register(new ManagedInt("show", SHOW_ALL, DataFlags.SAVE_NBT_SYNC_TILE));
    // Round C: look, units, thresholds, ETA target, alerts, redstone.
    public final ManagedString name = register(new ManagedString("name", "", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte unit = register(new ManagedByte("unit", (byte) CoreMonitorLogic.UNIT_DEFAULT, DataFlags.SAVE_NBT_SYNC_TILE)); // index into UNITS; new ones start on OP (#123), saved ones keep theirs
    public final ManagedByte warnAt = register(new ManagedByte("warn_at", (byte) 25, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte alarmAt = register(new ManagedByte("alarm_at", (byte) 10, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte target = register(new ManagedByte("target", DataFlags.SAVE_NBT_SYNC_TILE)); // ETA to this %, 0 = full/empty
    public final ManagedByte bgAlpha = register(new ManagedByte("bg_alpha", DataFlags.SAVE_NBT_SYNC_TILE)); // 0 solid, 1 75%, 2 50%
    public final ManagedInt alerts = register(new ManagedInt("alerts", Alerts.NEW_BLOCK, DataFlags.SAVE_NBT_SYNC_TILE)); // #111: none on a new Monitor; shared alert bits (#123)
    public final ManagedByte redstoneMode = register(new ManagedByte("redstone_mode", DataFlags.SAVE_NBT_SYNC_TILE)); // RedstoneOutput.MONITOR code (#123)
    // Screen redo (2026-11-26): graph range on the in-world screen, pylon count, and a one-time upgrade of the show bits.
    public final ManagedByte screenRange = register(new ManagedByte("screen_range", DataFlags.SAVE_NBT_SYNC_TILE)); // 0 5 min, 1 1 h, 2 24 h
    public final ManagedByte pylonCount = register(new ManagedByte("pylon_count", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte showVersion = register(new ManagedByte("show_version", DataFlags.SAVE_NBT));
    // #107 (the Monitor merge): what it watches, the Rift channel, and the alarms every kind shares
    /** {@link CoreMonitorLogic#WATCH_CORE} (every monitor saved before #107), WATCH_COMPACT or WATCH_RIFT. */
    public final ManagedByte watchKind = register(new ManagedByte("watch", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedString riftChannel = register(new ManagedString("rift_ch", "", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedString riftName = register(new ManagedString("rift_name", "", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedInt riftColour = register(new ManagedInt("rift_colour", 0x707080, DataFlags.SAVE_NBT_SYNC_TILE));
    /** False only while the channel is there but the owner may not see it. */
    public final ManagedBool riftAccess = register(new ManagedBool("rift_access", true, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedInt members = register(new ManagedInt("members", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedInt online = register(new ManagedInt("online", DataFlags.SAVE_NBT_SYNC_TILE));
    /** Rift alarm conditions (the Meter's): flow below (0 = off), a member offline, no source, someone joined (#96). */
    public final ManagedLong flowBelow = register(new ManagedLong("flow_below", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool onOffline = register(new ManagedBool("on_offline", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool onSource = register(new ManagedBool("on_source", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool onJoin = register(new ManagedBool("on_join", DataFlags.SAVE_NBT_SYNC_TILE));
    /** A bell at the block while the alarm rings (the Meter's sound), every kind. */
    public final ManagedBool bell = register(new ManagedBool("bell", DataFlags.SAVE_NBT_SYNC_TILE));
    /** When the alarms work ({@link RedstoneControl#STANDARD}; the Meter's redstone control), every kind. */
    public final ManagedByte alarmRedstone = register(new ManagedByte("alarm_rs", DataFlags.SAVE_NBT_SYNC_TILE));
    /** Rift comparator choice ({@link CoreMonitorLogic#CMP_STORE} ...); cores read the fill level. */
    public final ManagedByte comparatorMode = register(new ManagedByte("cmp", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool ringing = register(new ManagedBool("ringing", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool paused = register(new ManagedBool("paused", DataFlags.SAVE_NBT_SYNC_TILE));
    // #15 (watch 3, a Draconic Reactor): stored / capacity hold the saturation, input the generation, output the field
    // input; these hold the rest. New keys with safe defaults: older saves load with them unset (nothing to migrate).
    /** {@link ReactorWatch.State} ordinal. */
    public final ManagedByte reactorState = register(new ManagedByte("r_state", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedDouble reactorTemp = register(new ManagedDouble("r_temp", DataFlags.SAVE_NBT_SYNC_TILE));
    /** Field strength and fuel conversion, in percent. */
    public final ManagedDouble reactorField = register(new ManagedDouble("r_field", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedDouble reactorFuel = register(new ManagedDouble("r_fuel", DataFlags.SAVE_NBT_SYNC_TILE));
    /** Reactor alarms: temperature above (C, 0 = off), fuel conversion at or above (%, 0 = off). The field uses alarmAt. */
    public final ManagedInt tempAbove = register(new ManagedInt("temp_above", ReactorWatch.TEMP_DEFAULT, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte fuelAbove = register(new ManagedByte("fuel_above", DataFlags.SAVE_NBT_SYNC_TILE));
    /** "Shut down on alarm": Draconic's own Shutdown once when the alarm turns on. Off by default. */
    public final ManagedBool reactorSafety = register(new ManagedBool("r_safety", DataFlags.SAVE_NBT_SYNC_TILE));
    private int redstoneOut, comparatorOut, beep;
    /** #657: this panel's alert edges and lines, and the linked core's pylon set. */
    final MonitorAlerts alerting = new MonitorAlerts(this);
    final MonitorPylons pylons = new MonitorPylons();
    /** #657: one poller per kind it watches. */
    private static final MonitorPoller<TileEnergyCore> CORE = new CorePoller();
    private static final MonitorPoller<CompactCoreTile> COMPACT = new CompactPoller();
    private static final MonitorPoller<ReactorSource> REACTOR = new ReactorPoller();
    private static final MonitorPoller<UUID> RIFT = new RiftPoller();
    /** Client copy of the channels this player may pick (shared channel list rows, #93). */
    public JsonArray channelRows = new JsonArray();

    public static final String[] UNITS = CoreMonitorLogic.UNITS;
    public static final int MSG_LOOK = 6, MSG_ALERTS = 7, MSG_STATS = 8, MSG_LOCATE = 9, MSG_STATS_DATA = 11; // 9: was the core waypoint, now client side (#91); keep the number unused

    /** Client copy of the core's stats, filled when the Stats tab asks. series: 5 min, 1 h, 24 h (oldest first). */
    public long statAvg, statPeakIn, statPeakOut;
    public float statLow = -1;
    public int statMinutes;
    public long[][] statSeries = {new long[0], new long[0], new long[0]};

    public static final int SHOW_HEADER = 1, SHOW_STATUS = 2, SHOW_PERCENT = 4, SHOW_BAR = 8, SHOW_STORED = 16,
            SHOW_INOUT = 32, SHOW_NET = 64, SHOW_ETA = 128, SHOW_FRAME = 256, SHOW_RENDER = 512, SHOW_GRAPH = 1024, SHOW_STATS = 2048, SHOW_ALL = 4095;
    public static final int MSG_SCREEN_RANGE = 12, MSG_ALERT_TEST = 13, MSG_PYLON_LOCATE = 14;
    /** #107: channel list request / reply, pick a channel, the shared alarm settings. */
    public static final int MSG_CHANNELS = 15, MSG_CHANNEL_LIST = 16, MSG_RIFT_PICK = 17, MSG_ALARMS = 18;
    /** #15: the reactor alarms and the safety switch (temperature int, fuel byte, safety boolean). */
    public static final int MSG_REACTOR = 19;
    /** MSG_ALARMS flag bits. */
    public static final int AL_OFFLINE = 1, AL_SOURCE = 2, AL_JOIN = 4, AL_BELL = 8;
    public static final int MSG_SHOW = 1, MSG_TOGGLE_CORE = 2, MSG_PYLONS = 3, MSG_PYLON_FLIP = 4, MSG_LIMITS = 5, MSG_PYLON_LIST = 10;

    /** Client copy of the linked core's pylons, filled when the settings screen asks. */
    public record PylonRow(BlockPos pos, boolean input, long rate) {}
    public List<PylonRow> clientPylons = List.of();

    /** Ticks since the last poll (0: poll on the next tick; the packets reset it after a change). */
    int tick;

    public TileCoreMonitor(BlockPos pos, BlockState state) {
        super(DAContent.TILE_CORE_MONITOR.get(), pos, state);
    }

    public boolean isLinked() {
        return watch() == CoreMonitorLogic.WATCH_RIFT ? !riftChannel.get().isEmpty() : linkPos.notNull() && !linkDim.get().isEmpty();
    }

    /** What it watches (#107), made safe. */
    public int watch() {
        return CoreMonitorLogic.watchOf(watchKind.get());
    }

    public boolean watchesRift() {
        return watch() == CoreMonitorLogic.WATCH_RIFT;
    }

    /** #15: set to a Draconic Reactor. */
    public boolean watchesReactor() {
        return watch() == CoreMonitorLogic.WATCH_REACTOR;
    }

    /** #15: the synced reactor numbers as the plain rules see them (field and fuel as percents of 100). */
    public ReactorReading reactorNow() {
        ReactorWatch.State[] st = ReactorWatch.State.values();
        int i = reactorState.get();
        return new ReactorReading(i >= 0 && i < st.length ? st[i] : ReactorWatch.State.INVALID, reactorTemp.get(), reactorField.get(), 100,
                stored.get(), capacity.get(), 100 - reactorFuel.get(), reactorFuel.get(), input.get(), output.get());
    }

    /** Energy Core watching follows Draconic's coreMonitor switch (the core's limits and history are fork code). */
    public boolean switchedOff() {
        return watch() == CoreMonitorLogic.WATCH_CORE && !DEConfig.extra("coreMonitor");
    }

    UUID riftId() {
        try {
            return riftChannel.get().isEmpty() ? null : UUID.fromString(riftChannel.get());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** The synced channel numbers as the plain rules see them (comparator, client). */
    public CoreMonitorLogic.Channel channelNow() {
        return new CoreMonitorLogic.Channel(loaded.get(), riftAccess.get(), stored.get(), capacity.get(), input.get(), output.get(),
                members.get(), online.get(), true);
    }

    /** The word the screens show for this panel's numbers (#107: every kind). */
    public CoreMonitorLogic.Word word() {
        if (watchesReactor()) return !isLinked() ? CoreMonitorLogic.Word.NOT_LOADED
                : ReactorWatch.word(loaded.get(), reactorNow(), alarmAt.get(), tempAbove.get(), fuelAbove.get(), paused.get());
        boolean found = watchesRift() ? !riftName.get().isEmpty() : loaded.get();
        return CoreMonitorLogic.word(watch(), isLinked(), found, chunkLoaded.get(), riftAccess.get(), coreActive.get(), stabilizersOk.get(), fillPercent(),
                alarmAt.get(), input.get() - output.get(), ringing.get(), paused.get());
    }

    /**
     * #175: why the linked core is not seen: its chunk is not loaded, or the chunk is loaded and no core is built there.
     * NONE while it is seen (a core there but not active is INACTIVE, not missing). A reactor keeps "not loaded".
     */
    public CoreMonitorLogic.Missing missing() {
        if (watchesReactor()) return isLinked() && !loaded.get() ? CoreMonitorLogic.Missing.NOT_LOADED : CoreMonitorLogic.Missing.NONE;
        return CoreMonitorLogic.missing(watch(), isLinked(), loaded.get(), chunkLoaded.get());
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide() || tick++ % 20 != 0) return;
        second();
        // #448: the screen reads the time only while the core is not loaded, so it goes to players only then
        if (!loaded.get()) seenShown.set(lastSeen.get());
    }

    /** The once-a-second work: poll the watched core, channel or reactor and set the synced numbers. */
    private void second() {
        if (showVersion.get() < 1) { // panels placed before the graph/stats bits existed: switch them on once
            show.set(show.get() | SHOW_GRAPH | SHOW_STATS);
            showVersion.set((byte) 1);
        }
        if (!isLinked()) adoptNeighbour();
        if (!isLinked() || switchedOff()) {
            ringing.set(false);
            updateRedstone();
            return;
        }
        // Only the panel that draws the screen polls the core and syncs the numbers; the rest of the screen just
        // mirrors its redstone output (on a 4x4 that is 1 poll and 1 sync a second instead of 16).
        if (!isOriginPanel()) {
            TileCoreMonitor origin = cachedOrigin();
            if (origin != this) {
                updateRedstone(origin);
                return;
            }
        }
        if (tick % 100 == 1) pushStatsToNearby();
        paused.set(!RedstoneControl.STANDARD.runs(alarmRedstone.get(), level.hasNeighborSignal(worldPosition)));
        if (watchesRift()) {
            RIFT.poll(this, riftId());
            return;
        }
        BlockEntity target = findTarget();
        ReactorSource reactor = reactorAt(target);
        if (reactor != null || watchesReactor()) {
            REACTOR.poll(this, reactor);
            return;
        }
        if (target instanceof CompactCoreTile cc) {
            COMPACT.poll(this, cc);
            return;
        }
        CORE.poll(this, target instanceof TileEnergyCore c ? c : null);
    }

    /** #15: the reactor (or a GameTest mock) at the linked spot; null when none or not loaded. */
    @Nullable
    private ReactorSource reactorAt(@Nullable BlockEntity target) {
        if (!(level instanceof ServerLevel sl) || !isLinked() || watchesRift()) return null;
        ServerLevel tl = sl.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(linkDim.get())));
        if (tl == null) return null;
        if (DeReactorSource.mocked(GlobalPos.of(tl.dimension(), linkPos.get()))) return DeReactorSource.at(tl, linkPos.get(), null);
        return target == null ? null : DeReactorSource.at(tl, linkPos.get(), target);
    }

    /** The bell, the redstone output and the comparator after a check (origin panel). */
    void afterCheck() {
        if (ringing.get() && bell.get() && level instanceof ServerLevel sl && ++beep % (UiSounds.ALARM_GAP_TICKS / 20) == 0)
            UiSounds.alarmAt(sl, worldPosition); // #140: the one alarm bell (was the Rift Meter's sound)
        updateRedstone();
    }

    /**
     * A panel added to an existing screen takes the screen's link and settings from a linked neighbour. #648: only from
     * a neighbour its own owner may change (the same owner or team), so a stranger's panel never takes over a screen's
     * link, and a screen never takes over a stranger's panel.
     */
    private void adoptNeighbour() {
        Direction facing = getBlockState().getValue(CoreMonitor.FACING);
        for (Direction d : new Direction[]{Direction.UP, Direction.DOWN, facing.getClockWise(), facing.getCounterClockWise()}) {
            if (level.getBlockEntity(worldPosition.relative(d)) instanceof TileCoreMonitor o && o.isLinked()
                    && o.getBlockState().getValue(CoreMonitor.FACING) == facing
                    && (owner.isNull() || TeamAccess.who(level.getServer(), o.owner.get(), owner.get()).mayEdit())) {
                copyFrom(o);
                return;
            }
        }
    }

    /** GameTests (#684): this panel joins {@code o}'s screen, as a panel added next to it does. */
    void copyFromForTest(TileCoreMonitor o) {
        copyFrom(o);
    }

    private void copyFrom(TileCoreMonitor o) {
        copyWatch(o);
        linkDim.set(o.linkDim.get());
        linkPos.set(o.linkPos.get());
        owner.set(o.owner.get());
        ownerName.set(o.ownerName.get());
        show.set(o.show.get());
        name.set(o.name.get());
        unit.set(o.unit.get());
        warnAt.set(o.warnAt.get());
        alarmAt.set(o.alarmAt.get());
        target.set(o.target.get());
        bgAlpha.set(o.bgAlpha.get());
        alerts.set(o.alerts.get());
        redstoneMode.set(o.redstoneMode.get());
        screenRange.set(o.screenRange.get());
        copyAlarms(o);
        // #684: the core's limits stay with the screen: a new panel holds them as its neighbour does, and never runs
        // the one-time check for old saves unless the screen it joins still has to
        limitsSet.set(o.limitsSet.get());
        limitsChecked.set(o.limitsChecked.get());
        tick = 0;
    }

    private void copyWatch(TileCoreMonitor o) {
        watchKind.set(o.watchKind.get());
        riftChannel.set(o.riftChannel.get());
        riftName.set(o.riftName.get());
        riftColour.set(o.riftColour.get());
    }

    private void copyAlarms(TileCoreMonitor o) {
        tempAbove.set(o.tempAbove.get());
        fuelAbove.set(o.fuelAbove.get());
        reactorSafety.set(o.reactorSafety.get());
        flowBelow.set(o.flowBelow.get());
        onOffline.set(o.onOffline.get());
        onSource.set(o.onSource.get());
        onJoin.set(o.onJoin.get());
        bell.set(o.bell.get());
        alarmRedstone.set(o.alarmRedstone.get());
        comparatorMode.set(o.comparatorMode.get());
    }

    /**
     * #655: bumped whenever a panel loads or goes (placed, broken, chunk load or unload), so each panel's cached origin
     * is looked up again only after a screen may have changed.
     */
    private static int panelsChanged;
    /** Seconds between full lookups even with no change seen (a panel turned by a wrench changes no block entity). */
    static final int ORIGIN_RECHECK = 30;
    private @Nullable BlockPos originAt;
    private int originGen = -1, originAge;

    /**
     * {@link #originPanel()} for the once-a-second mirror (#655): the screen walk (up to 64 panels) runs again only when
     * a panel loaded or went since, the cached origin is no longer a bottom-left panel facing this way, or every
     * {@link #ORIGIN_RECHECK} seconds; otherwise it is one block-entity lookup.
     */
    TileCoreMonitor cachedOrigin() {
        if (originAt != null && originGen == panelsChanged && originAge++ < ORIGIN_RECHECK
                && LoadedLookup.isLoaded(level, originAt) && level.getBlockEntity(originAt) instanceof TileCoreMonitor o && !o.isRemoved()
                && o.getBlockState().getValue(CoreMonitor.FACING) == getBlockState().getValue(CoreMonitor.FACING) && o.isOriginPanel())
            return o;
        TileCoreMonitor o = originPanel();
        originWalks++;
        originAt = o.worldPosition;
        originGen = panelsChanged;
        originAge = 0;
        return o;
    }

    /** How many times {@link #cachedOrigin()} walked the screen, for the GameTest (#655). */
    int originWalks;

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) panelsChanged++;
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide()) panelsChanged++;
    }

    /**
     * #649: a panel broken (not a chunk unloading): the core's limits go only with the last panel of its screen linked to
     * that core. #684: when other panels of the screen are left, they hold the limits from now on (a screen saved with
     * the limits on its origin panel only hands them over when that panel goes).
     */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel && limitsSet.get() && linkedCore() != null) {
            GlobalPos at = linkedCore();
            List<TileCoreMonitor> rest = new ArrayList<>();
            for (TileCoreMonitor p : connectedPanels(level, worldPosition))
                if (p != this && at.equals(p.linkedCore())) rest.add(p);
            limitsSet.set(false);
            if (rest.isEmpty()) CoreLimits.clear(level.getServer(), at);
            else for (TileCoreMonitor p : rest) {
                p.limitsSet.set(true);
                p.limitsChecked.set(true);
            }
        }
        super.preRemoveSideEffects(pos, state);
    }

    /**
     * #649 / #684: the one-time check of a panel saved before #649, for its whole screen: every panel linked to the same
     * core is checked, and when the core has limits they all hold them (not only the origin panel that polled).
     */
    void checkOldLimits(boolean coreHasLimits) {
        GlobalPos at = linkedCore();
        limitsChecked.set(true);
        if (coreHasLimits) limitsSet.set(true);
        if (at == null || level == null) return;
        for (TileCoreMonitor p : connectedPanels(level, worldPosition)) {
            if (p == this || !at.equals(p.linkedCore()) || p.limitsChecked.get()) continue;
            p.limitsChecked.set(true);
            if (coreHasLimits) p.limitsSet.set(true);
        }
    }

    /** #649: the Energy Core this panel is linked to (null: none, or it watches another kind). */
    @Nullable
    GlobalPos linkedCore() {
        if (watch() != CoreMonitorLogic.WATCH_CORE || !isLinked() || watchesRift() || linkPos.get() == null) return null;
        Identifier dim = Identifier.tryParse(linkDim.get());
        return dim == null ? null : GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), linkPos.get());
    }

    /**
     * #649: {@code panels} are linked away from their core to {@code next} (null: a Rift channel): the core's limits
     * they had set are cleared.
     */
    static void releaseLimits(Collection<TileCoreMonitor> panels, @Nullable GlobalPos next) {
        Set<GlobalPos> old = new HashSet<>();
        MinecraftServer server = null;
        for (TileCoreMonitor p : panels) {
            GlobalPos at = p.linkedCore();
            if (p.limitsSet.get() && at != null && !at.equals(next)) {
                old.add(at);
                p.limitsSet.set(false);
            }
            if (p.getLevel() != null) server = p.getLevel().getServer();
        }
        if (server != null) for (GlobalPos at : old) CoreLimits.clear(server, at);
    }

    /** The panel that draws this screen (bottom-left); the settings screen always edits that one. */
    public TileCoreMonitor originPanel() {
        for (TileCoreMonitor p : connectedPanels(level, worldPosition)) if (p.isOriginPanel()) return p;
        return this;
    }

    /**
     * Graph and stat cards on the in-world screen: players near the screen get the stats, checked every 5 seconds.
     * #462: only when they changed since the last send, or to a player who just came near (was 1-2 KB to every
     * player near every 5 seconds, changed or not).
     */
    private void pushStatsToNearby() {
        List<ServerPlayer> near = new ArrayList<>();
        for (var p : level.players()) {
            if (p instanceof ServerPlayer sp && p.distanceToSqr(worldPosition.getCenter()) < 64 * 64) near.add(sp);
        }
        pushStats(near);
    }

    /** #462: who near the screen has the current stats. Not saved. */
    private final SendOnChange<ServerPlayer> statsPush = new SendOnChange<>();
    /** #462: stats packets sent by the 5-second push (tests). */
    public int statsPushed;

    /** #462: sends the stats to the players in {@code near} that do not have them yet; returns how many got them. */
    public int pushStats(List<ServerPlayer> near) {
        MonitorStats s = MonitorStats.of(this);
        if (s == null || near.isEmpty()) return 0;
        int n = statsPush.push(near, s.key(), sp -> sendPacketToClient(sp, s::write, MSG_STATS_DATA));
        statsPushed += n;
        return n;
    }

    /** Unit label for this monitor. */
    public String unitName() {
        int u = unit.get();
        return u <= 0 || u >= UNITS.length ? DEConfig.energyUnit() : UNITS[u];
    }

    /** OP (= RF = FE) converted to this monitor's unit. */
    public long toUnit(long op) {
        return unit.get() == 4 ? (long) (op * 2.5D) : op;
    }

    public double fillPercent() {
        if (watchesReactor()) return reactorField.get(); // #15: the field strength is a reactor's big number
        return unlimited.get() || capacity.get() <= 0 ? -1 : stored.get() * 100D / capacity.get();
    }

    private boolean samePanel(BlockPos pos) {
        var s = level.getBlockState(pos);
        return s.getBlock() instanceof CoreMonitor && s.getValue(CoreMonitor.FACING) == getBlockState().getValue(CoreMonitor.FACING);
    }

    /** The bottom-left panel of a screen; it draws the screen and sends the alerts, so each fires once. */
    public boolean isOriginPanel() {
        Direction right = getBlockState().getValue(CoreMonitor.FACING).getCounterClockWise();
        return !samePanel(worldPosition.relative(right.getOpposite())) && !samePanel(worldPosition.below());
    }

    // ### Redstone

    void updateRedstone() {
        updateRedstone(this);
    }

    /** Sets this panel's signal from {@code src}'s numbers (itself, or the screen's origin panel). */
    private void updateRedstone(TileCoreMonitor src) {
        int out = switchedOff() ? 0 : signalFrom(src);
        if (out != redstoneOut) {
            redstoneOut = out;
            level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        }
        int cmp = switchedOff() || !isLinked() ? 0 : comparatorFrom(src);
        if (cmp != comparatorOut) {
            comparatorOut = cmp;
            level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
        }
    }

    /** This panel's output for {@code src}'s numbers (the screen reads it too, for "Signal now"). */
    public int signalFrom(TileCoreMonitor src) {
        if (watchesReactor()) return ReactorWatch.signal(redstoneMode.get(), src.reactorNow(), alarmAt.get(), src.loaded.get(), src.ringing.get());
        return CoreMonitorLogic.signal(redstoneMode.get(), src.fillPercent(), alarmAt.get(), src.input.get() - src.output.get(), src.loaded.get(),
                src.ringing.get());
    }

    /** #107: the comparator reading for {@code src}'s numbers (cores: fill level; Rift: the picked reading). */
    public int comparatorFrom(TileCoreMonitor src) {
        if (watchesReactor()) return ReactorWatch.comparator(src.reactorNow()); // #15: temperature (last value while not loaded)
        if (!src.loaded.get() && !watchesRift()) return src.capacity.get() > 0 ? CoreMonitorLogic.comparator(watch(), 0, src.fillPercent(), src.channelNow()) : 0;
        return CoreMonitorLogic.comparator(watch(), comparatorMode.get(), src.fillPercent(), src.channelNow());
    }

    /** The comparator signal (the block reads it). */
    public int comparatorOut() {
        return comparatorOut;
    }

    @Override
    public int getWeakPower(BlockState blockState, Direction side) {
        return redstoneOut;
    }

    @Override
    public int getStrongPower(BlockState blockState, Direction side) {
        return 0;
    }

    /** Binder click with a saved energy core: link this screen to it (owner/team/ops only). */
    @Override
    public boolean onCoreBinderUse(Player player, InteractionHand hand, @Nullable GlobalPos target) {
        UUID msg = TileCrystalBase.MSG_ID;
        if (target == null) {
            ChatHelper.sendIndexed(player, Component.translatable("msg.draconicascension.core_monitor.binder_empty").withStyle(ChatFormatting.RED), msg);
            return true;
        }
        if (level == null || level.isClientSide()) {
            player.swing(hand);
            return true;
        }
        if (player instanceof ServerPlayer sp && !canControl(sp)) {
            ChatHelper.sendIndexed(player, TeamAccess.blocked(ownerName.get()), msg); // issue #14
            return true;
        }
        // #648: linking needs access to the core or reactor too (its claim, or a Compact Core's owner)
        if (player instanceof ServerPlayer sp && level.getServer() != null) {
            ServerLevel tl = level.getServer().getLevel(target.dimension());
            if (tl != null && !MonitorAccess.mayChange(sp, tl, target.pos())) {
                ChatHelper.sendIndexed(player, Component.translatable("msg.draconicascension.core_monitor.target_refused").withStyle(ChatFormatting.RED), msg);
                return true;
            }
        }
        BlockEntity at = targetAt(target);
        boolean otherKind = at instanceof CompactCoreTile || DeReactorSource.coreOf(at) != null;
        if (level.getServer() != null && !DEConfig.extra("coreMonitor") && !otherKind) {
            ChatHelper.sendIndexed(player, Component.translatable("msg.draconicascension.core_monitor.core_switched_off").withStyle(ChatFormatting.RED), msg);
            return true;
        }
        int n = linkScreen(target, player);
        ChatHelper.sendIndexed(player, Component.translatable(n == 1 ? "msg.draconicascension.core_monitor.linked_one" : "msg.draconicascension.core_monitor.linked",
                n, target.pos().getX(), target.pos().getY(), target.pos().getZ()).withStyle(ChatFormatting.GREEN), msg);
        return true;
    }

    @Override
    public AbstractContainerMenu createMenu(int windowId, Inventory inv, Player player) {
        return new CoreMonitorMenu(windowId, inv, this);
    }

    public boolean isShown(int flag) {
        return (show.get() & flag) != 0;
    }

    /**
     * The owner, their team and server operators may change settings; anyone may if nobody owns it yet. Issue #14 added
     * the team; #123 made the placer the owner (like every other owned block) and keeps the owner on a relink.
     */
    public boolean canControl(ServerPlayer player) {
        return TeamAccess.mayEdit(owner.get(), player);
    }

    @Override public UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return ownerName.get(); }
    @Override public boolean allowsEdit(ServerPlayer p) { return canControl(p); }

    // ### #107: Rift settings on the item, and old Rift Meters

    /**
     * A Rift Monitor's settings in the old Rift Meter's keys (so one reader takes both): "ch", "red", "cmp", "low",
     * "snd", "rso", "off", "src", "fb", plus the Monitor's own "out" (redstone output code), "join", "alerts", "warn".
     */
    public CompoundTag riftSettingsTag() {
        CompoundTag t = new CompoundTag();
        t.putString("ch", riftChannel.get());
        t.putInt("red", alarmRedstone.get());
        t.putInt("cmp", comparatorMode.get());
        t.putInt("low", alarmAt.get());
        t.putBoolean("snd", bell.get());
        t.putBoolean("rso", redstoneMode.get() == RedstoneOutput.MONITOR.code(RedstoneOutput.ON_WHILE_ALARM));
        t.putBoolean("off", onOffline.get());
        t.putBoolean("src", onSource.get());
        t.putLong("fb", flowBelow.get());
        t.putInt("out", redstoneMode.get());
        t.putBoolean("join", onJoin.get());
        t.putInt("alerts", alerts.get());
        t.putInt("warn", warnAt.get());
        return t;
    }

    /**
     * Sets this panel to watch the channel in {@code t} with its settings: a Rift Monitor's item, or an old Rift Meter
     * (its block or its item). Old Meters' values map through {@link CoreMonitorLogic#fromMeter}; the Monitor's own keys
     * win when present. The channel is kept as it is: watching still needs the owner to see it (checked every second).
     */
    public void applyRiftSettings(CompoundTag t) {
        CoreMonitorLogic.RiftSettings r = CoreMonitorLogic.fromMeter(t.getIntOr("red", 0), t.getIntOr("cmp", 0),
                t.getIntOr("low", RiftConfig.get().alarmDefaultPct()), t.getBooleanOr("snd", false),
                t.getBooleanOr("rso", true), t.getBooleanOr("off", false), t.getBooleanOr("src", false), t.getLongOr("fb", 0L));
        String ch = t.getStringOr("ch", "");
        watchKind.set((byte) CoreMonitorLogic.WATCH_RIFT);
        riftChannel.set(ch);
        linkDim.set("");
        linkPos.set((BlockPos) null);
        alarmAt.set((byte) r.alarmAt());
        bell.set(r.bell());
        alarmRedstone.set((byte) r.redstone());
        redstoneMode.set((byte) (t.contains("out") ? RedstoneOutput.MONITOR.load(t.getIntOr("out", 0)) : r.output()));
        comparatorMode.set((byte) r.cmp());
        onOffline.set(r.onOffline());
        onSource.set(r.onSource());
        flowBelow.set(r.flowBelow());
        onJoin.set(t.getBooleanOr("join", r.onJoin()));
        alerts.set(Alerts.load(t.getIntOr("alerts", r.alerts())));
        if (t.contains("warn")) warnAt.set((byte) Math.max(0, Math.min(100, t.getIntOr("warn", 25))));
        alerting.resetRift();
        tick = 0;
        setChanged();
    }

    /** #106 / #107: a Rift Monitor keeps its channel and alarms on its item (as the Meter did); core kinds keep nothing. */
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (watchesRift()) components.set(RiftContent.SETTINGS.get(), CustomData.of(riftSettingsTag()));
    }

    /** A Monitor item with Rift settings (a broken Rift Monitor, or an old Rift Meter item) places a Rift Monitor. */
    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(RiftContent.SETTINGS.get());
        if (d != null && level instanceof ServerLevel) applyRiftSettings(d.copyTag());
    }

    /**
     * #107: an old Rift Meter at this spot just became this Monitor (LoadMigrations). It keeps the Meter's channel,
     * alarms, redstone and owner, and faces a side with room in front where it joins no other Monitor.
     */
    @Override
    public void takeOver(CompoundTag data) {
        applyRiftSettings(data.getCompoundOrEmpty("rd_set"));
        String o = data.getStringOr("rd_owner", "");
        if (!o.isEmpty()) {
            try {
                owner.set(UUID.fromString(o));
                ownerName.set(data.getStringOr("rd_owner_name", ""));
            } catch (IllegalArgumentException ignored) {
                // a broken owner id: nobody owns it, the first linker claims it (#123)
            }
        }
        faceOpenSide();
    }

    private void faceOpenSide() {
        Direction[] sides = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        boolean[] open = new boolean[4], joins = new boolean[4];
        for (int i = 0; i < 4; i++) {
            Direction f = sides[i];
            BlockPos front = worldPosition.relative(f);
            open[i] = !level.getBlockState(front).isCollisionShapeFullBlock(level, front);
            for (Direction d : new Direction[]{Direction.UP, Direction.DOWN, f.getClockWise(), f.getCounterClockWise()}) {
                BlockState n = level.getBlockState(worldPosition.relative(d));
                if (n.getBlock() instanceof CoreMonitor && n.getValue(CoreMonitor.FACING) == f) joins[i] = true;
            }
        }
        Direction pick = sides[CoreMonitorLogic.pickFacing(open, joins)];
        if (getBlockState().getValue(CoreMonitor.FACING) != pick) level.setBlock(worldPosition, getBlockState().setValue(CoreMonitor.FACING, pick), Block.UPDATE_ALL);
    }

    /** #123: the player who places a panel owns it, like every other owned block. */
    @Override
    public void onTilePlaced(BlockPlaceContext context, BlockState state) {
        if (context.getPlayer() != null) {
            owner.set(context.getPlayer().getUUID());
            ownerName.set(context.getPlayer().getGameProfile().name());
        }
        limitsChecked.set(true); // #684: a new panel is not from before #649: limits on a core it links to are not its own
    }

    @Override
    public void receivePacketFromClient(MCDataInput data, ServerPlayer player, int id) {
        super.receivePacketFromClient(data, player, id);
        MonitorPackets.fromClient(this, data, player, id);
    }

    @Override
    public void receivePacketFromServer(MCDataInput data, int id) {
        if (!MonitorPackets.fromServer(this, data, id)) super.receivePacketFromServer(data, id);
    }

    /**
     * The settings menu always runs on the origin (bottom-left) panel, but the player may have clicked the far corner of a
     * 4x4 screen, up to ~4.3 blocks away from it. BC's default (8 blocks from the menu's block) then closed the menu at
     * once (DA 1.1.1). 13 blocks = 8 + the screen's diagonal, with margin.
     */
    @Override
    public int getAccessDistanceSq() {
        return 13 * 13;
    }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        // Holding a block: place it (building a bigger screen against this one), don't open the settings.
        if (hand != InteractionHand.MAIN_HAND || player.getItemInHand(hand).getItem() instanceof BlockItem) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            TileCoreMonitor target = originPanel();
            sp.openMenu(target, target.getBlockPos());
        }
        return InteractionResult.SUCCESS;
    }

    /** The linked core if its chunk is loaded right now; never loads anything. */
    @Nullable
    public TileEnergyCore findCore() {
        return findTarget() instanceof TileEnergyCore core ? core : null;
    }

    /** #175: is the linked spot's chunk loaded right now? (Never loads it.) */
    boolean targetChunkLoaded() {
        if (!(level instanceof ServerLevel sl) || !isLinked() || watchesRift()) return false;
        ServerLevel target = sl.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(linkDim.get())));
        return target != null && LoadedLookup.isLoaded(target, linkPos.get());
    }

    /** #107: the linked Energy Core or Compact Energy Core's tile, if its chunk is loaded right now. */
    @Nullable
    public BlockEntity findTarget() {
        if (!(level instanceof ServerLevel sl) || !isLinked() || watchesRift()) return null;
        ServerLevel target = sl.getServer().getLevel(ResourceKey.create(Registries.DIMENSION, Identifier.parse(linkDim.get())));
        if (target == null || !LoadedLookup.isLoaded(target, linkPos.get())) return null;
        return LoadedLookup.blockEntity(target, linkPos.get());
    }

    /** The tile at a binder's saved position if loaded (null otherwise or off the server). */
    @Nullable
    private BlockEntity targetAt(GlobalPos pos) {
        if (!(level instanceof ServerLevel sl)) return null;
        ServerLevel target = sl.getServer().getLevel(pos.dimension());
        if (target == null || !LoadedLookup.isLoaded(target, pos.pos())) return null;
        return LoadedLookup.blockEntity(target, pos.pos());
    }

    /**
     * Links this panel and every connected panel facing the same way (one screen) to the core. #648: only the panels the
     * player may change; a stranger's panel joined to the screen keeps its own link and owner.
     */
    public int linkScreen(GlobalPos core, Player player) {
        Set<TileCoreMonitor> panels = connectedPanels(level, worldPosition);
        if (player instanceof ServerPlayer sp) panels.removeIf(p -> p != this && !p.canControl(sp));
        releaseLimits(panels, core); // #649
        // #123: the screen keeps its owner on a relink (a teammate or op does not take it over); nobody owns it: the linker does
        UUID keep = CoreMonitorLogic.ownerAfterLink(owner.get(), player.getUUID());
        String keepName = keep.equals(owner.get()) ? ownerName.get() : player.getName().getString();
        // #107: an Energy Core or a Compact Energy Core (a far one that is not loaded counts as an Energy Core until seen)
        BlockEntity at = targetAt(core);
        int kind = at instanceof CompactCoreTile ? CoreMonitorLogic.WATCH_COMPACT
                : DeReactorSource.coreOf(at) != null || DeReactorSource.mocked(core) ? CoreMonitorLogic.WATCH_REACTOR : CoreMonitorLogic.WATCH_CORE;
        for (TileCoreMonitor p : panels) {
            // #15: a screen's first reactor link moves a still-default 10% alarm level to 20% (the field alarm)
            if (kind == CoreMonitorLogic.WATCH_REACTOR) p.alarmAt.set((byte) ReactorWatch.fieldLevelOnLink(p.alarmAt.get(), p.watchesReactor()));
            p.watchKind.set((byte) kind);
            p.riftChannel.set("");
            p.riftName.set("");
            p.owner.set(keep);
            p.ownerName.set(keepName);
            p.linkDim.set(core.dimension().identifier().toString());
            p.linkPos.set(core.pos());
            p.limitsChecked.set(true); // #649: a new link: limits already on that core are not this screen's
            p.loaded.set(false);
            p.chunkLoaded.set(false);
            p.tick = 0;
        }
        return panels.size();
    }

    public static Set<TileCoreMonitor> connectedPanels(Level level, BlockPos start) {
        Set<TileCoreMonitor> found = new HashSet<>();
        if (!(level.getBlockEntity(start) instanceof TileCoreMonitor first)) return found;
        Direction facing = first.getBlockState().getValue(CoreMonitor.FACING);
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        Set<BlockPos> seen = new HashSet<>();
        while (!queue.isEmpty() && found.size() < MAX_SIZE * MAX_SIZE * 4) {
            BlockPos p = queue.poll();
            if (!seen.add(p)) continue;
            if (!(level.getBlockEntity(p) instanceof TileCoreMonitor m) || m.getBlockState().getValue(CoreMonitor.FACING) != facing) continue;
            found.add(m);
            for (Direction d : new Direction[]{Direction.UP, Direction.DOWN, facing.getClockWise(), facing.getCounterClockWise()}) {
                queue.add(p.relative(d));
            }
        }
        return found;
    }
}
