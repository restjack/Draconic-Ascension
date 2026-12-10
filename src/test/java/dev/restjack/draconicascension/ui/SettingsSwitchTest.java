package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #248: every on / off setting in a flat Settings window is the flat switch ({@code SidePanel.flatToggleRow}), and a
 * pick-one there is a {@code SegmentStrip}. The 16 px icon form of the row is gone, and the Rift Charger, Rift Magnet
 * and Rift Crystal Settings use the switch, and so does the Rift Tank (#270). The charger's text says "paired", as the
 * rest of the Link Card text.
 * Source checks: the test classpath has no Brandon's Core.
 */
class SettingsSwitchTest {
    private static final Path MAIN = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    private static String read(String rel) throws IOException {
        return Files.readString(MAIN.resolve(rel)).replace("\r\n", "\n");
    }

    /** The text from {@code from} up to the next {@code to} (both must be there). */
    private static String between(String src, String from, String to) {
        int a = src.indexOf(from);
        assertTrue(a >= 0, "missing " + from);
        int b = src.indexOf(to, a + from.length());
        assertTrue(b > a, "missing " + to + " after " + from);
        return src.substring(a, b);
    }

    @Test
    void sidePanelHasOnlyTheSwitchRow() throws IOException {
        String src = read("ui/SidePanel.java");
        Matcher m = Pattern.compile("public static GuiButton flatToggleRow\\(([^)]*)\\)").matcher(src);
        List<String> forms = new ArrayList<>();
        while (m.find()) forms.add(m.group(1));
        assertEquals(1, forms.size(), "one flatToggleRow (the switch); the icon form is gone: " + forms);
        assertFalse(forms.get(0).contains("Material"), "the flatToggleRow is the switch, not an icon: " + forms.get(0));
    }

    @Test
    void noSettingsRowPassesAnIcon() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String[] lines = Files.readString(p).replace("\r\n", "\n").split("\n");
                for (int i = 0; i < lines.length; i++) {
                    String l = lines[i];
                    if (l.contains("flatToggleRow(") && (l.contains("icon(") || l.contains(".sprite()") || l.contains("hdSprite(")))
                        bad.add(MAIN.relativize(p) + ":" + (i + 1) + ": " + l.trim());
                }
            }
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void chargerSettingsAreSwitchesAndAPill() throws IOException {
        String s = between(read("riftcharge/client/ChargerScreen.java"), "settings.attach(", "infoWin.stats("); // #272: the Info window starts with its stats card
        assertEquals(2, count(s, "SidePanel.flatToggleRow("), "Show area and Show location are switches");
        assertTrue(s.contains("new SegmentStrip("), "who may charge is a pill");
        for (String old : List.of("UiIcons.scope(", "show_loc", "UiIcons.AREA", "cycleAccept"))
            assertFalse(s.contains(old), "the Charger's Settings still use " + old);
    }

    @Test
    void magnetSettingsAreSwitches() throws IOException {
        String s = between(read("gadget/client/MagnetView.java"), "void settings(GuiElement<?> body) {", "\n    }\n");
        assertEquals(1, count(s, "SidePanel.flatToggleRow("), "Show area is a switch");
        assertFalse(s.contains("UiIcons.AREA"), "no Show area icon toggle");
        assertFalse(s.contains(" toggle("), "no icon toggle in the Magnet's Settings");
    }

    @Test
    void riftCrystalSettingsAreSwitchesAndAPill() throws IOException {
        String s = between(read("rift/client/RiftScreen.java"), "private void buildSettings(GuiElement<?> root) {", "\n        }\n");
        assertEquals(2, count(s, "SidePanel.flatToggleRow("), "Beams and Chunk loading are switches");
        assertTrue(s.contains("strip(page,"), "the comparator output is a pill");
        for (String old : List.of("toggle(page", "cycle(page", "UiIcons.BEAMS", "chunk_load"))
            assertFalse(s.contains(old), "the Rift Crystal's Settings still use " + old);
    }

    /** #270: the Rift Tank's Sounds and Beams are switches; #259's In the tank and Unit rows stay. */
    @Test
    void tankSettingsAreSwitches() throws IOException {
        String s = between(read("tank/client/TankScreen.java"), "settings.attach(", "overflowMenu(");
        assertEquals(2, count(s, "SidePanel.flatToggleRow("), "Sounds and Beams are switches");
        for (String k : List.of("tr(\"slosh\")", "tr(\"beam\")"))
            assertTrue(s.contains(k), "the switch has its name: " + k);
        for (String old : List.of("button(sb, 0,", "\"slosh.on\" : \"slosh.off\"),\n", "\"beam.on\" : \"beam.off\"),\n"))
            assertFalse(s.contains(old), "the Rift Tank's Settings still use a word button: " + old);
        for (String keep : List.of("tr(\"show.row\")", "tr(\"unit\")", "tr(\"settings.fluids\")"))
            assertTrue(s.contains(keep), "the #259 row is still there: " + keep);
    }

    /** One word for a Link Card's tie to a charger: "paired" (52 uses), not "bound" (2 on the charger, 2026-12-10). */
    @Test
    void chargerTextSaysPaired() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        Pattern bound = Pattern.compile("\\bbound\\b", Pattern.CASE_INSENSITIVE);
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, com.google.gson.JsonElement> e : lang.entrySet())
            if ((e.getKey().contains(".rift_charger.") || e.getKey().contains(".rift_page.")) && bound.matcher(e.getValue().getAsString()).find()
                    && !e.getValue().getAsString().contains("bound to you"))
                bad.add(e.getKey() + ": " + e.getValue().getAsString());
        assertEquals(List.of(), bad);
    }

    private static int count(String s, String what) {
        int n = 0;
        for (int i = s.indexOf(what); i >= 0; i = s.indexOf(what, i + what.length())) n++;
        return n;
    }
}
