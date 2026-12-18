package dev.restjack.draconicascension.chrono;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.shield.ShieldEnergy;
import dev.restjack.draconicascension.shield.ShieldGauntlets;
import dev.restjack.draconicascension.shield.ShieldService;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #513: the Chrono burst. A Shield Gauntlet with the Chrono Burst Module in it ({@link Chronos#BURST}), worn in a
 * Curios hands slot (through Brandon's Core's equipment manager, {@link ShieldService#worn}; no Curios dependency) or
 * in the off hand, speeds up the machine its wearer looks at when they press the Chrono burst key: its block entity
 * ticker runs {@code multiplier - 1} more times a tick for {@code [chronoCrystal.burst]} seconds (default 4x for 10 s),
 * then the next burst waits the cooldown (default 30 s after it ends).
 * <p>
 * The Chrono Crystal's rules: it pays {@code base x 1.5 x multiplier} a tick ({@link ChronoLogic#cost}, the same base)
 * from the gauntlet, and ends at once without it (never half); the multiplier never goes above the server cap; the
 * blocked tag and list, other players' wards and claims and the feature switch keep it out. No stacking with a crystal:
 * a running crystal as fast or faster keeps the machine (the burst waits and pays nothing), a slower one leaves it to
 * the burst ({@link #beatsCrystal}, read by the crystal's scan). Server thread only; bursts are never saved.
 */
public final class ChronoBurst {
    private ChronoBurst() {}

    /** Lang key start of the action bar answers. */
    public static final String MSG = "msg.draconicascension.chrono_burst.";

    /** GameTests only (#484: never the shared config): one player's numbers and feature switch. */
    public record Rules(ChronoLogic.Tuning tuning, ChronoLogic.Burst burst, boolean feature) {}

    private static final Map<UUID, Rules> TEST = new ConcurrentHashMap<>();

    /** GameTests: this player's own numbers and switch ({@code null}: the shared config again). */
    public static void testRules(Player p, @Nullable Rules r) {
        if (r == null) TEST.remove(p.getUUID());
        else TEST.put(p.getUUID(), r);
    }

    static Rules rules(Player p) {
        Rules r = TEST.get(p.getUUID());
        return r != null ? r : new Rules(ChronoConfig.tuning(), ChronoConfig.burst(), ChronoConfig.featureOn());
    }

    /** One running burst. */
    private static final class Run {
        final Player player;
        final ServerLevel level;
        final BlockPos pos;
        final BlockEntity be;
        final Block block;
        final BlockEntityTicker<BlockEntity> ticker;
        final int mult;
        final long end;

        Run(Player player, ServerLevel level, BlockPos pos, BlockEntity be, BlockEntityTicker<BlockEntity> ticker, int mult, long end) {
            this.player = player;
            this.level = level;
            this.pos = pos;
            this.be = be;
            this.block = be.getBlockState().getBlock();
            this.ticker = ticker;
            this.mult = mult;
            this.end = end;
        }
    }

    private static final Map<Level, Map<Long, Run>> BY_LEVEL = new WeakHashMap<>();
    private static final Map<UUID, Run> BY_PLAYER = new HashMap<>();

    static void registerEvents() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel sl) tick(sl);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> stop(e.getEntity(), "left"));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> stop(e.getEntity(), "left"));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            BY_LEVEL.clear();
            BY_PLAYER.clear();
            TEST.clear();
        });
    }

    // ------------------------------------------------------------------ the gauntlet

    /** The first worn gauntlet with the module in it, or null. */
    public static @Nullable ShieldService.Worn module(Player p) {
        for (ShieldService.Worn w : ShieldService.worn(p, p.level().isClientSide() ? null : ShieldGauntlets.of(p)))
            if (w.stack().has(Chronos.BURST.get())) return w;
        return null;
    }

    /** Writes a worn gauntlet back to its Curios slot (the off hand holds the same stack). */
    private static void save(ShieldService.Worn w) {
        if (w.handler() != null && w.slot() >= 0 && w.slot() < w.handler().getSlots() && w.handler().getStackInSlot(w.slot()) == w.stack())
            w.handler().setStackInSlot(w.slot(), w.stack());
    }

    /**
     * Fits {@code module} (one is used) into the first worn gauntlet that has none. Returns null when fitted, else the
     * reason: {@code no_gauntlet} (none worn), {@code already} (every worn one has it already).
     */
    public static @Nullable String install(Player p, ItemStack module) {
        var worn = ShieldService.worn(p, p.level().isClientSide() ? null : ShieldGauntlets.of(p));
        if (worn.isEmpty()) return "no_gauntlet";
        for (ShieldService.Worn w : worn) {
            if (w.stack().has(Chronos.BURST.get())) continue;
            w.stack().set(Chronos.BURST.get(), ChronoBurstData.INSTALLED);
            save(w);
            if (!p.getAbilities().instabuild) module.shrink(1);
            return null;
        }
        return "already";
    }

    // ------------------------------------------------------------------ starting

    /** The Chrono burst key: aims at the block the player looks at, and answers on the action bar. */
    public static void onKey(Player p) {
        if (!(p.level() instanceof ServerLevel level)) return;
        HitResult hit = p.pick(p.blockInteractionRange(), 1F, false);
        BlockPos pos = hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : null;
        String why = startAt(p, pos);
        if (why == null) {
            Run r = BY_PLAYER.get(p.getUUID());
            Feedback.bar(p, Feedback.Kind.DONE, MSG + "started", r.mult, NumberFormat.seconds(r.end - level.getGameTime()));
            return;
        }
        ShieldService.Worn w = module(p);
        Rules rules = rules(p);
        long now = level.getGameTime();
        switch (why) {
            case "cooldown" -> Feedback.bar(p, Feedback.Kind.NOTICE, MSG + why, NumberFormat.seconds(w == null ? 0 : w.stack().get(Chronos.BURST.get()).waitLeft(now)));
            case "running" -> Feedback.bar(p, Feedback.Kind.NOTICE, MSG + why, NumberFormat.seconds(BY_PLAYER.get(p.getUUID()).end - now));
            case "crystal" -> Feedback.bar(p, Feedback.Kind.FAIL, MSG + why, crystalAt(level, pos));
            case "no_power" -> Feedback.bar(p, Feedback.Kind.FAIL, MSG + why,
                    NumberFormat.full(ChronoLogic.costPerBlock(rules.tuning().baseCost(), ChronoLogic.burstMultiplier(rules.tuning(), rules.burst()))));
            default -> Feedback.bar(p, Feedback.Kind.FAIL, MSG + why);
        }
    }

    /**
     * Starts a burst on the machine at {@code pos} (null: nothing aimed at). Returns null when it started, else why not:
     * {@code disabled} (feature off), {@code no_module} (no worn gauntlet with the module), {@code running} (this
     * player's burst still runs), {@code cooldown}, {@code no_target}, {@code blocked} (tag or list), {@code guarded}
     * (someone else's ward or claim), {@code no_machine} (no block entity that ticks), {@code crystal} (a running crystal
     * as fast or faster has it), {@code taken} (another player's burst), {@code no_power} (the gauntlet can't pay a tick).
     */
    public static @Nullable String startAt(Player p, @Nullable BlockPos pos) {
        if (!(p.level() instanceof ServerLevel level)) return "no_target";
        Rules rules = rules(p);
        if (!rules.feature()) return "disabled";
        ShieldService.Worn w = module(p);
        if (w == null) return "no_module";
        if (BY_PLAYER.containsKey(p.getUUID())) return "running";
        long now = level.getGameTime();
        ChronoBurstData data = w.stack().get(Chronos.BURST.get());
        if (data.waitLeft(now) > 0) return "cooldown";
        if (pos == null || !level.isLoaded(pos) || !level.shouldTickBlocksAt(pos)) return "no_target";
        BlockState st = level.getBlockState(pos);
        if (ChronoTile.blocked(st, rules.tuning())) return "blocked";
        if (ChronoTile.guarded(level, pos.getX() >> 4, pos.getZ() >> 4, pos.getY(), p.getUUID())) return "guarded";
        BlockEntity be = level.getBlockEntity(pos);
        BlockEntityTicker<BlockEntity> ticker = be == null ? null : ticker(level, st, be);
        if (ticker == null) return "no_machine";
        int mult = ChronoLogic.burstMultiplier(rules.tuning(), rules.burst());
        if (!ChronoLogic.burstBeats(mult, crystalAt(level, pos))) return "crystal";
        if (BY_LEVEL.containsKey(level) && BY_LEVEL.get(level).containsKey(pos.asLong())) return "taken";
        if (ShieldEnergy.stored(w.stack()) < ChronoLogic.costPerBlock(rules.tuning().baseCost(), mult)) return "no_power";
        long end = now + Math.max(1, rules.burst().ticks());
        Run r = new Run(p, level, pos.immutable(), be, ticker, mult, end);
        BY_LEVEL.computeIfAbsent(level, l -> new LinkedHashMap<>()).put(r.pos.asLong(), r);
        BY_PLAYER.put(p.getUUID(), r);
        w.stack().set(Chronos.BURST.get(), new ChronoBurstData(end, end + Math.max(0, rules.burst().cooldown())));
        save(w);
        ChronoIndex.changed(); // a slower crystal leaves the machine to the burst
        return null;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static @Nullable BlockEntityTicker<BlockEntity> ticker(ServerLevel level, BlockState st, BlockEntity be) {
        return (BlockEntityTicker<BlockEntity>) st.getTicker(level, (BlockEntityType) be.getType());
    }

    /** The fastest running crystal in Machines or Both mode that reaches {@code pos}: its multiplier, or 0. */
    static int crystalAt(ServerLevel level, BlockPos pos) {
        int best = 0;
        for (ChronoTile t : ChronoIndex.in(level)) {
            if (!t.claims() || !ChronoLogic.machines(t.modeNow())) continue;
            // #559: the crystal's cube and the speed it gives this machine (its row's speed, the list)
            int sp = t.speedFor(pos, level.getBlockState(pos).getBlock(), true);
            if (sp > 1) best = Math.max(best, sp);
        }
        return best;
    }

    /** A crystal's scan: a burst faster than {@code crystalMult} speeds up the machine at {@code pos}, so the crystal leaves it. */
    static boolean beatsCrystal(ServerLevel level, BlockPos pos, int crystalMult) {
        Map<Long, Run> m = BY_LEVEL.get(level);
        Run r = m == null ? null : m.get(pos.asLong());
        return r != null && ChronoLogic.burstBeats(r.mult, crystalMult);
    }

    /** #587: the multiplier of a burst running on the machine at {@code pos}, or 0 (the Chrono tag, {@link ChronoSpeed#at}). */
    static int runningAt(Level level, BlockPos pos) {
        Map<Long, Run> m = BY_LEVEL.get(level);
        Run r = m == null ? null : m.get(pos.asLong());
        return r == null ? 0 : r.mult;
    }

    /** The player's running burst's multiplier, or 0. */
    public static int running(Player p) {
        Run r = BY_PLAYER.get(p.getUUID());
        return r == null ? 0 : r.mult;
    }

    // ------------------------------------------------------------------ running

    private static void tick(ServerLevel level) {
        Map<Long, Run> m = BY_LEVEL.get(level);
        if (m == null || m.isEmpty()) return;
        long now = level.getGameTime();
        for (Run r : new ArrayList<>(m.values())) {
            String why = step(r, now);
            if (why != null) end(r, now, why);
        }
    }

    /** One tick of a burst: pays and runs the extra ticks. Returns null to go on, else why it ends. */
    private static @Nullable String step(Run r, long now) {
        Rules rules = rules(r.player);
        if (!rules.feature()) return "disabled";
        if (r.player.isRemoved() || r.player.level() != r.level) return "left";
        if (now >= r.end) return "done";
        ShieldService.Worn w = module(r.player);
        if (w == null) return "unworn";
        BlockEntity be = r.level.getBlockEntity(r.pos);
        if (be != r.be || be.isRemoved() || be.getBlockState().getBlock() != r.block) return "gone";
        if (!ChronoLogic.burstBeats(r.mult, crystalAt(r.level, r.pos))) return null; // a crystal as fast has it now: wait, pay nothing
        long cost = ChronoLogic.costPerBlock(rules.tuning().baseCost(), r.mult);
        if (ShieldEnergy.stored(w.stack()) < cost) return "no_power";
        ShieldEnergy.take(w.stack(), cost);
        for (int i = 1; i < r.mult; i++) {
            try {
                r.ticker.tick(r.level, r.pos, be.getBlockState(), be);
            } catch (RuntimeException e) {
                DraconicAscension.LOG.warn("Chrono burst: the block at {} failed an extra tick: {}", r.pos, e.toString());
                return "failed";
            }
            if (be.isRemoved()) return "gone";
        }
        if (now % 10 == 0)
            r.level.sendParticles(ParticleTypes.END_ROD, r.pos.getX() + 0.5, r.pos.getY() + 0.5, r.pos.getZ() + 0.5, 2, 0.4, 0.4, 0.4, 0.01);
        return null;
    }

    /** Ends a burst: an early end starts the cooldown now. Tells the player why. */
    private static void end(Run r, long now, String why) {
        Map<Long, Run> m = BY_LEVEL.get(r.level);
        if (m != null) m.remove(r.pos.asLong());
        BY_PLAYER.remove(r.player.getUUID(), r);
        ChronoIndex.changed();
        ShieldService.Worn w = module(r.player);
        long cooldown = Math.max(0, rules(r.player).burst().cooldown());
        if (w != null) {
            if (!why.equals("done")) w.stack().set(Chronos.BURST.get(), new ChronoBurstData(now, now + cooldown));
            save(w);
        }
        if (!why.equals("left")) {
            long wait = w == null ? cooldown : w.stack().get(Chronos.BURST.get()).waitLeft(now);
            Feedback.bar(r.player, why.equals("done") ? Feedback.Kind.ROW : Feedback.Kind.NOTICE, MSG + "end." + why, NumberFormat.seconds(wait));
        }
    }

    /** Ends this player's burst now, if one runs. */
    public static void stop(Player p, String why) {
        Run r = BY_PLAYER.get(p.getUUID());
        if (r != null) end(r, r.level.getGameTime(), why);
    }
}
