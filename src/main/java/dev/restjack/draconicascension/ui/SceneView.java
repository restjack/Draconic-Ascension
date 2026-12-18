package dev.restjack.draconicascension.ui;

/**
 * 3D sides view (#182): the camera and picking maths, pure so it can be tested. The block sits at the origin, one block
 * long (x east, y up, z south, as in the world). The camera turns by {@link #yaw} (about up) and {@link #pitch} (about
 * the screen's x) and looks straight on (no perspective, like the picture the scene renderer draws). {@link #project}
 * gives GUI pixels from the view's centre (y down) and a depth (bigger is nearer).
 * <p>
 * Sides are {@link SideFrame} world sides (0 down, 1 up, 2 north, 3 south, 4 west, 5 east). Plain Java.
 */
public final class SceneView {
    /** How far the neighbours sit from the block's centre: 1.5 blocks, so a half-block gap shows the flow beams. */
    public static final double SPREAD = 1.5;
    /** The start view: a 3/4 view, turned 45 degrees to the right of the front, looking 30 degrees down. */
    public static final double START_YAW = -45, START_PITCH = 30;
    public static final double MIN_ZOOM = 0.55, MAX_ZOOM = 2.2;
    /** Blocks across the view's width at zoom 1 (the block, two neighbours and their gaps fit). */
    public static final double SPAN = 4.4;

    /** Unit vectors of the world sides. */
    private static final int[][] DIR = {{0, -1, 0}, {0, 1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};

    /** Degrees. */
    public double yaw = START_YAW, pitch = START_PITCH, zoom = 1;
    /** The zoom of the start view (#187: the Weave I/O starts closer, so the block in the middle is bigger). */
    public double startZoom = 1;
    /** The side the start view looks at (the Front): yaw 0 looks at south. */
    private int front = SideFrame.SOUTH;
    /** A turn in progress (lookAt): from, to, start time, length (ms). */
    private double fromYaw, fromPitch, toYaw, toPitch;
    private long turnStart = -1;
    private static final long TURN_MS = 300;
    /** A drag's turn speed (degrees per ms), kept after the release so the view eases to a stop. */
    private double spinYaw, spinPitch;
    private long lastDrag = -1, lastTick = -1;
    private boolean held;
    /** How fast a glide slows: its speed halves about every this many ms. */
    private static final double GLIDE_HALF_MS = 90;

    public static int[] dir(int side) {
        return DIR[side];
    }

    /** The yaw that puts {@code side} (a horizontal world side) in front of the camera. */
    public static double yawFacing(int side) {
        return switch (side) {
            case SideFrame.SOUTH -> 0;
            case SideFrame.EAST -> -90;
            case SideFrame.NORTH -> 180;
            case SideFrame.WEST -> 90;
            default -> 0;
        };
    }

    /** Sets the Front (the side toward the player) and resets the view to the start view. */
    public SceneView front(int side) {
        front = side >= SideFrame.NORTH && side <= SideFrame.EAST ? side : SideFrame.SOUTH;
        reset();
        return this;
    }

    public int front() {
        return front;
    }

    public void reset() {
        turnStart = -1;
        spinYaw = spinPitch = 0;
        yaw = yawFacing(front) + START_YAW;
        pitch = START_PITCH;
        zoom = startZoom;
    }

    /**
     * The zoom at which the block and the neighbours in {@code mask} (bit per world side; 0 = the block alone) fill
     * about 90% of the view at the angles it has now.
     */
    public double fitZoom(int mask) {
        double m = extent(0, 0, 0);
        for (int side = 0; side < 6; side++) {
            if ((mask & 1 << side) == 0) continue;
            int[] d = DIR[side];
            m = Math.max(m, extent(d[0] * SPREAD, d[1] * SPREAD, d[2] * SPREAD));
        }
        return clamp(0.45 * SPAN / m, MIN_ZOOM, MAX_ZOOM);
    }

    /** The farthest a corner of the cube at (x, y, z) lies from the view's centre, across or up (block lengths). */
    private double extent(double x, double y, double z) {
        double m = 0;
        for (int k = 0; k < 8; k++) {
            double[] v = view(x + ((k & 1) == 0 ? -0.5 : 0.5), y + ((k & 2) == 0 ? -0.5 : 0.5), z + ((k & 4) == 0 ? -0.5 : 0.5));
            m = Math.max(m, Math.max(Math.abs(v[0]), Math.abs(v[1])));
        }
        return m;
    }

    /**
     * #564: as {@link #fitZoom(int)} for blocks at any places ({@code centres}: each block's centre, x y z in block
     * lengths from the view's centre): a multiblock and the storage round it (the Quarry's Sides view).
     */
    public double fitZoom(double[][] centres) {
        double m = extent(0, 0, 0);
        for (double[] c : centres) m = Math.max(m, extent(c[0], c[1], c[2]));
        return clamp(0.45 * SPAN / m, MIN_ZOOM, MAX_ZOOM);
    }

    /** #564: zooms so the blocks at {@code centres} fit ({@link #fitZoom(double[][])}); the start view uses it too. */
    public void fit(double[][] centres) {
        zoom = startZoom = fitZoom(centres);
    }

    /** Zooms so the block and the neighbours in {@code mask} fit; the start view uses this zoom too. */
    public void fit(int mask) {
        zoom = startZoom = fitZoom(mask);
    }

    /** Pixels per block for a view {@code size} pixels wide. */
    public double scale(double size) {
        return size / SPAN * zoom;
    }

    /** Turns by a mouse drag of (dx, dy) pixels. */
    public void drag(double dx, double dy) {
        drag(dx, dy, ScreenClock.millis());
    }

    /** As {@link #drag(double, double)} at time {@code now} (ms): also keeps the turn's speed for the glide. */
    public void drag(double dx, double dy, long now) {
        turnStart = -1;
        held = true;
        yaw += dx * 0.6;
        pitch = clamp(pitch + dy * 0.6, -89, 89);
        long dt = lastDrag < 0 ? 16 : Math.max(1, Math.min(100, now - lastDrag));
        // a smoothed speed, so one jumpy mouse event doesn't fling the view
        spinYaw = spinYaw * 0.5 + dx * 0.6 / dt * 0.5;
        spinPitch = spinPitch * 0.5 + dy * 0.6 / dt * 0.5;
        lastDrag = now;
    }

    /** The drag ended at {@code now}: the view glides on and eases to a stop (not when the mouse had stopped). */
    public void letGo(long now) {
        held = false;
        if (lastDrag < 0 || now - lastDrag > 80) spinYaw = spinPitch = 0;
        lastDrag = -1;
        lastTick = now;
    }

    public boolean gliding() {
        return !held && (spinYaw != 0 || spinPitch != 0);
    }

    /** Zooms in (positive) or out (negative) by mouse wheel steps. */
    public void scroll(double steps) {
        zoom = clamp(zoom * Math.pow(1.12, steps), MIN_ZOOM, MAX_ZOOM);
    }

    /** Starts a short turn so {@code side} faces the camera (keeps the zoom). */
    public void lookAt(int side, long now) {
        spinYaw = spinPitch = 0;
        double[] t = anglesFor(side);
        fromYaw = yaw;
        fromPitch = pitch;
        // the short way round
        toYaw = yaw + wrap(t[0] - yaw);
        toPitch = t[1];
        turnStart = now;
    }

    /** The view that shows {@code side} well: straight at a compass side from a little above, or from above / below. */
    public double[] anglesFor(int side) {
        return switch (side) {
            case SideFrame.UP -> new double[]{yawFacing(front) + START_YAW, 62};
            case SideFrame.DOWN -> new double[]{yawFacing(front) + START_YAW, -55};
            default -> new double[]{yawFacing(side) + START_YAW / 2, START_PITCH};
        };
    }

    /** Moves a turn on; call once a frame. */
    public void tick(long now) {
        long dt = lastTick < 0 ? 0 : Math.min(100, now - lastTick);
        lastTick = now;
        if (gliding() && dt > 0) {
            yaw += spinYaw * dt;
            pitch = clamp(pitch + spinPitch * dt, -89, 89);
            double f = Math.pow(0.5, dt / GLIDE_HALF_MS);
            spinYaw *= f;
            spinPitch *= f;
            if (Math.abs(spinYaw) < 0.002 && Math.abs(spinPitch) < 0.002) spinYaw = spinPitch = 0;
        }
        if (turnStart < 0) return;
        double f = Math.min(1, (now - turnStart) / (double) TURN_MS);
        double e = f * f * (3 - 2 * f);
        yaw = fromYaw + (toYaw - fromYaw) * e;
        pitch = fromPitch + (toPitch - fromPitch) * e;
        if (f >= 1) turnStart = -1;
    }

    public boolean turning() {
        return turnStart >= 0;
    }

    /** A point turned into the camera's frame: x right, y up, z toward the camera (block lengths). */
    public double[] view(double x, double y, double z) {
        double cy = Math.cos(Math.toRadians(yaw)), sy = Math.sin(Math.toRadians(yaw));
        double cp = Math.cos(Math.toRadians(pitch)), sp = Math.sin(Math.toRadians(pitch));
        // yaw about up, then pitch about the camera's x
        double x1 = x * cy + z * sy, z1 = -x * sy + z * cy;
        double y2 = y * cp - z1 * sp, z2 = y * sp + z1 * cp;
        return new double[]{x1, y2, z2};
    }

    /** A point on screen: GUI pixels from the view's centre (y down) for a view {@code size} wide, and its depth. */
    public double[] project(double x, double y, double z, double size) {
        double[] v = view(x, y, z);
        double s = scale(size);
        return new double[]{v[0] * s, -v[1] * s, v[2]};
    }

    /** Whether a side of the block (its outward face) faces the camera. */
    public boolean faces(int side) {
        int[] d = DIR[side];
        return view(d[0], d[1], d[2])[2] > 1e-6;
    }

    /** How near the camera a side's neighbour is (bigger is nearer): sorts the see-through neighbours. */
    public double depth(int side) {
        int[] d = DIR[side];
        return view(d[0], d[1], d[2])[2];
    }

    /**
     * A side's face of the block, shrunk by {@code inset} (0 = the whole face), as four screen points (x, y pairs) in
     * order round the face, from the view's centre.
     */
    public double[][] face(int side, double inset, double size) {
        double[][] c = faceCorners(side, inset);
        double[][] out = new double[4][];
        for (int k = 0; k < 4; k++) out[k] = project(c[k][0], c[k][1], c[k][2], size);
        return out;
    }

    /**
     * A point on a side's face in its own (u, v) frame, each from -0.5 to 0.5: u along the face's first edge, v along
     * its second (see {@link #faceCorners}). Block coordinates.
     */
    public static double[] onFace(int side, double u, double v) {
        int[] d = DIR[side];
        double[] a = axisU(side), b = axisV(side);
        return new double[]{d[0] * 0.5 + a[0] * u + b[0] * v, d[1] * 0.5 + a[1] * u + b[1] * v, d[2] * 0.5 + a[2] * u + b[2] * v};
    }

    static double[] axisU(int side) {
        int[] d = DIR[side];
        return d[1] != 0 ? new double[]{1, 0, 0} : d[0] != 0 ? new double[]{0, 0, 1} : new double[]{1, 0, 0};
    }

    static double[] axisV(int side) {
        int[] d = DIR[side];
        return d[1] != 0 ? new double[]{0, 0, 1} : new double[]{0, 1, 0};
    }

    static double[][] faceCorners(int side, double inset) {
        double h = 0.5 - inset;
        return new double[][]{onFace(side, -h, -h), onFace(side, h, -h), onFace(side, h, h), onFace(side, -h, h)};
    }

    /** The side whose face is under (mx, my) (from the view's centre), or -1. Only faces toward the camera count. */
    public int pick(double mx, double my, double size) {
        for (int side = 0; side < 6; side++) {
            if (!faces(side)) continue;
            if (inside(face(side, 0, size), mx, my)) return side;
        }
        return -1;
    }

    /** Point in a convex quad (either winding). */
    static boolean inside(double[][] q, double x, double y) {
        int sign = 0;
        for (int k = 0; k < 4; k++) {
            double[] a = q[k], b = q[(k + 1) % 4];
            double cross = (b[0] - a[0]) * (y - a[1]) - (b[1] - a[1]) * (x - a[0]);
            int s = cross > 0 ? 1 : cross < 0 ? -1 : 0;
            if (s == 0) continue;
            if (sign == 0) sign = s;
            else if (s != sign) return false;
        }
        return sign != 0;
    }

    /**
     * Whether a side needs a warning: it is set to move something (In, Out or Both) but the block there has nothing to
     * take or give ({@code connects} false: air, stone, or a block without the matching storage).
     */
    public static boolean warns(SideControl.Mode mode, boolean connects) {
        return mode != SideControl.Mode.OFF && !connects;
    }

    static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** An angle difference brought into -180..180. */
    static double wrap(double d) {
        d %= 360;
        if (d > 180) d -= 360;
        if (d < -180) d += 360;
        return d;
    }
}
