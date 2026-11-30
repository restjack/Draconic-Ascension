package dev.restjack.draconicascension.chaoscrop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What DA keeps on an AgriTech planter that grows Chaos Seeds (a data attachment on the planter's block entity, saved
 * with it): the counted growing ticks of this harvest, its length, the carry to the next one, and when it last grew or
 * asked for power (Jade). Written only by {@code agritech.PlanterHooks}.
 */
public final class PlanterState {
    /** Growing ticks counted this harvest (only ticks a feeder paid for). */
    public long grown;
    /** Events seen this harvest: stands in for the planter's own tick count if it can't be read. */
    public long events;
    /** Planter tick count seen last time (a lower one means the planter started over). */
    public int lastPlanterTicks;
    /** This harvest's length in ticks, 0 = not started. */
    public int cycleTicks;
    /** Scaled ticks past the last harvest point (see {@link CropLogic#nextCycle}). */
    public long carry;
    /** Game time of the last counted tick (one per game tick, so speeding the planter up does nothing). */
    public long lastTick = Long.MIN_VALUE;
    /** Game time the planter last wanted to grow Chaos Seeds, and last did. */
    public long lastAsk = Long.MIN_VALUE, lastGrow = Long.MIN_VALUE;

    public PlanterState() {}

    private PlanterState(long grown, long events, int lastPlanterTicks, int cycleTicks, long carry) {
        this.grown = grown;
        this.events = events;
        this.lastPlanterTicks = lastPlanterTicks;
        this.cycleTicks = cycleTicks;
        this.carry = carry;
    }

    /** Starts the next harvest: counters to zero, the carry stays. */
    public void newCycle() {
        grown = 0;
        events = 0;
        lastPlanterTicks = 0;
        cycleTicks = 0;
    }

    public boolean asking(long now) {
        return now - lastAsk <= 40;
    }

    public boolean growing(long now) {
        return now - lastGrow <= 40;
    }

    public static final MapCodec<PlanterState> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.LONG.optionalFieldOf("grown", 0L).forGetter(s -> s.grown),
            Codec.LONG.optionalFieldOf("events", 0L).forGetter(s -> s.events),
            Codec.INT.optionalFieldOf("last_ticks", 0).forGetter(s -> s.lastPlanterTicks),
            Codec.INT.optionalFieldOf("cycle", 0).forGetter(s -> s.cycleTicks),
            Codec.LONG.optionalFieldOf("carry", 0L).forGetter(s -> s.carry)).apply(i, PlanterState::new));
}
