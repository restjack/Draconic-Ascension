package dev.restjack.draconicascension.laserdrill;

/**
 * Where the held Laser Drill's crystal is on screen, in plain Java so it is unit tested (#402 part 1). The beam starts
 * there.
 * <p>
 * First person, the hand is drawn after the world with its own camera: a fixed 70 degree view (the "hud" field of view)
 * and the same view bobbing as the world. This class follows the same steps vanilla's hand renderer does, in the same
 * order: the hand sway ({@code xBob} / {@code yBob}), the arm's place ({@code applyItemArmTransform}, with the equip
 * height and #402's forward push), the item model's first-person display transform, then the crystal's spot on the
 * item ({@link LaserDrillLook#HEAD_X}, its bob along the shaft). That point is where the crystal is in the hand's camera.
 * The world is drawn with the player's own field of view, so the point is moved sideways and up by
 * {@code tan(fov / 2) / tan(hud fov / 2)} at the same depth: then the world point lands on the same pixel as the crystal,
 * for every FOV setting, sprinting FOV and under water.
 * <p>
 * Every number of the held pose lives here; #397 (smaller held drill) changes {@link #FIRST_PERSON_RIGHT} and
 * {@link #FIRST_PERSON_LEFT} together with the item model's display block (a unit test checks they agree).
 * <p>
 * Matrices are 3x4 affine, row by row: {@code {r00, r01, r02, tx, r10, r11, r12, ty, r20, r21, r22, tz}}. View space is
 * x right, y up, -z forward.
 */
public final class LaserDrillHold {
    private LaserDrillHold() {}

    // ------------------------------------------------------------------ the held pose (vanilla's numbers)

    /**
     * The drill's first-person display transforms: rotation (degrees x, y, z), translation (pixels), scale. Each tier's
     * held model ({@code <tier>_laser_drill_held}) sets these in its display block; third person, ground, frame and GUI
     * keep the parent's ({@code minecraft:item/handheld}).
     * <p>
     * #397: a quarter smaller than vanilla's handheld (scale 0.68 to 0.51), first person only. The translation moves so
     * the grip ({@link #GRIP}) stays where vanilla's pose puts it: the drill shrinks towards the hand, it does not float.
     */
    public static final float[] FIRST_PERSON_RIGHT = {0, -90, 25, 1.13F, 2.18F, 0.76F, 0.51F, 0.51F, 0.51F};
    public static final float[] FIRST_PERSON_LEFT = {0, 90, -25, 1.13F, 2.18F, 0.76F, 0.51F, 0.51F, 0.51F};
    /** Vanilla's handheld first-person right hand, the pose before #397 (the left hand is its mirror). */
    public static final float[] VANILLA_FIRST_PERSON_RIGHT = {0, -90, 25, 1.13F, 3.2F, 1.13F, 0.68F, 0.68F, 0.68F};
    /** #397: how much of vanilla's held size the drill keeps in first person. */
    public static final float FIRST_PERSON_SHRINK = 0.75F;
    /** #397: the grip on the item (item units, 0..1): the shaft's lower part, pixel (3, 12), where the hand holds it. */
    public static final float[] GRIP = {3.5F / 16F, 3.5F / 16F, 0.5F};
    /** Vanilla's arm place for a held item ({@code applyItemArmTransform}): sideways, down, forward; the equip drop. */
    public static final float ARM_X = 0.56F, ARM_Y = -0.52F, ARM_Z = -0.72F, ARM_EQUIP = -0.6F;
    /** Vanilla's hand sway: this share of how far the look ran ahead of the smoothed look ({@code xBob}, {@code yBob}). */
    public static final float SWAY = 0.1F;
    /** The hand's own field of view (degrees), before water or death change it. */
    public static final float HUD_FOV = 70F;

    // ------------------------------------------------------------------ #402 part 2: the forward push while firing

    /**
     * How far forward (blocks, view space) the drill pushes at full push. Small: long digs must not shake the view.
     * #397: 0.07 scaled with the smaller held drill (times {@link #FIRST_PERSON_SHRINK}), so the kick looks the same size.
     */
    public static final float PUSH = 0.0525F;
    /** The share of the way to full push made each tick when firing starts (quick), and back after release (slower). */
    public static final float PUSH_IN = 0.5F, PUSH_OUT = 0.25F;

    /** The push one tick on: towards 1 while firing, eased back to 0 after; snaps at the ends. */
    public static float push(float push, boolean firing) {
        float next = firing ? push + (1F - push) * PUSH_IN : push - push * PUSH_OUT;
        if (next > 0.995F) return 1F;
        return next < 0.005F ? 0F : next;
    }

    /** The forward offset (blocks) at push {@code p} (0..1), smoothed so the start and end are soft. */
    public static float pushOffset(float p) {
        float c = LaserDrillLook.clamp(p, 0F, 1F);
        return PUSH * c * c * (3F - 2F * c);
    }

    // ------------------------------------------------------------------ first person

    /** The crystal's spot on the item (item units, 0..1) at time {@code t} (ticks): the head, moved by its bob. */
    public static double[] crystalOnItem(float t) {
        float bob = LaserDrillLook.bob(t);
        return new double[]{LaserDrillLook.HEAD_X + LaserDrillLook.AXIS_X * bob, LaserDrillLook.HEAD_Y + LaserDrillLook.AXIS_Y * bob,
                LaserDrillLook.HEAD_Z};
    }

    /**
     * A model display transform as vanilla applies it ({@code ItemTransform.apply}): translate, rotate x-y-z, scale,
     * then the item's 0..1 box moved to its centre. The left hand mirrors the x shift and the y and z turns.
     */
    public static double[] display(float[] d, boolean left) {
        float tx = d[3] / 16F, ry = d[1], rz = d[2];
        if (left) {
            tx = -tx;
            ry = -ry;
            rz = -rz;
        }
        double[] m = translate(tx, d[4] / 16F, d[5] / 16F);
        m = mul(m, rotX(d[0]));
        m = mul(m, rotY(ry));
        m = mul(m, rotZ(rz));
        m = mul(m, scale(d[6], d[7], d[8]));
        return mul(m, translate(-0.5, -0.5, -0.5));
    }

    /** The arm's place: vanilla's held-item spot for this side, dropped by {@code equip} (0 held, 1 away), pushed forward. */
    public static double[] arm(boolean right, float equip, float push) {
        return translate((right ? 1 : -1) * ARM_X, ARM_Y + equip * ARM_EQUIP, ARM_Z - pushOffset(push));
    }

    /** The hand's pose with the item: the arm's place and the first-person display transform of that side. */
    public static double[] handPose(boolean right, float equip, float push) {
        return handPose(right, equip, push, right ? FIRST_PERSON_RIGHT : FIRST_PERSON_LEFT);
    }

    /** {@link #handPose} with that side's display transform {@code d} (as the model's block writes it for that hand). */
    public static double[] handPose(boolean right, float equip, float push, float[] d) {
        return mul(arm(right, equip, push), display(d, !right));
    }

    /** The left hand's block for a right hand's {@code d}: the same numbers with the y and z turns flipped, as vanilla's models. */
    public static float[] leftOf(float[] d) {
        float[] l = d.clone();
        l[1] = -l[1];
        l[2] = -l[2];
        return l;
    }

    /** Vanilla's hand sway: turns by {@link #SWAY} of {@code lookX - bobX} about x, then of {@code lookY - bobY} about y (degrees). */
    public static double[] sway(float aheadX, float aheadY) {
        return mul(rotX(aheadX * SWAY), rotY(aheadY * SWAY));
    }

    /** Vanilla's view bobbing ({@code GameRenderer.bobView}) at walk distance {@code walk} (backwards, as the camera keeps it) and bob amount {@code bob}. */
    public static double[] viewBob(float walk, float bob) {
        double s = Math.sin(walk * Math.PI), c = Math.cos(walk * Math.PI);
        double[] m = translate(s * bob * 0.5, -Math.abs(c * bob), 0);
        m = mul(m, rotZ((float) (s * bob * 3.0)));
        return mul(m, rotX((float) (Math.abs(Math.cos(walk * Math.PI - 0.2F) * bob) * 5.0)));
    }

    /** How much wider the world's view is than the hand's: {@code tan(fov / 2) / tan(hudFov / 2)}. */
    public static double fovScale(double fov, double hudFov) {
        return Math.tan(Math.toRadians(fov) / 2) / Math.tan(Math.toRadians(hudFov) / 2);
    }

    /**
     * The crystal of a first-person drill as a world point seen from the camera (view space, unturned by the camera's
     * look; the caller turns it by the camera's rotation and adds the camera's position). {@code hand}: the hand's pose
     * ({@link #handPose}); {@code item}: the crystal on the item; {@code sway}, {@code bob}: the hand sway and view bob
     * matrices; {@code k}: {@link #fovScale}.
     * <p>
     * The hand is seen as {@code hudProjection(bob * sway * hand * item)}, the world as {@code projection(bob * view * w)},
     * so the world point is {@code bob^-1 * k-scaled(bob * sway * hand * item)}.
     */
    public static double[] firstPerson(double[] hand, double[] item, double[] sway, double[] bob, double k) {
        double[] e = apply(mul(bob, mul(sway, hand)), item);
        e[0] *= k;
        e[1] *= k;
        return apply(invert(bob), e);
    }

    /** Where a view-space point {@code p} is on screen (-1..1 both ways, y up) through a camera of {@code fov} and {@code aspect}. */
    public static double[] screen(double[] p, double fov, double aspect) {
        double f = Math.tan(Math.toRadians(fov) / 2);
        return new double[]{p[0] / (-p[2] * f * aspect), p[1] / (-p[2] * f)};
    }

    // ------------------------------------------------------------------ small affine maths

    public static double[] identity() {
        return new double[]{1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};
    }

    public static double[] translate(double x, double y, double z) {
        return new double[]{1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z};
    }

    public static double[] scale(double x, double y, double z) {
        return new double[]{x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0};
    }

    /** Turns (degrees) about x, y, z, right-handed as Minecraft's {@code Axis.XP} and the like. */
    public static double[] rotX(float deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new double[]{1, 0, 0, 0, 0, c, -s, 0, 0, s, c, 0};
    }

    public static double[] rotY(float deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new double[]{c, 0, s, 0, 0, 1, 0, 0, -s, 0, c, 0};
    }

    public static double[] rotZ(float deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new double[]{c, -s, 0, 0, s, c, 0, 0, 0, 0, 1, 0};
    }

    /** {@code a * b}: b first, then a. */
    public static double[] mul(double[] a, double[] b) {
        double[] r = new double[12];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 4; j++) {
                double v = a[i * 4] * b[j] + a[i * 4 + 1] * b[4 + j] + a[i * 4 + 2] * b[8 + j];
                if (j == 3) v += a[i * 4 + 3];
                r[i * 4 + j] = v;
            }
        }
        return r;
    }

    /** The point {@code p} moved by {@code m}. */
    public static double[] apply(double[] m, double[] p) {
        return new double[]{
                m[0] * p[0] + m[1] * p[1] + m[2] * p[2] + m[3],
                m[4] * p[0] + m[5] * p[1] + m[6] * p[2] + m[7],
                m[8] * p[0] + m[9] * p[1] + m[10] * p[2] + m[11]};
    }

    /** The inverse of an affine matrix (any 3x3 part with a non-zero determinant). */
    public static double[] invert(double[] m) {
        double a = m[0], b = m[1], c = m[2], d = m[4], e = m[5], f = m[6], g = m[8], h = m[9], i = m[10];
        double A = e * i - f * h, B = -(d * i - f * g), C = d * h - e * g;
        double det = a * A + b * B + c * C;
        double[] r = new double[12];
        r[0] = A / det;
        r[1] = -(b * i - c * h) / det;
        r[2] = (b * f - c * e) / det;
        r[4] = B / det;
        r[5] = (a * i - c * g) / det;
        r[6] = -(a * f - c * d) / det;
        r[8] = C / det;
        r[9] = -(a * h - b * g) / det;
        r[10] = (a * e - b * d) / det;
        double[] t = apply(new double[]{r[0], r[1], r[2], 0, r[4], r[5], r[6], 0, r[8], r[9], r[10], 0}, new double[]{m[3], m[7], m[11]});
        r[3] = -t[0];
        r[7] = -t[1];
        r[11] = -t[2];
        return r;
    }
}
