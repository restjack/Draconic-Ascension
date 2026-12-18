package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * #552: what the release jar says about itself. The Mods list description is a plain description of the mod (no server
 * or pack name), and build.gradle packs LICENSE.md into META-INF and fills the manifest. The built jar itself is checked
 * by the Gradle task checkJarMetadata (finalizes jar, every build).
 */
class JarMetadataTest {
    private static final Pattern DESCRIPTION = Pattern.compile("\ndescription='''(.*?)'''", Pattern.DOTALL);

    @Test
    void descriptionNamesNoServer() throws IOException {
        String toml;
        try (InputStream in = JarMetadataTest.class.getResourceAsStream("/META-INF/neoforge.mods.toml")) {
            assertNotNull(in, "generated mods.toml on the test classpath");
            toml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        Matcher m = DESCRIPTION.matcher(toml);
        assertTrue(m.find(), "mods.toml has a description");
        String d = m.group(1);
        assertTrue(d.startsWith("An unofficial add-on for Draconic Evolution"), d);
        assertFalse(Pattern.compile("(?i)\\bserver\\b|\\bFTB\\b|\\bour\\b").matcher(d).find(), "description names a server or pack: " + d);
        assertTrue(toml.contains("see LICENSE.md"), "mods.toml points at LICENSE.md");
    }

    @Test
    void buildPacksLicenceAndManifest() throws IOException {
        assertTrue(Files.isRegularFile(Path.of("LICENSE.md")));
        String gradle = Files.readString(Path.of("build.gradle"));
        assertTrue(gradle.contains("from(rootProject.file('LICENSE.md')) { into 'META-INF' }"), "jar packs LICENSE.md into META-INF");
        for (String key : new String[] {"Specification-Title", "Specification-Vendor", "Specification-Version",
                "Implementation-Title", "Implementation-Version", "Implementation-Vendor"})
            assertTrue(gradle.contains("'" + key + "'"), "jar manifest sets " + key);
        assertTrue(gradle.contains("tasks.named('build') { dependsOn checkJarMetadata }"), "every build checks the jar");
    }
}
