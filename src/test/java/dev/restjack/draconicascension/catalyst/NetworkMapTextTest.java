package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static dev.restjack.draconicascension.catalyst.NetworkMapText.Shown.*;
import static org.junit.jupiter.api.Assertions.*;

/** #246: the Network Map's count split, empty states, card tier and warning rows. */
class NetworkMapTextTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");
    private static final String MAP = "screen.draconicascension.network_map.";

    /** {@code nw} counts problems too: 1 problem and 1 warning is nw 2, nb 1; the row says what the status line says. */
    @Test
    void countSplit() {
        assertArrayEquals(new long[]{1, 1}, NetworkMapText.split(2, 1));
        assertArrayEquals(new long[]{0, 2}, NetworkMapText.split(2, 0));
        assertArrayEquals(new long[]{3, 0}, NetworkMapText.split(3, 3));
        assertArrayEquals(new long[]{0, 0}, NetworkMapText.split(0, 0));

        List<Object[]> parts = NetworkMapText.countParts(2, 1);
        assertEquals(2, parts.size());
        assertEquals("sum.problems_one", parts.get(0)[0]);
        assertEquals(1L, parts.get(0)[1]);
        assertEquals("sum.warnings_one", parts.get(1)[0]);
        assertEquals(1L, parts.get(1)[1]);
        assertEquals("sum.warnings", NetworkMapText.countParts(2, 0).get(0)[0]);
        assertTrue(NetworkMapText.countParts(0, 0).isEmpty());
    }

    /** One place says the state: no tablet is an error, no Monitors its own state; "Pick a Monitor" only with Monitors. */
    @Test
    void emptyStates() {
        assertEquals(LOADING, NetworkMapText.shown(false, "", 0, false));
        assertEquals(ERROR, NetworkMapText.shown(true, "no_tablet", 0, false));
        assertEquals(NO_MONITORS, NetworkMapText.shown(true, "", 0, false));
        assertEquals(NONE_PICKED, NetworkMapText.shown(true, "", 2, false));
        assertEquals(PICKED, NetworkMapText.shown(true, "", 2, true));
    }

    @Test
    void emptyStateWords() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        assertEquals("No Monitor loaded", lang.get(MAP + "sum.empty").getAsString());
        assertEquals("Carry a Portal Tablet to read the map", lang.get(MAP + "err.no_tablet").getAsString());
        assertEquals("Pick a Monitor in the list", lang.get(MAP + "card.none").getAsString());
        assertFalse(lang.get(MAP + "tip.counts").getAsString().contains("warning"), "the tooltip's warnings come from the split");
    }

    @Test
    void tierOnce() {
        assertEquals("Draconic Energy Relay Crystal", NetworkMapText.withTier("Draconic Energy Relay Crystal", "Draconic"));
        assertEquals("Relay Crystal · Wyvern", NetworkMapText.withTier("Relay Crystal", "Wyvern"));
        assertEquals("Relay Crystal", NetworkMapText.withTier("Relay Crystal", ""));
        assertEquals("Drakeling Relay · Drake", NetworkMapText.withTier("Drakeling Relay", "Drake"), "a whole word only");
    }

    @Test
    void warningRowsStartWithACapital() {
        assertEquals("Finds 70 machines but powers at most 64; 6 get nothing", NetworkMapText.capitalise("finds 70 machines but powers at most 64; 6 get nothing"));
        assertEquals("Chunk not loaded at 1 2 3, not counted", NetworkMapText.capitalise("chunk not loaded at 1 2 3, not counted"));
        assertEquals("Ward Crystal low", NetworkMapText.capitalise("Ward Crystal low"));
        assertEquals("", NetworkMapText.capitalise(""));
    }

    /** #257 (#112: no toggles in the tab row): the Network Monitor's only-problems funnel sits on the key row. */
    @Test
    void problemsToggleOutOfTheTabRow() throws IOException {
        String src = Files.readString(Path.of("src/main/java/dev/restjack/draconicascension/catalyst/client/CatalystScreen.java"));
        int at = src.indexOf("hdSprite(\"funnel\")");
        assertTrue(at >= 0, "funnel switch not found");
        String place = src.substring(at, src.indexOf(";", at));
        assertFalse(place.contains("TAB_Y, 15, 15"), "the funnel is back in the tab row");
        assertTrue(place.contains("TAB_Y + 15 + 2"), "the funnel sits 2 px under the tabs, on the key row");
    }
}
