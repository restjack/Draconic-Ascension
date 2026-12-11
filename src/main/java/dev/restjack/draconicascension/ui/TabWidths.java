package dev.restjack.draconicascension.ui;

/**
 * Widths for a row of {@link FlatButton#tab} tabs that fit their labels (#324). A tab's label gets its width minus
 * {@link #PAD} (3 px a side, as {@code FlatButton} draws it). Each tab is as wide as its label needs, and the room
 * left over is shared out evenly, so the row still ends where it did. When the full labels ("Redstone 1 on") don't
 * fit, the short ones ("Redstone 1") are used; when even those don't fit, the tabs share the room evenly and the
 * labels trim. Plain Java ({@code WeaveIoTextFitTest}, {@code TabWidthsTest}).
 */
public final class TabWidths {
    private TabWidths() {}

    /** A label's room is its tab's width minus this. */
    public static final int PAD = 6;

    /** The tabs' widths, left to right, and whether they show the short labels. */
    public record Layout(int[] widths, boolean shortLabels) {
        /** The left edge of tab {@code k}, from the row's left, with {@code gap} px between tabs. */
        public int x(int k, int gap) {
            int x = 0;
            for (int i = 0; i < k; i++) x += widths[i] + gap;
            return x;
        }
    }

    /**
     * @param full  each tab's full label width
     * @param compact each tab's short label width (the same as {@code full} for a tab without a short form)
     * @param room  the row's width
     * @param gap   px between tabs
     */
    public static Layout of(int[] full, int[] compact, int room, int gap) {
        int[] w = fit(full, room, gap);
        if (w != null) return new Layout(w, false);
        w = fit(compact, room, gap);
        if (w != null) return new Layout(w, true);
        return new Layout(even(full.length, room, gap), true);
    }

    /** Each label plus {@link #PAD}, the rest of {@code room} shared out evenly; null when they don't fit. */
    static int @org.jetbrains.annotations.Nullable [] fit(int[] labels, int room, int gap) {
        int n = labels.length;
        int need = gap * (n - 1);
        for (int l : labels) need += l + PAD;
        if (need > room) return null;
        int extra = room - need;
        int[] w = new int[n];
        for (int i = 0; i < n; i++) w[i] = labels[i] + PAD + extra / n + (i < extra % n ? 1 : 0);
        return w;
    }

    private static int[] even(int n, int room, int gap) {
        int free = Math.max(0, room - gap * (n - 1));
        int[] w = new int[n];
        for (int i = 0; i < n; i++) w[i] = free / n + (i < free % n ? 1 : 0);
        return w;
    }
}
