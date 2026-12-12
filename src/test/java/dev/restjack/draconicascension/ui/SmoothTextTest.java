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
 * #79, smooth screen text: every DA screen goes through the shared base classes (so the client option reaches it),
 * screen code measures text with the screen's font, the option is in the client file and on by default, and the
 * Roboto font ships with its licence.
 */
class SmoothTextTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path FONT = Path.of("src/main/resources/assets/draconicascension/font");

    private static List<Path> javaFiles() throws IOException {
        try (Stream<Path> s = Files.walk(SRC)) {
            return s.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
    }

    @Test
    void everyScreenExtendsADaBaseClass() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path p : javaFiles()) {
            String t = Files.readString(p), name = SRC.relativize(p).toString().replace('\\', '/');
            if (name.equals("ui/DaScreen.java") || name.equals("ui/DaContainerScreen.java")) continue;
            if (t.matches("(?s).*\\bextends ModularGui(Screen|Container)\\b.*")) bad.add(name + " extends Brandon's Core's screen directly");
            if (t.matches("(?s).*\\bextends Screen\\s*\\{.*") && !t.contains("UiFont.current()")) bad.add(name + " (vanilla screen) does not take UiFont.current()");
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void screensMeasureWithTheScreenFont() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path p : javaFiles()) {
            String name = SRC.relativize(p).toString().replace('\\', '/');
            if (name.equals("ui/UiFont.java") || name.startsWith("monitor/RenderTile")
                    || name.equals("weave/client/WeaveStrandGeo.java")) continue; // in-world text (the monitor, the Weave strands' "+N", #188) stays pixel
            if (Files.readString(p).contains("getInstance().font")) bad.add(name);
        }
        assertEquals(List.of(), bad, "use UiFont.current() (or the element's font()) instead of Minecraft.getInstance().font");
    }

    @Test
    void theOptionIsAClientSettingOffByDefault() throws IOException {
        String look = Files.readString(SRC.resolve("LookConfig.java"));
        assertTrue(look.contains(".push(\"screens\")"), "[screens] section");
        assertTrue(look.contains(".define(\"smoothText\", SMOOTH_TEXT_DEFAULT)"), "smoothText option");
        assertTrue(look.contains("SMOOTH_TEXT_DEFAULT = true"), "on by default (owner, after the in-game screen check)");
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        assertTrue(lang.contains("\"draconicascension.configuration.smoothText\": \"Smooth screen text\""));
    }

    @Test
    void robotoShipsWithItsLicence() throws IOException {
        assertTrue(Files.size(FONT.resolve("roboto-medium.ttf")) > 100_000);
        // #413: the licence files live in META-INF/licenses (upper-case names are invalid resource paths in assets).
        Path licenses = Path.of("src/main/resources/META-INF/licenses");
        assertTrue(Files.readString(licenses.resolve("ROBOTO-LICENSE.txt")).contains("Apache License"));
        assertTrue(Files.readString(licenses.resolve("ROBOTO-NOTICE.txt")).contains("Apache License, Version 2.0"));
        assertFalse(Files.exists(FONT.resolve("ROBOTO-LICENSE.txt")) || Files.exists(FONT.resolve("ROBOTO-NOTICE.txt")));
        String ui = Files.readString(FONT.resolve("ui.json"));
        assertTrue(ui.contains("draconicascension:roboto-medium.ttf") && ui.contains("\"skip\"") && ui.contains("minecraft:default"), ui);
        assertTrue(Files.readString(FONT.resolve("pixel.json")).contains("minecraft:default"));
    }
}
