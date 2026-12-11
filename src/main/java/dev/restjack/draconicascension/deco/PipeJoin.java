package dev.restjack.draconicascension.deco;

import java.util.ArrayList;
import java.util.List;

/**
 * Issue #373: how a Decorative Pipe joins, in plain Java so tests can run it without the game. A pipe carries nothing;
 * the joins only pick its look.
 * <p>
 * Each of the six sides ({@code Direction} order: 0 down, 1 up, 2 north, 3 south, 4 west, 5 east) holds a link:
 * {@link #NONE}, {@link #PIPE} (the very same pipe, same tier, is next to it) or {@link #MACHINE} (a DA machine that
 * pipes show a join to is next to it, see {@code DecoPipeBlock#machine}). A linked side draws an arm out to the block
 * edge; a machine side also draws a flange against the machine. The middle is a plain stretch of tube when the pipe
 * runs straight through ({@link Shape#STRAIGHT}), and a wider joint collar for every other shape, so corners, T pieces,
 * crosses, ends and a lone pipe all show where they turn or stop.
 */
public final class PipeJoin {
    private PipeJoin() {}

    /** The link values (the ordinals of {@code DecoPipeBlock.Link}). */
    public static final int NONE = 0, PIPE = 1, MACHINE = 2;

    /** The shape a set of links makes (for the look and the tests; not stored). */
    public enum Shape {
        /** No links: a lone joint. */
        NODE,
        /** One link: an end cap. */
        END,
        /** Two opposite links: a plain stretch of tube. */
        STRAIGHT,
        /** Two links at right angles. */
        CORNER,
        /** Three links in one plane (two of them opposite). */
        T,
        /** Four links in one plane. */
        CROSS,
        /** Any other: three at right angles to each other, four not in one plane, five or six. */
        JUNCTION
    }

    /** The side opposite {@code side}. */
    public static int opposite(int side) {
        return side ^ 1;
    }

    /** The link of one side: the same pipe first, then a machine. */
    public static int link(boolean samePipe, boolean machine) {
        return samePipe ? PIPE : machine ? MACHINE : NONE;
    }

    /** The shape of six links. */
    public static Shape shape(int[] links) {
        int n = 0;
        boolean[] on = new boolean[6];
        for (int i = 0; i < 6; i++) if (on[i] = links[i] != NONE) n++;
        int pairs = 0; // opposite pairs both linked
        for (int a = 0; a < 3; a++) if (on[2 * a] && on[2 * a + 1]) pairs++;
        return switch (n) {
            case 0 -> Shape.NODE;
            case 1 -> Shape.END;
            case 2 -> pairs == 1 ? Shape.STRAIGHT : Shape.CORNER;
            case 3 -> pairs == 1 ? Shape.T : Shape.JUNCTION;
            case 4 -> pairs == 2 ? Shape.CROSS : Shape.JUNCTION;
            default -> Shape.JUNCTION;
        };
    }

    /** True when the middle draws the joint collar (every shape but a straight run). */
    public static boolean collar(int[] links) {
        return shape(links) != Shape.STRAIGHT;
    }

    /** One number per set of links (0 to 728), for a shape cache. */
    public static int index(int[] links) {
        int k = 0;
        for (int i = 5; i >= 0; i--) k = k * 3 + links[i];
        return k;
    }

    /** The links of {@link #index}. */
    public static int[] links(int index) {
        int[] out = new int[6];
        for (int i = 0; i < 6; i++) {
            out[i] = index % 3;
            index /= 3;
        }
        return out;
    }

    /** Tube from 5 to 11, the joint collar from 4 to 12, the flange from 3 to 13 and 2 deep (16 = a block). */
    public static final double TUBE_LO = 5, TUBE_HI = 11, COLLAR_LO = 4, COLLAR_HI = 12, FLANGE_LO = 3, FLANGE_HI = 13, FLANGE_DEPTH = 2;

    /** A box from {@code lo} to {@code hi} along the side's axis, {@code a} to {@code b} on the other two. */
    static double[] along(int side, double lo, double hi, double a, double b) {
        return switch (side / 2) {
            case 0 -> new double[] {a, lo, a, b, hi, b}; // y
            case 1 -> new double[] {a, a, lo, b, b, hi}; // z
            default -> new double[] {lo, a, a, hi, b, b}; // x
        };
    }

    /** True for the side towards +x, +y or +z (up, south, east). */
    static boolean positive(int side) {
        return (side & 1) == 1;
    }

    /** The arm towards {@code side}: the tube from the middle to the block edge. */
    public static double[] arm(int side) {
        return positive(side) ? along(side, TUBE_HI, 16, TUBE_LO, TUBE_HI) : along(side, 0, TUBE_LO, TUBE_LO, TUBE_HI);
    }

    /** The flange on {@code side}: a plate against the machine there. */
    public static double[] flange(int side) {
        return positive(side) ? along(side, 16 - FLANGE_DEPTH, 16, FLANGE_LO, FLANGE_HI) : along(side, 0, FLANGE_DEPTH, FLANGE_LO, FLANGE_HI);
    }

    /** The hit box pieces (16 = a block): the middle, then an arm per link and a flange per machine. */
    public static List<double[]> boxes(int[] links) {
        List<double[]> out = new ArrayList<>();
        double lo = collar(links) ? COLLAR_LO : TUBE_LO, hi = collar(links) ? COLLAR_HI : TUBE_HI;
        out.add(new double[] {lo, lo, lo, hi, hi, hi});
        for (int i = 0; i < 6; i++) {
            if (links[i] != NONE) out.add(arm(i));
            if (links[i] == MACHINE) out.add(flange(i));
        }
        return out;
    }
}
