package dev.restjack.draconicascension.picture.client;

import dev.restjack.draconicascension.ui.Feedback;
import com.mojang.blaze3d.platform.NativeImage;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.picture.PictureConfig;
import dev.restjack.draconicascension.picture.PictureIndex;
import dev.restjack.draconicascension.picture.PictureRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;

/**
 * Job 08: taking a picture. Vanilla's own world-icon screenshot is the model: the frame is copied right after the level
 * is drawn ({@code RenderLevelStageEvent.AfterLevel}: before the hand, the HUD and any open screen) with
 * {@link Screenshot#takeScreenshot}, an async GPU copy; the middle 3:2 is scaled down and written as PNG on the IO pool;
 * the texture is made back on the render thread. Nothing runs per frame unless a picture is due.
 */
final class PictureCapture {
    private PictureCapture() {}

    /** One picture to take: for which point, where the point is, where the player should stay. */
    record Job(String owner, String point, String dim, int px, int py, int pz, double lx, double ly, double lz, int minTicks, boolean tell) {}

    @Nullable private static Job pending;
    private static int ticks;
    private static boolean ready, grabbing;
    /** Audit L31: client ticks since the frame was grabbed, and which grab a late callback belongs to. */
    private static int grabTicks, grabId;
    private static final int GRAB_TIMEOUT = 200;

    private static void grabDone(int id) {
        if (id == grabId) grabbing = false; // a grab given up on (timeout, reset) must not end the next one
    }

    /** Arrived at a point (server packet): take a picture when it has none, Refresh is on or the point moved. */
    static void arrived(Job j) {
        if (!PictureConfig.enabled() || !PictureStore.ready() || !PictureStore.shown(j.owner())) return;
        PictureIndex.Entry e = PictureStore.entry(j.point());
        boolean has = e != null && e.has;
        boolean moved = has && PictureRules.moved(e.dim, e.x, e.y, e.z, j.dim(), j.px(), j.py(), j.pz());
        PictureStore.seen(j.point());
        if (!PictureRules.takeOnArrival(has, e != null && e.refresh, moved)) return;
        start(j);
    }

    /** Take a picture now, where the player stands (tablet Capture and Retake). */
    static void now(Job j) {
        if (!PictureConfig.enabled() || !PictureStore.ready()) return;
        start(j);
    }

    private static void start(Job j) {
        if (grabbing) return; // one at a time; the next visit tries again
        pending = j;
        ticks = 0;
        ready = false;
    }

    static boolean busy(String point) {
        return pending != null && pending.point().equals(point);
    }

    /** Client tick: is the pending picture ready to take, still waiting, or given up? */
    static void tick() {
        if (grabbing && ++grabTicks > GRAB_TIMEOUT) { // the save never came back: free the camera for the next picture
            grabbing = false;
            grabId++;
            DraconicAscension.LOG.warn("Point pictures: a picture took over {} ticks to save, giving up on it", GRAB_TIMEOUT);
        }
        Job j = pending;
        if (j == null || grabbing) return;
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || mc.level == null) return;
        boolean inDim = mc.level.dimension().identifier().toString().equals(j.dim());
        double dx = p.getX() - j.lx(), dy = p.getY() - j.ly(), dz = p.getZ() - j.lz();
        boolean rendered = mc.levelRenderer.countRenderedSections() > 10 && mc.levelRenderer.hasRenderedAllSections();
        int step = PictureRules.step(ticks++, j.minTicks(), inDim, dx * dx + dy * dy + dz * dz, mc.options.getCameraType().isFirstPerson(), rendered);
        if (step == PictureRules.TAKE) ready = true;
        else if (step == PictureRules.GIVE_UP) {
            pending = null;
            ready = false;
            if (j.tell()) Feedback.bar(p, Feedback.Kind.NOTICE, "msg.draconicascension.picture.gave_up");
        }
    }

    /** Right after the level is drawn (render thread): grab the frame if a picture is ready. */
    static void afterLevel() {
        Job j = pending;
        if (j == null || !ready || grabbing) return;
        Minecraft mc = Minecraft.getInstance();
        Path folder = PictureStore.folder();
        if (folder == null || mc.level == null) {
            pending = null;
            return;
        }
        grabbing = true;
        grabTicks = 0;
        int id = ++grabId;
        pending = null;
        ready = false;
        int dark = mc.level.getSkyDarken();
        boolean sky = mc.level.dimensionType().hasSkyLight();
        int session = PictureStore.session();
        int width = PictureConfig.width(), height = PictureRules.height(width);
        try {
            Screenshot.takeScreenshot(mc.getMainRenderTarget(), shot -> Util.ioPool().execute(() -> {
                NativeImage small = null;
                long bytes;
                try {
                    int[] c = PictureRules.centre(shot.getWidth(), shot.getHeight());
                    small = new NativeImage(width, height, false);
                    shot.resizeSubRectTo(c[0], c[1], c[2], c[3], small);
                    bytes = PictureStore.write(folder, j.point(), small);
                } catch (Exception e) {
                    DraconicAscension.LOG.warn("Point pictures: couldn't save a picture", e);
                    if (small != null) small.close();
                    mc.execute(() -> grabDone(id));
                    return;
                } finally {
                    shot.close();
                }
                NativeImage done = small;
                long size = bytes;
                mc.execute(() -> {
                    grabDone(id);
                    PictureStore.taken(j.point(), done, size, j.dim(), j.px(), j.py(), j.pz(), dark, sky, session);
                    if (j.tell() && mc.player != null) Feedback.bar(mc.player, Feedback.Kind.DONE, "msg.draconicascension.picture.taken");
                });
            }));
        } catch (RuntimeException e) {
            grabbing = false;
            DraconicAscension.LOG.warn("Point pictures: couldn't grab the frame", e);
        }
    }

    static void reset() {
        pending = null;
        ready = false;
        grabbing = false; // L31: a grab still saving belongs to the world we left
        grabId++;
    }
}
