package dev.restjack.draconicascension.client;

/**
 * Where DA's aurora crystal shader (#174) reads its numbers: byte offsets in the 176-byte parameter block that Brandon's
 * Core's {@code BCShader} keeps, matching {@code shaders/include/aurora_params.glsl}. Plain numbers only (no Minecraft
 * classes), so the unit tests can check the GLSL against them. {@link AuroraShader} writes them.
 */
public final class AuroraLayout {
    private AuroraLayout() {}

    /** Shader files, under {@code assets/draconicascension/shaders/}: {@code core/aurora_crystal.vsh} / {@code .fsh}. */
    public static final String SHADER = "core/aurora_crystal";
    /** The shared parameter block, under {@code assets/draconicascension/shaders/include/}. */
    public static final String PARAMS = "aurora_params.glsl";
    /** Name of the uniform block; Brandon's Core binds its buffer by this name. */
    public static final String BLOCK = "BCParams";
    /** Size of Brandon's Core's parameter buffer ({@code BCShader.BLOCK_SIZE}). */
    public static final int SIZE = 176;

    public static final int MODEL_MAT = 0, TIER_COLOUR = 64, TIME = 96, FAR = 100, LOCAL_MAT = 112;
    /** Every field of the block in order, and its byte offset (std140). */
    public static final String[] FIELDS = {"ModelMat", "TierColour", "Unused0", "Time", "Far", "Unused1", "Unused2", "LocalMat"};
    public static final int[] OFFSETS = {MODEL_MAT, TIER_COLOUR, 80, TIME, FAR, 104, 108, LOCAL_MAT};

    /** The shader's clock starts again after this many seconds, so the float stays exact in long sessions. */
    public static final double WRAP_SECONDS = 3600;

    /** Shader time in seconds from the client's render time in ticks (20 per second), wrapped at {@link #WRAP_SECONDS}. */
    public static float seconds(double renderTicks) {
        double s = (renderTicks / 20D) % WRAP_SECONDS;
        return (float) (s < 0 ? s + WRAP_SECONDS : s);
    }
}
