package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.vault.VaultLayout.Layout;
import dev.restjack.draconicascension.vault.VaultLayout.Rect;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The vault screen's compact layout: one header line, the grid, the centred player inventory, the button tab on the right. */
class VaultLayoutTest {
    /** Window sizes in GUI pixels: GUI scale 2 and 3 at 1080p, scale 4 at 1080p, scale 2 at 1440p. */
    private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}, {1280, 720}};

    private static VaultLogic.Grid grid(int slots, int[] screen, boolean status) {
        return grid(slots, screen, status, false);
    }

    private static VaultLogic.Grid grid(int slots, int[] screen, boolean status, boolean craft) {
        return VaultLogic.grid(slots, VaultLayout.maxColumns(screen[0]), VaultLayout.maxRows(screen[1], status, craft));
    }

    @Test
    void sizesAtGuiScale2() {
        int[] screen = SCREENS[0];
        int[] widths = {308, 308, 308, 362};
        for (int t = 0; t < VaultLogic.TIERS; t++) {
            VaultLogic.Grid g = grid(VaultLogic.DEFAULT_SLOTS[t], screen, false);
            Layout l = VaultLayout.of(g, 0, false, false);
            assertEquals(widths[t], l.width(), VaultLogic.TIER_NAMES[t]);
            assertFalse(g.scrolls(), VaultLogic.TIER_NAMES[t] + " shows every slot at GUI scale 2");
            assertEquals(Math.max(VaultLayout.GRID_Y + l.topH() + VaultLayout.INV_GAP + VaultLayout.BOTTOM_H + VaultLayout.PAD, l.tab().bottom()), l.height());
        }
    }

    @Test
    void doublesAtGuiScale2() {
        // run 2g: a double vault has twice the slots; at most 10 rows show, the rest scroll
        int[] screen = SCREENS[0];
        int[] widths = {308, 362, 480, 480}, columns = {15, 18, 24, 24}, rows = {8, 10, 12, 15};
        for (int t = 0; t < VaultLogic.TIERS; t++) {
            VaultLogic.Grid g = grid(2 * VaultLogic.DEFAULT_SLOTS[t], screen, false);
            Layout l = VaultLayout.of(g, 0, false, false);
            String at = "double " + VaultLogic.TIER_NAMES[t];
            assertEquals(widths[t], l.width(), at);
            assertEquals(columns[t], g.columns(), at);
            assertEquals(rows[t], g.rows(), at);
            assertEquals(Math.min(rows[t], VaultLogic.GRID_ROWS), g.visibleRows(), at);
            assertEquals(rows[t] > VaultLogic.GRID_ROWS, g.scrolls(), at);
        }
    }

    @Test
    void everyPartFitsAndNothingOverlaps() {
        for (int[] screen : SCREENS)
            for (int t = 0; t < VaultLogic.TIERS; t++)
                for (int size = 1; size <= 2; size++)
                    for (boolean status : new boolean[]{false, true})
                        for (boolean craft : new boolean[]{false, true})
                            for (boolean settings : new boolean[]{false, true}) {
                                VaultLogic.Grid g = grid(size * VaultLogic.DEFAULT_SLOTS[t], screen, status, craft);
                                int band = g.visibleRows() * 18;
                                Layout l = VaultLayout.of(g, settings ? VaultLayout.settingsH(band, screen[1], status, craft) : 0, status, craft);
                                String at = screen[0] + "x" + screen[1] + " " + (size == 2 ? "double " : "") + VaultLogic.TIER_NAMES[t]
                                        + (status ? " status" : "") + (craft ? " craft" : "") + (settings ? " settings" : "");
                                check(l, g, status, craft, settings, at);
                                // the whole window (top panel, tab, lower panel) fits the screen with its margin
                                assertTrue(l.width() <= screen[0] - 2 * VaultLayout.SCREEN_MARGIN, at + ": width " + l.width());
                                assertTrue(l.height() <= screen[1] - 2 * VaultLayout.SCREEN_MARGIN, at + ": height " + l.height());
                                assertTrue(l.lower().right() <= l.panelW() && l.lower().x() >= 0, at + ": lower panel under the top one");
                            }
    }

    private static void check(Layout l, VaultLogic.Grid g, boolean status, boolean craft, boolean settings, String at) {
        int w = l.width(), h = l.height(), pw = l.panelW();
        List<Rect> all = new ArrayList<>(List.of(l.title(), l.inventory(), l.hotbar()));
        all.add(settings ? l.settings() : l.grid());
        if (!settings && l.bar() != null) all.add(l.bar());
        if (status) all.add(l.status());
        if (craft) all.add(l.craft());
        for (Rect r : all) assertTrue(r.inside(pw, h), at + ": " + r + " outside the panel " + pw + "x" + h);
        // the bottom row sits in the lower panel, the band in the top one; the "Inventory" label between them
        for (Rect r : craft ? List.of(l.inventory(), l.hotbar(), l.craft()) : List.of(l.inventory(), l.hotbar()))
            assertTrue(r.x() >= l.lower().x() + VaultLayout.PAD - 1 && r.right() <= l.lower().right() - VaultLayout.PAD + 1 && r.bottom() <= h, at + ": lower " + r);
        Rect band = settings ? l.settings() : l.grid();
        assertTrue(band.bottom() + VaultLayout.PAD <= l.topPanelH() || status, at + ": band inside the top panel");
        assertTrue(l.inventory().y() - VaultLayout.INV_LABEL >= l.lower().y() && l.inventory().y() - VaultLayout.INV_LABEL >= band.bottom() + 2, at + ": label room");
        // no two parts overlap (the toast and the search field float)
        for (int i = 0; i < all.size(); i++)
            for (int j = i + 1; j < all.size(); j++)
                assertFalse(all.get(i).overlaps(all.get(j)), at + ": " + all.get(i) + " overlaps " + all.get(j));
        assertTrue(l.search().inside(pw, h) && l.search().right() == pw - VaultLayout.PAD && l.search().bottom() <= VaultLayout.GRID_Y, at + ": search field in the header");
        // the frame is kept clear
        for (Rect r : all) {
            assertTrue(r.x() >= VaultLayout.PAD - 2 && r.right() <= pw - VaultLayout.PAD + 2, at + ": side pads " + r);
            assertTrue(r.bottom() <= h - VaultLayout.PAD + 2, at + ": bottom pad " + r);
        }
        // the tab: right of the panel, inside the window, every button in it
        assertEquals(w, l.tab().right(), at);
        assertTrue(l.tab().inside(w, h) && l.tab().x() < pw, at + ": tab tucked under the panel edge");
        assertEquals(settings ? 1 : VaultLayout.BUTTONS, l.shownButtons(), at);
        for (int i = 0; i < l.shownButtons(); i++) {
            Rect b = l.button(i);
            assertTrue(b.x() >= pw && b.right() <= w - VaultLayout.TAB_PAD + 1 && b.y() >= l.tab().y() && b.bottom() <= l.tab().bottom(), at + ": button " + i);
        }
        if (settings) assertTrue(l.settings().h() >= Math.min(VaultLayout.SETTINGS_MIN_H, l.topH()), at);
        int bottomW = VaultLayout.INV_W + (craft ? VaultLayout.GAP + VaultLayout.CRAFT_W : 0);
        assertEquals(Math.max(l.zoneW(), bottomW) + VaultLayout.CHROME_W, pw, at + ": no wasted width");
        assertTrue(l.grid().right() + (l.bar() != null ? VaultLayout.BAR : 0) <= VaultLayout.PAD + l.zoneW(), at + ": grid in its zone");
        assertTrue(l.toast().inside(pw, h), at + ": toast");
        // the inventory is centred; the hotbar under it
        int left = l.inventory().x(), right = pw - (craft ? l.craft().right() : l.inventory().right());
        assertTrue(Math.abs(left - right) <= 1, at + ": centred " + left + " / " + right);
        assertEquals(l.inventory().x(), l.hotbar().x(), at);
        assertTrue(l.hotbar().y() >= l.inventory().bottom(), at);
    }

    @Test
    void settingsPageGetsRoomOnlyWhenTheScreenHasIt() {
        assertEquals(VaultLayout.SETTINGS_MIN_H, VaultLayout.settingsH(72, 540, false, false));
        assertEquals(180, VaultLayout.settingsH(180, 540, false, false), "never smaller than the band");
        int tight = VaultLayout.settingsH(113, 270, true, false);
        assertTrue(tight >= 113 && tight < VaultLayout.SETTINGS_MIN_H, "a short window gives what it can: " + tight);
    }

    @Test
    void statusLineTakesARow() {
        VaultLogic.Grid g = grid(60, SCREENS[0], false);
        Layout off = VaultLayout.of(g, 0, false, false), on = VaultLayout.of(g, 0, true, false);
        assertNull(off.status());
        assertNotNull(on.status());
        assertEquals(off.height() + VaultLayout.STATUS_H + VaultLayout.GAP, on.height());
        assertEquals(VaultLayout.maxRows(540, false, false), VaultLayout.maxRows(540 + VaultLayout.STATUS_H + VaultLayout.GAP, true, false), "the status row costs its height");
        assertEquals(VaultLayout.maxRows(270, false, false) - 1, VaultLayout.maxRows(270, false, true), "the crafting 3x3 is 10 px taller than the inventory");
    }

    @Test
    void smallWindowScrolls() {
        VaultLogic.Grid g = grid(180, SCREENS[2], false);
        assertTrue(g.scrolls(), "Chaotic at GUI scale 4 scrolls");
        assertEquals(18, g.columns(), "480 px still fits 18 columns now the info panel is gone");
        Layout l = VaultLayout.of(g, 0, false, false);
        assertNotNull(l.bar());
        assertTrue(l.height() <= 270 - 2 * VaultLayout.SCREEN_MARGIN, "fits: " + l.height());
    }
}
