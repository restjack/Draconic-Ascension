package dev.restjack.draconicascension.tank.client;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #485: the Rift Tank's key jewels sit centred inside the top plate, and an unset key colour draws nothing. */
class TankJewelsTest {
    private static final float EPS = 1e-4F;

    @Test
    void rowIsCentredAndInsideThePlate() {
        float left = TankJewels.x0(0), right = TankJewels.x0(2) + TankJewels.SIZE;
        assertEquals(8, (left + right) / 2, EPS, "row centred on 8 px");
        assertEquals(8, TankJewels.ROW_Z + TankJewels.SIZE / 2, EPS, "row centred on 8 px across");
        assertTrue(left >= TankJewels.PLATE_MIN && right <= TankJewels.PLATE_MAX, "row inside 5..11: " + left + ".." + right);
        for (int i = 0; i < 2; i++) assertTrue(TankJewels.x0(i) + TankJewels.SIZE < TankJewels.x0(i + 1), "jewels do not touch");
    }

    @Test
    void everyCellIsInsideThePlate() {
        List<TankJewels.Cell> cells = TankJewels.cells(new int[]{0, 11, 15}, id -> 0x3355AA);
        assertEquals(3 * TankJewels.GRID * TankJewels.GRID, cells.size());
        float minX = 99, maxX = -99, minZ = 99, maxZ = -99;
        for (TankJewels.Cell c : cells) {
            minX = Math.min(minX, c.x0());
            maxX = Math.max(maxX, c.x1());
            minZ = Math.min(minZ, c.z0());
            maxZ = Math.max(maxZ, c.z1());
            assertEquals(0xFF, c.argb() >>> 24, "opaque");
        }
        assertTrue(minX >= 5 && maxX <= 11 && minZ >= 5 && maxZ <= 11);
        assertEquals(8, (minX + maxX) / 2, EPS);
        assertEquals(8, (minZ + maxZ) / 2, EPS);
    }

    @Test
    void unsetColoursDrawNothing() {
        assertTrue(TankJewels.cells(new int[]{-1, -1, -1}, id -> 0xFFFFFF).isEmpty(), "fresh tank: clean plate");
        assertTrue(TankJewels.cells(new int[]{16, -5, 99}, id -> 0xFFFFFF).isEmpty(), "out of range counts as unset");
        List<TankJewels.Cell> one = TankJewels.cells(new int[]{-1, 4, -1}, id -> 0xFFD83D);
        assertEquals(TankJewels.GRID * TankJewels.GRID, one.size(), "only the set jewel draws");
        for (TankJewels.Cell c : one) assertTrue(c.x0() >= TankJewels.x0(1) - EPS && c.x1() <= TankJewels.x0(1) + TankJewels.SIZE + EPS);
    }

    @Test
    void gemHasALightCornerAndADarkEdge() {
        List<TankJewels.Cell> cells = TankJewels.cells(new int[]{1, -1, -1}, id -> 0x3355AA);
        int light = cells.get(0).argb(), base = cells.get(1).argb(), dark = cells.get(cells.size() - 1).argb();
        assertTrue(lum(light) > lum(base) && lum(base) > lum(dark), "lighter top-left, darker bottom-right");
    }

    private static int lum(int argb) {
        return (argb >> 16 & 0xFF) + (argb >> 8 & 0xFF) + (argb & 0xFF);
    }
}
