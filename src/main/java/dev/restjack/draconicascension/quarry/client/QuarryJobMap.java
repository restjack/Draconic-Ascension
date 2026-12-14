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
 * #511 part 4b: the Job page's map of the job, one cell per chunk the job mines (lane or area as seen from above, north
 * up): waiting (dim), being mined (purple), done (green), skipped for want of ores (dark). With the Ore Scanner a scanned
 * chunk with ores shows a gold dot, and the tooltip names the chunk under the mouse with its state and ore count. Cells are
 * as big as the card allows (6 px at most, 1 at least). Client only.
 */
public final class QuarryJobMap extends GuiElement<QuarryJobMap> implements BackgroundRender {
    static final int WAITING = 0xFF5A5A6A, WORKING = 0xFFA564FF, DONE = 0xFF4CC26A, SKIPPED = 0xFF2A2A33, ORE = 0xFFFFD54A;
    static final int MAX_CELL = 6;

    private final Supplier<QuarryTile> tile;
    private double mx = -1, my = -1;

    QuarryJobMap(@NotNull GuiParent<?> parent, Supplier<QuarryTile> tile, java.util.function.Function<Cell, List<Component>> tip) {
        super(parent);
        this.tile = tile;
        setTooltip(() -> {
            if (!isMouseOver()) return List.of();
            Cell c = at(mx, my);
            return c == null ? List.of() : tip.apply(c);
        });
    }

    /** One chunk of the map: its chunk position, its state (the busiest of its pieces) and its ores (-1: not scanned). */
    record Cell(int cx, int cz, int state, int ores) {}

    /** The grid: chunk bounds and the cells. */
    record Grid(int minX, int minZ, int cols, int rows, List<Cell> cells) {}

    /** The map's chunks from the controller's synced map (pieces of one chunk merged). */
    static Grid grid(int[][] pieces) {
        if (pieces.length == 0) return new Grid(0, 0, 0, 0, List.of());
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (int[] p : pieces) {
            minX = Math.min(minX, p[0]);
            maxX = Math.max(maxX, p[0]);
            minZ = Math.min(minZ, p[1]);
            maxZ = Math.max(maxZ, p[1]);
        }
        java.util.Map<Long, int[]> merged = new java.util.LinkedHashMap<>();
        for (int[] p : pieces) {
            long key = ((long) p[0] << 32) ^ (p[1] & 0xFFFFFFFFL);
            int[] c = merged.computeIfAbsent(key, k -> new int[]{p[0], p[1], -1, -1});
            c[2] = merge(c[2], p[2]);
            if (p[3] >= 0) c[3] = Math.max(0, c[3]) + p[3];
        }
        List<Cell> cells = new ArrayList<>(merged.size());
        for (int[] c : merged.values()) cells.add(new Cell(c[0], c[1], c[2], c[3]));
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
            gridNow = grid(t == null ? new int[0][] : QuarryTile.mapOf(t.map.get()));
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
        Cell hover = isMouseOver() ? at(mouseX, mouseY) : null;
        if (hover != null) {
            double x = ox + (hover.cx() - g.minX()) * s, y = oy + (hover.cz() - g.minZ()) * s;
            r.rect(x, y, s - gap, 1, ListColours.text());
            r.rect(x, y + s - gap - 1, s - gap, 1, ListColours.text());
        }
    }
}
