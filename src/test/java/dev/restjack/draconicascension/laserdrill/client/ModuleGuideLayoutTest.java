package dev.restjack.draconicascension.laserdrill.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.laserdrill.LaserModuleGuide;
import dev.restjack.draconicascension.ui.FontWidths;
import dev.restjack.draconicascension.ui.ListColours;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import java.util.zip.ZipFile;

import static dev.restjack.draconicascension.laserdrill.LaserModuleGuide.KEY;
import static org.junit.jupiter.api.Assertions.*;

/**
 * #405: the module guide finds room beside Draconic's 8x8 module window at the usual GUI scales, and its text fits its
 * rows in both fonts (Minecraft's pixel font and the smooth font, {@link FontWidths}) at the narrowest guide, with the
 * widest numbers it can show; its colours read on both themes' backgrounds.
 */
class ModuleGuideLayoutTest {
    private static final JsonObject LANG = daLang();
    /** Draconic's own names of its module kinds (from its jar in libs/, which the build needs anyway). */
    private static final JsonObject DE_LANG = deLang();

    private static JsonObject daLang() {
        try {
            return JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JsonObject deLang() {
        try (var files = Files.list(Path.of("libs"))) {
            Path jar = files.filter(p -> p.getFileName().toString().startsWith("Draconic-Evolution-")).findFirst().orElseThrow();
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                var e = zip.getEntry("assets/draconicevolution/lang/en_us.json");
                return JsonParser.parseString(new String(zip.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            }
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String lang(String key) {
        assertTrue(LANG.has(key), "missing " + key);
        return LANG.get(key).getAsString();
    }

    private static String typeName(String kind) {
        String k = "module_type.draconicevolution." + kind + ".name";
        if (LANG.has(k)) return LANG.get(k).getAsString();
        assertTrue(DE_LANG.has(k), "no name for " + kind);
        return DE_LANG.get(k).getAsString();
    }

    /** A Minecraft-style lang format: %s and %% only, with the arguments as text; {E} as the wider unit word. */
    private static String format(String template, Object... args) {
        return String.format(template.replace("{E}", "OP"), args);
    }

    /** Lines {@code text} wraps to in {@code room} pixels, breaking at spaces as the game's splitter does. */
    static int lines(String text, int room, ToIntFunction<String> width) {
        int n = 1;
        String line = "";
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (width.applyAsInt(next) <= room || line.isEmpty()) line = next;
            else {
                n++;
                line = word;
            }
            assertTrue(width.applyAsInt(word) <= room, "word wider than the row: \"" + word + "\"");
        }
        return n;
    }

    private static void fits(String what, String text, int room, int maxLines) {
        for (var font : fonts()) {
            int n = lines(text, room, font.width);
            assertTrue(n <= maxLines, font.name + ": " + what + " \"" + text + "\" takes " + n + " lines in " + room + " px, at most " + maxLines);
        }
    }

    /** The guide finds Draconic's window by its "supported modules" icon's class name: the module screen still makes one. */
    @Test
    void draconicsModuleScreenStillHasTheIcon() throws IOException {
        try (var files = Files.list(Path.of("libs"))) {
            Path jar = files.filter(p -> p.getFileName().toString().startsWith("Draconic-Evolution-")).findFirst().orElseThrow();
            try (ZipFile zip = new ZipFile(jar.toFile())) {
                String dir = "com/brandon3055/draconicevolution/client/gui/modular/";
                assertNotNull(zip.getEntry(dir + ModuleGuideLayout.DE_ICON_CLASS + ".class"), "no " + ModuleGuideLayout.DE_ICON_CLASS);
                byte[] gui = zip.getInputStream(zip.getEntry(dir + "ModularItemGui.class")).readAllBytes();
                assertTrue(new String(gui, StandardCharsets.ISO_8859_1).contains(ModuleGuideLayout.DE_ICON_CLASS), "ModularItemGui no longer makes the icon");
            }
        }
    }

    // ### where it goes

    /** The window at 8x8, centred on a screen {@code w} wide. */
    private static ModuleGuideLayout.Place centred(int w, double leftExtra, double rightExtra) {
        double x = (w - ModuleGuideLayout.DE_8X8_W) / 2.0;
        return ModuleGuideLayout.place(w, x - leftExtra, x + ModuleGuideLayout.DE_8X8_W + rightExtra, ModuleGuideLayout.DE_8X8_W);
    }

    @Test
    void fitsBesideTheChaoticWindow() {
        // 1080p at GUI scale 4 (480x270) and 3 (640x360), 1440p at 4 (640x360), the export's 1280x720 at 2 (640x360)
        ModuleGuideLayout.Place p4 = centred(480, 0, 0);
        assertEquals(ModuleGuideLayout.Side.LEFT, p4.side());
        assertTrue(p4.width() >= ModuleGuideLayout.MIN_W);
        assertTrue((480 - ModuleGuideLayout.DE_8X8_W) / 2.0 - p4.width() - ModuleGuideLayout.GAP >= ModuleGuideLayout.EDGE, "on screen");
        ModuleGuideLayout.Place p3 = centred(640, 0, 0);
        assertEquals(new ModuleGuideLayout.Place(ModuleGuideLayout.Side.LEFT, ModuleGuideLayout.MAX_W), p3);
        assertTrue(ModuleGuideLayout.DE_8X8_H <= 270, "the 8x8 window fits 1080p at GUI scale 4 in height");
    }

    @Test
    void takesTheRightWhenTheLeftIsFull() {
        // a Curios column on the left (Draconic puts it there), the info panel shut
        ModuleGuideLayout.Place p = centred(640, 120, 0);
        assertEquals(ModuleGuideLayout.Side.RIGHT, p.side());
        assertTrue(p.width() >= ModuleGuideLayout.MIN_W);
    }

    @Test
    void goesOverTheWindowWhenNoSideHasRoom() {
        // 1366x768 at GUI scale 3: 455 wide, 118 a side
        ModuleGuideLayout.Place p = centred(455, 0, 0);
        assertEquals(ModuleGuideLayout.Side.OVER, p.side());
        assertTrue(p.width() <= ModuleGuideLayout.DE_8X8_W - 2 * ModuleGuideLayout.PAD);
        assertTrue(p.width() >= ModuleGuideLayout.MIN_W, "still as wide as the narrowest side guide, so the text tests hold");
    }

    // ### text

    private static final int W = ModuleGuideLayout.MIN_W;

    @Test
    void titleAndHeadersFitOneLine() {
        int title = ModuleGuideLayout.titleW(W);
        for (var font : fonts()) {
            String t = format(lang(KEY + "title"), 99);
            assertTrue(font.width.applyAsInt(t) <= title, font.name + ": \"" + t + "\" in " + title);
            for (LaserModuleGuide.Group g : LaserModuleGuide.GROUPS) {
                String h = lang(g.key());
                assertTrue(font.width.applyAsInt(h) <= ModuleGuideLayout.textW(W), font.name + ": header \"" + h + "\"");
            }
        }
    }

    @Test
    void namesFitBesideTheIcon() {
        for (String kind : LaserModuleGuide.known()) fits("name", typeName(kind), ModuleGuideLayout.nameW(W), 2);
    }

    @Test
    void whatItDoesFitsThreeLines() {
        for (String kind : LaserModuleGuide.known()) fits("what", lang(LaserModuleGuide.whatKey(kind)), ModuleGuideLayout.textW(W), 3);
    }

    @Test
    void tierAndSizeLineFitsTwoLines() {
        String[] tiers = new String[4];
        for (int t = 0; t < 4; t++) tiers[t] = lang(LaserModuleGuide.tierKey(t));
        int room = ModuleGuideLayout.textW(W);
        String template = lang(KEY + "tiers_size");
        // a gap in the tiers (none today) with one size; a run or two tiers with sizes that differ (none today either)
        fits("tiers", format(template, format(lang(KEY + "tiers.all"), tiers[0], tiers[2], tiers[3]), "4x4"), room, 2);
        for (String size : new String[]{"1x1", "3x3", "4x4", "1x1 - 2x2"}) {
            fits("tiers", format(template, format(lang(KEY + "tiers.run"), tiers[2], tiers[3]), size), room, 2);
            fits("tiers", format(template, format(lang(KEY + "tiers.two"), tiers[2], tiers[3]), size), room, 2);
        }
    }

    @Test
    void powerFitsThreeLinesAtTheDefaults() {
        for (String kind : LaserModuleGuide.known()) {
            LaserModuleGuide.Line l = LaserModuleGuide.cost(kind, LaserDrillMath.ModuleCosts.DEFAULT, LaserDrillMath.Extras.DEFAULT, 1_000_000L, List.of(0, 1, 2, 3));
            Object[] args = l.args().stream().map(a -> a instanceof Long n ? (Object) String.format("%,d", n) : a).toArray();
            fits("power of " + kind, format(lang(l.key()), args), ModuleGuideLayout.textW(W), 3);
        }
    }

    @Test
    void powerFitsFourLinesWithWideNumbers() {
        // wide numbers: every tier priced, three digits, and a large Soulbound and Ore Locate cost (the row grows)
        var c = new LaserDrillMath.ModuleCosts(new int[]{20, 50, 100, 150}, new int[]{0, 100, 200, 300}, 100, 250, 50, 50, new int[]{200, 100, 500, 999}, 50, 100, 100, 100, 50, 50, 50, 50);
        var x = new LaserDrillMath.Extras(new int[]{64, 256, 0, -1}, 50, false, new int[]{8, 16, 24, 32}, 1_000_000_000L);
        for (String kind : LaserModuleGuide.known()) {
            LaserModuleGuide.Line l = LaserModuleGuide.cost(kind, c, x, 1_000_000_000L, List.of(0, 1, 2, 3));
            Object[] args = l.args().stream().map(a -> a instanceof Long n ? (Object) "1,000,000,000" : a).toArray();
            fits("power of " + kind, format(lang(l.key()), args), ModuleGuideLayout.textW(W), 4);
        }
    }

    @Test
    void statusFitsTwoLines() {
        String chaotic = lang(LaserModuleGuide.tierKey(3));
        List<String> all = new ArrayList<>();
        for (int f = 0; f <= 1; f++)
            for (int carried = 0; carried <= 1; carried++)
                for (boolean on : new boolean[]{true, false}) {
                    String key = LaserModuleGuide.statusKey(new LaserModuleGuide.Status(f * 64, on, carried * 2304, false));
                    all.add(format(lang(key), f * 64, carried * 2304));
                }
        all.add(format(lang(KEY + "status.too_low"), chaotic));
        for (String s : all) fits("status", s, ModuleGuideLayout.textW(W), 2);
    }

    // ### colours

    @Test
    void coloursReadInBothThemes() {
        for (boolean dark : new boolean[]{false, true}) {
            int bg = 0xFF000000 | ModuleGuideLayout.background(dark);
            int[] text = {ModuleGuideLayout.strong(dark), ModuleGuideLayout.body(dark), ModuleGuideLayout.fitted(dark), ModuleGuideLayout.carried(dark),
                    ModuleGuideLayout.warn(dark), ModuleGuideLayout.tier(0, dark), ModuleGuideLayout.tier(1, dark), ModuleGuideLayout.tier(2, dark),
                    ModuleGuideLayout.tier(3, dark)};
            for (int c : text) {
                double r = ListColours.contrast(0xFF000000 | c, bg);
                assertTrue(r >= ModuleGuideLayout.MIN_CONTRAST, (dark ? "dark" : "light") + String.format(": %06X on %06X is %.2f", c, bg & 0xFFFFFF, r));
            }
        }
    }

    private record Font(String name, ToIntFunction<String> width) {
    }

    private static Font[] fonts() {
        return new Font[]{new Font("pixel", FontWidths::pixel), new Font("smooth", FontWidths::smooth)};
    }
}
