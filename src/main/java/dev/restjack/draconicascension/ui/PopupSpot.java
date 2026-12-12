package dev.restjack.draconicascension.ui;

/**
 * Where a popup window (the shared {@link SidesPopup}) sits along one axis (#439). Plain Java ({@code PopupSpotTest}).
 * The popup is centred on its screen's window, so it stays inside the window where it fits, then moved so it stays on
 * the screen. A popup bigger than the screen starts at the screen's left (or top) edge, so its title stays in view.
 */
public final class PopupSpot {
    private PopupSpot() {}

    /**
     * The popup's left (or top) edge: {@code size} wide, centred on a window from {@code windowMin} that is
     * {@code windowSize} wide, kept on a screen {@code screen} wide.
     */
    public static double at(double windowMin, double windowSize, int size, int screen) {
        double centred = windowMin + Math.round((windowSize - size) / 2);
        return Math.max(0, Math.min(centred, screen - size));
    }
}
