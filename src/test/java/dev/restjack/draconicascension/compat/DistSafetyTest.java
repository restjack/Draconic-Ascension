package dev.restjack.draconicascension.compat;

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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Dedicated-server safety of the five job-23 features (Compact Generator, Chaos Summoning Crystal, Celestial
 * Manipulator, Mob Grinder, Drake gear), checked from the source because nothing here can start a real server.
 * <ul>
 *   <li>A dedicated server has no client classes. In these packages (and their Jade providers) only files under
 *       {@code client/} may name Minecraft's client code or DA's own client classes. (BC's {@code SlotGroup} sits in a
 *       {@code client} package but is common code, so BC is not checked.)</li>
 *   <li>Those {@code client/} classes are only registered inside the mod's {@code Dist.CLIENT} block.</li>
 *   <li>Each feature's numbers are a SERVER config (NeoForge sends it to every player, so tooltips, screens and the
 *       client's mining-speed guess use the server's numbers), and none of them registers a COMMON or CLIENT one.</li>
 *   <li>JEI's info pages are fixed text, not the server's config: any OP number on the five pages says "by default".</li>
 * </ul>
 */
class DistSafetyTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final List<String> PACKAGES = List.of("generator", "grinder", "celestial", "drakegear", "respawn", "sensor");
    private static final List<String> JADE = List.of("DAJadeGenerator.java", "DAJadeGrinder.java", "DAJadeCelestial.java", "DAJadeSummoning.java");
    private static final Pattern CLIENT = Pattern.compile("net\\.minecraft\\.client\\.|draconicascension\\.\\w+\\.client\\.|Minecraft\\.getInstance");
    /** Package -> the file that adds its options to the server config (#134: one server file, ConfigBuilders.SERVER). */
    private static final Map<String, String> CONFIG_OWNER = Map.of(
            "generator", "generator/GeneratorConfig.java",
            "grinder", "grinder/GrinderConfig.java",
            "celestial", "celestial/CelestialConfig.java",
            "drakegear", "drakegear/DrakeConfig.java",
            "respawn", "respawn/GuardianRespawn.java",
            "sensor", "sensor/SensorConfig.java");
    private static final List<String> JEI_FAMILIES = List.of("compact_generator", "mob_grinder", "celestial_manipulator",
            "chaos_summoning_crystal", "drake_gear");

    private static String code(Path p) throws IOException {
        return Files.readString(p).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
    }

    @Test
    void commonCodeNamesNoClientClass() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String pkg : PACKAGES) {
            try (Stream<Path> files = Files.walk(SRC.resolve(pkg))) {
                for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                    String rel = SRC.relativize(p).toString().replace('\\', '/');
                    if (rel.contains("/client/")) continue;
                    if (CLIENT.matcher(code(p)).find()) bad.add(rel);
                }
            }
        }
        for (String f : JADE) if (CLIENT.matcher(code(SRC.resolve("compat").resolve(f))).find()) bad.add("compat/" + f);
        assertTrue(bad.isEmpty(), "client code named from common code: " + bad);
    }

    @Test
    void clientClassesRegisteredOnlyOnTheClient() throws IOException {
        String main = code(SRC.resolve("DraconicAscension.java"));
        int open = main.indexOf("if (FMLEnvironment.getDist() == Dist.CLIENT) {");
        assertTrue(open >= 0, "no Dist.CLIENT block in DraconicAscension");
        int depth = 0, close = -1;
        for (int i = main.indexOf('{', open); i < main.length(); i++) {
            char c = main.charAt(i);
            if (c == '{') depth++;
            else if (c == '}' && --depth == 0) {
                close = i;
                break;
            }
        }
        assertTrue(close > open, "Dist.CLIENT block not closed");
        for (String pkg : PACKAGES) {
            Matcher m = Pattern.compile("draconicascension\\." + pkg + "\\.client\\.").matcher(main);
            while (m.find())
                assertTrue(m.start() > open && m.start() < close, pkg + ".client named outside the Dist.CLIENT block");
        }
    }

    @Test
    void numbersAreServerConfigs() throws IOException {
        Pattern any = Pattern.compile("registerConfig\\(|ConfigBuilders\\.(\\w+)");
        for (String pkg : PACKAGES) {
            int server = 0;
            try (Stream<Path> files = Files.walk(SRC.resolve(pkg))) {
                for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                    Matcher m = any.matcher(code(p));
                    while (m.find()) {
                        assertEquals("SERVER", m.group(1), SRC.relativize(p) + " registers its own config or adds to a non-server one");
                        server++;
                    }
                }
            }
            assertEquals(1, server, pkg + ": one SERVER config section expected");
            assertTrue(code(SRC.resolve(CONFIG_OWNER.get(pkg))).contains("ConfigBuilders.SERVER"), pkg + " config owner");
        }
    }

    @Test
    void jeiInfoNumbersSayDefault() throws IOException {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        Pattern op = Pattern.compile("\\d[\\d,.]*\\s*[MK]?\\s*OP");
        for (String family : JEI_FAMILIES) {
            Matcher m = Pattern.compile("\"jei\\.draconicascension\\.info\\." + family + "\":\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(lang);
            assertTrue(m.find(), "no JEI info for " + family);
            String text = m.group(1);
            if (op.matcher(text).find()) assertTrue(text.contains("by default"), family + ": JEI shows OP numbers without \"by default\"");
            assertFalse(m.find(), "two JEI info lines for " + family);
        }
    }
}
