package dev.restjack.draconicascension.ui;

import java.util.Set;

/**
 * The HD sprites drawn white on clear and tinted by the code (#234): {@code tools/make_hd_icons.py} and {@code tools/make_hd_sprites.py} "glyphs". A flat
 * icon button draws these in its text colour, so they read on the light theme. The other HD sprites (alerts, network,
 * info, theme, lock, lock_open) are coloured art with a dark outline and are drawn as they are. Plain Java.
 */
public final class GlyphSprites {
    private GlyphSprites() {}

    public static final Set<String> NAMES = Set.of("arrow_down", "arrow_up", "funnel", "gauge", "dots", "caret", "close", "pencil",
            "corner_reset", "corner_fit", "corner_neighbours", "corner_beams", "corner_follow",
            "arrow_left", "arrow_right", "search", "flow_arrow"); // #569: tools/make_hd_sprites.py

    private static final String DIR = "/hd/";

    /** True when a texture path ({@code gui/ui/hd/<name>}) is a white glyph sprite, to tint as text. */
    public static boolean isGlyph(String path) {
        String p = "/" + path;
        int at = p.lastIndexOf(DIR);
        return at >= 0 && NAMES.contains(p.substring(at + DIR.length()));
    }
}
