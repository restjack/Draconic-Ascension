package dev.restjack.draconicascension.companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** #613 polish: the Crystal Companion's own sound events. Reads the files only (no game). */
class CompanionSoundsTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/draconicascension");
    private static final Path PACKAGE = Path.of("src/main/java/dev/restjack/draconicascension/companion");

    private static JsonObject json(String file) throws IOException {
        return JsonParser.parseString(Files.readString(ASSETS.resolve(file))).getAsJsonObject();
    }

    @Test
    void everyCompanionSoundHasAVanillaEventAndASubtitle() throws IOException {
        JsonObject sounds = json("sounds.json"), lang = json("lang/en_us.json");
        Set<String> names = new HashSet<>(List.of(CompanionRules.SOUND_NAMES));
        assertEquals(CompanionRules.SOUND_NAMES.length, names.size(), "no name twice");
        for (String name : CompanionRules.SOUND_NAMES) {
            JsonObject e = sounds.getAsJsonObject(name);
            assertNotNull(e, name + " in sounds.json");
            String key = e.get("subtitle").getAsString();
            assertEquals("subtitles.draconicascension." + name, key, name);
            assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(), key + " in en_us.json");
            JsonArray list = e.getAsJsonArray("sounds");
            assertTrue(list.size() > 0, name);
            for (JsonElement s : list) {
                JsonObject o = s.getAsJsonObject();
                assertEquals("event", o.get("type").getAsString(), name + ": a vanilla sound event, no DA sound file");
                assertTrue(o.get("name").getAsString().startsWith("minecraft:"), name);
                float volume = o.has("volume") ? o.get("volume").getAsFloat() : 1F;
                assertTrue(volume > 0F && volume <= 1F, name + ": modest volume");
            }
        }
        // the quiet ones stay quiet
        for (String quiet : new String[]{"entity.crystal_companion.ambient", "entity.crystal_companion.farm", "entity.crystal_companion.collect"})
            assertTrue(sounds.getAsJsonObject(quiet).getAsJsonArray("sounds").get(0).getAsJsonObject().get("volume").getAsFloat() <= 0.4F, quiet);
        // and every companion entry in sounds.json is one of the registered names
        for (String key : sounds.keySet())
            if (key.contains("companion")) assertTrue(names.contains(key), key + " is in sounds.json but not registered");
    }

    @Test
    void registeredNamesMatchTheList() throws IOException {
        String src = Files.readString(PACKAGE.resolve("CompanionSounds.java"));
        for (String name : CompanionRules.SOUND_NAMES) assertTrue(src.contains("sound(\"" + name + "\")"), name + " registered");
        assertEquals(CompanionRules.SOUND_NAMES.length, src.split("sound\\(\"", -1).length - 1, "CompanionSounds registers only the list");
    }

    /** The companion plays its own events, not the vanilla amethyst sounds straight. */
    @Test
    void noVanillaAmethystSoundsLeftInTheCompanion() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(PACKAGE)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList())
                if (Files.readString(p).matches("(?s).*SoundEvents\\.(AMETHYST|SMALL_AMETHYST|MEDIUM_AMETHYST|LARGE_AMETHYST).*")) bad.add(p.getFileName().toString());
        }
        assertEquals(List.of(), bad);
    }

    @Test
    void biggerTierSoundsDeeper() {
        assertEquals(1.0F, CompanionRules.tierPitch(0));
        for (int t = 1; t <= CompanionRules.MAX_TIER; t++) assertTrue(CompanionRules.tierPitch(t) < CompanionRules.tierPitch(t - 1), "tier " + t);
        assertTrue(CompanionRules.tierPitch(CompanionRules.MAX_TIER) >= 0.75F, "never a growl");
        assertEquals(CompanionRules.tierPitch(CompanionRules.MAX_TIER), CompanionRules.tierPitch(99), "clamped");
    }

    @Test
    void workSoundIsRateLimitedAndAmbientIsRare() {
        assertTrue(CompanionRules.workSoundDue(100, 100 - CompanionRules.WORK_SOUND_GAP));
        assertTrue(!CompanionRules.workSoundDue(100, 100 - CompanionRules.WORK_SOUND_GAP + 1));
        assertTrue(CompanionRules.workSoundDue(0, Long.MIN_VALUE / 2), "the first one plays");
        assertTrue(CompanionRules.WORK_SOUND_GAP >= 20, "at most one a second");
        assertTrue(CompanionRules.AMBIENT_INTERVAL > 80, "rarer than a vanilla mob");
    }
}
