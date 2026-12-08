package dev.restjack.draconicascension.ui;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    /** #80: the Crystal Weave plays its chime through UiSounds.weave, with a repeat gap (a held binder click is one chime). */
    @Test
    void weaveChimeGoesThroughUiSounds() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path p : sources()) {
            if (!p.getParent().endsWith(Path.of("draconicascension", "weave"))) continue;
            String text = Files.readString(p);
            if (text.contains("playSound(") || text.contains("SoundEvents.")) bad.add(p.getFileName() + ": plays a sound itself (use UiSounds.weave)");
        }
        assertEquals(List.of(), bad);
        String tile = Files.readString(SRC.resolve("dev/restjack/draconicascension/weave/WeaveTile.java"));
        assertTrue(tile.contains("UiSounds.weave(") && tile.contains("UiSounds.WEAVE_GAP_TICKS"), "WeaveTile: chime through UiSounds with its gap");
        assertTrue(UiSounds.WEAVE_VOLUME <= 0.5F, "the Weave chime stays soft");
        // constants only (UiSounds itself needs Minecraft): a held right-click repeats every 4 ticks
        assertTrue(UiSounds.WEAVE_GAP_TICKS > 4 && UiSounds.WEAVE_GAP_TICKS <= 20, "the gap covers a held click, not a real second click");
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
