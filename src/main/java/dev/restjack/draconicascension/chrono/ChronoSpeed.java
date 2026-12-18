package dev.restjack.draconicascension.chrono;

import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import dev.restjack.draconicascension.GameTickIO;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * #587: the Chrono tag: which machines a Chrono Crystal (or a Chrono burst) speeds up now, and by how much, so a DA
 * machine can say so ("Sped up 16x by Chrono Crystal") and multiply its speed and time-left estimates. A crystal marks
 * its machines at each look at its cube (once a second) and takes the marks back when it stops; a mark it does not
 * renew runs out after {@link #HOLD} ticks. Server thread only; on the client every block reads 1.
 */
public final class ChronoSpeed {
    private ChronoSpeed() {}

    /** The line a sped-up machine's status, card and Jade show: "Sped up 16x by Chrono Crystal". */
    public static final String SPED_KEY = "ui.draconicascension.chrono_sped";

    /** Ticks a mark holds without being renewed: a little over one look at the cube. */
    static final int HOLD = ChronoTile.RESCAN + 5;
    /** Ticks between two clean-ups of the marks that ran out. */
    private static final int PRUNE = 1200;

    /** Per level: position to (game time the mark holds until) << 16 | speed. */
    private static final Map<Level, Long2LongOpenHashMap> BY_LEVEL = new WeakHashMap<>();
    private static final Map<Level, Long> NEXT_PRUNE = new WeakHashMap<>();

    /** The speed a Chrono Crystal or burst runs the block at {@code pos} at now: 1 when nothing speeds it up. */
    public static int at(@Nullable Level level, BlockPos pos) {
        if (level == null || level.isClientSide()) return 1;
        int crystal = 1;
        Long2LongOpenHashMap m = BY_LEVEL.get(level);
        if (m != null) {
            long v = m.get(pos.asLong());
            if (v != 0 && (v >>> 16) >= level.getGameTime()) crystal = (int) (v & 0xFFFF);
        }
        return Math.max(crystal, Math.max(1, ChronoBurst.runningAt(level, pos)));
    }

    /** A crystal speeds the machine at {@code pos} up {@code speed} times, until it renews or takes back the mark. */
    static void mark(Level level, long pos, int speed) {
        if (speed <= 1) return;
        long now = level.getGameTime();
        Long2LongOpenHashMap m = BY_LEVEL.computeIfAbsent(level, l -> new Long2LongOpenHashMap());
        m.put(pos, (now + HOLD) << 16 | Math.min(speed, 0xFFFF));
        Long next = NEXT_PRUNE.get(level);
        if (next == null || now >= next) {
            NEXT_PRUNE.put(level, now + PRUNE);
            m.long2LongEntrySet().removeIf(e -> (e.getLongValue() >>> 16) < now);
        }
    }

    /** The crystal that ran the machine at {@code pos} at {@code speed} stopped: the mark goes (unless another one's). */
    static void unmark(Level level, long pos, int speed) {
        Long2LongOpenHashMap m = BY_LEVEL.get(level);
        if (m == null) return;
        long v = m.get(pos);
        if (v != 0 && (v & 0xFFFF) == speed) m.remove(pos);
    }

    /** Server stopped: forget everything. */
    static void clear() {
        BY_LEVEL.clear();
        NEXT_PRUNE.clear();
    }

    // ------------------------------------------------------------------ measured power

    /** #587: a block entity whose own energy store is not its OP capability (or has none) names it here. */
    public interface Metered {
        @Nullable OPStorage meteredStore();
    }

    /**
     * #587: what the block's own store really draws, OP a tick over the last second, or -1 when that can't be read safely:
     * only a DA store with the game-tick meter ({@link GameTickIO}) that takes power in and gives none out (a generator's
     * or a battery's out is not a draw). Server.
     */
    public static long measuredDraw(BlockEntity be) {
        OPStorage s = null;
        if (be instanceof Metered m) s = m.meteredStore();
        else if (be instanceof TileBCore t) s = store(t);
        if (s == null || s.maxExtract() > 0) return -1;
        return GameTickIO.measuredOutput(s);
    }

    private static @Nullable OPStorage store(TileBCore t) {
        IOPStorage op = t.getCapability(CapabilityOP.OP, null).orElse(null);
        if (op == null) op = t.getCapability(CapabilityOP.OP, Direction.UP).orElse(null);
        return op instanceof OPStorage s ? s : null;
    }
}
