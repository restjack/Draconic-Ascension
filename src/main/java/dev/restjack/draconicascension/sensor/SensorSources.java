package dev.restjack.draconicascension.sensor;

import com.brandon3055.draconicevolution.blocks.reactor.tileentity.TileReactorComponent;
import com.brandon3055.draconicevolution.blocks.reactor.tileentity.TileReactorCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.lib.LoadedLookup;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftEngine;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Where the Chaotic sensor's Energy watch reads its value (issue #9): one {@link Reader} per source, picked by the index
 * the sensor saves ({@link SensorLogic#SRC_KEYS}). A reader never loads a chunk; it says why there is no reading instead.
 * <p>
 * Adding a source (issue #15, reactor values): add its key at the end of {@code SRC_KEYS} (saves keep the index, so old
 * sensors read the same), its reader at the same place in {@link #READERS}, and the lang keys
 * {@code screen.draconicascension.sensor.src.<key>}, {@code .info}, {@code area.<key>} and {@code st.<why>} for each new
 * refusal. A value that is not a percent also needs its own "On at" / "Full at" range in {@link SensorLogic#levelMax}.
 */
public final class SensorSources {
    private SensorSources() {}

    /** A value, or -1 with the status key ({@code screen.draconicascension.sensor.st.<status>}) saying why there is none. */
    public record Reading(long value, String status) {
        public static final String OK = "running";

        public static Reading of(long value) {
            return new Reading(value, OK);
        }

        public static Reading fail(String why) {
            return new Reading(-1, why);
        }

        public boolean ok() {
            return OK.equals(status);
        }
    }

    @FunctionalInterface
    public interface Reader {
        Reading read(SensorTile sensor, ServerLevel level);
    }

    /** In the order of {@link SensorLogic#SRC_KEYS}. */
    private static final Reader[] READERS = {SensorSources::core, SensorSources::reactor, SensorSources::channel};

    static {
        if (READERS.length != SensorLogic.SRC_KEYS.length) throw new IllegalStateException("one reader per sensor source");
    }

    public static Reading read(int source, SensorTile sensor, ServerLevel level) {
        return READERS[Math.floorMod(source, READERS.length)].read(sensor, level);
    }

    /** A Draconic energy core linked with the Crystal Binder, in any dimension, only while its chunk is loaded. */
    private static Reading core(SensorTile sensor, ServerLevel level) {
        GlobalPos core = sensor.core();
        if (core == null) return Reading.fail("no_core");
        ServerLevel target = level.getServer() == null ? null : level.getServer().getLevel(core.dimension());
        if (target == null || !LoadedLookup.isLoaded(target, core.pos())) return Reading.fail("core_unloaded");
        if (!(LoadedLookup.blockEntity(target, core.pos()) instanceof TileEnergyCore c)) return Reading.fail("core_gone");
        return Reading.of(SensorLogic.percent(c.energy.getOPStored(), c.energy.getMaxOPStored()));
    }

    /** Energy saturation of a reactor core touching the sensor, or of the core a touching stabilizer / injector serves. */
    private static Reading reactor(SensorTile sensor, ServerLevel level) {
        TileReactorCore r = touchingReactor(sensor, level);
        if (r == null) return Reading.fail("no_reactor");
        return Reading.of(SensorLogic.percent(r.saturation.get(), r.maxSaturation.get()));
    }

    /** The store of the sensor's Rift channel (Compact Cores on Channel storage), if the owner may view the channel. */
    private static Reading channel(SensorTile sensor, ServerLevel level) {
        UUID id = sensor.channel();
        if (id == null) return Reading.fail("no_channel");
        RiftChannel ch = RiftEngine.INSTANCE.channel(id);
        if (ch == null) return Reading.fail("channel_gone");
        if (!RiftEngine.INSTANCE.role(ch, sensor.owner()).view) return Reading.fail("no_access");
        long[] s = RiftEngine.INSTANCE.store(ch.id);
        if (s[1] <= 0) return Reading.fail("no_store");
        return Reading.of(SensorLogic.percent(s[0], s[1]));
    }

    /** Neighbours are in loaded chunks or the sensor would not tick; {@code getBlockEntity} never loads one here. */
    @Nullable
    static TileReactorCore touchingReactor(SensorTile sensor, ServerLevel level) {
        for (Direction d : Direction.values()) {
            BlockEntity be = level.getBlockEntity(sensor.getBlockPos().relative(d));
            if (be instanceof TileReactorCore r) return r;
            if (be instanceof TileReactorComponent c) {
                TileReactorCore r = c.tryGetCore();
                if (r != null) return r;
            }
        }
        return null;
    }
}
