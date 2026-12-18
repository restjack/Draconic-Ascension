package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.api.power.IOTracker;
import com.brandon3055.brandonscore.api.power.OPStorage;
import net.neoforged.fml.util.thread.EffectiveSide;

/**
 * #587: the measured power of a DA machine's energy store: the OP that went in and out a tick, averaged over the last
 * second of game ticks. Brandon's Core's own tracker steps once per tick of its block entity, so a machine a Chrono
 * Crystal speeds up 16x (its tick run 16 times a game tick) read as its unsped rate; this one steps on the server's
 * tick instead, so it shows what the machine really draws. Two fixed arrays, nothing allocated per tick. The client
 * reads the values the store syncs, as with the tracker it replaces.
 */
public final class GameTickIO extends IOTracker {
    /** Ticks averaged over (one second); one more slot holds the tick in progress, which is left out. */
    public static final int SPAN = TickWindow.SPAN;
    private final TickWindow in = new TickWindow(), out = new TickWindow();

    public GameTickIO() {
        super(2); // the parent's arrays are not used
    }

    /** Puts a game-tick tracker on {@code store} (in place of {@code TileBCore.installIOTracker}; not a tickable). */
    public static GameTickIO install(OPStorage store) {
        GameTickIO io = new GameTickIO();
        store.setIOTracker(io);
        return io;
    }

    /** The measured output of {@code store}, OP a tick over the last second, or -1 when it has no game-tick tracker. */
    public static long measuredOutput(OPStorage store) {
        return store.getIOInfo() instanceof GameTickIO io ? Math.max(0, io.currentOutput()) : -1;
    }

    @Override
    public void run() {} // stepped by the server tick, never by its block entity

    private static int now() {
        return TimeKeeper.getServerTick();
    }

    @Override
    public void energyInserted(long amount) {
        insertedAt(amount, now());
    }

    @Override
    public void energyExtracted(long amount) {
        extractedAt(amount, now());
    }

    @Override
    public void energyModified(long amount) {
        if (amount > 0) energyInserted(amount);
        else if (amount < 0) energyExtracted(amount == Long.MIN_VALUE ? Long.MAX_VALUE : -amount);
    }

    @Override
    public long currentInput() {
        if (EffectiveSide.get().isClient()) return inputPerTick;
        return inputPerTick = inputAt(now());
    }

    @Override
    public long currentOutput() {
        if (EffectiveSide.get().isClient()) return outputPerTick;
        return outputPerTick = outputAt(now());
    }

    void insertedAt(long amount, int tick) {
        in.add(amount, tick);
    }

    void extractedAt(long amount, int tick) {
        out.add(amount, tick);
    }

    long inputAt(int tick) {
        return in.average(tick);
    }

    long outputAt(int tick) {
        return out.average(tick);
    }
}
