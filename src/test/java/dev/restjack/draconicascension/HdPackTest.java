package dev.restjack.draconicascension;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/**
 * Issue #78: the optional HD resource pack (src/hdpack, zipped next to the jar by Gradle's hdPack task). Checks the
 * pack.mcmeta format, that every HD file replaces a real 16x file at the same path, that every HD texture is exactly
 * {@link #SCALE} times its 16x source in both directions (so strips and sheets keep their layout), and that animated
 * textures carry the same .mcmeta as the 16x one. The textures come from tools/make_hd_pack.py.
 */
class HdPackTest {
    private static final Path PACK = Path.of("src/hdpack");
    private static final Path HD_ASSETS = PACK.resolve("assets");
    private static final Path MOD_ASSETS = Path.of("src/main/resources/assets");

    /** 32x: twice the mod's 16x (tools/hdkit.py PACK_SCALE). */
    private static final int SCALE = 2;
    /**
     * Resource pack format of Minecraft 26.1.2: "pack_version": {"resource_major": 84, "resource_minor": 0} in the
     * 26.1.2 client jar's version.json. Change it together with minecraft_version.
     */
    private static final int RESOURCE_FORMAT = 84;
    private static final String FORMAT_FOR_VERSION = "26.1.2";

    @Test
    void packMcmetaHasTheFormatOfTheSupportedMinecraft() throws IOException {
        Properties gradle = new Properties();
        try (InputStream in = Files.newInputStream(Path.of("gradle.properties"))) {
            gradle.load(in);
        }
        assertEquals(FORMAT_FOR_VERSION, gradle.getProperty("minecraft_version"),
                "minecraft_version changed: look up the new resource pack format in the client jar's version.json "
                        + "and update RESOURCE_FORMAT here and src/hdpack/pack.mcmeta");
        JsonObject pack = JsonParser.parseString(Files.readString(PACK.resolve("pack.mcmeta"), StandardCharsets.UTF_8))
                .getAsJsonObject().getAsJsonObject("pack");
        assertNotNull(pack, "pack.mcmeta needs a \"pack\" object");
        assertFalse(pack.get("description").getAsString().isBlank(), "pack description");
        for (String key : List.of("min_format", "max_format")) {
            assertEquals(RESOURCE_FORMAT, major(pack.get(key)), key + " in src/hdpack/pack.mcmeta");
        }
        if (pack.has("pack_format")) {
            assertEquals(RESOURCE_FORMAT, pack.get("pack_format").getAsInt(), "pack_format");
        }
        BufferedImage icon = ImageIO.read(PACK.resolve("pack.png").toFile());
        assertNotNull(icon, "src/hdpack/pack.png");
        assertEquals(icon.getWidth(), icon.getHeight(), "pack.png is square");
    }

    @Test
    void everyHdFileHasA16xSource() throws IOException {
        List<String> bad = new ArrayList<>();
        List<Path> files = hdFiles();
        assertFalse(files.isEmpty(), "the HD pack has no textures; run tools/make_hd_pack.py");
        for (Path hd : files) {
            String rel = HD_ASSETS.relativize(hd).toString().replace('\\', '/');
            if (!rel.matches("draconicascension/textures/.+\\.(png|png\\.mcmeta)")) {
                bad.add(rel + ": the pack only replaces DA textures (and their animation files)");
            } else if (!Files.exists(MOD_ASSETS.resolve(rel))) {
                bad.add(rel + ": no 16x texture at the same path in src/main/resources/assets");
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void hdTexturesAreExactMultiplesOfTheirSource() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path hd : hdFiles()) {
            String rel = HD_ASSETS.relativize(hd).toString().replace('\\', '/');
            Path src = MOD_ASSETS.resolve(rel);
            if (!rel.endsWith(".png") || !Files.exists(src)) continue;
            BufferedImage a = ImageIO.read(hd.toFile());
            BufferedImage b = ImageIO.read(src.toFile());
            if (a.getWidth() != b.getWidth() * SCALE || a.getHeight() != b.getHeight() * SCALE) {
                bad.add(rel + ": " + a.getWidth() + "x" + a.getHeight() + ", the 16x one is " + b.getWidth() + "x"
                        + b.getHeight() + " (expected exactly " + SCALE + "x)");
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void animatedTexturesKeepTheirAnimationFile() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Path hd : hdFiles()) {
            String rel = HD_ASSETS.relativize(hd).toString().replace('\\', '/');
            if (!rel.endsWith(".png")) continue;
            Path srcMeta = MOD_ASSETS.resolve(rel + ".mcmeta");
            Path hdMeta = HD_ASSETS.resolve(rel + ".mcmeta");
            if (Files.exists(srcMeta) != Files.exists(hdMeta)) {
                bad.add(rel + ".mcmeta: " + (Files.exists(srcMeta) ? "missing in the pack" : "the 16x texture has none"));
            } else if (Files.exists(srcMeta) && !JsonParser.parseString(Files.readString(srcMeta))
                    .equals(JsonParser.parseString(Files.readString(hdMeta)))) {
                bad.add(rel + ".mcmeta: differs from the 16x one (frame times and order must match)");
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    private static int major(JsonElement e) {
        assertNotNull(e, "format missing");
        return e.isJsonArray() ? e.getAsJsonArray().get(0).getAsInt() : e.getAsInt();
    }

    private static List<Path> hdFiles() throws IOException {
        try (Stream<Path> s = Files.walk(HD_ASSETS)) {
            return s.filter(Files::isRegularFile).sorted().toList();
        }
    }
}
