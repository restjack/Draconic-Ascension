package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import org.junit.jupiter.api.Test;

/**
 * #442: the Mods list shows the issue tracker, website, credits and update check. The mods.toml template has all four
 * keys, and the update file it points at ({@code update.json} at the repo root) lists a released version for the
 * current Minecraft version.
 */
class ModMetadataTest {
    private static final Path TEMPLATE = Path.of("src/main/templates/META-INF/neoforge.mods.toml");
    private static final Path UPDATE = Path.of("update.json");

    @Test
    void templateHasMetadataLinks() throws IOException {
        String toml = Files.readString(TEMPLATE);
        for (String key : new String[] {"issueTrackerURL", "displayURL", "credits"})
            assertTrue(toml.contains("\n" + key + "=\""), "mods.toml template is missing " + key);
        assertTrue(toml.contains("\nupdateJSONURL=\"https://raw.githubusercontent.com/restjack/Draconic-Ascension/main/update.json\""),
                "updateJSONURL must point at update.json on main");
    }

    @Test
    void updateJsonListsReleasedVersion() throws IOException {
        Properties props = new Properties();
        try (Reader r = Files.newBufferedReader(Path.of("gradle.properties"))) {
            props.load(r);
        }
        String mc = props.getProperty("minecraft_version");
        JsonObject json = JsonParser.parseString(Files.readString(UPDATE)).getAsJsonObject();
        assertTrue(json.has("homepage") && !json.get("homepage").getAsString().isBlank(), "update.json needs a homepage");
        JsonObject promos = json.getAsJsonObject("promos");
        assertNotNull(promos, "update.json needs promos");
        String changelog = Files.readString(Path.of("CHANGELOG.md"));
        for (String kind : new String[] {"-latest", "-recommended"}) {
            assertTrue(promos.has(mc + kind), "update.json promos lack " + mc + kind);
            String version = promos.get(mc + kind).getAsString();
            assertTrue(changelog.contains("\n## [" + version + "]"), "update.json lists " + version + ", not released in CHANGELOG.md");
            assertTrue(json.has(mc) && json.getAsJsonObject(mc).has(version), "update.json has no changelog entry for " + version);
        }
    }
}
