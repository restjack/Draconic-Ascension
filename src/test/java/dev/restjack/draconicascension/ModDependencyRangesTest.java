package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;
import org.junit.jupiter.api.Test;

/**
 * #455: the mods.toml template asks for the Minecraft, NeoForge, Draconic Evolution, Brandon's Core and CodeChicken
 * Lib versions DA is built and tested with, so a wrong version stops at start with a clear message instead of a crash.
 * The ranges are checked with Maven's version ordering, the one NeoForge uses for versionRange.
 */
class ModDependencyRangesTest {
    private static final Path TEMPLATE = Path.of("src/main/templates/META-INF/neoforge.mods.toml");

    /** mod id in the toml, gradle.properties key of its range, the version built with, older versions to refuse. */
    private record Dep(String modId, String rangeKey, String versionKey, List<String> older) {}

    private static final List<Dep> DEPS = List.of(
            new Dep("minecraft", "minecraft_version_range", "minecraft_version", List.of("26.1.1", "26.1")),
            new Dep("neoforge", "neo_version_range", "neo_version", List.of("26.1.2.125", "26.1.1.200")),
            new Dep("draconicevolution", "de_version_range", "de_version",
                    List.of("3.1.4-unofficial-1.49", "3.1.4-unofficial-1.48", "3.1.4-unofficial-1.47", "3.1.4-unofficial-1.46", "3.1.4-unofficial-1.45", "3.1.4-unofficial-1.43", "3.1.4", "3.1.3")),
            new Dep("brandonscore", "bc_version_range", "bc_version",
                    List.of("3.2.1+26.1.2-port.6", "3.2.1+26.1.2-port.1", "3.2.1", "3.2.0+26.1.2-port.9")),
            new Dep("codechickenlib", "ccl_version_range", "ccl_version",
                    List.of("4.7.0+26.1.2-port.2", "4.7.0+26.1.2-port.1", "4.7.0")));

    private static Properties props() throws IOException {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(Path.of("gradle.properties"))) {
            p.load(r);
        }
        return p;
    }

    /** The versionRange of the required dependency on {@code modId}, as written in the template. */
    private static String templateRange(String toml, String modId) {
        Matcher m = Pattern.compile("\\[\\[dependencies\\.\\$\\{mod_id}]]\\s*modId=\"" + Pattern.quote(modId)
                + "\"\\s*type=\"required\"\\s*versionRange=\"([^\"]*)\"").matcher(toml);
        assertTrue(m.find(), "mods.toml template has no required dependency on " + modId + " with a versionRange");
        return m.group(1);
    }

    @Test
    void everyDependencyIsRequiredWithItsPropertyRange() throws IOException {
        String toml = Files.readString(TEMPLATE);
        for (Dep d : DEPS)
            assertEquals("${" + d.rangeKey + "}", templateRange(toml, d.modId), d.modId + " range must come from gradle.properties");
    }

    @Test
    void rangesAcceptBuiltVersionsAndRefuseOlderOnes() throws IOException, InvalidVersionSpecificationException {
        Properties p = props();
        for (Dep d : DEPS) {
            String spec = p.getProperty(d.rangeKey), built = p.getProperty(d.versionKey);
            assertNotNull(spec, "gradle.properties lacks " + d.rangeKey);
            assertNotNull(built, "gradle.properties lacks " + d.versionKey);
            VersionRange range = VersionRange.createFromVersionSpec(spec);
            assertTrue(range.containsVersion(new DefaultArtifactVersion(built)), d.modId + " " + spec + " refuses the built " + built);
            for (String old : d.older)
                assertFalse(range.containsVersion(new DefaultArtifactVersion(old)), d.modId + " " + spec + " accepts the older " + old);
        }
    }

    /** Lower bound only: newer fork builds (and two-digit ports) still load. */
    @Test
    void forkRangesAcceptNewerBuilds() throws IOException, InvalidVersionSpecificationException {
        Properties p = props();
        String[][] newer = {
                {"de_version_range", "3.1.4-unofficial-1.51", "3.1.4-unofficial-2.0"},
                {"bc_version_range", "3.2.1+26.1.2-port.8", "3.2.1+26.1.2-port.10", "3.2.2+26.1.2-port.1"},
                {"ccl_version_range", "4.7.0+26.1.2-port.4", "4.7.0+26.1.2-port.10", "4.7.1+26.1.2-port.1"}};
        for (String[] row : newer) {
            VersionRange range = VersionRange.createFromVersionSpec(p.getProperty(row[0]));
            for (int i = 1; i < row.length; i++)
                assertTrue(range.containsVersion(new DefaultArtifactVersion(row[i])), row[0] + " refuses the newer " + row[i]);
        }
    }

    /** The versions in gradle.properties are the jars in libs/ (when libs/ is there; it is never committed). */
    @Test
    void versionsMatchLibsJars() throws IOException {
        Path libs = Path.of("libs");
        if (!Files.isDirectory(libs)) return;
        Properties p = props();
        String[][] jars = {
                {"Draconic-Evolution-26.1.2-", "de_version"},
                {"BrandonsCore-", "bc_version"},
                {"codechickenlib-", "ccl_version"}};
        List<String> names;
        try (var s = Files.list(libs)) {
            names = s.map(f -> f.getFileName().toString()).toList();
        }
        for (String[] j : jars) {
            String expected = j[0] + p.getProperty(j[1]) + ".jar";
            if (names.stream().anyMatch(n -> n.startsWith(j[0])))
                assertTrue(names.contains(expected), "libs/ has no " + expected + "; update " + j[1] + " in gradle.properties");
        }
    }
}
