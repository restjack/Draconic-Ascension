package dev.restjack.draconicascension.drakegear;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** #606: a worn chestpiece does not count itself, and DA's Curios files only use slots Curios names and draws. */
class BodyCurioRuleTest {

    @Test
    void theCheckedStackIsNotAnotherChestpiece() {
        Object worn = new Object(), second = new Object();
        Predicate<Object> anyChestpiece = o -> true;
        Predicate<Object> other = BodyCurioRule.otherThan(worn, anyChestpiece);
        assertFalse(other.test(worn), "the stack Curios re-checks on join must not block itself");
        assertTrue(other.test(second), "a second chestpiece still blocks");
        assertFalse(BodyCurioRule.otherThan(worn, o -> false).test(second));
    }

    @Test
    void onlyTheBodySlotAndOnlyOneChestpiece() {
        assertTrue(BodyCurioRule.canWear("body", false, false));
        assertFalse(BodyCurioRule.canWear("curio", false, false));
        assertFalse(BodyCurioRule.canWear("body", true, false));
        assertFalse(BodyCurioRule.canWear("body", false, true));
        assertFalse(BodyCurioRule.canWear(null, false, false));
    }

    /** Curios' built-in slots: each has a curios.identifier.* name and a curios:slot/empty_*_slot icon in Curios itself. */
    private static final Set<String> CURIOS_PRESETS = Set.of("back", "belt", "body", "bracelet", "charm", "curio", "feet",
            "hands", "head", "necklace", "ring");

    private static Path dir(String path) throws Exception {
        URL url = BodyCurioRuleTest.class.getClassLoader().getResource(path);
        return url == null ? null : Path.of(url.toURI());
    }

    private static List<Path> jsons(Path dir) throws IOException {
        if (dir == null || !Files.isDirectory(dir)) return List.of();
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.toString().endsWith(".json")).toList();
        }
    }

    @Test
    void entitySlotsAreCuriosOwnSlots() throws Exception {
        List<Path> files = jsons(dir("data/draconicascension/curios/entities"));
        assertFalse(files.isEmpty(), "DA's Curios entity files");
        Pattern slots = Pattern.compile("\"slots\"\\s*:\\s*\\[([^\\]]*)]");
        for (Path f : files) {
            Matcher m = slots.matcher(Files.readString(f, StandardCharsets.UTF_8));
            assertTrue(m.find(), "slots list in " + f.getFileName());
            Matcher id = Pattern.compile("\"([^\"]+)\"").matcher(m.group(1));
            while (id.find()) {
                assertTrue(CURIOS_PRESETS.contains(id.group(1)), f.getFileName() + " names slot " + id.group(1)
                        + ", which is not a Curios built-in slot: add it under curios/slots with a lang key and an icon");
            }
        }
    }

    /** A slot type DA defines itself needs its own name and icon, or Curios shows a capitalised id and a missing texture. */
    @Test
    void ownSlotTypesHaveNameAndIcon() throws Exception {
        String lang = new String(BodyCurioRuleTest.class.getClassLoader()
                .getResourceAsStream("assets/draconicascension/lang/en_us.json").readAllBytes(), StandardCharsets.UTF_8);
        for (Path f : jsons(dir("data/draconicascension/curios/slots"))) {
            String id = f.getFileName().toString().replace(".json", "");
            if (CURIOS_PRESETS.contains(id)) continue;
            assertTrue(lang.contains("\"curios.identifier." + id + "\""), "lang curios.identifier." + id);
            Matcher icon = Pattern.compile("\"icon\"\\s*:\\s*\"([^:\"]+):([^\"]+)\"").matcher(Files.readString(f));
            assertTrue(icon.find(), "icon in slot " + id);
            assertNotNull(BodyCurioRuleTest.class.getClassLoader()
                    .getResource("assets/" + icon.group(1) + "/textures/" + icon.group(2) + ".png"), "icon texture of slot " + id);
        }
    }
}
