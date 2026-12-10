package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.BCConfig;

/**
 * The wash over a slot whose item does not match a search in the Rift Vault (#281). Drawn over the 16 x 16 item area.
 * <ul>
 *     <li>Dark theme: a near-black wash (as before), so the item fades into the dark slot.</li>
 *     <li>Light theme: the light slot fill ({@link #LIGHT_SLOT}, as {@link FlatButton#slot}) at the same strength, so the
 *     item fades into the light slot. The old near-black wash on light made every slot look like a dark slot.</li>
 * </ul>
 * Read it each frame ({@link #colour()}), so a theme switch shows at once. {@link #colour(boolean)} is plain logic for tests.
 */
public final class SlotDim {
    private SlotDim() {}

    /** How strong the wash is (alpha): the item still shows faintly under it. */
    public static final int ALPHA = 0xD0;
    /** The dark theme's wash colour. */
    public static final int DARK = 0x101010;
    /** The light theme's slot fill ({@link FlatButton#slot}), the light wash colour. */
    public static final int LIGHT_SLOT = 0xD3D6E2;

    public static int colour() {
        return colour(BCConfig.darkMode);
    }

    public static int colour(boolean dark) {
        return ALPHA << 24 | (dark ? DARK : LIGHT_SLOT);
    }
}
