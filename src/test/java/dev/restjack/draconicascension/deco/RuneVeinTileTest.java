package dev.restjack.draconicascension.deco;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/**
 * Issue #220: the joined rune stone's tile veins (tools/make_deco_connect.py) run on across block edges. For every
 * tier, at 16x and in both HD packs (32x, 64x), every frame: where a vein touches an edge of one tile variant, a vein
 * touches the opposite edge of every variant at the same pixels, so any two joined blocks meet vein to vein. At 16x
 * the pulse runs on too: the last column in frame f matches the first column in frame f + 1.
 */
class RuneVeinTileTest {
    private static final String TEX = "assets/draconicascension/textures/block/deco/";
    private static final List<Path> PACKS = List.of(Path.of("src/main/resources"), Path.of("src/hdpack"), Path.of("src/hdpack64"));
    private static final int[] SIZES = {16, 32, 64};
    private static final int FRAMES = 16;

    /** [variant][frame] -> the frame's pixels (ARGB). */
    private static int[][][][] tiles(Path pack, String tier, int size) throws IOException {
        int[][][][] out = new int[DecoJoinFilesTest.RUNE_TILES][][][];
        for (int k = 0; k < out.length; k++) {
            Path p = pack.resolve(TEX + "join/rune_veins_" + tier + "_" + k + ".png");
            assertTrue(Files.exists(p), "missing " + p);
            assertTrue(Files.exists(Path.of(p + ".mcmeta")), "missing " + p + ".mcmeta");
            BufferedImage img = ImageIO.read(p.toFile());
            assertEquals(size, img.getWidth(), p + ": width");
            assertEquals(size * FRAMES, img.getHeight(), p + ": " + FRAMES + " frames, like the old veins");
            out[k] = new int[FRAMES][size][size];
            for (int f = 0; f < FRAMES; f++)
                for (int y = 0; y < size; y++)
                    for (int x = 0; x < size; x++) out[k][f][y][x] = img.getRGB(x, f * size + y);
        }
        return out;
    }

    private static boolean vein(int argb) {
        return (argb >>> 24) != 0;
    }

    /** The vein pixels of one edge: "w", "e" (columns, top to bottom), "n", "s" (rows, left to right). */
    private static List<Integer> edge(int[][] px, String side) {
        int n = px.length;
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int c = switch (side) {
                case "w" -> px[i][0];
                case "e" -> px[i][n - 1];
                case "n" -> px[0][i];
                default -> px[n - 1][i];
            };
            if (vein(c)) out.add(i);
        }
        return out;
    }

    @Test
    void veinsMeetAtEveryEdge() throws IOException {
        for (int s = 0; s < PACKS.size(); s++)
            for (String t : DecoIds.TIERS) {
                int[][][][] tiles = tiles(PACKS.get(s), t, SIZES[s]);
                String at = t + " " + SIZES[s] + "x";
                List<Integer> west = edge(tiles[0][0], "w"), north = edge(tiles[0][0], "n");
                assertFalse(west.isEmpty(), at + ": a vein crosses the west / east edges");
                assertFalse(north.isEmpty(), at + ": a vein crosses the top / bottom edges");
                for (int[][][] a : tiles)
                    for (int f = 0; f < FRAMES; f++) {
                        // every variant, every frame, every edge: the same exit pixels as variant 0's opposite edge
                        assertEquals(west, edge(a[f], "w"), at + " frame " + f + ": west exit");
                        assertEquals(west, edge(a[f], "e"), at + " frame " + f + ": east exit meets the next west exit");
                        assertEquals(north, edge(a[f], "n"), at + " frame " + f + ": top exit");
                        assertEquals(north, edge(a[f], "s"), at + " frame " + f + ": bottom exit meets the next top exit");
                    }
            }
    }

    /** At 16x the pulse steps one pixel a frame with a cycle of 16 frames, so it runs on into the next block. */
    @Test
    void pulseRunsOn16x() throws IOException {
        for (String t : DecoIds.TIERS) {
            int[][][][] tiles = tiles(PACKS.get(0), t, 16);
            for (int[][][] a : tiles)
                for (int[][][] b : tiles)
                    for (int f = 0; f < FRAMES; f++) {
                        int[][] now = a[f], next = b[(f + 1) % FRAMES];
                        for (int i = 0; i < 16; i++) {
                            if (vein(now[i][15])) assertEquals(now[i][15], next[i][0], t + " frame " + f + ": pulse west to east, row " + i);
                            if (vein(now[15][i])) assertEquals(now[15][i], next[0][i], t + " frame " + f + ": pulse top to bottom, column " + i);
                        }
                    }
        }
    }

    /** The tile animates like the old veins: same frame time. */
    @Test
    void animationLikeTheOldVeins() throws IOException {
        for (Path pack : PACKS)
            for (String t : DecoIds.TIERS) {
                String old = Files.readString(pack.resolve(TEX + "rune_veins_" + t + ".png.mcmeta")).replaceAll("\\s", "");
                for (int k = 0; k < DecoJoinFilesTest.RUNE_TILES; k++)
                    assertEquals(old, Files.readString(pack.resolve(TEX + "join/rune_veins_" + t + "_" + k + ".png.mcmeta")).replaceAll("\\s", ""),
                            pack + " " + t + " tile " + k);
            }
    }
}
