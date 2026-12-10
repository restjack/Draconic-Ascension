package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import dev.restjack.draconicascension.pedestal.PedestalList;
import dev.restjack.draconicascension.picture.PictureConfig;
import dev.restjack.draconicascension.picture.PictureIndex;
import dev.restjack.draconicascension.picture.PictureRules;
import dev.restjack.draconicascension.picture.client.PictureClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

/**
 * Job 08: the snapshot of a point's far side, kept on this player's computer. Keyed by the point's UUID alone (a synced
 * point has the same UUID on the pedestal and the tablet, so they share it); {@code ownerId} is the pedestal or tablet
 * whose "Show pictures" setting applies. The screens, the wheels and the portal renderer all ask here.
 */
public final class PointPicture {
    private PointPicture() {}

    /** A picture ready to draw: its texture, size, when it was taken, and its tint for the sky now. */
    public record Pic(Identifier texture, int width, int height, long taken, float tint, boolean old) {}

    /** The picture of a point, or null (none yet, still loading, pictures off, or "Show pictures" off for the owner). */
    @Nullable
    public static Pic get(String ownerId, String pointId) {
        if (!PictureConfig.enabled() || pointId == null || pointId.isEmpty()) return null;
        if (!PictureClient.shown(ownerId)) return null;
        var l = PictureClient.texture(pointId);
        if (l == null) return null;
        PictureIndex.Entry e = PictureClient.entry(pointId);
        long taken = e == null ? 0 : e.taken;
        var level = Minecraft.getInstance().level;
        float tint = e == null || level == null ? 1F : PictureRules.tint(e.sky, e.dark, level.dimensionType().hasSkyLight(), level.getSkyDarken());
        boolean old = PictureRules.old(taken, ScreenClock.millis(), PictureConfig.staleDays());
        return new Pic(l.id(), l.w(), l.h(), taken, tint, old);
    }

    /** The point now is more than 2 blocks from where its picture was taken (its next visit retakes it). */
    public static boolean moved(String pointId, String dim, int x, int y, int z) {
        PictureIndex.Entry e = PictureClient.entry(pointId);
        return e != null && e.has && PictureRules.moved(e.dim, e.x, e.y, e.z, dim, x, y, z);
    }

    /** Refresh is on for this point: its next visit takes a new picture. */
    public static boolean refreshing(String pointId) {
        PictureIndex.Entry e = PictureClient.entry(pointId);
        return e != null && e.refresh;
    }

    /** Turns Refresh on or off; false when pictures are off or not ready (the status line says why). */
    public static boolean setRefresh(String pointId, boolean on) {
        if (!PictureConfig.enabled() || !PictureClient.ready()) return false;
        PictureClient.setRefresh(pointId, on);
        return true;
    }

    /** The "Show pictures" setting of a pedestal or tablet (per player, kept on this computer; default on). */
    public static boolean shown(String ownerId) {
        return PictureClient.shown(ownerId);
    }

    public static void setShown(String ownerId, boolean on) {
        PictureClient.setShown(ownerId, on);
    }

    /** Pictures are switched on in the client config and the folder for this world or server is open. */
    public static boolean available() {
        return PictureConfig.enabled() && PictureClient.ready();
    }

    /** How long ago, short ("3d"), or "" without a picture. */
    public static String age(@Nullable Pic p) {
        return p == null || p.taken() <= 0 ? "" : PedestalList.ago(ScreenClock.millis() - p.taken());
    }

    /** The server confirmed a tablet Capture where the player stands: take the first picture now. */
    public static void captured(String ownerId, String pointId) {
        if (PictureClient.shown(ownerId)) PictureClient.takeHere(ownerId, pointId, false, null);
    }

    /** "Retake picture": the server found the tablet point the player stands at; take a new picture now. */
    public static void retake(String ownerId, String pointId, int x, int y, int z) {
        PictureClient.takeHere(ownerId, pointId, true, new int[]{x, y, z});
    }

    /** A picture is being taken for this point right now (between the click and the grab). */
    public static boolean taking(String pointId) {
        return PictureClient.taking(pointId);
    }

    /** Draws the picture to cover the box (the middle kept, nothing stretched), tinted for the sky now. */
    public static void draw(GuiRender r, Pic p, double x, double y, double w, double h) {
        float[] c = PictureRules.cover(p.width(), p.height(), w, h);
        int x0 = (int) Math.round(x), y0 = (int) Math.round(y), x1 = (int) Math.round(x + w), y1 = (int) Math.round(y + h);
        int g = Math.round(255 * p.tint());
        int colour = 0xFF000000 | g << 16 | g << 8 | g;
        int tw = p.width(), th = p.height();
        float u = c[0] * tw, v = c[2] * th;
        int sw = Math.max(1, Math.round((c[1] - c[0]) * tw)), sh = Math.max(1, Math.round((c[3] - c[2]) * th));
        r.withExtraction(() -> r.guiGraphicsWrapper().blit(RenderPipelines.GUI_TEXTURED, p.texture(), x0, y0, u, v, x1 - x0, y1 - y0, sw, sh, tw, th, colour));
    }
}
