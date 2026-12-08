package dev.restjack.draconicascension.ui;

/**
 * Box-area picker (#109), the plain-Java model. Every block that works on a box near it (Field Crystal, Rift Charger,
 * Rift Magnet, and any new box-area block) keeps the box the same way: a radius and an offset per axis (X, Y, Z). A
 * radius r is 2r+1 blocks across; the offset moves the box's centre away from its anchor.
 * <p>
 * Two kinds of limits ({@link Limits}): per axis (the Field Crystal: radius 0 to max, offset -max to max, each on its
 * own) or by reach (the Rift Charger and Rift Magnet: no edge more than {@code reach} blocks from the block; growing
 * the box moves it back toward the block if it has to). Two anchors ({@link Anchor}): the block itself, or the front
 * of one of its faces (the Mob Grinder zone, #126: the box sits in front of the face and touches it at offset 0).
 * <p>
 * Saved data is unchanged: blocks still store radius[3] and offset[3]. The screen part is {@link BoxArea}, the in-world
 * outline {@link BoxOutline}. Servers clamp with the same rules ({@code MagnetLogic.clampBox}, the Field Crystal tile).
 */
public final class BoxPicker {
    private BoxPicker() {}

    public static final String[] AXES = {"X", "Y", "Z"};

    /** Where the box sits when its offset is 0. */
    public enum Anchor {
        /** Centred on the block. */
        CENTRE,
        /** In front of a face: the box's near side touches that face. */
        FRONT
    }

    /** The face a {@link Anchor#FRONT} box sits in front of: axis 0..2 and sign -1 or +1 (e.g. north = Z, -1). */
    public record Face(int axis, int sign) {
        public Face {
            if (axis < 0 || axis > 2) throw new IllegalArgumentException("axis " + axis);
            sign = sign < 0 ? -1 : 1;
        }

        /** From a direction's step (Direction.getStepX/Y/Z); the first non-zero axis wins. */
        public static Face of(int dx, int dy, int dz) {
            if (dx != 0) return new Face(0, dx);
            if (dy != 0) return new Face(1, dy);
            return new Face(2, dz == 0 ? 1 : dz);
        }
    }

    /**
     * Limits for a tier. {@code byReach}: every edge stays within {@code radiusMax} blocks of the block (offsetMax is
     * then the same number); otherwise radius 0..radiusMax and offset -offsetMax..offsetMax on each axis, separately.
     */
    public record Limits(int radiusMax, int offsetMax, boolean byReach) {
        public Limits {
            radiusMax = Math.max(0, radiusMax);
            offsetMax = Math.max(0, offsetMax);
        }

        /** Field Crystal style: radius and offset each have their own limit. */
        public static Limits perAxis(int radiusMax, int offsetMax) {
            return new Limits(radiusMax, offsetMax, false);
        }

        /** Rift Charger / Rift Magnet style: no edge more than {@code reach} blocks out. */
        public static Limits reach(int reach) {
            return new Limits(reach, reach, true);
        }

        /** The number range a typed radius or offset is checked against (the reach rule then narrows the offset). */
        public NumberInput spec(boolean radius) {
            return radius ? NumberInput.numbers(0, radiusMax) : NumberInput.numbers(-offsetMax, offsetMax);
        }
    }

    public static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    /** Blocks across for a radius: 2r+1. */
    public static int width(int radius) {
        return 2 * radius + 1;
    }

    /** "17x5x9": blocks along X, Y, Z. */
    public static String size(int[] radius) {
        return width(radius[0]) + "x" + width(radius[1]) + "x" + width(radius[2]);
    }

    /** Blocks in the box: (2rx+1)(2ry+1)(2rz+1). */
    public static long volume(int[] radius) {
        return (2L * radius[0] + 1) * (2L * radius[1] + 1) * (2L * radius[2] + 1);
    }

    /** How far the anchor moves the box's centre on {@code axis} (0 for a centred box). */
    static int shift(int axis, int radius, Anchor anchor, Face face) {
        if (anchor != Anchor.FRONT || face == null || face.axis() != axis) return 0;
        return face.sign() * (radius + 1);
    }

    /** Clamp a centred box in place. */
    public static void clamp(int[] radius, int[] offset, Limits limits) {
        clamp(radius, offset, limits, Anchor.CENTRE, null);
    }

    /**
     * Clamp a box in place: radius first, then the offset. By reach the offset is held so both edges stay within the
     * reach (for a front box the near edge counts from the face, so the far edge is what limits it).
     */
    public static void clamp(int[] radius, int[] offset, Limits limits, Anchor anchor, Face face) {
        for (int a = 0; a < 3; a++) {
            radius[a] = clamp(radius[a], 0, limits.radiusMax());
            if (limits.byReach()) {
                int reach = limits.radiusMax(), s = shift(a, radius[a], anchor, face);
                offset[a] = clamp(offset[a], radius[a] - reach - s, reach - radius[a] - s);
            } else {
                offset[a] = clamp(offset[a], -limits.offsetMax(), limits.offsetMax());
            }
        }
    }

    /** Centred box relative to the block, inclusive: {minX, minY, minZ, maxX, maxY, maxZ}. */
    public static int[] box(int[] radius, int[] offset) {
        return box(radius, offset, Anchor.CENTRE, null);
    }

    /** Box relative to the block, inclusive: {minX, minY, minZ, maxX, maxY, maxZ}. */
    public static int[] box(int[] radius, int[] offset, Anchor anchor, Face face) {
        int[] b = new int[6];
        for (int a = 0; a < 3; a++) {
            int centre = shift(a, radius[a], anchor, face) + offset[a];
            b[a] = centre - radius[a];
            b[a + 3] = centre + radius[a];
        }
        return b;
    }

    /** What one change did: the value before and after (clamped), and the offset if the reach rule moved it. */
    public record Change(boolean radius, int axis, int before, int after, int offsetBefore, int offsetAfter) {
        public boolean changed() {
            return before != after;
        }

        /** True when growing the radius pushed the box back toward the block. */
        public boolean shifted() {
            return radius && offsetBefore != offsetAfter;
        }
    }

    /**
     * Set the radius ({@code radius} true) or offset on one axis to {@code target}, then clamp the whole box. The arrays
     * are changed in place; the result says what happened so the screen can say it.
     */
    public static Change set(int[] radius, int[] offset, Limits limits, Anchor anchor, Face face, boolean isRadius, int axis, int target) {
        int[] row = isRadius ? radius : offset;
        int before = row[axis], offBefore = offset[axis];
        row[axis] = target;
        clamp(radius, offset, limits, anchor, face);
        return new Change(isRadius, axis, before, row[axis], offBefore, offset[axis]);
    }

    /** {@link #set} for a centred box. */
    public static Change set(int[] radius, int[] offset, Limits limits, boolean isRadius, int axis, int target) {
        return set(radius, offset, limits, Anchor.CENTRE, null, isRadius, axis, target);
    }
}
