package dev.restjack.draconicascension.quarry.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * #511 part 4b: the Jobs tab's map of the job, one cell per chunk the job mines (lane or area as seen from above, north
 * up): waiting (dim), being mined (purple), done (green), skipped for want of ores (dark). With the Ore Scanner a scanned
 * chunk with ores shows a gold dot, and the tooltip names the chunk under the mouse with its state and ore count. Cells are
 * as big as the card allows (6 px at most, 1 at least). Client only.
 * <p>
 * #534 (the Jobs tab): the grid also takes in the controller's chunk, marked with a white ring, and a north arrow sits in
 * the top left corner; the tooltip adds the blocks mined in the chunk. The colours match the legend under the map.
 */
public final class QuarryJobMap extends GuiElement<QuarryJobMap> implements BackgroundRender {
    static final int WAITING = 0xFF5A5A6A, WORKING = 0xFFA564FF, DONE = 0xFF4CC26A, SKIPPED = 0xFF2A2A33, ORE = 0xFFFFD54A;
    static final int MAX_CELL = 6;

    private final Supplier<QuarryTile> tile;
    private final @org.jetbrains.annotations.Nullable Supplier<int[]> controller;
    /** The controller ring's colour (#534). */
    static final int CONTROLLER = 0xFFFFFFFF;
    private double mx = -1, my = -1;

    QuarryJobMap(@NotNull GuiParent<?> parent, Supplier<QuarryTile> tile, java.util.function.Function<Cell, List<Component>> tip) {
        this(parent, tile, tip, null);
    }

    /** #534: {@code controller}: the controller's chunk {x, z}, marked on the map (null: not marked). */
    QuarryJobMap(@NotNull GuiParent<?> parent, Supplier<QuarryTile> tile, java.util.function.Function<Cell, List<Component>> tip,
                 @org.jetbrains.annotations.Nullable Supplier<int[]> controller) {
        super(parent);
        this.tile = tile;
        this.controller = controller;
        setTooltip(() -> {
            if (!isMouseOver()) return List.of();
            Cell c = at(mx, my);
            return c == null ? List.of() : tip.apply(c);
        });
    }

    /** One chunk of the map: its chunk position, its state (the busiest of its pieces), its ores (-1: not scanned) and blocks mined (#534). */
    record Cell(int cx, int cz, int state, int ores, long mined) {}

    /** The grid: chunk bounds and the cells. */
    record Grid(int minX, int minZ, int cols, int rows, List<Cell> cells) {}

    /** The map's chunks from the controller's synced map (pieces of one chunk merged). */
    static Grid grid(int[][] pieces) {
        return grid(pieces, null);
    }

    /** #534: as {@link #grid(int[][])}, the bounds stretched to take in {@code with} (the controller's chunk {x, z}) too. */
    static Grid grid(int[][] pieces, int @org.jetbrains.annotations.Nullable [] with) {
        if (pieces.length == 0) return new Grid(0, 0, 0, 0, List.of());
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        if (with != null) {
            minX = maxX = with[0];
            minZ = maxZ = with[1];
        }
        for (int[] p : pieces) {
            minX = Math.min(minX, p[0]);
            maxX = Math.max(maxX, p[0]);
            minZ = Math.min(minZ, p[1]);
            maxZ = Math.max(maxZ, p[1]);
        }
        java.util.Map<Long, long[]> merged = new java.util.LinkedHashMap<>();
        for (int[] p : pieces) {
            long key = ((long) p[0] << 32) ^ (p[1] & 0xFFFFFFFFL);
            long[] c = merged.computeIfAbsent(key, k -> new long[]{p[0], p[1], -1, -1, 0});
            c[2] = merge((int) c[2], p[2]);
            if (p[3] >= 0) c[3] = Math.max(0, c[3]) + p[3];
            if (p.length > 4) c[4] += p[4];
        }
        List<Cell> cells = new ArrayList<>(merged.size());
        for (long[] c : merged.values()) cells.add(new Cell((int) c[0], (int) c[1], (int) c[2], (int) c[3], c[4]));
        return new Grid(minX, minZ, maxX - minX + 1, maxZ - minZ + 1, cells);
    }

    /** A chunk's state from its pieces': working over waiting over done over skipped. */
    static int merge(int a, int b) {
        if (a < 0) return b;
        int[] rank = {2, 3, 1, 0}; // waiting, working, done, skipped
        return rank[Math.floorMod(b, 4)] > rank[Math.floorMod(a, 4)] ? b : a;
    }

    /** The cell size that fits {@code cols} x {@code rows} into {@code w} x {@code h}. */
    static int cellSize(int cols, int rows, double w, double h) {
        if (cols <= 0 || rows <= 0) return 0;
        return Math.max(1, Math.min(MAX_CELL, (int) Math.min((w - 4) / cols, (h - 4) / rows)));
    }

    private Object gridFrom;
    private Grid gridNow = new Grid(0, 0, 0, 0, List.of());

    /** The grid, worked out again only when the synced map changes. */
    private Grid grid() {
        QuarryTile t = tile.get();
        Object now = t == null ? null : t.map.get();
        if (now != gridFrom) {
            gridFrom = now;
            gridNow = grid(t == null ? new int[0][] : QuarryTile.mapOf(t.map.get()), controller == null ? null : controller.get());
        }
        return gridNow;
    }

    private Cell at(double x, double y) {
        Grid g = grid();
        int s = cellSize(g.cols(), g.rows(), xSize(), ySize());
        if (s == 0) return null;
        double ox = xMin() + (xSize() - g.cols() * s) / 2.0, oy = yMin() + (ySize() - g.rows() * s) / 2.0;
        int cx = (int) Math.floor((x - ox) / s), cz = (int) Math.floor((y - oy) / s);
        for (Cell c : g.cells()) if (c.cx() - g.minX() == cx && c.cz() - g.minZ() == cz) return c;
        return null;
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        mx = mouseX;
        my = mouseY;
        FlatButton.card(r, xMin(), yMin(), xSize(), ySize());
        Grid g = grid();
        int s = cellSize(g.cols(), g.rows(), xSize(), ySize());
        if (s == 0) return;
        double ox = Math.floor(xMin() + (xSize() - g.cols() * s) / 2.0), oy = Math.floor(yMin() + (ySize() - g.rows() * s) / 2.0);
        int gap = s >= 4 ? 1 : 0;
        for (Cell c : g.cells()) {
            double x = ox + (c.cx() - g.minX()) * s, y = oy + (c.cz() - g.minZ()) * s;
            int colour = switch (c.state()) {
                case QuarryTile.MAP_WORKING -> WORKING;
                case QuarryTile.MAP_DONE -> DONE;
                case QuarryTile.MAP_SKIPPED -> SKIPPED;
                default -> WAITING;
            };
            r.rect(x, y, s - gap, s - gap, colour);
            if (c.ores() > 0 && s >= 3) r.rect(x + (s - gap) / 2.0 - 0.5, y + (s - gap) / 2.0 - 0.5, 1, 1, ORE);
        }
        int[] home = controller == null ? null : controller.get();
        if (home != null) { // #534: the controller's chunk, a ring
            double x = ox + (home[0] - g.minX()) * s, y = oy + (home[1] - g.minZ()) * s;
            ring(r, x, y, Math.max(2, s - gap), CONTROLLER);
        }
        north(r, xMin() + 3, yMin() + 2);
        Cell hover = isMouseOver() ? at(mouseX, mouseY) : null;
        if (hover != null) {
            double x = ox + (hover.cx() - g.minX()) * s, y = oy + (hover.cz() - g.minZ()) * s;
            r.rect(x, y, s - gap, 1, ListColours.text());
            r.rect(x, y + s - gap - 1, s - gap, 1, ListColours.text());
        }
    }

    /** A {@code size} px square ring at (x, y). */
    private static void ring(GuiRender r, double x, double y, double size, int colour) {
        r.rect(x, y, size, 1, colour);
        r.rect(x, y + size - 1, size, 1, colour);
        r.rect(x, y, 1, size, colour);
        r.rect(x + size - 1, y, 1, size, colour);
    }

    /** #534: the north arrow: a small up arrow with an "N" beside it. */
    private static void north(GuiRender r, double x, double y) {
        int c = ListColours.text();
        r.rect(x + 2, y, 1, 1, c);
        r.rect(x + 1, y + 1, 3, 1, c);
        r.rect(x, y + 2, 5, 1, c);
        r.rect(x + 2, y + 3, 1, 4, c);
        r.drawString("N", x + 7, y, c, false);
    }

}
