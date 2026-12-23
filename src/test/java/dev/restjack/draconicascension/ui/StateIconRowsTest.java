package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.catalyst.CatalystLogic;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * #243: state words on the Network Monitor's Machines list, the Ward Crystal and the Portal Pedestal / Tablet lists have
 * their state's icon in front (rule #102 / #179), go through {@code StatusBox}, start with a capital, and fit their
 * column with the icon in both fonts.
 */
class StateIconRowsTest {
    private static final Path SRC = Path.of("src/main/java/dev/restjack/draconicascension");
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    /** The icon and its space in front of a word, as {@code StatusBox.prefixed} adds it (any icon: all count 9 px). */
    private static final String ICON = "✔ ";

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
    }

    private static String src(String file) throws IOException {
        return Files.readString(SRC.resolve(file));
    }

    @Test
    void machineStates() {
        assertEquals(StatusState.WORKING, CatalystLogic.machineState(CatalystLogic.OK));
        assertEquals(StatusState.WORKING, CatalystLogic.machineState(CatalystLogic.FULL));
        assertEquals(StatusState.WAITING, CatalystLogic.machineState(CatalystLogic.CAPPED));
        assertEquals(StatusState.STOPPED, CatalystLogic.machineState(CatalystLogic.UNPOWERED));
        assertNull(CatalystLogic.machineState(CatalystLogic.IDLE));
        assertNull(CatalystLogic.machineState(CatalystLogic.UNLOADED_M));
    }

    @Test
    void stateWordsStartWithACapital() throws IOException {
        JsonObject l = lang();
        List<String> bad = new ArrayList<>();
        for (int i = 0; i <= 5; i++) check(l, "screen.draconicascension.crystal_catalyst.state." + i, bad);
        for (int i = 0; i <= 3; i++) {
            check(l, "screen.draconicascension.ward_crystal.ostate." + i, bad);
            check(l, "screen.draconicascension.ward_crystal.ostate.short." + i, bad);
        }
        assertEquals(List.of(), bad);
    }

    private static void check(JsonObject l, String key, List<String> bad) {
        assertTrue(l.has(key), key);
        String w = l.get(key).getAsString();
        if (!Character.isUpperCase(w.charAt(0))) bad.add(key + " = " + w);
    }

    @Test
    void wordsFitTheirColumnWithTheIcon() throws IOException {
        JsonObject l = lang();
        List<String> bad = new ArrayList<>();
        // Network Monitor Machines list: the State column is 64 px (CatalystScreen.machineCols), 3 px kept at the right
        for (int i = 0; i <= 5; i++) fits(l, "screen.draconicascension.crystal_catalyst.state." + i, 61, bad);
        // Ward Crystal Wards list: the Status column is 57 px
        for (int i = 0; i <= 3; i++) fits(l, "screen.draconicascension.ward_crystal.ostate.short." + i, 57, bad);
        assertEquals(List.of(), bad);
    }

    private static void fits(JsonObject l, String key, int w, List<String> bad) {
        String s = ICON + l.get(key).getAsString();
        int got = FontWidths.widest(s);
        if (got > w) bad.add(key + " \"" + s + "\" " + got + " px > " + w);
    }

    @Test
    void stateRowsUseStatusBox() throws IOException {
        String cat = src("catalyst/client/CatalystScreen.java");
        assertTrue(cat.contains("StatusBox.prefixed(state, mst)"), "Machines list state word without its icon");
        assertFalse(cat.contains("getAsInt()).withStyle(ChatFormatting.GOLD)"), "machine tooltip state in plain gold");

        // #667: the Ward screen is WardView and one file per page
        String ward = String.join("\n", src("ward/client/WardView.java"), src("ward/client/WardWardsTab.java"), src("ward/client/WardPowerTab.java"),
                src("ward/client/WardMapTab.java"));
        assertTrue(ward.contains("stateWordShort(st)"), "Wards list Status column without its icon");
        assertFalse(ward.contains("th(\"good\") : th(\"bad\")"), "a ward state in good / bad colour alone");
        assertFalse(ward.contains("ChatFormatting.GREEN : ChatFormatting.RED"), "a ward state in green / red alone");
        assertFalse(Pattern.compile("tr\\(\"state\\.\" \\+ st\\(\\)\\), this::").matcher(ward).find(), "State: line in colour alone");

        // Pedestal: no state word in good() colour alone; Tablet: the well row's states through StatusBox
        String ped = src("gadget/client/PedestalBase.java");
        assertFalse(Pattern.compile("translate\\(\"state\\.[a-z_]+\"[^;]*withStyle\\(good\\(").matcher(ped).find(), "Pedestal state in colour alone");
        String tab = src("gadget/client/TabletPortalPage.java");
        assertFalse(tab.contains("PointText.on(v.tr(\"state."), "Tablet well row state in colour alone");
    }
}
