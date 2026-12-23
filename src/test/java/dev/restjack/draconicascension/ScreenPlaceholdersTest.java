package dev.restjack.draconicascension;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #172: every key a screen reads from its state without a {@code has} check is in the stand-in state it shows before
 * the server's first reply. The Ward Crystal map crashed on a hover because its stand-in had no {@code cx} / {@code cz};
 * this test fails on that stand-in. It reads the screen's source for {@code s.get("k")}, {@code s.getAsJsonArray("k")}
 * and {@code s.getAsJsonObject("k")} (also {@code v.s.} on the pages), and builds the stand-in from
 * {@link ScreenPlaceholders}.
 */
class ScreenPlaceholdersTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final String GADGET = "gadget/client/";

    private static final Pattern READ = Pattern.compile("(?<![\\w.])(?:v\\.|view\\.)?s\\.(get|getAsJsonArray|getAsJsonObject)\\(\"(\\w+)\"\\)");
    private static final Pattern EITHER = Pattern.compile("(?<![\\w.])(?:v\\.|view\\.)?s\\.(get|getAsJsonArray|getAsJsonObject)\\(\\w+ \\? \"(\\w+)\" : \"(\\w+)\"\\)");
    private static final Pattern ANY = Pattern.compile("(?<![\\w.])(?:v\\.|view\\.)?s\\.(get|getAsJsonArray|getAsJsonObject)\\(");
    private static final Pattern HAS = Pattern.compile("(?<![\\w.])(?:v\\.|view\\.)?s\\.has\\(\"(\\w+)\"\\)");

    private record Screen(JsonObject stand, List<String> files) {}

    private static Map<String, Screen> screens() throws IOException {
        Map<String, Screen> m = new LinkedHashMap<>();
        m.put("Ward Crystal", new Screen(ScreenPlaceholders.ward(2, -1234, 567), List.of("ward/client/WardView.java", "ward/client/WardMapTab.java", "ward/client/WardSpawnsTab.java", "ward/client/WardRulesTab.java", "ward/client/WardStatsTab.java", "ward/client/WardPowerTab.java", "ward/client/WardWardsTab.java", "ward/client/WardPlayersTab.java")));
        m.put("Field Crystal", new Screen(ScreenPlaceholders.fieldCrystal(1), List.of("fieldcrystal/client/FieldCrystalScreen.java")));
        m.put("Compact Energy Core", new Screen(ScreenPlaceholders.compactCore(), gadget("CompactCoreView")));
        m.put("Rift Magnet", new Screen(ScreenPlaceholders.magnet(), gadget("MagnetView")));
        m.put("Dislocator Pedestal", new Screen(ScreenPlaceholders.pedestal(), gadget("Pedestal")));
        m.put("Rift Sensor", new Screen(ScreenPlaceholders.sensor(), gadget("SensorView")));
        m.put("Dislocator Tablet", new Screen(ScreenPlaceholders.tablet(), gadget("Tablet")));
        m.put("Crystal Weave", new Screen(ScreenPlaceholders.weave(14), gadget("Weave")));
        m.put("Rift Crystal", new Screen(ScreenPlaceholders.rift(), List.of("rift/client/RiftScreen.java"))); // #173
        return m;
    }

    /** GadgetView (the shared helpers) plus every gadget screen file whose name starts with {@code prefix}, shots left out. */
    private static List<String> gadget(String prefix) throws IOException {
        List<String> out = new ArrayList<>(List.of(GADGET + "GadgetView.java"));
        try (var files = Files.list(SRC.resolve(GADGET))) {
            files.map(p -> p.getFileName().toString()).filter(n -> n.startsWith(prefix) && !n.endsWith("Shots.java")).sorted()
                    .forEach(n -> out.add(GADGET + n));
        }
        return out;
    }

    @Test
    void everyUncheckedReadIsInTheStandIn() throws IOException {
        List<String> bad = new ArrayList<>();
        int reads = 0;
        for (var e : screens().entrySet()) {
            JsonObject stand = e.getValue().stand();
            Set<String> checked = new HashSet<>();
            List<String> sources = new ArrayList<>();
            for (String f : e.getValue().files()) sources.add(Files.readString(SRC.resolve(f)));
            for (String src : sources) {
                Matcher h = HAS.matcher(src);
                while (h.find()) checked.add(h.group(1));
            }
            for (int n = 0; n < sources.size(); n++) {
                String file = e.getValue().files().get(n);
                String[] lines = sources.get(n).split("\n");
                for (int ln = 0; ln < lines.length; ln++) {
                    String line = lines[ln];
                    String at = e.getKey() + ", " + file + ":" + (ln + 1) + ": ";
                    Matcher m = READ.matcher(line);
                    while (m.find()) {
                        reads++;
                        String k = m.group(2);
                        if (checked.contains(k)) continue;
                        String why = wrong(stand.get(k), m.group(1));
                        if (why != null) bad.add(at + "\"" + k + "\" " + why);
                    }
                    Matcher two = EITHER.matcher(line);
                    while (two.find()) {
                        reads++;
                        for (String k : new String[]{two.group(2), two.group(3)}) {
                            String why = checked.contains(k) ? null : wrong(stand.get(k), two.group(1));
                            if (why != null) bad.add(at + "\"" + k + "\" " + why);
                        }
                    }
                    // a key the test can't read (a variable): the same line must check it with has
                    Matcher any = ANY.matcher(line);
                    while (any.find()) {
                        String rest = line.substring(any.end());
                        if (rest.startsWith("\"") || EITHER.matcher(line.substring(any.start())).lookingAt()) continue;
                        if (!line.contains("s.has(")) bad.add(at + "reads a key it does not check: " + line.trim());
                    }
                }
            }
        }
        assertTrue(reads > 100, "reads found: " + reads);
        assertTrue(bad.isEmpty(), "stand-in states miss keys their screens read:\n" + String.join("\n", bad));
    }

    private static String wrong(JsonElement v, String how) {
        if (v == null || v.isJsonNull()) return "is not in the stand-in";
        if (how.equals("getAsJsonArray") && !v.isJsonArray()) return "is not a list in the stand-in";
        if (how.equals("getAsJsonObject") && !v.isJsonObject()) return "is not an object in the stand-in";
        return null;
    }

    /** Lists read by side or dye number need one entry per side / dye (list rows are read only while the row exists). */
    @Test
    void listsReadByNumberAreFull() {
        assertEquals(6, ScreenPlaceholders.compactCore().getAsJsonArray("sides").size());
        assertEquals(6, ScreenPlaceholders.compactCore().getAsJsonArray("near").size());
        assertEquals(6, ScreenPlaceholders.magnet().getAsJsonArray("push").size());
        assertEquals(6, ScreenPlaceholders.magnet().getAsJsonArray("near").size());
        JsonObject w = ScreenPlaceholders.weave(14);
        assertEquals(16, w.getAsJsonArray("ch").size());
        assertEquals(16, w.getAsJsonArray("cn").size());
        assertEquals(14, w.get("cmp").getAsInt());
    }

    /** The Ward map's centre comes from the block's position (the crash of the big test). */
    @Test
    void wardStandInCentresOnTheBlock() {
        JsonObject o = ScreenPlaceholders.ward(0, -1234, 567);
        assertEquals(-1234 >> 4, o.get("cx").getAsInt());
        assertEquals(567 >> 4, o.get("cz").getAsInt());
        assertEquals(-1234 & 15, o.get("bx").getAsInt());
        assertEquals(567 & 15, o.get("bz").getAsInt());
        JsonArray w = o.getAsJsonArray("w");
        assertTrue(w.isEmpty());
    }
}
