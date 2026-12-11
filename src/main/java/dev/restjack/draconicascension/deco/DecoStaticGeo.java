package dev.restjack.draconicascension.deco;

/**
 * #365: the plain maths of the Decorative Crystal's static mesh (no Minecraft classes, so unit tests run it). The client
 * half ({@code deco/client/DecoStaticMeshes}) captures the Still look once per style and tier with the real look code
 * ({@code DecoLooks}), then uses these to turn each captured vertex into a chunk-mesh vertex:
 * <ul>
 *   <li>{@link #placePoint} / {@link #placeNormal}: the placement on the face and the lean ({@code DecoLooks.place}, the
 *       block renderer's own pose) applied to a captured vertex;</li>
 *   <li>{@link #diffuse} / {@link #shade}: the entity shader's level lighting (two lights, 0.6 power, 0.4 ambient),
 *       worked out once and kept in the vertex colour, as the chunk shader has no lights of its own;</li>
 *   <li>{@link #emission}: the light a captured vertex asked for, as a block light the chunk mesh can hold;</li>
 *   <li>{@link #wrapUv}: a quad's texture corners moved into one copy of the texture (an atlas sprite cannot repeat);</li>
 *   <li>{@link #tube}: a line (the Weave gem's edges; a chunk mesh has no lines) as a thin square tube.</li>
 * </ul>
 * One frozen frame per state (#365): every static crystal shows the item icon's frame ({@link #STILL_PHASE}).
 */
public final class DecoStaticGeo {
    private DecoStaticGeo() {}

    /** The phase of the frozen frame every static crystal shows: the item icon's. */
    public static final float STILL_PHASE = 0.25F;

    /** The frozen time (ticks) of the static mesh. */
    public static float stillTime() {
        return DecoCrystalLook.stillTime(STILL_PHASE);
    }

    /** States of the static mesh: style, tier, facing (Minecraft's order: down, up, north, south, west, east), tilt. */
    public static final int FACINGS = 6, KEYS = DecoCrystalLook.STYLES.size() * 4 * FACINGS * 2;

    /** One number per mesh: style, tier, facing ordinal and tilt. */
    public static int key(int style, int tier, int facing, boolean tilted) {
        return ((style * 4 + tier) * FACINGS + facing) * 2 + (tilted ? 1 : 0);
    }

    public static int keyStyle(int key) {
        return key / (2 * FACINGS * 4);
    }

    public static int keyTier(int key) {
        return key / (2 * FACINGS) % 4;
    }

    public static int keyFacing(int key) {
        return key / 2 % FACINGS;
    }

    public static boolean keyTilted(int key) {
        return (key & 1) != 0;
    }

    // ---------------------------------------------------------------- placement (column-major 4x4, as joml's get(float[]))

    /** {@code m} (column-major) times the point at {@code in[i..i+2]}, into {@code out[o..o+2]}: joml's transformPosition. */
    public static void placePoint(float[] m, float[] in, int i, float[] out, int o) {
        float x = in[i], y = in[i + 1], z = in[i + 2];
        out[o] = Math.fma(m[0], x, Math.fma(m[4], y, Math.fma(m[8], z, m[12])));
        out[o + 1] = Math.fma(m[1], x, Math.fma(m[5], y, Math.fma(m[9], z, m[13])));
        out[o + 2] = Math.fma(m[2], x, Math.fma(m[6], y, Math.fma(m[10], z, m[14])));
    }

    /** {@code n} (column-major 3x3, the pose's normal matrix) times the normal at {@code in[i..i+2]}, normalized. */
    public static void placeNormal(float[] n, float[] in, int i, float[] out, int o) {
        float x = in[i], y = in[i + 1], z = in[i + 2];
        float nx = Math.fma(n[0], x, Math.fma(n[3], y, n[6] * z));
        float ny = Math.fma(n[1], x, Math.fma(n[4], y, n[7] * z));
        float nz = Math.fma(n[2], x, Math.fma(n[5], y, n[8] * z));
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 0) {
            float inv = 1F / len;
            nx *= inv;
            ny *= inv;
            nz *= inv;
        }
        out[o] = nx;
        out[o + 1] = ny;
        out[o + 2] = nz;
    }

    // ---------------------------------------------------------------- lighting

    /** Minecraft's level light directions (Lighting.DIFFUSE_LIGHT_0 / 1), normalized. */
    static final float[] LIGHT0 = norm(0.2F, 1.0F, -0.7F), LIGHT1 = norm(-0.2F, 1.0F, 0.7F);

    private static float[] norm(float x, float y, float z) {
        float inv = 1F / (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x * inv, y * inv, z * inv};
    }

    /**
     * The entity shader's light for a face with world normal (nx, ny, nz) (light.glsl's minecraft_mix_light): the two
     * level lights at 0.6, plus 0.4, at most 1. A translucent face seen from behind uses the negated normal.
     */
    public static float diffuse(float nx, float ny, float nz) {
        float a = Math.max(0F, LIGHT0[0] * nx + LIGHT0[1] * ny + LIGHT0[2] * nz);
        float b = Math.max(0F, LIGHT1[0] * nx + LIGHT1[1] * ny + LIGHT1[2] * nz);
        return Math.min(1F, (a + b) * 0.6F + 0.4F);
    }

    /** {@code argb} with its colour (not its alpha) times {@code f}, rounded to the byte the chunk mesh stores. */
    public static int shade(int argb, float f) {
        int r = Math.round((argb >> 16 & 255) * f), g = Math.round((argb >> 8 & 255) * f), b = Math.round((argb & 255) * f);
        return argb & 0xFF000000 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
    }

    /**
     * The captured light the look code asks for with the block's own light: the capture passes this marker, so a vertex
     * that has it takes the world's light in the chunk mesh (the Celestial pendant's metal, the Chaos prism).
     */
    public static final int WORLD_LIGHT = 0x00300030;

    /** The block light (0 to 15) a captured vertex keeps in the chunk mesh: its own (full bright = 15), or 0 for {@link #WORLD_LIGHT}. */
    public static int emission(int packedLight) {
        if (packedLight == WORLD_LIGHT) return 0;
        return (packedLight & 0xFFFF) >> 4 & 15;
    }

    // ---------------------------------------------------------------- texture corners and faces

    /**
     * Moves one quad's texture corners ({@code uv[o..o+7]}, u v pairs) into one copy of the texture: shifted by whole
     * textures so the smallest u and v are in [0, 1), then clamped to [0, 1]. Corners already in [0, 1] stay as they are.
     */
    public static void wrapUv(float[] uv, int o) {
        float minU = Float.MAX_VALUE, minV = Float.MAX_VALUE, maxU = -Float.MAX_VALUE, maxV = -Float.MAX_VALUE;
        for (int k = 0; k < 4; k++) {
            minU = Math.min(minU, uv[o + k * 2]);
            maxU = Math.max(maxU, uv[o + k * 2]);
            minV = Math.min(minV, uv[o + k * 2 + 1]);
            maxV = Math.max(maxV, uv[o + k * 2 + 1]);
        }
        float du = minU >= 0 && maxU <= 1 ? 0 : (float) Math.floor(minU), dv = minV >= 0 && maxV <= 1 ? 0 : (float) Math.floor(minV);
        for (int k = 0; k < 4; k++) {
            uv[o + k * 2] = Math.clamp(uv[o + k * 2] - du, 0F, 1F);
            uv[o + k * 2 + 1] = Math.clamp(uv[o + k * 2 + 1] - dv, 0F, 1F);
        }
    }

    /** The face (Minecraft's Direction ordinal: down, up, north, south, west, east) nearest to the normal. */
    public static int face(float nx, float ny, float nz) {
        float ax = Math.abs(nx), ay = Math.abs(ny), az = Math.abs(nz);
        if (ay >= ax && ay >= az) return ny < 0 ? 0 : 1;
        if (az >= ax) return nz < 0 ? 2 : 3;
        return nx < 0 ? 4 : 5;
    }

    /** The quad's normal by its winding (front face: counter-clockwise, as Minecraft draws), from corners {@code p[o..o+11]}. */
    public static float[] windingNormal(float[] p, int o) {
        float ax = p[o + 6] - p[o], ay = p[o + 7] - p[o + 1], az = p[o + 8] - p[o + 2];
        float bx = p[o + 9] - p[o + 3], by = p[o + 10] - p[o + 4], bz = p[o + 11] - p[o + 5];
        float nx = ay * bz - az * by, ny = az * bx - ax * bz, nz = ax * by - ay * bx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        return len < 1e-12F ? new float[]{0, 0, 0} : new float[]{nx / len, ny / len, nz / len};
    }

    // ---------------------------------------------------------------- lines

    /** Half the width of a line's tube (blocks): a fifth of a texture pixel. */
    public static final float LINE_HALF = 0.2F / 32F;

    /**
     * A line from a to b as a square tube of half width {@code half}: 4 quads, 12 floats each (corners, front face
     * outward), and their outward normals (3 floats each). Null for a line too short to draw.
     */
    public static float[][] tube(float ax, float ay, float az, float bx, float by, float bz, float half) {
        float dx = bx - ax, dy = by - ay, dz = bz - az, len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-5F) return null;
        dx /= len;
        dy /= len;
        dz /= len;
        // u: across the line (from the up axis, or x for an upright line), v = d x u
        float ux, uy, uz;
        if (Math.abs(dy) > 0.9F) {
            ux = 0;
            uy = dz;
            uz = -dy; // d x (1, 0, 0)
        } else {
            ux = -dz;
            uy = 0;
            uz = dx; // d x (0, 1, 0)
        }
        float ul = (float) Math.sqrt(ux * ux + uy * uy + uz * uz);
        ux /= ul;
        uy /= ul;
        uz /= ul;
        float vx = dy * uz - dz * uy, vy = dz * ux - dx * uz, vz = dx * uy - dy * ux;
        float[][] off = new float[4][];
        for (int k = 0; k < 4; k++) {
            float su = k == 0 || k == 3 ? 1 : -1, sv = k < 2 ? 1 : -1;
            off[k] = new float[]{(su * ux + sv * vx) * half, (su * uy + sv * vy) * half, (su * uz + sv * vz) * half};
        }
        float[] quads = new float[48], normals = new float[12];
        for (int k = 0; k < 4; k++) {
            float[] o0 = off[k], o1 = off[(k + 1) % 4];
            float nx = o0[0] + o1[0], ny = o0[1] + o1[1], nz = o0[2] + o1[2];
            float nl = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            nx /= nl;
            ny /= nl;
            nz /= nl;
            float[] q = {ax + o0[0], ay + o0[1], az + o0[2], bx + o0[0], by + o0[1], bz + o0[2],
                    bx + o1[0], by + o1[1], bz + o1[2], ax + o1[0], ay + o1[1], az + o1[2]};
            float[] w = windingNormal(q, 0);
            if (w[0] * nx + w[1] * ny + w[2] * nz < 0) q = reversed(q);
            System.arraycopy(q, 0, quads, k * 12, 12);
            normals[k * 3] = nx;
            normals[k * 3 + 1] = ny;
            normals[k * 3 + 2] = nz;
        }
        return new float[][]{quads, normals};
    }

    /** The four corners (12 floats) in the other order: the same face, seen from the other side. */
    public static float[] reversed(float[] q) {
        float[] r = new float[12];
        for (int k = 0; k < 4; k++) System.arraycopy(q, (3 - k) * 3, r, k * 3, 3);
        return r;
    }

    // ---------------------------------------------------------------- icons (#367)

    /** How much of the icon's block the fitted crystal fills (a small margin, so its glow is not cut). */
    public static final float ICON_FILL = 0.95F;

    /**
     * #367: the move that fits a look's box ({@code min x y z, max x y z}) into the unit block, centred, its longest side
     * {@link #ICON_FILL} long: {scale, x, y, z}, so a point p goes to p x scale + (x, y, z). Null for no box.
     */
    public static float[] fit(float[] box) {
        if (box == null) return null;
        float dx = box[3] - box[0], dy = box[4] - box[1], dz = box[5] - box[2], longest = Math.max(dx, Math.max(dy, dz));
        if (!(longest > 1e-6F)) return null;
        float s = ICON_FILL / longest;
        return new float[]{s, 0.5F - (box[0] + box[3]) / 2 * s, 0.5F - (box[1] + box[4]) / 2 * s, 0.5F - (box[2] + box[5]) / 2 * s};
    }

    /**
     * #368: whether a style's GUI icon draws only its crystal: the Monitor (Catalyst look), whose wide, faint network map
     * would set the fit and leave the crystal tiny. Every other icon draws the whole look.
     */
    public static boolean iconCrystalOnly(int style) {
        return style == DecoCrystalLook.CATALYST;
    }

    /**
     * #368: whether a style's GUI icon gets a light lift over its own texture: the Chaos prism, whose texture is nearly
     * black, so the icon reads on both themes. Every other icon is drawn as the look is.
     */
    public static boolean iconLifted(int style) {
        return style == DecoCrystalLook.CHAOS;
    }

    /** The Chaos prism's two boxes in pixels (the Chaos Summoning Crystal's prism and tip, block/deco/crystal/chaos). */
    public static final float[][] CHAOS_BOXES = {{6, 2, 6, 10, 13, 10}, {7, 13, 7, 9, 15, 9}};
    /** How far the lift's shell sits out from the prism (pixels), so it draws over it without fighting its faces. */
    public static final float LIFT_OUT = 0.05F;
    /**
     * The light added to each face of the lifted icon (0 to 1, by Direction ordinal: down, up, north, south, west, east),
     * brighter on top as a lit prism's facets are: the near-black texture reads as dark red with brighter red veins.
     */
    public static final float[] LIFT = {0.24F, 0.84F, 0.60F, 0.60F, 0.44F, 0.44F};
    /** The lift's colour (0xRRGGBB): toward the Chaos texture's red veins, so they and the facets read. */
    public static final int LIFT_RGB = 0xFF5060;
    /** #370: how far the lift moves toward the tier colour (0 to 1): a light tint, the prism still reads as Chaos red. */
    public static final float LIFT_TIER_MIX = 0.4F;

    /**
     * #370: the Chaos icon's lift colour (0xRRGGBB) for the tier colour {@code tierRgb}: {@link #LIFT_RGB} moved
     * {@link #LIFT_TIER_MIX} of the way toward it. The real Chaos crystal has one look; in the picker the tier sets the
     * base colour, so each tier's icon gets a light tint of that colour and the four tier buttons differ.
     */
    public static int liftRgb(int tierRgb) {
        int out = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            float a = LIFT_RGB >> shift & 255, b = tierRgb >> shift & 255;
            out |= Math.round(a + (b - a) * LIFT_TIER_MIX) << shift;
        }
        return out;
    }

    /**
     * #368: the Monitor icon crystal's colour channel (0 to 1) for a tier colour channel {@code c} (0 to 1): lifted
     * toward white (as the Fusion look's pale tint), so the dark tier colours read on the dark theme too.
     */
    public static float iconTint(float c) {
        return 0.45F + 0.55F * c;
    }

    /** The far look tints its crystal by its colour times this (CatalystModel.crystal); the icon colour divides it out. */
    public static final float FAR_TINT = 1.6F;

    /** The four corners (12 floats, front face outward) of face {@code d} (Direction ordinal) of box {@code b} (min x y z, max x y z). */
    public static float[] boxFace(float[] b, int d) {
        float x0 = b[0], y0 = b[1], z0 = b[2], x1 = b[3], y1 = b[4], z1 = b[5];
        return switch (d) {
            case 0 -> new float[]{x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1};
            case 1 -> new float[]{x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0};
            case 2 -> new float[]{x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0};
            case 3 -> new float[]{x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1};
            case 4 -> new float[]{x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0};
            default -> new float[]{x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1};
        };
    }
}
