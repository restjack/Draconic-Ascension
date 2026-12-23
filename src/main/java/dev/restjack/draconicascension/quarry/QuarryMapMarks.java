package dev.restjack.draconicascension.quarry;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * #583: the Crystal Quarry on a map mod (JourneyMap), in plain Java so {@code QuarryMapMarksTest} can check it: what a
 * quarry shows (a waypoint at the controller and the job area's outline), its colour by state (mining, restoring,
 * waiting, done, idle), the outline's corners, and which quarries a player gets. The JourneyMap side
 * ({@code quarry.client.jm.QuarryJourneyMap}) only turns these into its waypoints and polygons; nothing here touches
 * JourneyMap, so DA runs the same without it.
 */
public final class QuarryMapMarks {
    private QuarryMapMarks() {}

    /** The most quarries one answer lists (nearest the player first is not needed: a player rarely owns this many). */
    public static final int MAX = 64;
    /** How often the client asks for the list while JourneyMap is loaded (ticks; the server board moves every 200). */
    public static final int ASK_TICKS = 200;

    /** What a quarry is doing, as the map shows it. */
    public enum Kind {
        MINING("mining", QuarryFrame.PURPLE),
        RESTORING("restoring", QuarryFrame.TEAL),
        WAITING("waiting", QuarryFrame.ORANGE),
        DONE("done", QuarryFrame.GREEN),
        IDLE("idle", 0xA0A0A0);

        private final String key;
        private final int rgb;

        Kind(String key, int rgb) {
            this.key = key;
            this.rgb = rgb;
        }

        /** The lang key part: {@code screen.draconicascension.quarry.worldmap.<key>}. */
        public String key() {
            return key;
        }

        public int rgb() {
            return rgb;
        }
    }

    /** The map's kind for a quarry state: mining (or loading a chunk), restoring, done, idle (no job, stopped), else waiting. */
    public static Kind kind(QuarryMath.State s) {
        return switch (s) {
            case RUNNING, LOADING -> Kind.MINING;
            case RESTORING -> Kind.RESTORING;
            case FINISHED -> Kind.DONE;
            case IDLE, STOPPED, NOT_FORMED, FEATURE_OFF -> Kind.IDLE;
            default -> Kind.WAITING;
        };
    }

    /**
     * One quarry on the map: its dimension, the controller ({@code pos}, a {@code BlockPos} long), its state ordinal and
     * the job area's blocks {minX, minZ, maxX, maxZ} (null: no area to draw).
     */
    public record Mark(String dim, long pos, int state, int @Nullable [] area) {
        public Mark {
            if (area != null && area.length != 4) area = null;
        }

        public QuarryMath.State stateEnum() {
            return QuarryMath.State.of(state);
        }

        public Kind kind() {
            return QuarryMapMarks.kind(stateEnum());
        }

        /** The same key the quarry board uses ({@code dim|pos}). */
        public String key() {
            return dim + "|" + pos;
        }

        /** Changes when anything the map shows changes; the map redraws a quarry only then. */
        public String look() {
            return kind().key() + (area == null ? "" : "|" + area[0] + "," + area[1] + "," + area[2] + "," + area[3]);
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Mark m && m.pos == pos && m.state == state && m.dim.equals(dim) && java.util.Arrays.equals(m.area, area);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(dim, pos, state, java.util.Arrays.hashCode(area));
        }
    }

    /** The job area {minX, minZ, maxX, maxZ} from a plan's bounds {minX, minY, minZ, maxX, maxY, maxZ}; null for none. */
    public static int @Nullable [] area(int @Nullable [] bounds) {
        if (bounds == null || bounds.length < 6) return null;
        return new int[]{Math.min(bounds[0], bounds[3]), Math.min(bounds[2], bounds[5]), Math.max(bounds[0], bounds[3]), Math.max(bounds[2], bounds[5])};
    }

    /**
     * The outline's corners {x, z}, clockwise from the north-west, on the blocks' outer edges (a one-block area is one
     * block wide on the map, not a point).
     */
    public static int[][] corners(int[] area) {
        int x0 = area[0], z0 = area[1], x1 = area[2] + 1, z1 = area[3] + 1;
        return new int[][]{{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}};
    }

    /**
     * One quarry on the server's board: its mark, owner, whether its Show on map switch is on, and (#634) its access
     * level ({@link QuarryAccess}): Owner only keeps the mark off teammates' maps too.
     */
    public record Entry(Mark mark, @Nullable UUID owner, boolean shown, int access) {
        public Entry(Mark mark, @Nullable UUID owner, boolean shown) {
            this(mark, owner, shown, QuarryAccess.DEFAULT);
        }
    }

    /** What one player gets: the shown quarries they may see ({@code may}: owner or team), sorted, at most {@link #MAX}. */
    public static List<Mark> visible(Collection<Entry> board, Predicate<@Nullable UUID> may) {
        List<Mark> out = new ArrayList<>();
        for (Entry e : board) if (e.shown() && e.owner() != null && may.test(e.owner())) out.add(e.mark());
        out.sort(Comparator.comparing(Mark::dim).thenComparingLong(Mark::pos));
        return out.size() > MAX ? List.copyOf(out.subList(0, MAX)) : out;
    }
}
