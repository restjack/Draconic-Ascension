package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.vault.VaultLayout.Layout;
import dev.restjack.draconicascension.vault.VaultLayout.Rect;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Run 2f: the Rift Vault screen's layout (no info panel, 6 buttons, survival-style player area, settings page). */
class VaultLayoutTest {
    /** Window sizes in GUI pixels: GUI scale 2 and 3 at 1080p, scale 4 at 1080p, scale 2 at 1440p. */
    private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}, {1280, 720}};

    private static VaultLogic.Grid grid(int slots, int[] screen, boolean status) {
        return VaultLogic.grid(slots, VaultLayout.maxColumns(screen[0]), VaultLayout.maxRows(screen[1], status));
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
            assertEquals(VaultLayout.GRID_Y + l.topH() + VaultLayout.GAP + VaultLayout.BOTTOM_H + VaultLayout.PAD, l.height());
        }
        assertEquals(113, VaultLayout.SIDE_H);
        assertEquals(VaultLayout.MIN_ZONE + VaultLayout.CHROME_W, VaultLayout.MIN_W);
    }

    @Test
    void everyPartFitsAndNothingOverlaps() {
        for (int[] screen : SCREENS)
            for (int t = 0; t < VaultLogic.TIERS; t++)
                for (boolean status : new boolean[]{false, true})
                    for (boolean craft : new boolean[]{false, true})
                        for (boolean settings : new boolean[]{false, true}) {
                            VaultLogic.Grid g = grid(VaultLogic.DEFAULT_SLOTS[t], screen, status);
                            int band = Math.max(VaultLayout.SIDE_H, g.visibleRows() * 18);
                            Layout l = VaultLayout.of(g, settings ? VaultLayout.settingsH(band, screen[1], status) : 0, status, craft);
                            check(l, g, status, craft, settings, screen[0] + "x" + screen[1] + " " + VaultLogic.TIER_NAMES[t]
                                    + (status ? " status" : "") + (craft ? " craft" : "") + (settings ? " settings" : ""));
                        }
    }

    private static void check(Layout l, VaultLogic.Grid g, boolean status, boolean craft, boolean settings, String at) {
        int w = l.width(), h = l.height();
        List<Rect> all = new ArrayList<>(List.of(l.title(), l.fill(), l.search(), l.viewers(), l.buttons(), l.armour(), l.model(), l.offhand(),
                l.inventory(), l.hotbar(), l.invLabel()));
        all.add(settings ? l.settings() : l.grid());
        if (!settings && l.bar() != null) all.add(l.bar());
        if (status) all.add(l.status());
        if (craft) all.add(l.craft());
        for (Rect r : all) assertTrue(r.inside(w, h), at + ": " + r + " outside " + w + "x" + h);
        // pairs that must not overlap (the label row spans the player area on purpose; the toast floats)
        List<Rect> solid = new ArrayList<>(all);
        solid.remove(l.invLabel());
        solid.remove(l.fill()); // inside the title column, under the two text rows
        for (int i = 0; i < solid.size(); i++)
            for (int j = i + 1; j < solid.size(); j++)
                assertFalse(solid.get(i).overlaps(solid.get(j)), at + ": " + solid.get(i) + " overlaps " + solid.get(j));
        assertFalse(l.fill().overlaps(l.search()), at + ": fill bar under the search");
        assertTrue(l.fill().y() >= VaultLayout.TIER_Y + 9, at + ": fill bar below the tier line");
        // the frame (8 px) is kept clear
        for (Rect r : all) {
            assertTrue(r.x() >= VaultLayout.PAD - 2 && r.right() <= w - VaultLayout.PAD + 2, at + ": side pads " + r);
            assertTrue(r.bottom() <= h - VaultLayout.PAD + 2, at + ": bottom pad " + r);
        }
        for (int i = 0; i < VaultLayout.BUTTONS; i++) assertTrue(l.button(i).bottom() <= VaultLayout.GRID_Y + l.topH(), at + ": button " + i);
        assertEquals(l.buttons().right(), l.search().right(), at + ": search lines up with the buttons");
        if (settings) assertTrue(l.settings().h() >= Math.min(VaultLayout.SETTINGS_MIN_H, l.topH()), at);
        if (craft) assertEquals(Math.max(VaultLayout.CRAFT_RIGHT, l.zoneW() + VaultLayout.CHROME_W), w, at + ": the window widens for the 3x3");
        assertTrue(l.grid().right() + (l.bar() != null ? VaultLayout.BAR : 0) <= VaultLayout.PAD + l.zoneW(), at + ": grid in its zone");
        assertTrue(l.toast().inside(w, h), at + ": toast");
        // the player area as in survival: armour, model, offhand left of the 3x9; hotbar under it
        assertTrue(l.armour().right() <= l.model().x() && l.model().right() <= l.offhand().x() && l.offhand().right() <= l.inventory().x(), at);
        assertEquals(l.inventory().x(), l.hotbar().x(), at);
        assertTrue(l.hotbar().y() >= l.inventory().bottom(), at);
    }

    @Test
    void settingsPageGetsRoomOnlyWhenTheScreenHasIt() {
        assertEquals(VaultLayout.SETTINGS_MIN_H, VaultLayout.settingsH(72, 540, false));
        assertEquals(180, VaultLayout.settingsH(180, 540, false), "never smaller than the band");
        int tight = VaultLayout.settingsH(113, 270, true);
        assertTrue(tight >= 113 && tight < VaultLayout.SETTINGS_MIN_H, "a short window gives what it can: " + tight);
    }

    @Test
    void statusLineTakesARow() {
        VaultLogic.Grid g = grid(60, SCREENS[0], false);
        Layout off = VaultLayout.of(g, 0, false, false), on = VaultLayout.of(g, 0, true, false);
        assertNull(off.status());
        assertNotNull(on.status());
        assertEquals(off.height() + VaultLayout.STATUS_H + VaultLayout.GAP, on.height());
        assertEquals(VaultLayout.maxRows(540, false), VaultLayout.maxRows(540 + VaultLayout.STATUS_H + VaultLayout.GAP, true), "the status row costs its height");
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
