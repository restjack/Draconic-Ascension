package dev.restjack.draconicascension;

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
 * #134: every class that adds to a shared config builder is loaded by {@link ConfigFiles} before that file is built
 * (a class missing there would add its options after the build, and they would never load), and no config class builds
 * a file of its own any more (except the Crystal Weave and start-up files).
 */
class ConfigFilesTest {
    private static final Path SRC = Path.of("src/main/java");
    private static final Pattern USE = Pattern.compile("ConfigBuilders\\.(COMMON|SERVER|CLIENT)");

    @Test
    void everyBuilderUserIsListed() throws IOException {
        String files = Files.readString(SRC.resolve("dev/restjack/draconicascension/ConfigFiles.java"));
        List<String> missing = new ArrayList<>(), ownSpec = new ArrayList<>();
        int users = 0;
        try (Stream<Path> all = Files.walk(SRC)) {
            for (Path p : all.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String text = Files.readString(p);
                String name = p.getFileName().toString().replace(".java", "");
                if (name.equals("ConfigFiles") || name.equals("ConfigBuilders")) continue;
                Matcher m = USE.matcher(text);
                if (m.find()) {
                    users++;
                    String type = m.group(1);
                    int start = files.indexOf("ModConfigSpec " + type + " = build(");
                    int end = files.indexOf(");", start);
                    String list = files.substring(start, end);
                    if (!list.matches("(?s).*\\b" + name + "\\.class.*")) missing.add(name + " (" + type + ")");
                }
                if (text.contains("new ModConfigSpec.Builder()") && !name.equals("WeaveConfig") && !name.equals("Installer"))
                    ownSpec.add(name);
            }
        }
        assertTrue(users >= 19, "only " + users + " config classes found: the pattern no longer matches the code");
        assertTrue(missing.isEmpty(), "add these to ConfigFiles: " + missing);
        assertTrue(ownSpec.isEmpty(), "these build their own config file; add a section to ConfigBuilders instead (#134): " + ownSpec);
    }
}
