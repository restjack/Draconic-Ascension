package dev.restjack.draconicascension.client;

import java.nio.ByteBuffer;

/**
 * #359: the maths of the GPU steel path ({@link SteelDraw}) in plain Java, for the unit tests and the in-game check
 * ({@link SteelDraw#check}), which holds it against the old path (Brandon's Core's {@code ExtractedModel.submit}: every
 * vertex moved by the pose on the CPU, its normal by the pose's normal matrix, then packed into a byte by
 * {@code BufferBuilder}).
 * <p>
 * {@link SteelDraw#place} takes the very pose the old path used for a part: the block entity's pose with the part's
 * matrix multiplied on ({@code pushPose; mulPose(mat)}), its normal matrix, and whether its normals are trusted (not
 * normalised again). The shader ({@code shaders/core/steel_gpu.vsh}) does {@link #position} and {@link #normal} per
 * vertex with them; this class is its Java twin, in the order JOML adds the terms (the old path's maths). The card may
 * add them in another order, a difference in the last bit of a float. No Minecraft or JOML classes, so it is unit tested.
 * <p>
 * Matrices are column-major float arrays, as JOML's {@code get(float[])} gives them: {@code m[col * 4 + row]} (4x4),
 * {@code n[col * 3 + row]} (3x3).
 */
public final class SteelMath {
    private SteelMath() {}

    /** Bytes per vertex in the GPU buffer: position 12, colour 4, uv 8, overlay 4, light 4, normal 12 (floats). */
    public static final int VERTEX_BYTES = 44;
    /** Bytes of one part's uniform block {@code DASteel}: PartModel (mat4), PartNormal (mat4), PartFlags (vec4), PartTint (vec4). */
    public static final int UBO_BYTES = 64 + 64 + 16 + 16;

    /**
     * The shader's {@code PartModel * vec4(Position, 1.0)}: what {@code VertexConsumer.addVertex(Matrix4fc, x, y, z)}
     * did ({@code Matrix4f.transformPosition}: {@code m00 x + (m10 y + (m20 z + m30))}).
     */
    public static void position(float[] m, float x, float y, float z, float[] out) {
        out[0] = m[0] * x + (m[4] * y + (m[8] * z + m[12]));
        out[1] = m[1] * x + (m[5] * y + (m[9] * z + m[13]));
        out[2] = m[2] * x + (m[6] * y + (m[10] * z + m[14]));
    }

    /**
     * The shader's normal: {@code mat3(PartNormal) * Normal} ({@code Matrix3f.transform}), normalised unless trusted
     * (what {@code PoseStack.Pose.transformNormal} did), as the three bytes {@code BufferBuilder} would write. The shader
     * reads them back as GL reads a normalised byte (byte / 127).
     */
    public static void normal(float[] n, boolean trusted, float x, float y, float z, int[] out) {
        float nx = n[0] * x + (n[3] * y + n[6] * z);
        float ny = n[1] * x + (n[4] * y + n[7] * z);
        float nz = n[2] * x + (n[5] * y + n[8] * z);
        if (!trusted) {
            float inv = 1F / (float) Math.sqrt(nx * nx + (ny * ny + nz * nz));
            nx *= inv;
            ny *= inv;
            nz *= inv;
        }
        out[0] = normalByte(nx);
        out[1] = normalByte(ny);
        out[2] = normalByte(nz);
    }

    /** The byte {@code BufferBuilder} writes for one normal component: {@code (int) (clamp(c, -1, 1) * 127)}. */
    public static int normalByte(float c) {
        return (int) ((c < -1F ? -1F : Math.min(c, 1F)) * 127F);
    }

    /**
     * One vertex in the GPU buffer's layout ({@link SteelDraw#format}): as {@code BufferBuilder} writes Minecraft's
     * entity format (colour as R, G, B, A bytes; overlay and light as two shorts each), but the normal as three floats
     * in the part's own space. {@code colour} is ARGB; {@code overlay} and {@code light} packed as u | v << 16.
     */
    public static void vertex(ByteBuffer out, float x, float y, float z, int colour, float u, float v, int overlay, int light, float nx, float ny, float nz) {
        out.putFloat(x).putFloat(y).putFloat(z);
        out.put((byte) (colour >> 16)).put((byte) (colour >> 8)).put((byte) colour).put((byte) (colour >>> 24));
        out.putFloat(u).putFloat(v);
        out.putShort((short) overlay).putShort((short) (overlay >>> 16));
        out.putShort((short) light).putShort((short) (light >>> 16));
        out.putFloat(nx).putFloat(ny).putFloat(nz);
    }

    /** The part's uniform block, std140, for a part that keeps its own colour and light ({@link #uniform(ByteBuffer, float[], float[], boolean, boolean, int, int)}). */
    public static void uniform(ByteBuffer out, float[] m, float[] n, boolean trusted) {
        uniform(out, m, n, trusted, false, 0, 0);
    }

    /**
     * The part's uniform block, std140: PartModel, PartNormal (the 3x3 in a mat4's upper left), PartFlags (x: trusted,
     * y: tinted, z / w: the light's two shorts), PartTint (the ARGB tint as R, G, B, A from 0 to 1).
     * <p>
     * #425: a tinted part draws every vertex with {@code argb} as its colour and {@code light} as its light, as
     * {@link CachedGeo#submitTinted} wrote them (the Compact Core's inner sphere, whose tint and light change each frame).
     * The colour is the byte over 255, as the card reads a colour byte; the light is whole numbers, as the card reads it.
     */
    public static void uniform(ByteBuffer out, float[] m, float[] n, boolean trusted, boolean tinted, int argb, int light) {
        int at = out.position();
        for (int i = 0; i < 16; i++) out.putFloat(at + i * 4, m[i]);
        for (int c = 0; c < 4; c++)
            for (int r = 0; r < 4; r++) out.putFloat(at + 64 + (c * 4 + r) * 4, c < 3 && r < 3 ? n[c * 3 + r] : c == r ? 1F : 0F);
        out.putFloat(at + 128, trusted ? 1F : 0F).putFloat(at + 132, tinted ? 1F : 0F)
                .putFloat(at + 136, tinted ? light & 0xFFFF : 0F).putFloat(at + 140, tinted ? light >>> 16 & 0xFFFF : 0F);
        out.putFloat(at + 144, tinted ? (argb >> 16 & 0xFF) / 255F : 0F).putFloat(at + 148, tinted ? (argb >> 8 & 0xFF) / 255F : 0F)
                .putFloat(at + 152, tinted ? (argb & 0xFF) / 255F : 0F).putFloat(at + 156, tinted ? (argb >>> 24) / 255F : 0F);
        out.position(at + UBO_BYTES);
    }

    // ------------------------------------------------------------------ #431: which switch lets a part on the card

    /**
     * #431: the Solar Crystal's shell and gems on the GPU glass draw ({@code LookConfig.solarGpuGlass}): on with "GPU
     * steel" (on by default) or "GPU glass", so turning "GPU steel" off still gives the whole old path to compare.
     */
    public static boolean solarGlassOnCard(boolean gpuSteel, boolean gpuGlass) {
        return gpuSteel || gpuGlass;
    }

    /**
     * Whether a solid part may go on the card: "GPU steel". A part its renderer chose for the glass draw ({@code chosen},
     * {@code SteelDraw.takeGlass}) never: a chosen model that turns out solid keeps the old path.
     */
    public static boolean steelOnCard(boolean gpuSteel, boolean chosen) {
        return gpuSteel && !chosen;
    }

    /** Whether a see-through part may go on the card: "GPU glass", or always when its renderer chose it (#431). */
    public static boolean glassOnCard(boolean gpuGlass, boolean chosen) {
        return gpuGlass || chosen;
    }

    /**
     * #596 follow-up: the Compact Energy Core's see-through shell on the GPU glass draw ({@code LookConfig.coreGpuShell}):
     * only with its own switch "GPU shell" (off by default) and "GPU steel" both on, so "GPU steel" off still gives the
     * whole old path. With "GPU shell" off the shell is drawn as before ("GPU glass" still puts it on the card, to compare).
     */
    public static boolean coreShellOnCard(boolean gpuShell, boolean gpuSteel) {
        return gpuShell && gpuSteel;
    }
}
