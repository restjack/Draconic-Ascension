package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;

/**
 * #464: every build is a dev build ({@code mod_version-dev+<short commit>}, plus {@code .dirty} for changes not yet
 * committed, {@code -dev+unknown} without git); only {@code -Prelease} gives the plain number. The build passes the
 * version it computed; this checks its shape and that the mods.toml the jar ships (Mods list, /da report) has it.
 * The rule itself, for fixed inputs, is tested by the checkVersionScheme Gradle task.
 */
class ModVersionTest {
    @Test
    void buildVersionFollowsTheDevRule() throws IOException {
        String version = System.getProperty("draconicascension.version");
        assertNotNull(version, "build.gradle passes draconicascension.version to the tests");
        Properties props = new Properties();
        try (Reader r = Files.newBufferedReader(Path.of("gradle.properties"))) {
            props.load(r);
        }
        String base = props.getProperty("mod_version");
        assertTrue(base.matches("\\d+\\.\\d+\\.\\d+"), "mod_version is a plain release number: " + base);
        if (Boolean.getBoolean("draconicascension.release"))
            assertEquals(base, version, "-Prelease builds the plain number");
        else
            assertTrue(version.matches(java.util.regex.Pattern.quote(base) + "-dev\\+([0-9a-f]{7,}|unknown)(\\.dirty)?"),
                    "a build without -Prelease is a dev build: " + version);
    }

    @Test
    void modsTomlShowsTheBuildVersion() throws IOException {
        String version = System.getProperty("draconicascension.version");
        String toml;
        try (InputStream in = ModVersionTest.class.getResourceAsStream("/META-INF/neoforge.mods.toml")) {
            assertNotNull(in, "generated mods.toml on the test classpath");
            toml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertTrue(toml.contains("\nversion=\"" + version + "\""), "mods.toml version is " + version);
    }
}
