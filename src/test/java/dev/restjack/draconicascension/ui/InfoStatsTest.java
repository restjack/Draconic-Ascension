package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #272: every Info window shows its numbers in a stats card ({@code SidePanel#stats}, a {@link StatRows} card under the
 * text), not as "Label: value" text lines. Checks each screen that has numbers passes a card and has no "Label: value"
 * helper left, and that every row's name and value fit side by side in both fonts with long sample values.
 */
class InfoStatsTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final JsonObject LANG;

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Screens whose Info window has numbers (#256 and #272). Gadget views pass them by overriding {@code infoStats}. */
    private static final List<String> SCREENS = List.of(
            "celestial/client/CelestialScreen.java", "generator/client/GeneratorScreen.java", "fusion/FusionConductorGui.java",
            "nexus/client/NexusScreen.java", "grinder/client/GrinderScreen.java", "solar/client/SolarScreen.java",
            "tank/client/TankScreen.java", "monitor/CoreMonitorGui.java", "catalyst/client/CatalystScreen.java",
            "fieldcrystal/client/FieldCrystalScreen.java", "ward/client/WardScreen.java", "riftcharge/client/ChargerScreen.java");
    private static final List<String> GADGETS = List.of("gadget/client/CompactCoreView.java", "gadget/client/WeaveView.java",
            "gadget/client/TabletView.java");

    /** The old "Label: value" helpers: {@code line("info.x", ...)}, {@code label("info.x")}, {@code stat("stats.x", ...)}. */
    private static final Pattern OLD = Pattern.compile("\\b(line|label|stat)\\(\"(info|stats)\\.");

    @Test
    void everyScreenWithNumbersHasAStatsCard() throws IOException {
        List<String> bad = new ArrayList<>();
        for (String f : SCREENS) {
            String text = Files.readString(SRC.resolve(f));
            if (!text.contains(".stats(this::infoStats)") && !text.contains("info.stats(() -> List.of(")) bad.add(f + ": no stats card");
            if (OLD.matcher(text).find()) bad.add(f + ": a \"Label: value\" Info line is left");
        }
        for (String f : GADGETS) {
            String text = Files.readString(SRC.resolve(f));
            if (!Pattern.compile("boolean hasInfoStats\\(\\) \\{\\s*return true;").matcher(text).find()) bad.add(f + ": no stats card");
        }
        assertEquals(List.of(), bad);
    }

    /** A row: the Info text width ({@code SidePanel#info}'s w - 8), the name's lang key, the value with long samples. */
    private record Row(String screen, int textW, String label, String value) {}

    private static String t(String key, Object... args) {
        assertTrue(LANG.has(key), "missing " + key);
        return String.format(LANG.get(key).getAsString(), args);
    }

    private static final String S = "screen.draconicascension.";
    private static final String NAME = "ABCDEFGHIJKLMNOP"; // a 16-letter player name
    private static final String DUR = "88 min 88 s", OPT = "88.8M OP/t";

    private static List<Row> rows() {
        List<Row> r = new ArrayList<>();
        String n = S + "rift_nexus.info.";
        r.add(new Row("rift_nexus", 212, n + "owner", NAME));
        r.add(new Row("rift_nexus", 212, n + "upkeep", OPT));
        r.add(new Row("rift_nexus", 212, n + "restart", t(n + "restart.value", DUR)));
        String g = S + "mob_grinder.info.";
        r.add(new Row("mob_grinder", 192, g + "zone", "88x88x88"));
        r.add(new Row("mob_grinder", 192, g + "looting", "VIII"));
        r.add(new Row("mob_grinder", 192, g + "speed", t(g + "speed.value", "8.8 s", "88")));
        r.add(new Row("mob_grinder", 192, g + "cost", "88,888,888 OP"));
        r.add(new Row("mob_grinder", 192, g + "tank", "88,888,888"));
        String so = S + "solar_crystal.info.";
        r.add(new Row("solar_crystal", 232, so + "owner", NAME));
        r.add(new Row("solar_crystal", 232, so + "peak", OPT));
        r.add(new Row("solar_crystal", 232, so + "links", "4 / 4"));
        String tk = S + "rift_tank.info.";
        r.add(new Row("rift_tank", 202, tk + "cards", "8"));
        r.add(new Row("rift_tank", 202, tk + "rate", "88,888 mB/t"));
        r.add(new Row("rift_tank", 202, tk + "dims", t(tk + "dims.all")));
        r.add(new Row("rift_tank", 202, tk + "fee", t(tk + "fee.value", "888")));
        r.add(new Row("rift_tank", 202, tk + "energy", "88.8M / 888.8M OP"));
        r.add(new Row("rift_tank", 202, tk + "owner", NAME));
        String cm = S + "core_monitor.info.row.";
        r.add(new Row("core_monitor", 252, cm + "screen", t(cm + "screen.value", "4", "4")));
        r.add(new Row("core_monitor", 252, cm + "owner", NAME));
        r.add(new Row("core_monitor", 252, cm + "owner", t(cm + "no_owner")));
        String ca = S + "crystal_catalyst.info.row.";
        r.add(new Row("crystal_catalyst", 232, ca + "red", t(S + "crystal_catalyst.red.on_warnings")));
        r.add(new Row("crystal_catalyst", 232, ca + "comparator", "15"));
        String fc = S + "field_crystal.info.row.";
        r.add(new Row("field_crystal", 232, fc + "per_machine", t(fc + "per_machine.value", "88.8M")));
        r.add(new Row("field_crystal", 232, fc + "machines", "888"));
        r.add(new Row("field_crystal", 232, fc + "area", t(fc + "area.value", "888")));
        r.add(new Row("field_crystal", 232, fc + "links", "88"));
        String w = S + "ward_crystal.info.row.";
        r.add(new Row("ward_crystal", 232, w + "reach", t(w + "reach.value", "88", "177", "177")));
        r.add(new Row("ward_crystal", 232, w + "budget", "8888"));
        r.add(new Row("ward_crystal", 232, w + "loaded", "888"));
        r.add(new Row("ward_crystal", 232, w + "grace", DUR));
        String ch = S + "rift_charger.info.row.";
        r.add(new Row("rift_charger", 232, ch + "area", t(ch + "area.value", "888")));
        r.add(new Row("rift_charger", 232, ch + "cards", "888"));
        r.add(new Row("rift_charger", 232, ch + "upkeep", t(ch + "upkeep.value", "88.8k")));
        String wv = S + "weave.info.row.";
        for (String k : new String[]{"links", "threads"}) r.add(new Row("weave", 280, wv + k, t(wv + "reach", "88", "888")));
        r.add(new Row("weave", 280, wv + "colours", "16"));
        r.add(new Row("weave", 280, wv + "owner", NAME));
        String tb = S + "dislocator_tablet.info.row.";
        r.add(new Row("tablet", 232, tb + "cd", t(tb + "cd.value", "88.8 s")));
        return r;
    }

    /**
     * {@link StatRows#draw}: the value shows whole when it is at most {@code room - 14} wide ({@code room} = the card's
     * width - 10); the name gets {@code room - value - 6} and trims past that. Both must fit whole in the wider font.
     */
    @Test
    void everyRowFitsWholeInBothFonts() {
        List<String> bad = new ArrayList<>();
        for (Row row : rows()) {
            String label = t(row.label());
            int room = row.textW() - 10, vw = FontWidths.widest(row.value()), lw = FontWidths.widest(label);
            if (vw > room - 14) bad.add(row.screen() + ": value \"" + row.value() + "\" " + vw + " px, room " + (room - 14));
            else if (lw > room - vw - 6) bad.add(row.screen() + ": \"" + label + "\" " + lw + " px trims beside \"" + row.value() + "\" (" + (room - vw - 6) + " px)");
        }
        assertEquals(List.of(), bad);
    }
}
