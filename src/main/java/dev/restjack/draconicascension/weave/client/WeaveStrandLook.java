package dev.restjack.draconicascension.weave.client;

import dev.restjack.draconicascension.weave.WeaveSides;

/**
 * #321: which look each kind of Binder strand gets, and the small sums behind the energy look. Items are dashed,
 * fluids wavy, energy a zigzag spark (a lightning line with bright sparks running fast from In to Out), redstone a
 * dotted glow. On a link's candy-stripe tube an energy band flickers toward white. Plain maths (no Minecraft),
 * unit-tested; {@link WeaveStrandGeo} draws it.
 */
final class WeaveStrandLook {
    private WeaveStrandLook() {}

    /** How a strand is drawn. */
    enum Look { DASHES, WAVE, ZIGZAG, DOTS }

    /** The look for a strand of {@code type} ({@link WeaveSides#ITEMS} etc.); anything unknown draws as redstone did. */
    static Look of(int type) {
        return switch (type) {
            case WeaveSides.ITEMS -> Look.DASHES;
            case WeaveSides.FLUIDS -> Look.WAVE;
            case WeaveSides.ENERGY -> Look.ZIGZAG;
            default -> Look.DOTS;
        };
    }

    /** How much faster than the other strands a look moves: energy sparks run twice as fast. */
    static float speed(Look look) {
        return look == Look.ZIGZAG ? 2F : 1F;
    }

    /** A triangle wave of {@code period} at {@code a}: 0 at 0, up to 1 at a quarter, -1 at three quarters (the zigzag). */
    static float zig(float a, float period) {
        float f = a / period - (float) Math.floor(a / period); // 0..1
        return f < 0.25F ? f * 4 : f < 0.75F ? 2 - f * 4 : f * 4 - 4;
    }

    /**
     * How far toward white a band of {@code type} on the candy-stripe tube is at {@code t} client ticks: energy flickers
     * between 0.2 and 0.5 (0.35 when still), every other type keeps its colour (0).
     */
    static float bandWhite(int type, float t) {
        return type == WeaveSides.ENERGY ? 0.35F + 0.15F * (float) Math.sin(t * 0.7F) : 0F;
    }
}
