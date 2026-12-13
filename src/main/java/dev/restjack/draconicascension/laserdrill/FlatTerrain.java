package dev.restjack.draconicascension.laserdrill;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * #472: Laser Restore's original ground on a superflat world. A flat world's generator puts the same layer list in every
 * column (layer 0 at the world's bottom, e.g. bedrock, dirt, dirt, grass), so what was there first is known at once
 * without running a generator: the layer at that height, air over the top layer. It is the same kind of
 * {@link SeedTerrain.Source} as the seed copies, so the core rule, the seed check, the material settings, Topsoil,
 * Plants, Flowing, Mine ores and Area all work as on a seed world.
 * <p>
 * Bedrock is never placed back: its layers read as air here, so a spot that was bedrock is never filled. A void world
 * (only air) or a list with nothing but bedrock says {@link SeedTerrain.Source#supported()} false and keeps the "can't
 * be read" message.
 */
public final class FlatTerrain {
    private FlatTerrain() {}

    /** The layers of the level's flat generator (air for a missing one), or null when its generator is not the flat one. */
    static @Nullable List<BlockState> layers(ServerLevel level) {
        if (!(level.getChunkSource().getGenerator() instanceof FlatLevelSource flat)) return null;
        List<BlockState> out = new ArrayList<>();
        for (BlockState b : flat.settings().getLayers()) out.add(b == null ? Blocks.AIR.defaultBlockState() : b);
        return Collections.unmodifiableList(out);
    }

    /** Solid: neither air nor a fluid (as the seed copy's top). */
    static boolean solid(BlockState b) {
        return !b.isAir() && b.getFluidState().isEmpty();
    }

    /** A layer Restore can put back: solid and not bedrock. */
    static boolean fillable(BlockState b) {
        return solid(b) && !b.is(Blocks.BEDROCK);
    }

    /** The source for the level's own flat layers (from its bottom). */
    static Source of(ServerLevel level, List<BlockState> layers) {
        return new Source(level.getMinY(), layers);
    }

    /** A source from a layer list with layer 0 at {@code minY} (a GameTest builds its own). */
    public static Source source(int minY, List<BlockState> layers) {
        return new Source(minY, layers);
    }

    /** Every column of a flat world is the same: one copy for all. */
    record Copy(int minY, List<BlockState> layers, int top) implements SeedTerrain.Copy {
        @Override
        public BlockState at(int x, int y, int z) {
            BlockState air = Blocks.AIR.defaultBlockState();
            BlockState b = LaserRestore.flatLayer(layers, minY, y, air);
            return b.is(Blocks.BEDROCK) ? air : b; // never placed back
        }

        @Override
        public int top(int x, int z) {
            return top;
        }
    }

    /** The flat layers as a {@link SeedTerrain.Source}: always ready, never failing; the seed check as on a seed world. */
    public static final class Source implements SeedTerrain.Source {
        private final Copy copy;
        private final boolean supported;
        private final Map<Long, long[]> verdicts = new HashMap<>();

        Source(int minY, List<BlockState> layers) {
            List<BlockState> l = List.copyOf(layers);
            this.copy = new Copy(minY, l, LaserRestore.flatTop(l, minY, FlatTerrain::solid));
            this.supported = LaserRestore.flatFillable(l, FlatTerrain::fillable);
        }

        @Override
        public boolean supported() {
            return supported;
        }

        @Override
        public SeedTerrain.@Nullable Copy copy(int cx, int cz) {
            return supported ? copy : null;
        }

        @Override
        public boolean failed(int cx, int cz) {
            return false;
        }

        @Override
        public LaserRestore.@Nullable Verdict verdict(ServerLevel level, int cx, int cz) {
            long now = level.getGameTime(), k = net.minecraft.world.level.ChunkPos.pack(cx, cz);
            long[] had = verdicts.get(k);
            if (had != null && now - had[1] < SeedTerrain.VERDICT_TICKS && now >= had[1]) return LaserRestore.Verdict.values()[(int) had[0]];
            List<int[]> columns = new ArrayList<>();
            int[][] around = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] d : around) if (level.hasChunk(cx + d[0], cz + d[1])) SeedTerrain.sample(cx + d[0], cz + d[1], columns);
            LaserRestore.Verdict v = SeedTerrain.check(level, (x, z) -> copy, columns);
            if (verdicts.size() > SeedTerrain.CACHE * 4) verdicts.clear();
            verdicts.put(k, new long[]{v.ordinal(), now});
            return v;
        }
    }
}
