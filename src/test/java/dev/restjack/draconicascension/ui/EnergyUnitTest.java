package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #301: the energy unit is the player's choice (RF by default, or OP), from one place: {@link NumberFormat} and the
 * lang tokens of {@link EnergyUnit}. No lang value writes the unit itself.
 */
class EnergyUnitTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    /** A unit name written out: OP, OP/t, OP/s, RF, RF/t, RF/s, FE. */
    private static final Pattern UNIT = Pattern.compile("\\b(?:OP|RF|FE)\\b");
    /**
     * Values allowed to name a unit: prose about Draconic Evolution's own energy, which is OP whatever DA shows.
     * Keep this list short.
     */
    private static final Set<String> ABOUT_DE = Set.of(
            "screen.draconicascension.weave.info.energy"); // "Energy: DE's OP or Forge Energy ..."
    private static final Pattern TOKEN = Pattern.compile("\\{E[^}]*}");

    @AfterEach
    void reset() {
        NumberFormat.setUnit(EnergyUnit.DEFAULT);
    }

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
    }

    @Test
    void noLangValueWritesTheUnit() throws IOException {
        List<String> bad = new ArrayList<>();
        for (Map.Entry<String, com.google.gson.JsonElement> e : lang().entrySet()) {
            if (ABOUT_DE.contains(e.getKey()) || !e.getValue().isJsonPrimitive()) continue;
            if (UNIT.matcher(e.getValue().getAsString()).find()) bad.add(e.getKey() + ": " + e.getValue().getAsString());
        }
        assertTrue(bad.isEmpty(), "write the energy unit as {E}, {E/t} or {E/s} (#301), not as text:\n" + String.join("\n", bad));
    }

    @Test
    void allowListStillNeeded() throws IOException {
        JsonObject l = lang();
        for (String k : ABOUT_DE) {
            assertTrue(l.has(k), "allow-listed key is gone: " + k);
            assertTrue(UNIT.matcher(l.get(k).getAsString()).find(), "allow-listed key no longer names a unit: " + k);
        }
    }

    @Test
    void everyTokenIsKnown() throws IOException {
        List<String> bad = new ArrayList<>();
        int used = 0;
        for (Map.Entry<String, com.google.gson.JsonElement> e : lang().entrySet()) {
            if (!e.getValue().isJsonPrimitive()) continue;
            Matcher m = TOKEN.matcher(e.getValue().getAsString());
            while (m.find()) {
                used++;
                if (!Set.of(EnergyUnit.AMOUNT_TOKEN, EnergyUnit.RATE_TOKEN, EnergyUnit.PER_SECOND_TOKEN).contains(m.group()))
                    bad.add(e.getKey() + ": " + m.group());
            }
            if (!EnergyUnit.ours(e.getKey()) && EnergyUnit.hasToken(e.getValue().getAsString())) bad.add("not a DA key: " + e.getKey());
        }
        assertTrue(used > 200, "only " + used + " unit tokens: the lang file changed shape");
        assertTrue(bad.isEmpty(), "unknown unit tokens:\n" + String.join("\n", bad));
    }

    @Test
    void tokensExpand() {
        assertEquals("Up to 4k RF/t per machine", EnergyUnit.RF.expand("Up to 4k {E/t} per machine"));
        assertEquals("Up to 4k OP/t per machine", EnergyUnit.OP.expand("Up to 4k {E/t} per machine"));
        assertEquals("1 RF, 2 RF/t, 3 RF/s", EnergyUnit.RF.expand("1 {E}, 2 {E/t}, 3 {E/s}"));
        assertEquals("1 OP, 2 OP/t, 3 OP/s", EnergyUnit.OP.expand("1 {E}, 2 {E/t}, 3 {E/s}"));
        assertEquals("no unit", EnergyUnit.OP.expand("no unit"));
        assertNull(EnergyUnit.OP.expand(null));
    }

    @Test
    void onlyDaKeysExpand() {
        assertEquals("5 RF/t", EnergyUnit.RF.expand("screen.draconicascension.x", "5 {E/t}"));
        assertEquals("5 OP", EnergyUnit.OP.expand("draconicascension.configuration.x", "5 {E}"));
        assertEquals("5 {E/t}", EnergyUnit.RF.expand("gui.draconicevolution.x", "5 {E/t}"));
    }

    @Test
    void defaultIsRfAndNamesLoad() {
        assertEquals(EnergyUnit.RF, EnergyUnit.DEFAULT);
        assertEquals(EnergyUnit.OP, EnergyUnit.of("op"));
        assertEquals(EnergyUnit.RF, EnergyUnit.of("RF"));
        assertEquals(EnergyUnit.RF, EnergyUnit.of("joules"));
    }

    @Test
    void numberFormatFollowsTheUnit() {
        assertEquals("1.2M RF", NumberFormat.op(1_200_000));
        assertEquals("4.1k RF/t", NumberFormat.opt(4_100));
        assertEquals("4,100 RF", NumberFormat.fullOp(4_100));
        assertEquals("4,100 RF/t", NumberFormat.fullOpt(4_100));
        assertEquals("1k RF/t", NumberInput.numbers(0, 10_000).unit(1000).suffix(" " + EnergyUnit.RATE_TOKEN).stepText(1000));
        NumberFormat.setUnit(EnergyUnit.OP);
        assertEquals("1.2M OP", NumberFormat.op(1_200_000));
        assertEquals("4.1k OP/t", NumberFormat.opt(4_100));
        assertEquals("4,100 OP", NumberFormat.fullOp(4_100));
        assertEquals("4,100 OP/t", NumberFormat.fullOpt(4_100));
        assertEquals("OP/t", NumberFormat.rateUnit());
        assertEquals("1k OP/t", NumberInput.numbers(0, 10_000).unit(1000).suffix(" " + EnergyUnit.RATE_TOKEN).stepText(1000));
        NumberFormat.setUnit(null);
        assertEquals(EnergyUnit.RF, NumberFormat.unit());
    }
}
