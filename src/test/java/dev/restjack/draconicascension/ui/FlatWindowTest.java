package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #241 (style guide 1b): a flat screen sits in the flat window and has the flat side tab; no screen mixes Brandon's
 * Core's bevelled frame with flat parts. Reads the screens' source: a screen with a flat side column
 * ({@code SideButtons.of(...).flat(true)}) builds its root with {@link FlatWindow#root} and never draws
 * {@code background_dynamic}; a screen with {@code FlatWindow.root} has only flat side columns. {@code GadgetView}
 * swaps both on {@code flat()}.
 */
class FlatWindowTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    /** One {@code SideButtons.of(...)...;} statement. */
    private static final Pattern SIDE = Pattern.compile("SideButtons\\.of\\([^;]*;");
    private static final String BEVEL = "\"background_dynamic\"", FLAT_ROOT = "FlatWindow.root(";
    /** Flat screens another job is still moving; each must still be bevelled, so the entry is dropped once it moves. */
    private static final List<String> PENDING = List.of("tank/client/TankScreen.java");

    private static Map<String, String> sources() throws IOException {
        Map<String, String> m = new TreeMap<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList())
                m.put(SRC.relativize(p).toString().replace('\\', '/'), Files.readString(p));
        }
        return m;
    }

    /** The file builds a flat side column. */
    private static boolean flatSide(String src) {
        var m = SIDE.matcher(src);
        while (m.find()) if (m.group().contains(".flat(true)")) return true;
        return false;
    }

    @Test
    void flatScreensUseTheFlatWindow() throws IOException {
        List<String> bad = new ArrayList<>(), flat = new ArrayList<>();
        for (var e : sources().entrySet()) {
            String file = e.getKey(), src = e.getValue();
            if (!flatSide(src) || file.startsWith("ui/")) continue;
            flat.add(file);
            if (PENDING.contains(file)) continue;
            if (src.contains(BEVEL)) bad.add(file + ": draws the bevelled background_dynamic");
            if (!src.contains(FLAT_ROOT)) bad.add(file + ": no FlatWindow.root");
        }
        assertTrue(flat.size() >= 10, "found the flat screens: " + flat);
        assertTrue(bad.isEmpty(), "flat screens in a bevelled frame (#241):\n" + String.join("\n", bad));
    }

    @Test
    void flatWindowsHaveTheFlatSideTab() throws IOException {
        List<String> bad = new ArrayList<>();
        for (var e : sources().entrySet()) {
            String file = e.getKey(), src = e.getValue();
            if (!src.contains(FLAT_ROOT) || file.startsWith("ui/")) continue;
            var m = SIDE.matcher(src);
            while (m.find()) if (!m.group().contains(".flat(true)") && !m.group().contains(".flat(flat())")) bad.add(file + ": " + m.group());
        }
        assertTrue(bad.isEmpty(), "side columns without the flat tab in a flat window (#241):\n" + String.join("\n", bad));
    }

    @Test
    void gadgetViewSwapsFrameAndTabOnFlat() throws IOException {
        String src = sources().get("gadget/client/GadgetView.java");
        int root = src.indexOf("createRootElement(");
        assertTrue(root >= 0);
        int swap = src.indexOf("if (flat()) return " + FLAT_ROOT, root), bevel = src.indexOf(BEVEL, root);
        assertTrue(swap > root && swap < bevel, "GadgetView returns the flat window before the bevelled one");
        assertTrue(src.contains("SideButtons.of(tk, root, width(), 16).flat(flat())"), "GadgetView's side tab follows flat()");
    }

    @Test
    void sideTabIsOnlyTheFlatOneWhenFlat() throws IOException {
        String src = sources().get("ui/SideButtons.java");
        assertTrue(src.contains("tab = flat ? new FlatTab(root) : new GuiTexture("),
                "SideButtons makes one tab: the flat one on a flat column, never both");
    }

    @Test
    void pendingScreensAreStillPending() throws IOException {
        Map<String, String> src = sources();
        for (String file : PENDING)
            assertTrue(src.get(file).contains(BEVEL), file + " now uses the flat window: drop it from PENDING");
    }
}
