package dev.restjack.draconicascension.export.client;

import com.mojang.blaze3d.platform.Window;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.export.ExportWindow;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ConfigureMainRenderTargetEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWWindowFocusCallback;

import java.lang.reflect.Field;
import java.nio.file.Files;

/**
 * Dev tool (#274): runs the screen / shape export with the game window hidden, so the owner can keep working while
 * {@code tools/run_client_export.py --hidden} runs. Does nothing (registers no listener) unless {@link ExportWindow#hidden}
 * says so: the {@code DA_EXPORT_HIDDEN} variable is set and a request file sits in the game folder.
 * <p>
 * Mod code cannot run before the window is created (FML's early loading window, or vanilla's own window when the
 * script turns the early window off), so a window hint is out of reach. Instead, on the main thread right after the
 * window exists (the main render target event): focus-on-show off, {@code glfwHideWindow}, and if the window is still
 * visible, it moves far off-screen. Minimising is not used (it gives a 0x0 framebuffer).
 * <p>
 * The pictures come from the main render target, which in this game version is an offscreen texture, not the window.
 * While the screen export runs, its size is held at {@link ExportWindow#WIDTH} x {@link ExportWindow#HEIGHT} whatever
 * the (hidden) window's size, so a hidden pass draws exactly what a visible one does. Every frame also counts as input
 * for the AFK frame-rate cap, and Minecraft is kept believing the window has focus (no pause on lost focus).
 */
public final class HiddenExportWindow {
    private static boolean active, vsyncOff;

    private HiddenExportWindow() {}

    public static void register(IEventBus modBus) {
        if (!ExportWindow.hidden(System.getenv(ExportWindow.ENV), name -> Files.exists(FMLPaths.GAMEDIR.get().resolve(name)))) return;
        active = true;
        DraconicAscension.LOG.info("Export: hidden mode ({} is set)", ExportWindow.ENV);
        modBus.addListener(HiddenExportWindow::onMainTarget);
        NeoForge.EVENT_BUS.addListener(HiddenExportWindow::onFrame);
    }

    /** True in a hidden export run. */
    public static boolean active() {
        return active;
    }

    /** Fired on the main thread just after the window is created and before the main render target is made. */
    private static void onMainTarget(ConfigureMainRenderTargetEvent event) {
        try {
            hide(Minecraft.getInstance().getWindow());
        } catch (Throwable e) {
            DraconicAscension.LOG.error("Export: could not hide the window; the export still runs", e);
        }
    }

    private static void hide(Window window) {
        long h = window.handle();
        GLFW.glfwSetWindowAttrib(h, GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        GLFW.glfwHideWindow(h);
        if (GLFW.glfwGetWindowAttrib(h, GLFW.GLFW_VISIBLE) == GLFW.GLFW_TRUE) {
            GLFW.glfwSetWindowPos(h, ExportWindow.OFF_SCREEN, ExportWindow.OFF_SCREEN);
            DraconicAscension.LOG.warn("Export: the window would not hide; moved off-screen instead");
        } else {
            DraconicAscension.LOG.info("Export: window hidden");
        }
        // No pause on lost focus: drop the focus callback (hiding already sent "lost"), then mark the window focused.
        GLFWWindowFocusCallback old = GLFW.glfwSetWindowFocusCallback(h, null);
        if (old != null) old.free();
        try {
            Field f = Window.class.getDeclaredField("focused");
            f.setAccessible(true);
            f.setBoolean(window, true);
        } catch (ReflectiveOperationException | RuntimeException e) {
            DraconicAscension.LOG.warn("Export: could not mark the hidden window focused", e);
        }
    }

    /** Before each frame: no AFK cap, no vsync on the hidden window, and the capture size held while shots are taken. */
    private static void onFrame(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        mc.getFramerateLimitTracker().onInputReceived();
        if (!vsyncOff) {
            vsyncOff = true;
            mc.getWindow().updateVsync(false); // a hidden window's buffer swap may wait on a display that never shows it
        }
        if (ScreenExport.running()) pin(mc);
    }

    /** Holds the render size at the capture size (the hidden window may be smaller, e.g. clamped to a small screen). */
    public static void pin(Minecraft mc) {
        Window w = mc.getWindow();
        if (!ExportWindow.needsPin(w.getWidth(), w.getHeight())) return;
        DraconicAscension.LOG.info("Export: render size {}x{} set to {}x{}", w.getWidth(), w.getHeight(), ExportWindow.WIDTH, ExportWindow.HEIGHT);
        w.setWidth(ExportWindow.WIDTH);
        w.setHeight(ExportWindow.HEIGHT);
        mc.resizeGui();
    }
}
