package dev.restjack.draconicascension.client;

/**
 * #370: the far look's crystal tint (0xRRGGBBAA, as CCL's {@code Colour.packRGBA} packs it): the crystal colour times a
 * lift, each channel kept at most 1. CCL's float packer does not clamp, so a channel over 1 spills into the next one:
 * the Field Crystal's Chaotic teal turned navy, and the Decorative Crystal's Ward (DE tier colours) came out green, red,
 * green and black. Plain Java, so unit tests run it.
 */
public final class FarTint {
    private FarTint() {}

    /** {@code (r, g, b) * k}, each channel clamped to 0..1, packed RGBA with full alpha (truncated as CCL does). */
    public static int rgba(float r, float g, float b, float k) {
        return channel(r * k) << 24 | channel(g * k) << 16 | channel(b * k) << 8 | 255;
    }

    private static int channel(float f) {
        return (int) (Math.max(0F, Math.min(1F, f)) * 255);
    }
}
