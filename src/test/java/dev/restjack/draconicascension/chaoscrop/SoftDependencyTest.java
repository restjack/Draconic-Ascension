package dev.restjack.draconicascension.chaoscrop;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DA must load without Mystical Agriculture, Cucumber or AgriTech. Their classes may only be named in
 * {@code chaoscrop/ma} (MA, Cucumber) and {@code chaoscrop/agritech} (AgriTech, and MA if needed), which load only when
 * those mods are there; everything else (also DraconicAscension, ChaosCrop, the tiles and Jade) uses plain types.
 * GameTest sources (#388): they are part of the mod in dev runs, and DAGameTests loads every {@code *GameTests} class
 * at registration, so a GameTest class naming AgriTech crashed the dev client without it. There the mods may only be
 * named in classes that are not {@code *GameTests} (bodies such as {@code ChaosFertilizerChecks}, loaded only when the
 * entry class's ModList check passes).
 */
class SoftDependencyTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path GAMETEST = Path.of("src/gametest/java/dev/restjack/draconicascension");
    private static final Pattern MA = Pattern.compile("com\\.blakebr0\\.(mysticalagriculture|cucumber)");
    private static final Pattern AGRITECH = Pattern.compile("com\\.misterd\\.agritechevolved");

    @Test
    void onlyTheCompatPackagesNameTheseMods() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(SRC)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                String rel = SRC.relativize(p).toString().replace('\\', '/');
                String text = Files.readString(p);
                boolean inMa = rel.startsWith("chaoscrop/ma/"), inAgri = rel.startsWith("chaoscrop/agritech/");
                if (MA.matcher(text).find() && !inMa && !inAgri) bad.add(rel + " names Mystical Agriculture / Cucumber");
                if (AGRITECH.matcher(text).find() && !inAgri) bad.add(rel + " names AgriTech");
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void gameTestEntryClassesNameNoSoftMod() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(GAMETEST)) {
            for (Path p : files.filter(f -> f.getFileName().toString().endsWith("GameTests.java")).toList()) {
                String text = Files.readString(p);
                if (MA.matcher(text).find() || AGRITECH.matcher(text).find())
                    bad.add(GAMETEST.relativize(p) + " is loaded at GameTest registration and names Mystical Agriculture / Cucumber / AgriTech");
            }
        }
        assertTrue(bad.isEmpty(), String.join("\n", bad));
    }

    @Test
    void chaosCropIsOnlyRegisteredWithMysticalAgriculture() throws IOException {
        String main = Files.readString(SRC.resolve("DraconicAscension.java"));
        int call = main.indexOf("chaoscrop.ChaosCrop.register(");
        assertTrue(call > 0, "DraconicAscension registers the Chaos crop");
        String before = main.substring(Math.max(0, call - 300), call);
        assertTrue(before.contains("isLoaded(\"mysticalagriculture\")"), "only inside a mysticalagriculture ModList check");
        int tips = main.indexOf("chaoscrop.client.CropTooltips.register(");
        assertTrue(tips > 0, "DraconicAscension registers the seed and essence tooltips");
        assertTrue(main.substring(Math.max(0, tips - 200), tips).contains("isLoaded(\"mysticalagriculture\")"),
                "tooltips only inside a mysticalagriculture ModList check");
        String crop = Files.readString(SRC.resolve("chaoscrop/ChaosCrop.java"));
        assertTrue(crop.contains("isLoaded(AGRITECH)) dev.restjack.draconicascension.chaoscrop.agritech.PlanterHooks.register()"),
                "AgriTech hooks only with AgriTech loaded");
    }

    @Test
    void recipesAndLootNeedTheirMods() throws IOException {
        Path data = Path.of("src/main/resources/data/draconicascension");
        try (Stream<Path> files = Stream.concat(Files.walk(data.resolve("recipe/chaos_crop")),
                Stream.of(data.resolve("loot_table/blocks/chaos_crux.json"), data.resolve("loot_table/blocks/chaos_feeder.json")))) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                String text = Files.readString(p);
                assertTrue(text.contains("\"modid\": \"mysticalagriculture\""), p + " needs mysticalagriculture");
                if (p.toString().contains("recipe")) assertTrue(text.contains("mysticalagriculture:crop_enabled"), p + " needs crop_enabled");
                if (text.contains("agritechevolved:") || p.getFileName().toString().contains("feeder") && p.toString().contains("recipe"))
                    assertTrue(text.contains("\"modid\": \"agritechevolved\""), p + " needs agritechevolved");
                if (text.contains("mysticalagradditions:")) assertTrue(text.contains("\"modid\": \"mysticalagradditions\""), p + " needs mysticalagradditions");
            }
        }
    }
}
