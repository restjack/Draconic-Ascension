package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import org.jetbrains.annotations.Nullable;

/**
 * Job 08's hook: the snapshot of a point's far side, kept on this player's computer, keyed by the pedestal's and the
 * point's UUIDs (both stable). Until job 08 there are no pictures, so the Points page's picture box and the wheel's
 * centre show the point's item icon instead.
 */
public final class PointPicture {
    private PointPicture() {}

    /** The picture of a point, or null when there is none (always, for now). */
    @Nullable
    public static Material get(String pedestalId, String pointId) {
        return null;
    }
}
