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
 * Issue #78: the optional HD resource packs, 32x (src/hdpack) and 64x (src/hdpack64), zipped next to the jar by
 * Gradle's hdPack / hdPack64 tasks. For each pack: the pack.mcmeta format, that every HD file replaces a real 16x file
 * at the same path, that every HD texture is exactly the pack's scale times its 16x source in both directions (so strips
 * and sheets keep their layout), that animated textures keep their frame count and carry the 16x .mcmeta (a frame
 * width / height scaled), that every 16x block texture (textures/block/**, the decorative ones too) is in both packs
 * (exceptions only through {@link #NOT_IN_PACK}, empty since the finish slice), and that block textures keep hard alpha
 * where the 16x ones have it (the game picks the render layer from it). The textures come from tools/make_hd_pack.py.
 */
class HdPackTest {
    /** A pack source folder and its scale over the mod's 16x (tools/hdkit.py PACK_SCALES / pack_dir). */
    private record Pack(Path dir, int scale) {
        Path assets() {
            return dir.resolve("assets");
        }

        String name() {
            return dir + " (" + 16 * scale + "x)";
        }
    }

    private static final List<Pack> PACKS = List.of(new Pack(Path.of("src/hdpack"), 2), new Pack(Path.of("src/hdpack64"), 4));
    private static final Path MOD_ASSETS = Path.of("src/main/resources/assets");
    private static final String DECO = "draconicascension/textures/block/deco/";
    private static final String BLOCK = "draconicascension/textures/block/";
    /**
     * 16x block textures allowed to stay out of the HD packs, as paths under textures/block/, each with the reason it
     * cannot be drawn at HD. Empty: every DA block texture has a script drawer (tools/make_hd_pack.py lists them).
     */
    private static final List<String> NOT_IN_PACK = List.of();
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
                        + "and update RESOURCE_FORMAT here and src/hdpack/pack.mcmeta (make_hd_pack.py copies it)");
        for (Pack p : PACKS) {
            JsonObject pack = JsonParser.parseString(Files.readString(p.dir().resolve("pack.mcmeta"), StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonObject("pack");
            assertNotNull(pack, p.name() + ": pack.mcmeta needs a \"pack\" object");
            String description = pack.get("description").getAsString();
            assertTrue(description.contains(16 * p.scale() + "x"), p.name() + ": the description names the size");
            for (String key : List.of("min_format", "max_format")) {
                assertEquals(RESOURCE_FORMAT, major(pack.get(key)), key + " in " + p.dir() + "/pack.mcmeta");
            }
            if (pack.has("pack_format")) {
                assertEquals(RESOURCE_FORMAT, pack.get("pack_format").getAsInt(), "pack_format");
            }
            BufferedImage icon = ImageIO.read(p.dir().resolve("pack.png").toFile());
            assertNotNull(icon, p.dir() + "/pack.png");
            assertEquals(icon.getWidth(), icon.getHeight(), "pack.png is square");
        }
    }

    @Test
    void everyHdFileHasA16xSource() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Pack p : PACKS) {
            List<Path> files = hdFiles(p);
            assertFalse(files.isEmpty(), p.name() + " has no textures; run tools/make_hd_pack.py");
            for (Path hd : files) {
                String rel = rel(p, hd);
                if (!rel.matches("draconicascension/textures/.+\\.(png|png\\.mcmeta)")) {
                    bad.add(p.name() + " " + rel + ": the pack only replaces DA textures (and their animation files)");
                } else if (!Files.exists(MOD_ASSETS.resolve(rel))) {
                    bad.add(p.name() + " " + rel + ": no 16x texture at the same path in src/main/resources/assets");
                }
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void bothPacksHaveTheSameTextures() throws IOException {
        List<String> a = hdFiles(PACKS.get(0)).stream().map(f -> rel(PACKS.get(0), f)).toList();
        List<String> b = hdFiles(PACKS.get(1)).stream().map(f -> rel(PACKS.get(1), f)).toList();
        assertEquals(a, b, "the 32x and 64x packs must cover the same textures (run tools/make_hd_pack.py)");
    }

    @Test
    void hdTexturesAreExactMultiplesOfTheirSource() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Pack p : PACKS) {
            for (Path hd : hdFiles(p)) {
                String rel = rel(p, hd);
                Path src = MOD_ASSETS.resolve(rel);
                if (!rel.endsWith(".png") || !Files.exists(src)) continue;
                BufferedImage a = ImageIO.read(hd.toFile());
                BufferedImage b = ImageIO.read(src.toFile());
                if (a.getWidth() != b.getWidth() * p.scale() || a.getHeight() != b.getHeight() * p.scale()) {
                    bad.add(p.name() + " " + rel + ": " + a.getWidth() + "x" + a.getHeight() + ", the 16x one is "
                            + b.getWidth() + "x" + b.getHeight() + " (expected exactly " + p.scale() + "x)");
                }
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void animatedTexturesKeepTheirFramesAndAnimationFile() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Pack p : PACKS) {
            int animated = 0;
            for (Path hd : hdFiles(p)) {
                String rel = rel(p, hd);
                if (!rel.endsWith(".png")) continue;
                Path srcMeta = MOD_ASSETS.resolve(rel + ".mcmeta");
                Path hdMeta = p.assets().resolve(rel + ".mcmeta");
                if (Files.exists(srcMeta) != Files.exists(hdMeta)) {
                    bad.add(p.name() + " " + rel + ".mcmeta: "
                            + (Files.exists(srcMeta) ? "missing in the pack" : "the 16x texture has none"));
                    continue;
                }
                if (!Files.exists(srcMeta)) continue;
                animated++;
                JsonObject want = JsonParser.parseString(Files.readString(srcMeta)).getAsJsonObject();
                JsonObject anim = want.getAsJsonObject("animation");
                for (String k : List.of("width", "height")) {
                    if (anim != null && anim.has(k)) anim.addProperty(k, anim.get(k).getAsInt() * p.scale());
                }
                if (!want.equals(JsonParser.parseString(Files.readString(hdMeta)))) {
                    bad.add(p.name() + " " + rel + ".mcmeta: differs from the 16x one (frame times and order must "
                            + "match; a frame width / height is scaled)");
                }
                BufferedImage a = ImageIO.read(hd.toFile());
                BufferedImage b = ImageIO.read(MOD_ASSETS.resolve(rel).toFile());
                int frameW = anim != null && anim.has("width") ? anim.get("width").getAsInt() : a.getWidth();
                int frameH = anim != null && anim.has("height") ? anim.get("height").getAsInt() : frameW;
                int srcFrameW = frameW / p.scale();
                int srcFrameH = frameH / p.scale();
                int frames = (a.getWidth() / frameW) * (a.getHeight() / frameH);
                int srcFrames = (b.getWidth() / srcFrameW) * (b.getHeight() / srcFrameH);
                if (frames != srcFrames || frames < 2) {
                    bad.add(p.name() + " " + rel + ": " + frames + " frames, the 16x one has " + srcFrames);
                }
            }
            if (animated == 0) {
                bad.add(p.name() + ": no animated texture at all (the deco lamps, veins, trims and rainbow light are)");
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void everyBlockTextureIsInBothPacks() throws IOException {
        List<String> bad = new ArrayList<>();
        List<Path> block;
        try (Stream<Path> s = Files.walk(MOD_ASSETS.resolve(BLOCK))) {
            block = s.filter(f -> f.toString().endsWith(".png")).sorted().toList();
        }
        assertTrue(block.size() > 300, "expected all of DA's block textures, found " + block.size());
        for (String skip : NOT_IN_PACK) {
            assertTrue(Files.exists(MOD_ASSETS.resolve(BLOCK + skip)), "NOT_IN_PACK lists a texture that is gone: " + skip);
        }
        for (Pack p : PACKS) {
            for (Path src : block) {
                String rel = MOD_ASSETS.relativize(src).toString().replace('\\', '/');
                if (!NOT_IN_PACK.contains(rel.substring(BLOCK.length())) && !Files.exists(p.assets().resolve(rel))) {
                    bad.add(p.name() + ": no HD " + rel + " (draw it in a tools/ script run by make_hd_pack.py)");
                }
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void everyDecorativeTextureIsInThePack() throws IOException {
        List<String> bad = new ArrayList<>();
        List<Path> deco;
        try (Stream<Path> s = Files.walk(MOD_ASSETS.resolve(DECO))) {
            deco = s.filter(f -> f.toString().endsWith(".png")).sorted().toList();
        }
        assertFalse(deco.isEmpty());
        for (Pack p : PACKS) {
            for (Path src : deco) {
                String rel = MOD_ASSETS.relativize(src).toString().replace('\\', '/');
                if (!Files.exists(p.assets().resolve(rel))) {
                    bad.add(p.name() + ": no HD " + rel + " (run tools/make_hd_pack.py)");
                }
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void blockTexturesKeepHardAlpha() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Pack p : PACKS) {
            for (Path hd : hdFiles(p)) {
                String rel = rel(p, hd);
                if (!rel.startsWith(BLOCK) || !rel.endsWith(".png")) continue;
                if (hardAlpha(ImageIO.read(MOD_ASSETS.resolve(rel).toFile())) && !hardAlpha(ImageIO.read(hd.toFile()))) {
                    bad.add(p.name() + " " + rel + ": has see-through edges, the 16x one is opaque / cut out only");
                }
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    private static boolean hardAlpha(BufferedImage img) {
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int a = img.getRGB(x, y) >>> 24;
                if (a != 0 && a != 255) return false;
            }
        }
        return true;
    }

    private static int major(JsonElement e) {
        assertNotNull(e, "format missing");
        return e.isJsonArray() ? e.getAsJsonArray().get(0).getAsInt() : e.getAsInt();
    }

    private static String rel(Pack p, Path hd) {
        return p.assets().relativize(hd).toString().replace('\\', '/');
    }

    private static List<Path> hdFiles(Pack p) throws IOException {
        try (Stream<Path> s = Files.walk(p.assets())) {
            return s.filter(Files::isRegularFile).sorted().toList();
        }
    }
}
