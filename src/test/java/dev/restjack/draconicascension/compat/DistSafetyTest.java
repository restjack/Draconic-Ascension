package dev.restjack.draconicascension.compat;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A dedicated server has no client classes. In these feature packages, only files under {@code client/} may name
 * Minecraft's client code or DA's own client classes; the registration loads those behind {@code Dist.CLIENT}.
 * (BC's {@code SlotGroup} sits in a {@code client} package but is common code, so BC is not checked.)
 */
class DistSafetyTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final List<String> PACKAGES = List.of("generator", "grinder", "celestial", "drakegear", "respawn", "sensor");
    private static final Pattern CLIENT = Pattern.compile("net\\.minecraft\\.client\\.|draconicascension\\.\\w+\\.client\\.|Minecraft\\.getInstance");

    @Test
    void commonCodeNamesNoClientClass() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String pkg : PACKAGES) {
            try (Stream<Path> files = Files.walk(SRC.resolve(pkg))) {
                for (Path p : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                    String rel = SRC.relativize(p).toString().replace('\\', '/');
                    if (rel.contains("/client/")) continue;
                    String code = Files.readString(p).replaceAll("(?s)/\\*.*?\\*/", "").replaceAll("//[^\\n]*", "");
                    if (CLIENT.matcher(code).find()) bad.add(rel);
                }
            }
        }
        assertTrue(bad.isEmpty(), "client code named from common code: " + bad);
    }
}
