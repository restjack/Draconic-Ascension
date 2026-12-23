package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #278: Brandon's Core's {@code GuiTextField.create} keeps the value's shadow on (its {@code createTextField} turns it
 * off), and the Core Monitor's number boxes looked bold and smeared on the light theme. {@link FlatButton#flatten}
 * gives every flat field the shared text colour with no shadow, and every field made with {@code GuiTextField.create}
 * goes through it. Brandon's Core is not on the unit test classpath, so these are source checks.
 */
class FieldShadowTest {
    private static final Path FLAT = Path.of("src/main/java/dev/restjack/draconicascension/ui/FlatButton.java");
    private static final Path MAIN = Path.of("src/main/java/dev/restjack/draconicascension");

    private static String flattenBody() throws IOException {
        String src = Files.readString(FLAT);
        int at = src.indexOf("TextField flatten(");
        assertTrue(at >= 0, "FlatButton.flatten not found");
        return src.substring(at, src.indexOf("return tf;", at));
    }

    @Test
    void flattenDrawsTheValueWithoutAShadow() throws IOException {
        String body = flattenBody();
        assertTrue(body.contains("setShadow(false)"), "flatten must turn the value's shadow off (#278)");
        assertTrue(body.contains("setTextColor(() -> text(true))"), "flatten must give the value the shared text colour");
        assertFalse(body.matches("(?s).*setShadow\\((true|BCConfig).*"), "no shadow in either theme");
    }

    /** A field from {@code GuiTextField.create} is flattened within the next lines, so it gets the shadow-less look. */
    @Test
    void everyCreatedFieldIsFlattened() throws IOException {
        List<String> bad = new ArrayList<>();
        int seen = 0;
        try (Stream<Path> files = Files.walk(MAIN)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String[] lines = Files.readString(p).split("\n");
                for (int i = 0; i < lines.length; i++) {
                    if (!lines[i].contains("GuiTextField.create(")) continue;
                    seen++;
                    boolean flat = false;
                    for (int j = i; j < Math.min(lines.length, i + 3); j++)
                        flat |= lines[j].contains("FlatButton.flatten(") || lines[j].contains("setShadow(false)");
                    if (!flat) bad.add(MAIN.relativize(p) + ":" + (i + 1));
                }
            }
        }
        assertTrue(seen > 0, "the Core Monitor's number boxes use GuiTextField.create; the check found none");
        assertEquals(List.of(), bad, "a GuiTextField.create field keeps Brandon's Core's shadow (#278): pass it through FlatButton.flatten");
    }

    /** #283: the Core Monitor makes its fields with {@code FlatButton.flatField}, not with colours flatten never shows. #657: its fields are made in MonitorGuiBase. */
    @Test
    void theCoreMonitorPassesNoUnusedColours() throws IOException {
        String gui = Files.readString(MAIN.resolve("monitor/CoreMonitorGui.java")), base = Files.readString(MAIN.resolve("monitor/MonitorGuiBase.java"));
        assertFalse(gui.contains("GuiTextField.create(") || base.contains("GuiTextField.create("), "CoreMonitorGui: use FlatButton.flatField");
        assertTrue(base.contains("FlatButton.flatField(root)"));
        assertTrue(Files.readString(FLAT).contains("return FlatButton.flatten(com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField.create("),
                "flatField flattens what it makes");
    }

    /**
     * #290: the entity filter's text fields (Mob Grinder): Brandon's Core's back is a child of the field, so it draws
     * after the value. It must stay see-through; the flat box is a plate that holds the field, so the typed id and the
     * grey hint draw on top of it. An opaque fill there hid both (a smooth-font descender showed as a stray dot).
     */
    @Test
    void entityFilterFieldBoxDrawsUnderTheValue() throws IOException {
        String src = Files.readString(MAIN.resolve("ui/FlatEntityFilter.java"));
        assertTrue(src.contains("rect.fill(() -> 0).border(() -> 0)"), "the field's own back must stay see-through");
        assertTrue(src.contains("plate.adoptChild(f)"), "the flat box must hold the field so it draws first");
    }
}
