package dev.restjack.draconicascension.quarry;

import java.util.List;

/**
 * #578: the build helper's plain part (unit tested): where each part of the multiblock goes round a controller, and how
 * long the outline shows. The client draws it ({@code client.QuarryGhost}): a see-through box on each spot, green where the
 * right part is, red where it is missing or another block is in the way. It shows for {@link #SHOW_TICKS} after the
 * player uses a controller that is not formed (or one of its parts), and while the player holds a Quarry Casing, a
 * Quarry Crystal or a Quarry Controller within {@link #HOLD_RANGE} blocks of one; never once the quarry is formed.
 */
public final class QuarryGhostParts {
    private QuarryGhostParts() {}

    /** Ticks the outline shows after a use (30 s). */
    public static final int SHOW_TICKS = 600;
    /** Holding a quarry part shows the outline of unformed controllers this near, in blocks. */
    public static final int HOLD_RANGE = 16;

    /** One spot: its offset from the controller and whether the Quarry Crystal goes there (else a Quarry Casing). */
    public record Spot(int dx, int dy, int dz, boolean crystal) {}

    /** The eight casings round the controller, then the crystal on top. */
    public static final List<Spot> SPOTS = List.of(
            new Spot(-1, 0, -1, false), new Spot(0, 0, -1, false), new Spot(1, 0, -1, false),
            new Spot(-1, 0, 0, false), new Spot(1, 0, 0, false),
            new Spot(-1, 0, 1, false), new Spot(0, 0, 1, false), new Spot(1, 0, 1, false),
            new Spot(0, 1, 0, true));

    /** The outline shows at {@code now} after a use at {@code shownAt} ({@link Long#MIN_VALUE}: never used). */
    public static boolean showing(long shownAt, long now) {
        return shownAt != Long.MIN_VALUE && now >= shownAt && now - shownAt < SHOW_TICKS;
    }
}
