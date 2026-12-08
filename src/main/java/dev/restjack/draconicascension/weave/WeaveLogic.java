package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.ui.StatusLine;
import dev.restjack.draconicascension.ui.StatusState;

/**
 * Crystal Weave numbers and rules (#80, part 1), plain Java so they can be unit-tested: what each tier allows (colours,
 * wireless cards, Weave links, range), the fixed colour order, and the link / remote range checks.
 */
public final class WeaveLogic {
    private WeaveLogic() {}

    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;
    public static final int COLOURS = 16;

    /**
     * Dye ids (DyeColor ordinal) in channel order: a tier allows the first {@code colours} of these, and the I/O's 16
     * jewels sit in this order round the slab, so a colour is always in the same spot. Red first (the redstone card).
     */
    public static final int[] ORDER = {14, 11, 13, 4, 10, 9, 1, 0, 6, 5, 3, 2, 12, 8, 7, 15};

    /** The server's numbers (the [weave] section of config/draconicascension-server.toml), per tier Drake..Chaotic. */
    public record Tuning(int[] colours, int[] remotes, int[] links, int[] range, int[] remoteRange, int clockLimit) {}

    public static final Tuning DEFAULT = new Tuning(new int[]{4, 8, 16, 16}, new int[]{2, 4, 8, 16},
            new int[]{2, 4, 8, 16}, new int[]{16, 32, 64, 128}, new int[]{8, 12, 16, 24}, 10);

    public static int tier(int t) {
        return Math.clamp(t, 0, 3);
    }

    /** Position of a dye in {@link #ORDER} (its jewel), or -1. */
    public static int slotOf(int dye) {
        for (int i = 0; i < ORDER.length; i++) if (ORDER[i] == dye) return i;
        return -1;
    }

    /** May a crystal of this tier use this dye colour? */
    public static boolean colourAllowed(Tuning u, int tier, int dye) {
        int at = slotOf(dye);
        return at >= 0 && at < u.colours()[tier(tier)];
    }

    /** The next allowed colour after (d = 1) or before (d = -1) {@code dye}, in channel order. */
    public static int nextColour(Tuning u, int tier, int dye, int d) {
        int n = Math.max(1, u.colours()[tier(tier)]);
        int at = Math.max(0, slotOf(dye));
        return ORDER[Math.floorMod(Math.min(at, n - 1) + d, n)];
    }

    /** Distance check for a Weave link: both ends must reach (each end's own range). */
    public static boolean linkInRange(Tuning u, int tierA, int tierB, double distSq) {
        int r = Math.min(u.range()[tier(tierA)], u.range()[tier(tierB)]);
        return distSq <= (long) r * r;
    }

    public static boolean remoteInRange(Tuning u, int tier, double distSq) {
        int r = u.remoteRange()[tier(tier)];
        return distSq <= (long) r * r;
    }

    /** Lang keys of the status line (the screen's, so Jade says the same words). */
    public static final String SUM = "screen.draconicascension.weave.sum.";

    /**
     * The crystal's status line (#80, #138), the same for the screen and Jade: a card or side that can't work (target
     * gone) stops it; held cards (clock guard), an I/O with every side Off, or no links make it wait; else it works,
     * with how many colours are on. {@code used}: sides that are In or Out plus wireless cards.
     */
    public static StatusLine status(boolean io, int links, int used, int broken, int held, int coloursOn) {
        if (broken > 0) return StatusLine.of(StatusState.STOPPED, SUM + "problem", broken);
        if (held > 0) return StatusLine.of(StatusState.WAITING, SUM + "held", held);
        if (io && used == 0) return StatusLine.of(StatusState.WAITING, SUM + "no_sides");
        if (links == 0) return StatusLine.of(StatusState.WAITING, SUM + "no_links");
        return StatusLine.of(StatusState.WORKING, SUM + "working", coloursOn);
    }
}
