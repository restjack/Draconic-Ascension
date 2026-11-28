package dev.restjack.draconicascension.ward;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Data for the screen's chunk map. Colours: 4 x 4 samples per chunk, each a vanilla packed map colour (colour id * 4 +
 * brightness, shaded by height against the sample to the north like a map item). 0 = not loaded (drawn grey); chunks are
 * never loaded for this. Claims: one byte per chunk, low 7 bits = index into the team name list (0 = none), bit 7 = another
 * ward covers it. Rows run north to south, columns west to east, (2 vr + 1)^2 chunks centred on the crystal.
 */
public final class WardMap {
    private WardMap() {}

    public static final int SAMPLES = 4;

    public static String colours(ServerLevel level, int cx, int cz, int vr) {
        int n = 2 * vr + 1, side = n * SAMPLES;
        byte[] out = new byte[side * side];
        int[] prevRow = new int[side];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int sz = -1; sz < side; sz++) {
            for (int sx = 0; sx < side; sx++) {
                int chunkX = cx - vr + sx / SAMPLES, chunkZ = cz - vr + Math.floorDiv(sz, SAMPLES);
                int bx = (chunkX << 4) + (sx % SAMPLES) * 4 + 2, bz = sz < 0 ? (cz - vr) * 16 - 2 : (chunkZ << 4) + (sz % SAMPLES) * 4 + 2;
                int cxx = bx >> 4, czz = bz >> 4;
                if (!level.hasChunk(cxx, czz)) {
                    if (sz >= 0) out[sz * side + sx] = 0;
                    prevRow[sx] = Integer.MIN_VALUE;
                    continue;
                }
                LevelChunk chunk = level.getChunk(cxx, czz);
                int y = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, bx & 15, bz & 15);
                if (sz >= 0) {
                    p.set(bx, y, bz);
                    BlockState s = chunk.getBlockState(p);
                    MapColor c = s.getMapColor(level, p);
                    while (c == MapColor.NONE && p.getY() > level.getMinY()) {
                        p.move(0, -1, 0);
                        s = chunk.getBlockState(p);
                        c = s.getMapColor(level, p);
                    }
                    MapColor.Brightness b;
                    if (c == MapColor.WATER) b = ((bx + bz) & 1) == 0 ? MapColor.Brightness.NORMAL : MapColor.Brightness.HIGH;
                    else if (prevRow[sx] == Integer.MIN_VALUE) b = MapColor.Brightness.NORMAL;
                    else b = y > prevRow[sx] ? MapColor.Brightness.HIGH : y < prevRow[sx] ? MapColor.Brightness.LOW : MapColor.Brightness.NORMAL;
                    out[sz * side + sx] = c == MapColor.NONE ? 0 : c.getPackedId(b);
                }
                prevRow[sx] = y;
            }
        }
        return Base64.getEncoder().encodeToString(out);
    }

    public record Biomes(String packed, List<String> palette) {}

    /** Biome id at each chunk's centre (surface), as palette index bytes; 255 = not loaded. */
    public static Biomes biomes(ServerLevel level, int cx, int cz, int vr) {
        int n = 2 * vr + 1;
        byte[] out = new byte[n * n];
        List<String> palette = new ArrayList<>();
        Map<String, Integer> index = new HashMap<>();
        for (int z = 0; z < n; z++)
            for (int x = 0; x < n; x++) {
                int chunkX = cx - vr + x, chunkZ = cz - vr + z;
                if (!level.hasChunk(chunkX, chunkZ)) {
                    out[z * n + x] = (byte) 255;
                    continue;
                }
                int bx = (chunkX << 4) + 8, bz = (chunkZ << 4) + 8;
                int y = level.getChunk(chunkX, chunkZ).getHeight(Heightmap.Types.WORLD_SURFACE, 8, 8);
                String id = level.getBiome(new BlockPos(bx, y, bz)).unwrapKey().map(k -> k.identifier().toString()).orElse("");
                Integer i = index.get(id);
                if (i == null && palette.size() < 254) {
                    i = palette.size();
                    palette.add(id);
                    index.put(id, i);
                }
                out[z * n + x] = (byte) (i == null ? 255 : i);
            }
        return new Biomes(Base64.getEncoder().encodeToString(out), palette);
    }

    public record Claims(String packed, List<String> names, int ownIndex) {}

    public static Claims claims(ServerLevel level, WardCrystalTile self, int cx, int cz, int vr, UUID owner) {
        int n = 2 * vr + 1;
        byte[] out = new byte[n * n];
        List<String> names = new ArrayList<>();
        names.add("");
        Map<UUID, Integer> index = new HashMap<>();
        UUID ownTeam = WardFtb.teamOf(owner);
        int own = 0;
        for (int z = 0; z < n; z++)
            for (int x = 0; x < n; x++) {
                int chunkX = cx - vr + x, chunkZ = cz - vr + z;
                int v = 0;
                var claim = WardFtb.claim(level, chunkX, chunkZ);
                if (claim.isPresent()) {
                    Integer i = index.get(claim.get().team());
                    if (i == null && names.size() < 127) {
                        i = names.size();
                        names.add(claim.get().name());
                        index.put(claim.get().team(), i);
                        if (claim.get().team().equals(ownTeam)) own = i;
                    }
                    v = i == null ? 0 : i;
                }
                for (WardCrystalTile t : WardIndex.at(level, chunkX, chunkZ)) if (t != self) v |= 0x80;
                out[z * n + x] = (byte) v;
            }
        return new Claims(Base64.getEncoder().encodeToString(out), names, own);
    }
}
