package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import org.jetbrains.annotations.Nullable;

/**
 * Job 08's hook: the snapshot of a point's far side, kept on this player's computer, keyed by the owner's (a pedestal's
 * or a tablet's) and the point's UUIDs (both stable; a synced point has the same UUID on the pedestal and the tablet,
 * so job 08 may key by the point alone). Until job 08 there are no pictures, so the picture boxes and the wheels'
 * centres show the point's item icon instead.
 */
public final class PointPicture {
    private PointPicture() {}

    /** The picture of a point, or null when there is none (always, for now). */
    @Nullable
    public static Material get(String ownerId, String pointId) {
        return null;
    }

    /** The server confirmed a tablet Capture where the player stands: job 08 takes the first picture here. Does nothing yet. */
    public static void captured(String ownerId, String pointId) {}
}
