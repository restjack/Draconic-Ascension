package dev.restjack.draconicascension.chaoscrop;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * #385: the AgriTech fertilizer mixins. DA must still load without AgriTech (config not required, every mixin
 * {@code @Pseudo}), the config must list every mixin class, and each target class and method must be in the AgriTech jar
 * DA builds against (its inner classes are numbered, so an AgriTech update can move them).
 */
class ChaosFertilizerMixinTest {
    private static final Path MIXINS = Path.of("src/main/java/dev/restjack/draconicascension/chaoscrop/agritech/mixin");
    private static final Path CONFIG = Path.of("src/main/resources/draconicascension.agritech.mixins.json");
    private static final Pattern TARGET = Pattern.compile("targets = \"([^\"]+)\"");
    private static final Pattern METHOD = Pattern.compile("method = \"([^\"(]+)");

    private static JsonObject config() throws IOException {
        return JsonParser.parseString(Files.readString(CONFIG)).getAsJsonObject();
    }

    private static List<Path> mixinFiles() throws IOException {
        try (Stream<Path> s = Files.list(MIXINS)) {
            return s.filter(p -> p.toString().endsWith(".java")).sorted().toList();
        }
    }

    @Test
    void configIsOptionalAndListsEveryMixin() throws IOException {
        JsonObject c = config();
        assertFalse(c.get("required").getAsBoolean(), "DA must load without AgriTech");
        assertEquals("dev.restjack.draconicascension.chaoscrop.agritech.mixin", c.get("package").getAsString());
        TreeSet<String> listed = new TreeSet<>();
        JsonArray a = c.getAsJsonArray("mixins");
        a.forEach(e -> listed.add(e.getAsString()));
        TreeSet<String> files = new TreeSet<>();
        for (Path p : mixinFiles()) files.add(p.getFileName().toString().replace(".java", ""));
        assertEquals(files, listed, "the config lists exactly the classes in the mixin package");
        assertFalse(c.has("client") || c.has("server"), "the fertilizer checks run on both sides");
        String toml = Files.readString(Path.of("src/main/templates/META-INF/neoforge.mods.toml"));
        assertTrue(toml.contains("[[mixins]]") && toml.contains("config=\"draconicascension.agritech.mixins.json\""), "mods.toml declares the config");
    }

    @Test
    void everyMixinIsPseudoAndAsksChaosFertilizer() throws IOException {
        for (Path p : mixinFiles()) {
            String s = Files.readString(p);
            assertTrue(s.contains("@Pseudo"), p + " must be @Pseudo (AgriTech may be missing)");
            assertTrue(TARGET.matcher(s).find(), p + " names its target as a string");
            assertTrue(s.contains("ChaosFertilizer.refusesFor("), p + " asks ChaosFertilizer");
        }
    }

    @Test
    void targetsAreInTheAgriTechJar() throws IOException {
        Path jar = null;
        if (Files.isDirectory(Path.of("libs")))
            try (Stream<Path> s = Files.list(Path.of("libs"))) {
                jar = s.filter(p -> p.getFileName().toString().startsWith("agritechevolved-")).findFirst().orElse(null);
            }
        assumeTrue(jar != null, "no AgriTech jar in libs/");
        List<String> bad = new ArrayList<>();
        try (ZipFile z = new ZipFile(jar.toFile())) {
            for (Path p : mixinFiles()) {
                String s = Files.readString(p);
                Matcher t = TARGET.matcher(s);
                t.find();
                var entry = z.getEntry(t.group(1).replace('.', '/') + ".class");
                if (entry == null) {
                    bad.add(p.getFileName() + ": no class " + t.group(1));
                    continue;
                }
                String bytes = new String(z.getInputStream(entry).readAllBytes(), StandardCharsets.ISO_8859_1);
                Matcher m = METHOD.matcher(s);
                while (m.find()) if (!m.group(1).equals("<init>") && !bytes.contains(m.group(1))) bad.add(p.getFileName() + ": no method " + m.group(1));
                if (s.contains("isValid(") && !bytes.contains("net/neoforged/neoforge/transfer/item/ItemStacksResourceHandler"))
                    bad.add(p.getFileName() + ": " + t.group(1) + " is not the planter inventory any more");
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }
}
