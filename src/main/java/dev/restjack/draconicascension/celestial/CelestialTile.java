package dev.restjack.draconicascension.celestial;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import codechicken.lib.data.MCDataInput;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.brandonscore.lib.IInteractTile;
import com.brandon3055.brandonscore.lib.datamanager.DataFlags;
import com.brandon3055.brandonscore.lib.datamanager.ManagedBool;
import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;
import com.brandon3055.brandonscore.lib.datamanager.ManagedInt;
import com.brandon3055.brandonscore.lib.datamanager.ManagedLong;
import com.brandon3055.brandonscore.lib.datamanager.ManagedString;
import com.brandon3055.brandonscore.lib.datamanager.ManagedTextComponent;
import com.brandon3055.brandonscore.lib.datamanager.ManagedUUID;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.ui.RedstoneControl;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static dev.restjack.draconicascension.celestial.CelestialLogic.*;

/**
 * Celestial Manipulator, Wyvern / Draconic / Chaotic (one block entity). DE's ten actions with the tier's prices, a
 * redstone mode (Off, Pulse, Strength, Night), Draconic+ weather lock and longer skips, Chaotic time speed (the
 * Overworld clock's rate). Who may use it follows the tier's rule in the config. Every reply lands in {@link #status}.
 */
public class CelestialTile extends TileBCore implements MenuProvider, IInteractTile, dev.restjack.draconicascension.team.Owned {
    /** Client to server: run an action (byte; -2 = Stop). */
    public static final int PKT_ACTION = 50;
    /** Client to server: change a setting (byte which, int value). */
    public static final int PKT_SET = 51;
    public static final int SET_DAYS = 0, SET_RS_MODE = 1, SET_RS_ACTION = 2, SET_LOCK = 3, SET_SPEED = 4, SET_OWNER_ONLY = 5, SET_NOTICE = 6;
    public static final int STOP = -2;

    /** Weather lock / time speed state for the screen and Jade. */
    public static final int ST_OFF = 0, ST_ON = 1, ST_NO_POWER = 2, ST_HELD = 3, ST_CYCLE_OFF = 4, ST_DISABLED = 5;

    private final int tier;
    /** Creative Celestial Manipulator (#181): the buffer stays full, so nothing costs power. */
    private final boolean creative;
    public final OPStorage opStorage;

    // Run
    public final ManagedBool active = register(new ManagedBool("active", false, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte runAction = register(new ManagedByte("run_action", (byte) -1, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedString runBy = register(new ManagedString("run_by", "", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedLong targetTime = register(new ManagedLong("target_time", 0L, DataFlags.SAVE_NBT_SYNC_TILE));
    // Settings (also kept on the item)
    public final ManagedByte days = register(new ManagedByte("days", (byte) 1, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte rsMode = register(new ManagedByte("rs_mode", (byte) RS_OFF, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte rsAction = register(new ManagedByte("rs_act", (byte) CLEAR, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte lock = register(new ManagedByte("lock", (byte) LOCK_OFF, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte speed = register(new ManagedByte("speed", (byte) NORMAL_RATE, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool ownerOnly = register(new ManagedBool("owner_only", false, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedBool notice = register(new ManagedBool("notice", false, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedUUID owner = register(new ManagedUUID("owner", (UUID) null, DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedString ownerName = register(new ManagedString("owner_name", "", DataFlags.SAVE_NBT_SYNC_TILE));
    public final ManagedByte rsLast = register(new ManagedByte("rs_last", (byte) 0, DataFlags.SAVE_NBT));
    // Screen-only data
    public final ManagedTextComponent status = register(new ManagedTextComponent("status", DataFlags.SYNC_CONTAINER));
    public final ManagedInt statusSeq = register(new ManagedInt("status_seq", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedBool raining = register(new ManagedBool("raining", false, DataFlags.SYNC_CONTAINER));
    public final ManagedBool thundering = register(new ManagedBool("thundering", false, DataFlags.SYNC_CONTAINER));
    public final ManagedInt cooldown = register(new ManagedInt("cooldown", 0, DataFlags.SYNC_CONTAINER));
    public final ManagedByte lockState = register(new ManagedByte("lock_state", (byte) ST_OFF, DataFlags.SYNC_TILE));
    public final ManagedByte speedState = register(new ManagedByte("speed_state", (byte) ST_OFF, DataFlags.SYNC_TILE));
    public final ManagedByte worldRate = register(new ManagedByte("world_rate", (byte) NORMAL_RATE, DataFlags.SYNC_CONTAINER));
    public final ManagedString heldBy = register(new ManagedString("held_by", "", DataFlags.SYNC_CONTAINER));
    /** Client only (#72): the pendant's turn in degrees, its speed in degrees per tick, and the last frame's time. */
    public float renderAngle, renderSpeed = CelestialLook.IDLE, renderTime = -1;

    private int lastComparator = -1;

    public CelestialTile(BlockPos pos, BlockState state) {
        super(Celestials.TILE.get(), pos, state);
        tier = tierOf(state.getBlock() instanceof CelestialBlock b ? b.tier : WYVERN);
        creative = state.getBlock() instanceof CelestialBlock b && b.creative;
        long buf = tuning().buffer()[tier];
        opStorage = new OPStorage(this, buf, buf, 0);
        capManager.setManaged("energy", CapabilityOP.OP, opStorage).syncContainer();
        notice.set(CelestialConfig.noticeByDefault());
    }

    public int tier() {
        return tier;
    }

    /** Creative Celestial Manipulator (#181). */
    public boolean creative() {
        return creative;
    }

    public Tuning tuning() {
        return CelestialConfig.tuning();
    }

    public int pickedDays() {
        return days(tuning(), tier, days.get());
    }

    public int speedIndex() {
        return rateIndex(speed.get());
    }

    public int lockIndex() {
        return clamp(lock.get(), LOCK_OFF, LOCK_STORM);
    }

    public int rsModeIndex() {
        return RS.load(rsMode.get());
    }

    public int rsActionIndex() {
        return clamp(rsAction.get(), 0, ACTIONS - 1);
    }

    /** Cost of an action right now (client or server). */
    public long costOf(int action) {
        return CelestialLogic.costOf(tuning(), tier, action, level == null ? 0 : level.getOverworldClockTime(), pickedDays());
    }

    public long skipLength(int action) {
        return CelestialLogic.skipLength(tuning(), tier, action, level == null ? 0 : level.getOverworldClockTime(), pickedDays());
    }

    // ------------------------------------------------------------------ tick

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) {
            clientEffects();
            return;
        }
        Tuning u = tuning();
        if (opStorage.getMaxOPStored() != u.buffer()[tier]) opStorage.setCapacity(Math.max(u.buffer()[tier], opStorage.getOPStored()));
        if (opStorage.maxReceive() != opStorage.getMaxOPStored()) opStorage.setMaxReceive(opStorage.getMaxOPStored());
        topUp();

        boolean on = CelestialConfig.enabled();
        if (active.get()) {
            if (on) warpStep(sl);
            else stopWarp(Component.translatable("msg.draconicascension.celestial.disabled"));
        }
        tickLock(sl, u, on);
        tickSpeed(sl, u, on);
        topUp(); // #310: refills after the lock, speed and warp payments too, so no one sees it short until the next tick

        if (onInterval(20)) {
            raining.set(sl.getWeatherData().isRaining());
            thundering.set(sl.getWeatherData().isThundering());
            cooldown.set(cooldownLeft());
            dev.restjack.draconicascension.ManagedBytes.set(worldRate, (byte) nearestRate(sl.clockManager().getRate(worldClock(sl))));
            if (on && rsModeIndex() == RS_NIGHT && rsLast.get() > 0 && !active.get() && isNight(sl.getOverworldClockTime())) {
                run(SUNRISE, null, "night", true);
            }
            int c = comparator();
            if (c != lastComparator) {
                lastComparator = c;
                level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
            }
        }
    }

    /** Creative (#181): the buffer is full, so nothing costs power. */
    private void topUp() {
        if (creative) opStorage.modifyEnergyStored(opStorage.getMaxOPStored() - opStorage.getOPStored());
    }

    private void clientEffects() {
        var r = level.getRandom();
        double x = worldPosition.getX() + 0.5, y = worldPosition.getY() + 0.7, z = worldPosition.getZ() + 0.5;
        if (active.get()) {
            level.addParticle(ParticleTypes.END_ROD, x + r.nextGaussian() * 0.15, y, z + r.nextGaussian() * 0.15, 0, 0.12 + r.nextDouble() * 0.1, 0);
        } else if (lockState.get() == ST_ON || speedState.get() == ST_ON) {
            if (r.nextInt(6) == 0) level.addParticle(ParticleTypes.WITCH, x + r.nextGaussian() * 0.2, y, z + r.nextGaussian() * 0.2, 0, 0.05, 0);
        } else if (r.nextInt(20) == 0) {
            level.addParticle(ParticleTypes.PORTAL, x, y, z, r.nextGaussian() * 0.2, 0.1, r.nextGaussian() * 0.2);
        }
    }

    static Holder<WorldClock> worldClock(ServerLevel sl) {
        return sl.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(WorldClocks.OVERWORLD);
    }

    private String key() {
        return level.dimension().identifier() + "|" + worldPosition.getX() + "," + worldPosition.getY() + "," + worldPosition.getZ();
    }

    private static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }

    // ------------------------------------------------------------------ weather lock

    private void tickLock(ServerLevel sl, Tuning u, boolean on) {
        if (!hasLock(tier)) return;
        CelestialData d = CelestialData.get(sl.getServer());
        int want = lockIndex();
        if (!on || want == LOCK_OFF) {
            releaseLock(d);
            dev.restjack.draconicascension.ManagedBytes.set(lockState, (byte) (on ? ST_OFF : ST_DISABLED));
            return;
        }
        long t = now(sl.getServer());
        String me = key();
        if (!mayClaim(d.lockHolder, me, d.lockSeen, t)) {
            dev.restjack.draconicascension.ManagedBytes.set(lockState, (byte) ST_HELD);
            heldBy.set(d.lockHolder);
            return;
        }
        long cost = u.lockPerTick()[tier];
        if (opStorage.getOPStored() < cost) {
            if (lockState.get() == ST_ON) setStatus(Component.translatable("msg.draconicascension.celestial.lock_paused").withStyle(ChatFormatting.RED));
            releaseLock(d);
            dev.restjack.draconicascension.ManagedBytes.set(lockState, (byte) ST_NO_POWER);
            return;
        }
        opStorage.modifyEnergyStored(-cost);
        if (!me.equals(d.lockHolder)) {
            d.lockHolder = me;
            d.changed();
        }
        d.lockSeen = t;
        dev.restjack.draconicascension.ManagedBytes.set(lockState, (byte) ST_ON);
        heldBy.set("");
        if (onInterval(20) || !lockMatches(want, sl.getWeatherData().isRaining(), sl.getWeatherData().isThundering())) {
            WeatherSet w = lockPlan(want);
            var weather = sl.getWeatherData();
            weather.setRaining(w.rain());
            weather.setThundering(w.thunder());
            weather.setClearWeatherTime(w.clearTime());
            weather.setRainTime(w.rainTime());
            weather.setThunderTime(w.thunderTime());
        }
    }

    private void releaseLock(CelestialData d) {
        if (level != null && !d.lockHolder.isEmpty() && d.lockHolder.equals(key())) {
            d.lockHolder = "";
            d.changed();
        }
    }

    // ------------------------------------------------------------------ time speed

    private void tickSpeed(ServerLevel sl, Tuning u, boolean on) {
        if (!hasSpeed(tier)) return;
        CelestialData d = CelestialData.get(sl.getServer());
        int want = speedIndex();
        if (!on || want == NORMAL_RATE) {
            releaseSpeed(sl, d);
            dev.restjack.draconicascension.ManagedBytes.set(speedState, (byte) (on ? ST_OFF : ST_DISABLED));
            return;
        }
        if (!Boolean.TRUE.equals(sl.getServer().getGlobalGameRules().get(GameRules.ADVANCE_TIME))) {
            releaseSpeed(sl, d);
            dev.restjack.draconicascension.ManagedBytes.set(speedState, (byte) ST_CYCLE_OFF);
            return;
        }
        long t = now(sl.getServer());
        String me = key();
        if (!mayClaim(d.speedHolder, me, d.speedSeen, t)) {
            dev.restjack.draconicascension.ManagedBytes.set(speedState, (byte) ST_HELD);
            heldBy.set(d.speedHolder);
            return;
        }
        long cost = speedCost(u, want);
        if (opStorage.getOPStored() < cost) {
            if (speedState.get() == ST_ON) setStatus(Component.translatable("msg.draconicascension.celestial.speed_paused").withStyle(ChatFormatting.RED));
            releaseSpeed(sl, d);
            dev.restjack.draconicascension.ManagedBytes.set(speedState, (byte) ST_NO_POWER);
            return;
        }
        opStorage.modifyEnergyStored(-cost);
        float rate = RATES[want];
        var clock = worldClock(sl);
        if (Math.abs(sl.clockManager().getRate(clock) - rate) > 1e-4F) sl.clockManager().setRate(clock, rate);
        if (!me.equals(d.speedHolder) || d.appliedRate != rate) {
            d.speedHolder = me;
            d.appliedRate = rate;
            d.changed();
        }
        d.speedSeen = t;
        dev.restjack.draconicascension.ManagedBytes.set(speedState, (byte) ST_ON);
        heldBy.set("");
    }

    /** Lets go of time speed; puts the day back to normal if the rate is still the one DA set. */
    private void releaseSpeed(ServerLevel sl, CelestialData d) {
        if (d.speedHolder.isEmpty() || !d.speedHolder.equals(key())) return;
        var clock = worldClock(sl);
        if (resetRate(d.appliedRate, sl.clockManager().getRate(clock))) sl.clockManager().setRate(clock, 1F);
        d.speedHolder = "";
        d.appliedRate = 1F;
        d.changed();
    }

    /**
     * #548: loaded blocks on a server (not the client's copies), so {@code /da celestial} finds the ones set to lock
     * the weather or change time speed. Server thread only; weak, so a block that is gone never stays here.
     */
    private static final java.util.Set<CelestialTile> LOADED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    /** #548: every loaded block on the server, in no order. */
    public static java.util.List<CelestialTile> loaded() {
        java.util.List<CelestialTile> out = new java.util.ArrayList<>();
        for (CelestialTile t : LOADED) if (!t.isRemoved() && t.level instanceof ServerLevel) out.add(t);
        return out;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel) LOADED.add(this);
    }

    /** #548: the key this block holds the weather lock or time speed under in {@link CelestialData}. */
    public String holderKey() {
        return key();
    }

    /**
     * #548 {@code /da celestial clear}: weather lock off and time speed back to normal, and the shared claims let go
     * (the day speed goes back to 1x when it is still the one DA set). Logged on the celestial audit line. False when
     * nothing was set.
     */
    public boolean adminClear(String by) {
        boolean set = lockIndex() != LOCK_OFF || speedIndex() != NORMAL_RATE;
        lock.set((byte) LOCK_OFF);
        speed.set((byte) NORMAL_RATE);
        if (level instanceof ServerLevel sl) {
            CelestialData d = CelestialData.get(sl.getServer());
            set |= key().equals(d.lockHolder) || key().equals(d.speedHolder);
            releaseLock(d);
            if (hasSpeed(tier)) releaseSpeed(sl, d);
            dev.restjack.draconicascension.ManagedBytes.set(lockState, (byte) ST_OFF);
            dev.restjack.draconicascension.ManagedBytes.set(speedState, (byte) ST_OFF);
            if (set) dev.restjack.draconicascension.AuditLog.line(dev.restjack.draconicascension.AuditLog.Area.CELESTIAL,
                    "Celestial Manipulator ({}) at {} in {}: weather lock and time speed cleared by {} (/da celestial clear)",
                    TIER_NAMES[tier], worldPosition.toShortString(), sl.dimension().identifier(), by);
        }
        setChanged();
        return set;
    }

    /** Broken or unloaded: let go of the weather lock and time speed. */
    @Override
    public void setRemoved() {
        LOADED.remove(this); // #548
        if (level instanceof ServerLevel sl && sl.getServer() != null && sl.getServer().overworld() != null) {
            try {
                CelestialData d = CelestialData.get(sl.getServer());
                releaseLock(d);
                if (hasSpeed(tier)) releaseSpeed(sl, d);
            } catch (RuntimeException e) {
                DraconicAscension.LOG.warn("Celestial Manipulator could not let go of its claims: {}", e.toString());
            }
        }
        super.setRemoved();
    }

    // ------------------------------------------------------------------ actions

    public int cooldownLeft() {
        if (!(level instanceof ServerLevel sl)) return cooldown.get();
        return CelestialLogic.cooldownLeft(CelestialLogic.cooldownSeconds(creative, tuning().cooldownSeconds()[tier]), // #193: Creative has none
                now(sl.getServer()), CelestialData.get(sl.getServer()).lastRun[tier]);
    }

    /**
     * Starts an action. {@code player} = null for redstone or the night trigger (they run as the owner, no permission
     * check). {@code by} = "p:Name", "rs" or "night". {@code quiet}: no status line when nothing happens (night trigger).
     */
    public void run(int action, @Nullable ServerPlayer player, String by, boolean quiet) {
        if (!(level instanceof ServerLevel sl)) return;
        if (action == STOP) {
            if (player != null && !mayUse(player)) {
                lockedStatus();
            } else if (active.get()) {
                runBy.set(by);
                stopWarp(Component.translatable("msg.draconicascension.celestial.stopped", clock(sl.getOverworldClockTime())));
            } else if (!quiet) {
                setStatus(Component.translatable("msg.draconicascension.celestial.nothing_to_stop"));
            }
            return;
        }
        if (!validAction(action)) return;
        if (!CelestialConfig.enabled()) {
            setStatus(Component.translatable("msg.draconicascension.celestial.disabled").withStyle(ChatFormatting.RED));
            return;
        }
        if (active.get()) {
            if (!quiet) setStatus(Component.translatable("msg.draconicascension.celestial.busy", label(runAction.get())).withStyle(ChatFormatting.GOLD));
            return;
        }
        if (player != null && !mayUse(player)) {
            lockedStatus();
            return;
        }
        boolean op = player != null && isOp(player);
        int cd = cooldownLeft();
        if (cd > 0 && !op) {
            if (!quiet) setStatus(Component.translatable("msg.draconicascension.celestial.cooldown", NumberFormat.duration(cd)).withStyle(ChatFormatting.GOLD));
            return;
        }
        String already = already(action, sl.getWeatherData().isRaining(), sl.getWeatherData().isThundering());
        if (already != null) {
            if (!quiet) setStatus(Component.translatable("msg.draconicascension.celestial." + already).withStyle(ChatFormatting.GOLD));
            return;
        }
        if (isWeather(action) && hasLock(tier) && lockIndex() != LOCK_OFF) {
            setStatus(Component.translatable("msg.draconicascension.celestial.lock_on").withStyle(ChatFormatting.GOLD));
            return;
        }
        long cost = costOf(action);
        if (opStorage.getOPStored() < cost) {
            if (!quiet) setStatus(Component.translatable("msg.draconicascension.celestial.power", NumberFormat.shortNum(cost), NumberFormat.shortNum(opStorage.getOPStored())).withStyle(ChatFormatting.RED));
            return;
        }
        if (player != null && owner.isNull()) setOwner(player); // first allowed user claims an unowned block
        runAction.set((byte) action);
        runBy.set(by);
        // The cooldown starts now, not at the finish, so a second block can't start while this one warps.
        // #193: a Creative run leaves the shared Chaotic time alone (saved data keeps its shape).
        if (CelestialLogic.startsCooldown(creative)) {
            CelestialData data = CelestialData.get(sl.getServer());
            data.lastRun[tier] = now(sl.getServer());
            data.changed();
        }
        cooldown.set(cooldownLeft());
        if (isWeather(action)) {
            opStorage.modifyEnergyStored(-cost);
            topUp(); // #310: a button press pays between ticks; Creative is full again at once
            boolean rain = action != CLEAR, storm = action == STORM;
            int time = (10 * 60 * 20) + sl.getRandom().nextInt(20 * 60 * 20);
            var weather = sl.getWeatherData();
            weather.setRaining(rain);
            weather.setThundering(storm);
            weather.setRainTime(rain ? time : 0);
            weather.setThunderTime(storm ? time : 0);
            weather.setClearWeatherTime(rain ? 0 : time);
            raining.set(rain);
            thundering.set(storm);
            sl.playSound(null, worldPosition, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1F, 0.6F);
            finished(label(action));
        } else {
            targetTime.set(sl.getOverworldClockTime() + skipLength(action));
            active.set(true);
            sl.playSound(null, worldPosition, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1F, 1.2F);
            setStatus(Component.translatable("msg.draconicascension.celestial.running", label(action), NumberFormat.shortNum(cost)).withStyle(ChatFormatting.AQUA));
        }
    }

    private void warpStep(ServerLevel sl) {
        long left = targetTime.get() - sl.getOverworldClockTime();
        if (left <= 0) {
            stopWarp(label(runAction.get()));
            return;
        }
        long ticks = CelestialLogic.warpStep(tuning(), tier, left, opStorage.getOPStored());
        if (ticks <= 0) {
            stopWarp(Component.translatable("msg.draconicascension.celestial.out_of_power", clock(sl.getOverworldClockTime())));
            return;
        }
        sl.clockManager().addTicks(worldClock(sl), (int) ticks);
        opStorage.modifyEnergyStored(-ticks * tuning().opPerSkippedTick()[tier]);
        if (left - ticks <= 0) stopWarp(label(runAction.get()));
    }

    private void stopWarp(Component what) {
        active.set(false);
        level.playSound(null, worldPosition, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1F, 1.2F);
        finished(what);
    }

    /** Status line, server log, chat notice, cooldown display (the cooldown itself started in {@link #run}). */
    private void finished(Component what) {
        setStatus(Component.translatable("msg.draconicascension.celestial.done", what).withStyle(ChatFormatting.GREEN));
        if (!(level instanceof ServerLevel sl)) return;
        Component who = whoName();
        dev.restjack.draconicascension.AuditLog.line(dev.restjack.draconicascension.AuditLog.Area.CELESTIAL, "Celestial Manipulator ({}) at {} in {}: {} -> {}", TIER_NAMES[tier], worldPosition.toShortString(), sl.dimension().identifier(), who.getString(), what.getString());
        cooldown.set(cooldownLeft());
        tellEveryone(sl, Component.translatable("msg.draconicascension.celestial.notice", who, what));
    }

    /** Chat notice to everyone, only with the block's notice toggle on (off by default). Every change is logged anyway. */
    private void tellEveryone(ServerLevel sl, Component what) {
        if (!notice.get()) return;
        Feedback.everyone(sl.getServer(), getBlockState().getBlock().getName(), Feedback.line(Feedback.Kind.NOTICE, what));
    }

    private Component whoName() {
        String by = runBy.get();
        if (by.startsWith("p:")) return Component.literal(by.substring(2));
        if (by.equals("night")) return Component.translatable("msg.draconicascension.celestial.by_night");
        return Component.translatable("msg.draconicascension.celestial.by_redstone");
    }

    public static Component label(int action) {
        return validAction(action) ? Component.translatable("screen.draconicascension.celestial.action." + KEYS[action]) : Component.literal("-");
    }

    public void setStatus(Component c) {
        status.set(c);
        statusSeq.set(statusSeq.get() + 1);
    }

    public int comparator() {
        return CelestialLogic.comparator(opStorage.getOPStored(), opStorage.getMaxOPStored());
    }

    // ------------------------------------------------------------------ owner and permission

    public int rule() {
        return tuning().rule()[tier];
    }

    static boolean isOp(ServerPlayer p) {
        MinecraftServer s = p.level().getServer();
        return dev.restjack.draconicascension.team.TeamAccess.isOp(p) || (s != null && s.isSingleplayerOwner(p.nameAndId()));
    }

    /** The tier's rule (config) plus the owner lock. */
    public boolean mayUse(ServerPlayer p) {
        var who = who(p);
        return CelestialLogic.mayUse(rule(), ownerOnly.get(), who.op(), !who.unowned(), who.owner(), who.team());
    }

    /** #135: the shared check; the single-player host counts as an op here. */
    private dev.restjack.draconicascension.team.TeamRules.Who who(ServerPlayer p) {
        return dev.restjack.draconicascension.team.TeamAccess.who(p.level().getServer(), owner.get(), p.getUUID()).withOp(isOp(p));
    }

    /** Owner, the owner's team or an operator (who may change the owner lock). */
    private boolean isOwnerOrTeam(ServerPlayer p) {
        var who = who(p);
        return CelestialLogic.mayUse(RULE_TEAM, true, who.op(), !who.unowned(), who.owner(), who.team());
    }

    // issue #14: the shared owner model; settings (the lock) follow isOwnerOrTeam, which also lets the single-player host in
    @Override public UUID accessOwner() { return owner.get(); }
    @Override public String accessOwnerName() { return ownerName.get(); }
    @Override public boolean allowsEdit(ServerPlayer p) { return isOwnerOrTeam(p); }

    public void setOwner(@Nullable Player player) {
        owner.set(player == null ? null : player.getUUID());
        ownerName.set(player == null ? "" : player.getName().getString());
    }

    private void lockedStatus() {
        setStatus(rule() == RULE_OP ? dev.restjack.draconicascension.team.TeamAccess.opsOnly() : dev.restjack.draconicascension.team.TeamAccess.blocked(ownerName.get())); // issue #14: the shared lines
    }

    // ------------------------------------------------------------------ packets, redstone, menu

    @Override
    public void receivePacketFromClient(MCDataInput data, ServerPlayer client, int id) {
        if (id == PKT_ACTION) {
            run(data.readByte(), client, "p:" + client.getName().getString(), false);
        } else if (id == PKT_SET) {
            int which = data.readByte(), v = data.readInt();
            if (which == SET_OWNER_ONLY) {
                if (!isOwnerOrTeam(client)) {
                    lockedStatus();
                    return;
                }
                if (owner.isNull()) setOwner(client);
                ownerOnly.set(v != 0);
                setStatus(onOff("owner_only", v != 0));
                return;
            }
            if (!mayUse(client)) {
                lockedStatus();
                return;
            }
            if (owner.isNull()) setOwner(client);
            ServerLevel sl = (ServerLevel) level;
            switch (which) {
                case SET_DAYS -> {
                    days.set((byte) days(tuning(), tier, v));
                    setStatus(Component.translatable("msg.draconicascension.celestial.days", pickedDays(), NumberFormat.shortNum(costOf(SKIP_DAYS))));
                }
                case SET_RS_MODE -> {
                    rsMode.set((byte) RS.load(v));
                    rsLast.set((byte) level.getBestNeighborSignal(worldPosition));
                    setStatus(Component.translatable(RedstoneControl.LINE,
                            Component.translatable(RS.choice(rsModeIndex()).key()).withStyle(ChatFormatting.GOLD)));
                }
                case SET_RS_ACTION -> {
                    rsAction.set((byte) clamp(v, 0, ACTIONS - 1));
                    setStatus(Component.translatable("msg.draconicascension.celestial.rs_action", label(rsActionIndex())));
                }
                case SET_LOCK -> {
                    if (!hasLock(tier)) return;
                    int before = lockIndex();
                    lock.set((byte) clamp(v, LOCK_OFF, LOCK_STORM));
                    Component name = Component.translatable("screen.draconicascension.celestial.lock." + LOCK_KEYS[lockIndex()]);
                    setStatus(Component.translatable("msg.draconicascension.celestial.lock_set", name, NumberFormat.shortNum(lockIndex() == LOCK_OFF ? 0 : tuning().lockPerTick()[tier])));
                    if (before != lockIndex()) {
                        logSetting(sl, client, "weather lock", LOCK_KEYS[lockIndex()]);
                        tellEveryone(sl, Component.translatable("msg.draconicascension.celestial.notice.lock", client.getName(), name));
                    }
                }
                case SET_SPEED -> {
                    if (!hasSpeed(tier)) return;
                    int before = speedIndex();
                    speed.set((byte) rateIndex(v));
                    Component name = Component.literal(RATE_LABELS[speedIndex()] + "x");
                    setStatus(Component.translatable("msg.draconicascension.celestial.speed_set", name, NumberFormat.shortNum(speedCost(tuning(), speedIndex()))));
                    if (before != speedIndex()) {
                        logSetting(sl, client, "day speed", RATE_LABELS[speedIndex()] + "x");
                        tellEveryone(sl, Component.translatable("msg.draconicascension.celestial.notice.speed", client.getName(), name));
                    }
                }
                case SET_NOTICE -> {
                    notice.set(v != 0);
                    setStatus(onOff("notice", v != 0));
                }
                default -> {}
            }
        } else super.receivePacketFromClient(data, client, id);
    }

    /** Server log line for a lock or speed change: who, where (dimension and position) and the new value ([auditLog] celestial, #122). */
    private void logSetting(ServerLevel sl, ServerPlayer p, String what, String value) {
        dev.restjack.draconicascension.AuditLog.line(dev.restjack.draconicascension.AuditLog.Area.CELESTIAL, "Celestial Manipulator ({}) at {} in {}: {} set {} to {}", TIER_NAMES[tier], worldPosition.toShortString(),
                sl.dimension().identifier(), p.getName().getString(), what, value);
    }

    private static Component onOff(String key, boolean on) {
        return Component.translatable("screen.draconicascension.celestial." + key).append(": ")
                .append(Component.translatable(on ? "screen.draconicascension.celestial.on" : "screen.draconicascension.celestial.off")
                        .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED));
    }

    /** Redstone: Pulse runs the picked action on a rising edge; Strength picks the action by signal (11-15 = Stop). */
    @Override
    public void onNeighborChange(BlockPos neighbor) {
        super.onNeighborChange(neighbor);
        if (level == null || level.isClientSide()) return;
        int s = level.getBestNeighborSignal(worldPosition), last = rsLast.get();
        if (s == last) return;
        rsLast.set((byte) s);
        if (!CelestialConfig.enabled()) return;
        switch (rsModeIndex()) {
            case RS_PULSE -> {
                if (last == 0 && s > 0) run(rsActionIndex(), null, "rs", false);
            }
            case RS_STRENGTH -> {
                int a = actionForStrength(s);
                if (a != -1) run(a == -2 ? STOP : a, null, "rs", false);
            }
            default -> {}
        }
    }

    @Override
    public InteractionResult onBlockUse(BlockState state, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player instanceof ServerPlayer) {
            player.openMenu(this, worldPosition);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
        return new CelestialMenu(id, inv, this);
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    public void addDisplayData(List<Component> list) {
        list.add(Component.literal(NumberFormat.op(opStorage.getOPStored())).withStyle(ChatFormatting.GOLD));
    }

    // ------------------------------------------------------------------ save + item

    private CompoundTag settings() {
        CompoundTag t = new CompoundTag();
        t.putLong("e", opStorage.getOPStored());
        t.putByte("days", (byte) days.get());
        t.putByte("rs", (byte) rsMode.get());
        t.putByte("rsa", (byte) rsAction.get());
        t.putByte("lock", (byte) lock.get());
        t.putByte("speed", (byte) speed.get());
        t.putBoolean("owner_only", ownerOnly.get());
        t.putBoolean("notice", notice.get());
        return t;
    }

    private void readSettings(CompoundTag t) {
        long e = Math.max(0, t.getLongOr("e", 0L));
        opStorage.setCapacity(Math.max(tuning().buffer()[tier], e));
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
        days.set((byte) days(tuning(), tier, t.getByteOr("days", (byte) 1)));
        rsMode.set((byte) RS.load(t.getByteOr("rs", (byte) RS_OFF)));
        rsAction.set((byte) clamp(t.getByteOr("rsa", (byte) CLEAR), 0, ACTIONS - 1));
        lock.set((byte) (hasLock(tier) ? clamp(t.getByteOr("lock", (byte) LOCK_OFF), LOCK_OFF, LOCK_STORM) : LOCK_OFF));
        speed.set((byte) (hasSpeed(tier) ? rateIndex(t.getByteOr("speed", (byte) NORMAL_RATE)) : NORMAL_RATE));
        ownerOnly.set(t.getBooleanOr("owner_only", false));
        notice.set(t.getBooleanOr("notice", CelestialConfig.noticeByDefault()));
    }

    private boolean isDefault() {
        return opStorage.getOPStored() <= 0 && days.get() == 1 && rsMode.get() == RS_OFF && rsAction.get() == CLEAR && lock.get() == LOCK_OFF
                && speed.get() == NORMAL_RATE && !ownerOnly.get() && notice.get() == CelestialConfig.noticeByDefault();
    }

    @Override
    public boolean saveToItem() {
        return false; // the loot table copies our own component instead (collectImplicitComponents)
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (!isDefault()) components.set(Celestials.DATA.get(), CustomData.of(settings()));
    }

    @Override
    protected void applyImplicitComponents(DataComponentGetter components) {
        super.applyImplicitComponents(components);
        CustomData d = components.get(Celestials.DATA.get());
        if (d != null) readSettings(d.copyTag());
    }

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.put("cm", settings());
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        tag.getCompound("cm").ifPresent(this::readSettings);
    }
}
