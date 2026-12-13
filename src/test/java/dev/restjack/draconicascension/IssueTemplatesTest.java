package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * #454: GitHub issue forms. The bug and idea forms exist with their labels and unique field ids, the bug form asks
 * for {@code /da report}, the log and the versions, and the README and the Mods list issue link point to the forms.
 * A light check without a YAML parser (none on the test classpath); GitHub's own schema is stricter.
 */
class IssueTemplatesTest {
    private static final Path DIR = Path.of(".github/ISSUE_TEMPLATE");
    private static final String CHOOSE = "https://github.com/restjack/Draconic-Ascension/issues/new/choose";
    private static final Pattern ID = Pattern.compile("(?m)^    id: (\\S+)$");
    private static final Pattern TYPE = Pattern.compile("(?m)^  - type: (\\S+)$");
    private static final Set<String> TYPES = Set.of("markdown", "textarea", "input", "dropdown", "checkboxes");

    private static String form(String file, String label) throws IOException {
        String yml = Files.readString(DIR.resolve(file));
        assertFalse(yml.contains("\t"), file + ": YAML must not use tabs");
        for (String key : new String[] {"name: ", "description: ", "body:"})
            assertTrue(yml.contains("\n" + key), file + " is missing " + key.strip());
        assertTrue(yml.contains("\nlabels: [\"" + label + "\"]"), file + " must be labelled " + label);
        Set<String> ids = new HashSet<>();
        for (Matcher m = ID.matcher(yml); m.find(); )
            assertTrue(m.group(1).matches("[A-Za-z0-9_-]+") && ids.add(m.group(1)), file + ": bad or repeated id " + m.group(1));
        int fields = 0;
        for (Matcher m = TYPE.matcher(yml); m.find(); ) {
            assertTrue(TYPES.contains(m.group(1)), file + ": unknown field type " + m.group(1));
            if (!m.group(1).equals("markdown")) fields++;
        }
        assertEquals(fields, ids.size(), file + ": every field but markdown needs an id");
        return yml;
    }

    @Test
    void bugFormAsksForWhatWeNeed() throws IOException {
        String yml = form("bug_report.yml", "bug");
        for (String id : List.of("searched", "da-version", "de-version", "bc-ccl-versions", "neoforge-version", "side",
                "other-mods", "steps", "expected", "actual", "da-report", "log", "screenshots"))
            assertTrue(yml.contains("\n    id: " + id + "\n"), "bug form lacks " + id);
        assertTrue(yml.contains("`/da report`") && yml.contains("latest.log") && yml.contains("-dev+"), "bug form must explain /da report, the log and dev versions");
    }

    @Test
    void featureFormAsksWhatAndWhy() throws IOException {
        String yml = form("feature_request.yml", "enhancement");
        for (String id : List.of("what", "why", "alternatives", "mockup"))
            assertTrue(yml.contains("\n    id: " + id + "\n"), "feature form lacks " + id);
    }

    @Test
    void chooserAndLinksPointToTheForms() throws IOException {
        String config = Files.readString(DIR.resolve("config.yml"));
        assertTrue(config.contains("\nblank_issues_enabled: false\n") && config.contains("\ncontact_links:\n"), "config.yml shape");
        assertTrue(Files.readString(Path.of("README.md")).contains(CHOOSE), "README must link the issue forms");
        assertTrue(Files.readString(Path.of("src/main/templates/META-INF/neoforge.mods.toml")).contains("\nissueTrackerURL=\"" + CHOOSE + "\""),
                "the Mods list issue link must open the issue forms");
    }
}
