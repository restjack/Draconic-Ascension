package dev.restjack.draconicascension.client;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * #260: the batched crystal shader draw, in plain numbers (no Minecraft classes, so it is unit tested). Up to {@link #SLOTS}
 * crystals share one draw: Brandon's Core uploads its 176-byte parameter block ({@link AuroraLayout}) and right after it
 * one entry per crystal ({@code ShaderDraw.capture(type, extra)}), read by {@code shaders/include/aurora_batch_params.glsl}.
 * Each crystal's vertices carry its entry's index in UV0.x (the shader never read UV0).
 * <p>
 * An entry is what the old per-crystal draw put in its own block: the model matrix (the pose Brandon's Core's
 * {@code withPose} wrote at offset 0), the tier colour, the distance factor, and the y flip of {@code AuroraShader.cached}.
 */
public final class AuroraBatchLayout {
    private AuroraBatchLayout() {}

    /** The include with the batched block, under {@code assets/draconicascension/shaders/include/}. */
    public static final String PARAMS = "aurora_batch_params.glsl";
    /** Shader define that turns the batched path on, and the define holding {@link #SLOTS}. */
    public static final String DEFINE = "DA_BATCHED", SLOTS_DEFINE = "AURORA_SLOTS";

    /** Crystals in one draw. 176 + 128 * 96 = 12464 bytes, under the 16384 every OpenGL 3.3 card allows for a block. */
    public static final int SLOTS = 128;
    /** One entry (std140): mat4 ModelMat, vec4 TierColour, vec4 FarFlip (x = far, y = 1 or -1). */
    public static final int STRIDE = 96;
    public static final int MODEL_MAT = 0, TIER_COLOUR = 64, FAR_FLIP = 80;
    /** Bytes after Brandon's Core's block. */
    public static final int EXTRA_BYTES = SLOTS * STRIDE;
    /** The whole block the shader declares. */
    public static final int BLOCK_BYTES = AuroraLayout.SIZE + EXTRA_BYTES;
    /** OpenGL's smallest allowed uniform block size limit. */
    public static final int GL_MIN_BLOCK_LIMIT = 16384;

    /** A zeroed entry buffer for one draw, in the GPU's byte order, full size so the whole block is always bound. */
    public static ByteBuffer newEntries() {
        return ByteBuffer.allocate(EXTRA_BYTES).order(ByteOrder.nativeOrder());
    }

    /**
     * Writes entry {@code slot}.
     *
     * @param model      the model matrix's 16 floats in column order (JOML's {@code Matrix4f.get(float[])}, the order
     *                   Brandon's Core's {@code BCUniform.writeMatrix} writes)
     * @param upsideDown the crystal is drawn upside down ({@code AuroraShader.cached(true)}): the ribbons flip back
     */
    public static void put(ByteBuffer entries, int slot, float[] model, float r, float g, float b, float far, boolean upsideDown) {
        if (slot < 0 || slot >= SLOTS) throw new IndexOutOfBoundsException("slot " + slot);
        int at = slot * STRIDE;
        for (int i = 0; i < 16; i++) entries.putFloat(at + MODEL_MAT + i * Float.BYTES, model[i]);
        entries.putFloat(at + TIER_COLOUR, r).putFloat(at + TIER_COLOUR + 4, g).putFloat(at + TIER_COLOUR + 8, b).putFloat(at + TIER_COLOUR + 12, 1F);
        entries.putFloat(at + FAR_FLIP, far).putFloat(at + FAR_FLIP + 4, upsideDown ? -1F : 1F).putFloat(at + FAR_FLIP + 8, 0F)
                .putFloat(at + FAR_FLIP + 12, 0F);
    }

    /**
     * Whether a crystal needs a new draw rather than the open one: it is full, already drawn, from another frame, or for
     * another submit collector (a screen preview draws into its own).
     */
    public static boolean needsNewDraw(int used, boolean drawn, long drawFrame, Object drawOwner, long frame, Object owner) {
        return used >= SLOTS || drawn || drawFrame != frame || drawOwner != owner;
    }

    /**
     * The order a draw writes its crystals in: farthest first (camera-relative model positions, {@code xyz} three floats
     * per slot), so a near crystal blends over a far one within the draw. Ties keep slot order. Returns {@code out}.
     */
    public static int[] backToFront(float[] xyz, int count, int[] out) {
        for (int i = 0; i < count; i++) out[i] = i;
        // insertion sort: at most SLOTS entries, mostly in order already from frame to frame
        for (int i = 1; i < count; i++) {
            int s = out[i];
            float d = dist2(xyz, s);
            int j = i - 1;
            while (j >= 0 && dist2(xyz, out[j]) < d) {
                out[j + 1] = out[j];
                j--;
            }
            out[j + 1] = s;
        }
        return out;
    }

    private static float dist2(float[] xyz, int slot) {
        float x = xyz[slot * 3], y = xyz[slot * 3 + 1], z = xyz[slot * 3 + 2];
        return x * x + y * y + z * z;
    }

    /** Receives one vertex of the batched draw: position and UV0. */
    @FunctionalInterface
    public interface VertexSink {
        void vertex(float x, float y, float z, float u, float v);
    }

    /**
     * Writes one crystal's cached vertices ({@code xyzuv}: x, y, z, u, v per vertex, in the crystal's own space, as the
     * old draw sent them) for entry {@code slot}: the same position and v, with u = the slot.
     */
    public static void vertices(float[] xyzuv, int slot, VertexSink sink) {
        float u = slot;
        for (int o = 0; o + 4 < xyzuv.length; o += 5) sink.vertex(xyzuv[o], xyzuv[o + 1], xyzuv[o + 2], u, xyzuv[o + 4]);
    }
}
