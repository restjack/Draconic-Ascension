package dev.restjack.draconicascension.compat;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DA must load without Jade, CC: Tweaked, FTB Teams / Chunks or Curios. Their classes may only be named in the files
 * that load only when the mod is there (Jade plugins, computer glue behind an isLoaded check, FTB inner Impl classes).
 * Mystical Agriculture and AgriTech are covered by chaoscrop/SoftDependencyTest.
 */
class OptionalModsTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Pattern JADE = Pattern.compile("snownee\\.jade");
    private static final Pattern CC = Pattern.compile("dan200\\.computercraft");
    private static final Pattern FTB = Pattern.compile("dev\\.ftb\\.");
    private static final Pattern CURIOS = Pattern.compile("top\\.theillusivec4");
    private static final Pattern PERIPHERAL = Pattern.compile("\\bPeripheral[A-Z]\\w*");
    private static final Pattern JADE_CLASS = Pattern.compile("\\b(DAJade\\w*|RiftJade|ChargeJade|SensorJade)\\b");

    private record Src(String rel, String code) {}

    /** Every main source file with its comments removed (comments may name anything). */
    private static List<Src> sources() throws IOException {
        List<Src> out = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String text = Files.readString(p).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
                out.add(new Src(SRC.relativize(p).toString().replace('\\', '/'), text));
            }
        }
        return out;
    }

    private static boolean isJadeFile(String rel) {
        return rel.matches("compat/DAJade\\w*\\.java") || rel.equals("rift/compat/RiftJade.java")
                || rel.equals("riftcharge/ChargeJade.java") || rel.equals("sensor/SensorJade.java");
    }

    private static boolean isComputerFile(String rel) {
        return rel.equals("compat/DAComputers.java") || rel.matches("\\w+/Peripheral\\w*\\.java");
    }

    @Test
    void jadeOnlyInJadePlugins() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Src s : sources()) {
            if (isJadeFile(s.rel())) continue;
            if (JADE.matcher(s.code()).find()) bad.add(s.rel() + " names Jade");
            if (JADE_CLASS.matcher(s.code()).find()) bad.add(s.rel() + " names a Jade plugin class (Jade loads them itself)");
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void computerCraftOnlyInComputerGlue() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Src s : sources()) {
            if (isComputerFile(s.rel())) continue;
            if (CC.matcher(s.code()).find()) bad.add(s.rel() + " names CC: Tweaked");
            Matcher m = PERIPHERAL.matcher(s.code());
            if (m.find()) bad.add(s.rel() + " names " + m.group() + " (only DAComputers may)");
            int at = -1;
            while ((at = s.code().indexOf("DAComputers.", at + 1)) >= 0) {
                String before = s.code().substring(Math.max(0, at - 200), at);
                if (!before.contains("isLoaded(\"computercraft\")")) bad.add(s.rel() + " calls DAComputers without an isLoaded(\"computercraft\") check");
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void ftbOnlyInsideImplClasses() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Src s : sources()) {
            String code = s.code();
            if (!FTB.matcher(code).find()) continue;
            if (!s.rel().equals("ward/WardFtb.java") && !s.rel().equals("rift/RiftTeams.java")) {
                bad.add(s.rel() + " names FTB");
                continue;
            }
            int impl = code.indexOf("class Impl");
            if (impl < 0) { bad.add(s.rel() + " has no Impl class"); continue; }
            // Imports load nothing; any other use must sit inside Impl (the last part of the file).
            String body = code.replaceAll("(?m)^import [^;]+;", "");
            int bodyImpl = body.indexOf("class Impl");
            if (FTB.matcher(body.substring(0, bodyImpl)).find()) bad.add(s.rel() + " uses FTB outside its Impl class");
            if (!code.contains("isLoaded(\"ftbteams\")")) bad.add(s.rel() + " has no isLoaded(\"ftbteams\") flag");
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    /**
     * Issue #445: the quest chapter is data only. No FTB Quests class is named anywhere, and the one call that copies
     * the chapter sits behind an isLoaded("ftbquests") check, so DA loads the same without FTB Quests.
     */
    @Test
    void ftbQuestsIsNeverNamed() throws IOException {
        List<String> bad = new ArrayList<>();
        int calls = 0;
        for (Src s : sources()) {
            if (Pattern.compile("dev\\.ftb\\.mods\\.ftbquests|dev\\.ftb\\.quests").matcher(s.code()).find()) bad.add(s.rel() + " names FTB Quests");
            int at = -1;
            while ((at = s.code().indexOf("Installer.installQuestChapter(", at + 1)) >= 0) {
                calls++;
                String line = s.code().substring(at, s.code().indexOf(';', at));
                if (!line.contains("isLoaded(\"ftbquests\")")) bad.add(s.rel() + " copies the quest chapter without an isLoaded(\"ftbquests\") check");
            }
        }
        assertEquals(1, calls, "the quest chapter copy is called once, from the mod constructor");
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void curiosIsNeverNamed() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Src s : sources()) if (CURIOS.matcher(s.code()).find()) bad.add(s.rel() + " names Curios (go through DE's EquipmentManager)");
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }
}
