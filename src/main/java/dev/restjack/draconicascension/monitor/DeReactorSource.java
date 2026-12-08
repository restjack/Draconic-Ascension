package dev.restjack.draconicascension.monitor;

import com.brandon3055.draconicevolution.blocks.reactor.tileentity.TileReactorComponent;
import com.brandon3055.draconicevolution.blocks.reactor.tileentity.TileReactorCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #15: Draconic's reactor core as a {@link ReactorSource}. Reads only Draconic's public synced fields (the ones its own
 * screen and the CC peripheral read) and calls only its public {@code shutdownReactor()}; nothing is set and nothing
 * in Draconic is changed. Also finds the core from a stabilizer or injector, and holds GameTest mock reactors.
 */
public final class DeReactorSource implements ReactorSource {
    private final TileReactorCore core;

    public DeReactorSource(TileReactorCore core) {
        this.core = core;
    }

    @Override public String state() { return core.reactorState.get().name(); }
    @Override public double temperature() { return core.temperature.get(); }
    @Override public double field() { return core.shieldCharge.get(); }
    @Override public double maxField() { return core.maxShieldCharge.get(); }
    @Override public long saturation() { return core.saturation.get(); }
    @Override public long maxSaturation() { return core.maxSaturation.get(); }
    @Override public double fuelLeft() { return core.reactableFuel.get(); }
    @Override public double fuelConverted() { return core.convertedFuel.get(); }
    @Override public double generation() { return core.generationRate.get(); }
    @Override public double fieldInput() { return core.fieldInputRate.get(); }
    @Override public boolean canStop() { return core.canStop(); }

    /** Draconic's own Shutdown, on the server thread (the Monitor ticks there). */
    @Override
    public void shutDown() {
        if (core.canStop()) core.shutdownReactor();
    }

    // ------------------------------------------------------------------ finding a reactor

    /** GameTest mock reactors by position (empty in play: only GameTests add to it). */
    private static final Map<GlobalPos, ReactorSource> MOCKS = new ConcurrentHashMap<>();

    /** GameTests: a mock reactor at {@code pos} (null removes it). */
    public static void mock(GlobalPos pos, @Nullable ReactorSource source) {
        if (source == null) MOCKS.remove(pos);
        else MOCKS.put(pos, source);
    }

    /** True when {@code pos} holds a mock reactor. */
    public static boolean mocked(GlobalPos pos) {
        return MOCKS.containsKey(pos);
    }

    /** The reactor at {@code pos} in {@code level} (already checked loaded), or a mock; null when none. */
    @Nullable
    public static ReactorSource at(ServerLevel level, BlockPos pos, @Nullable BlockEntity be) {
        ReactorSource m = MOCKS.get(GlobalPos.of(level.dimension(), pos));
        if (m != null) return m;
        return be instanceof TileReactorCore c ? new DeReactorSource(c) : null;
    }

    /** The reactor core position for a clicked core, stabilizer or injector (null for anything else or an unbound part). */
    @Nullable
    public static BlockPos coreOf(@Nullable BlockEntity be) {
        if (be instanceof TileReactorCore c) return c.getBlockPos();
        if (be instanceof TileReactorComponent part) {
            TileReactorCore c = part.tryGetCore();
            return c == null ? null : c.getBlockPos();
        }
        return null;
    }
}
