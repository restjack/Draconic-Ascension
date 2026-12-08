package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * #140: one sound set. Clicks and alarm bells go through {@link UiSounds}, and every file that plays a sound is in the
 * sound list ({@code docs/ui/SOUNDS.md}), so the volume / repeat check stays whole. Reads the sources only.
 */
class UiSoundsFilesTest {
    private static final Path SRC = Path.of("src/main/java");
    private static final Path LIST = Path.of("docs/ui/SOUNDS.md");

    private static List<Path> sources() throws IOException {
        try (Stream<Path> files = Files.walk(SRC)) {
            return files.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
    }

    @Test
    void clicksAndBellsGoThroughUiSounds() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path p : sources()) {
            if (p.getFileName().toString().equals("UiSounds.java")) continue;
            String text = Files.readString(p);
            if (text.contains("UI_BUTTON_CLICK")) bad.add(p.getFileName() + ": plays the click itself (use UiSounds.Client.click())");
            if (text.contains("NOTE_BLOCK_BELL")) bad.add(p.getFileName() + ": rings its own bell (use UiSounds.alarmAt / alarmTo)");
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void everyFileThatPlaysASoundIsInTheList() throws IOException {
        String list = Files.readString(LIST);
        List<String> missing = new ArrayList<>();
        for (Path p : sources()) {
            String text = Files.readString(p), name = p.getFileName().toString().replace(".java", "");
            boolean plays = text.contains("playSound(") || text.contains("playLocalSound(") || text.contains("ClientboundSoundPacket(");
            if (plays && !list.contains("`" + name + "`") && !list.contains("`" + name + ".")) missing.add(name);
        }
        assertEquals(List.of(), missing, "add these to " + LIST);
    }
}
