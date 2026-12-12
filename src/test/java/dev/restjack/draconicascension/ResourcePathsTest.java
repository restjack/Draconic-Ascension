package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Issue #413: every file under assets/ and data/ must have a valid resource path (lowercase namespace and path, the
 * same rule as Minecraft's ResourceLocation). Minecraft skips any other file and logs "Invalid path in datapack" on
 * every launch, as it did for the upper-case Roboto licence files (now in META-INF/licenses).
 */
class ResourcePathsTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH = Pattern.compile("[a-z0-9/._-]+");

    @Test
    void assetAndDataPathsAreValidResourcePaths() throws IOException {
        List<String> bad = new ArrayList<>();
        int checked = 0;
        for (String root : List.of("assets", "data")) {
            Path dir = RESOURCES.resolve(root);
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path file : files.filter(Files::isRegularFile).toList()) {
                    checked++;
                    String rel = dir.relativize(file).toString().replace('\\', '/');
                    int slash = rel.indexOf('/');
                    if (slash < 0 || !NAMESPACE.matcher(rel.substring(0, slash)).matches()
                            || !PATH.matcher(rel.substring(slash + 1)).matches()) {
                        bad.add(root + "/" + rel);
                    }
                }
            }
        }
        assertTrue(checked > 100, "found only " + checked + " files; wrong working folder?");
        assertTrue(bad.isEmpty(), "Not valid lowercase resource paths (Minecraft ignores them with a warning):\n  "
                + String.join("\n  ", bad));
    }
}
