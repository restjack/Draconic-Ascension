package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.ui.FontWidths;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/** #276: the Pedestal Portals columns hold their words with the state's icon in both fonts; the Tablet well rows have an icon. */
class PortalColumnsTest {
    private static final String P = "screen.draconicascension.dislocator_pedestal.";
    /** A state's icon in front, counted 9 px (the widest glyph), as NetColumnsTest does. */
    private static final String ICON = "⌛ ";

    private static JsonObject lang() throws IOException {
        return JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
    }

    @Test
    void textColumnsKeepTwoPixelsApart() {
        for (int k = PortalColumns.NAME; k < PortalColumns.X.length; k++) {
            int gap = PortalColumns.x(k) - (PortalColumns.x(k - 1) + PortalColumns.w(k - 1));
            assertTrue(gap >= 2, "column " + k + " starts " + gap + " px after the one before it");
        }
    }

    @Test
    void stateEndsBeforeTheScrollMark() {
        int end = PortalColumns.x(PortalColumns.STATE) + PortalColumns.w(PortalColumns.STATE);
        assertTrue(PortalColumns.MARK_X - end >= 2, "State ends " + (PortalColumns.MARK_X - end) + " px before the scroll mark");
    }

    /** Every state word with its icon fits State in either font: "Draconic+" and "Low power!" are the long ones. */
    @Test
    void stateColumnHoldsEveryWordWithItsIcon() throws IOException {
        JsonObject lang = lang();
        String[] words = {"idle", "return", "back", "loading", "closing", "low", "held", "ready", "no_power", "cross"};
        for (String k : words) {
            String word = ICON + lang.get(P + "state." + k).getAsString();
            assertTrue(FontWidths.widest(word) <= PortalColumns.w(PortalColumns.STATE), k + " is " + FontWidths.widest(word) + " px");
        }
        // with a time: the open state while a portal counts down, and the wait for power
        String open = ICON + lang.get(P + "state.open").getAsString().replace("%s", "59 s");
        String wait = ICON + lang.get(P + "state.wait").getAsString().replace("%s", "59 min");
        assertTrue(FontWidths.widest(open) <= PortalColumns.w(PortalColumns.STATE), open);
        assertTrue(FontWidths.widest(wait) <= PortalColumns.w(PortalColumns.STATE), wait);
        assertTrue(FontWidths.widest(lang.get(P + "state.empty").getAsString()) <= PortalColumns.w(PortalColumns.STATE));
    }

    @Test
    void farAndNameKeepRoomForTheirTexts() {
        assertTrue(PortalColumns.w(PortalColumns.FAR) >= FontWidths.widest("1.01k"), "a short distance");
        assertTrue(PortalColumns.w(PortalColumns.FAR) >= FontWidths.widest("N 46"), "another dimension's letter");
        assertTrue(PortalColumns.w(PortalColumns.NAME) >= FontWidths.widest("★Main Base"), "a starred name");
        assertTrue(PortalColumns.x(PortalColumns.NAME) >= PortalColumns.x(PortalColumns.ICON) + PortalColumns.w(PortalColumns.ICON) + 2);
    }

    /** #283: a two-digit spot number ('10' was 12 px in a 9 px column) ends before the row icon, in both fonts. */
    @Test
    void spotNumberEndsBeforeTheIcon() {
        assertEquals(dev.restjack.draconicascension.pedestal.PedestalLogic.MAX_SPOTS, PortalColumns.MAX_SPOT);
        for (int n = 1; n <= PortalColumns.MAX_SPOT; n++) {
            int w = FontWidths.widest(String.valueOf(n));
            assertTrue(w <= PortalColumns.w(PortalColumns.N), n + " is " + w + " px");
        }
        assertTrue(PortalColumns.x(PortalColumns.ICON) >= PortalColumns.x(PortalColumns.N) + PortalColumns.w(PortalColumns.N) + 1,
                "the icon starts after the # column");
    }

    /** The well row: icon, name, state and cross in order with gaps; the state words fit; both icons exist. */
    @Test
    void tabletWellRowHasAnIconAndRoomForItsState() throws IOException {
        assertTrue(PortalColumns.WELL_NAME >= PortalColumns.WELL_ICON + PortalColumns.WELL_ICON_W + 2, "icon and name apart");
        assertTrue(PortalColumns.WELL_STATE >= PortalColumns.WELL_NAME + PortalColumns.WELL_NAME_W + 2, "name and state apart");
        assertTrue(PortalColumns.WELL_CROSS >= PortalColumns.WELL_STATE + PortalColumns.WELL_STATE_W + 2, "state and cross apart");
        JsonObject lang = lang();
        String t = "screen.draconicascension.dislocator_tablet.";
        for (String k : new String[]{"state.loading", "state.closing"}) {
            String w = ICON + lang.get(t + k).getAsString();
            assertTrue(FontWidths.widest(w) <= PortalColumns.WELL_STATE_W, w);
        }
        String open = ICON + lang.get(t + "state.open").getAsString().replace("%s", "1 min 30 s");
        assertTrue(FontWidths.widest(open) <= PortalColumns.WELL_STATE_W, open);
        for (boolean party : new boolean[]{false, true}) {
            String icon = PortalColumns.wellIcon(party);
            assertNotNull(icon);
            assertTrue(Files.exists(Path.of("src/main/resources/assets/draconicascension/textures/gui/" + icon + ".png")), icon);
        }
        assertNotEquals(PortalColumns.wellIcon(false), PortalColumns.wellIcon(true), "a party portal shows its own icon");
    }
}
