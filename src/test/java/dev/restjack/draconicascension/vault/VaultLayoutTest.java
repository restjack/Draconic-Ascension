package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.vault.VaultLayout.Layout;
import dev.restjack.draconicascension.vault.VaultLayout.Rect;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Run 2e: the vault screen's layout with the channel box shown and hidden. */
class VaultLayoutTest {
    /** Screen sizes (GUI pixels): 1080p at GUI scale 2, 3 and 4, and a big one. */
    private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}, {1920, 1080}};

    private static VaultLogic.Grid grid(int slots, int[] screen, boolean panelArea) {
        return VaultLogic.grid(slots, VaultLayout.maxColumns(screen[0], panelArea), VaultLayout.maxRows(screen[1]));
    }

    @Test
    void defaultNumbers() {
        // 7 buttons now (the "i" toggle), so the band is at least 126 high
        assertEquals(126, VaultLayout.SIDE_H);
        assertEquals(418, VaultLayout.SETTINGS_W);
        assertEquals(368, VaultLayout.CRAFT_RIGHT);
        int[] shown = {452, 452, 452, 506}, hidden = {304, 304, 304, 358};
        for (int t = 0; t < VaultLogic.TIERS; t++) {
            VaultLogic.Grid g = VaultLogic.grid(VaultLogic.DEFAULT_SLOTS[t], 99, 99);
            assertEquals(shown[t], VaultLayout.of(g, true, false, false).width(), VaultLogic.TIER_NAMES[t]);
            assertEquals(hidden[t], VaultLayout.of(g, false, false, false).width(), VaultLogic.TIER_NAMES[t]);
        }
    }

    /** Hidden is exactly INFO_W + GAP narrower; the grid, the band's height and the bottom don't move. */
    @Test
    void hiddenIsNarrowerAndTheGridIsUnchanged() {
        for (int slots = VaultLogic.COLUMNS; slots <= 600; slots += VaultLogic.COLUMNS) {
            for (int[] screen : SCREENS) {
                VaultLogic.Grid g = grid(slots, screen, true);
                Layout on = VaultLayout.of(g, true, false, false), off = VaultLayout.of(g, false, false, false);
                String at = slots + " slots, " + screen[0] + "x" + screen[1];
                assertEquals(on.width() - VaultLayout.INFO_W - VaultLayout.GAP, off.width(), at);
                assertEquals(on.height(), off.height(), at);
                assertEquals(on.grid(), off.grid(), at);
                assertEquals(on.bar(), off.bar(), at);
                assertEquals(on.statusY(), off.statusY(), at);
                assertTrue(on.info() && on.infoRect() != null, at);
                assertFalse(off.info() || off.panelArea(), at);
                assertNull(off.infoRect(), at);
                // the buttons follow the grid zone straight away
                assertEquals(VaultLayout.GRID_X + off.zoneW() + VaultLayout.GAP, off.buttons().x(), at);
            }
        }
    }

    /** Every tier, every slot count the config allows, both states, with and without the 3x3 and the settings tab. */
    @Test
    void nothingOverlapsAndEverythingFits() {
        for (int slots = VaultLogic.COLUMNS; slots <= 600; slots += VaultLogic.COLUMNS) {
            for (int[] screen : SCREENS) {
                for (boolean shown : new boolean[]{true, false}) {
                    for (boolean settings : new boolean[]{false, true}) {
                        for (boolean craft : new boolean[]{false, true}) {
                            VaultLogic.Grid g = grid(slots, screen, shown || settings);
                            check(VaultLayout.of(g, shown, settings, craft), g, shown, settings, craft,
                                    slots + " slots " + screen[0] + "x" + screen[1] + " shown=" + shown + " settings=" + settings + " craft=" + craft);
                        }
                    }
                }
            }
        }
    }

    private static void check(Layout l, VaultLogic.Grid g, boolean shown, boolean settings, boolean craft, String at) {
        int w = l.width(), h = l.height();
        // the grid itself: every column and visible row
        assertEquals(g.columns() * 18, l.grid().w(), at);
        assertEquals(g.visibleRows() * 18, l.grid().h(), at);
        assertTrue(l.grid().right() + (l.bar() != null ? VaultLayout.BAR : 0) <= VaultLayout.GRID_X + l.zoneW(), at + ": grid in its zone");

        List<Rect> top = new ArrayList<>();
        top.add(l.grid());
        if (l.bar() != null) top.add(l.bar());
        if (l.info()) top.add(l.infoRect());
        top.add(l.buttons());
        List<Rect> all = new ArrayList<>(top);
        all.add(l.status());
        all.add(l.inventory());
        if (craft) all.add(l.craft());
        all.add(l.title());
        all.add(l.search());
        all.add(l.theme());
        for (int i = 0; i < all.size(); i++) {
            assertTrue(all.get(i).inside(w, h), at + ": " + all.get(i) + " inside " + w + "x" + h);
            assertTrue(all.get(i).x() >= VaultLayout.PAD - 1 && all.get(i).right() <= w - VaultLayout.PAD + 3, at + ": pads " + all.get(i));
            for (int j = i + 1; j < all.size(); j++)
                assertFalse(all.get(i).overlaps(all.get(j)), at + ": " + all.get(i) + " overlaps " + all.get(j));
        }
        for (int i = 0; i < 7; i++) assertTrue(l.button(i).bottom() <= VaultLayout.GRID_Y + l.topH(), at + ": button " + i);
        // the status line spans the window and the search box keeps its full width right of the title
        assertEquals(w - 2 * VaultLayout.PAD, l.status().w(), at);
        assertEquals(VaultLayout.SEARCH_W, l.search().w(), at);
        assertTrue(l.title().w() >= 100, at + ": title room " + l.title().w());
        assertTrue(l.title().right() < l.search().x(), at);
        assertTrue(l.search().right() < l.theme().x(), at);
        // the settings page: over the grid zone (and the box's room), never on the buttons, always its designed width
        if (settings) {
            assertTrue(l.settings().w() >= VaultLayout.SETTINGS_W, at + ": settings page " + l.settings().w());
            assertTrue(l.settings().right() <= l.buttons().x() - VaultLayout.GAP, at);
            assertTrue(l.settings().w() >= l.zoneW(), at);
            assertEquals(l.topH(), l.settings().h(), at);
        }
        if (l.info()) {
            assertTrue(shown, at);
            assertEquals(VaultLayout.INFO_W, l.infoRect().w(), at);
            assertEquals(l.infoRect().right() + VaultLayout.GAP, l.buttons().x(), at);
        }
        assertEquals(shown || settings && l.zoneW() < VaultLayout.SETTINGS_W, l.panelArea(), at);
        if (craft) assertTrue(w >= VaultLayout.CRAFT_RIGHT, at);
    }

    /** Hidden, the settings page needs the box's room back for every default tier (their zones are under 418). */
    @Test
    void settingsTabBringsThePanelRoomBack() {
        for (int t = 0; t < VaultLogic.TIERS; t++) {
            VaultLogic.Grid g = VaultLogic.grid(VaultLogic.DEFAULT_SLOTS[t], 99, 99);
            Layout off = VaultLayout.of(g, false, true, false), on = VaultLayout.of(g, true, true, false);
            assertTrue(off.panelArea() && !off.info(), VaultLogic.TIER_NAMES[t]);
            assertEquals(on.width(), off.width(), VaultLogic.TIER_NAMES[t]);
            assertEquals(on.settings(), off.settings(), VaultLogic.TIER_NAMES[t]);
        }
        // a 24-column grid (600 slots) is wide enough on its own
        VaultLogic.Grid wide = VaultLogic.grid(600, 99, 99);
        assertFalse(VaultLayout.of(wide, false, true, false).panelArea());
    }

    /** The "i" button's and the config entry's text. */
    @Test
    void langKeys() throws IOException {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        for (String k : new String[]{"", ".info", ".hidden", ".on", ".off"})
            assertTrue(lang.contains("\"screen.draconicascension.rift_vault.info_panel" + k + "\""), "info_panel" + k);
        for (String k : new String[]{"config.draconicascension.rift_vault", "config.draconicascension.rift_vault.tooltip",
                "config.draconicascension.rift_vault.show_info", "config.draconicascension.rift_vault.show_info.tooltip"})
            assertTrue(lang.contains("\"" + k + "\""), k);
    }
}
