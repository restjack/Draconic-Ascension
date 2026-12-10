package dev.restjack.draconicascension.export;

import java.util.function.Predicate;

/**
 * The window rules of the dev exports (#274): the capture size, and when the export runs hidden. No Minecraft classes,
 * so it is unit tested; the GLFW side is {@code export.client.HiddenExportWindow}.
 * <p>
 * Hidden mode is opt-in: {@code tools/run_client_export.py --hidden} sets {@link #ENV} for the dev client. It only
 * counts while a request file sits in the game folder (export mode), so a stray variable never hides normal play.
 */
public final class ExportWindow {
    /** Environment variable that asks for a hidden export ("1" or "true"). */
    public static final String ENV = "DA_EXPORT_HIDDEN";
    /** Every screen shot is drawn at this size, visible or hidden. */
    public static final int WIDTH = 1280, HEIGHT = 720;
    /** Where the window goes when the platform will not hide it (fallback). */
    public static final int OFF_SCREEN = -32000;
    /** The request files that switch an export on (see docs/EXPORTS.md). */
    public static final String[] REQUESTS = {"screen-export.request", "shape-export.request"};

    private ExportWindow() {}

    /** True when the variable asks for hidden mode and a request file exists (checked by name in the game folder). */
    public static boolean hidden(String envValue, Predicate<String> requestExists) {
        if (envValue == null) return false;
        String v = envValue.trim();
        if (!v.equals("1") && !v.equalsIgnoreCase("true")) return false;
        for (String r : REQUESTS) if (requestExists.test(r)) return true;
        return false;
    }

    /** True when a render size is not the capture size, so it has to be set back to {@link #WIDTH} x {@link #HEIGHT}. */
    public static boolean needsPin(int width, int height) {
        return width != WIDTH || height != HEIGHT;
    }
}
