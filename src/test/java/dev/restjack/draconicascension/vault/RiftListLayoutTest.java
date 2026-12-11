package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.FontWidths;
import dev.restjack.draconicascension.ui.NumberFormat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.vault.RiftListLayout.Cols;
import dev.restjack.draconicascension.vault.RiftListLayout.Rect;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import static dev.restjack.draconicascension.vault.RiftListLayout.*;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Issue #1: the Vault Tablet / Vault Terminal list (design A) fits 320 x 240 and every GUI scale, its parts don't
 * overlap, and the en_us texts fit their places at worst-case numbers, measured with Minecraft's default font widths
 * (so nothing is cut off in game). Like {@code VaultLayoutTest}; long names and modded dimension names may still be
 * trimmed with "..." (the row tooltip has them in full). Every text is full size since #177 (no 3/4-size text), and the
 * widths are checked in both looks (pixel font and Smooth screen text) where the smooth font table is at hand.
 */
class RiftListLayoutTest {
    /** GUI-pixel screens: scale 2, 3 and 4 at 1080p, scale 2 at 1440p, and the style rule's 320 x 240. */
    private static final int[][] SCREENS = {{960, 540}, {640, 360}, {480, 270}, {1280, 720}, {320, 240}};
    private static final JsonObject LANG;

    static {
        try {
            LANG = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The wider of Minecraft's pixel font and the smooth font (#79): a text fits a place when this fits. */
    static int width(String s) {
        return FontWidths.widest(s);
    }

    private static String tr(String key, Object... args) {
        String full = "screen.draconicascension.rift_list." + key;
        assertTrue(LANG.has(full), "missing " + full);
        return String.format(Locale.ROOT, LANG.get(full).getAsString(), args);
    }

    private static String lang(String key) {
        return LANG.get(key).getAsString();
    }

    @Test
    void fitsEveryScreen() {
        for (int[] s : SCREENS) assertTrue(fits(s[0], s[1]), "fits " + s[0] + "x" + s[1]);
        assertTrue(W + 2 * FRAME <= 320 && H + 2 * FRAME <= 240, "style rule: 320 x 240 with the frame");
    }

    @Test
    void partsStayInsideAndApart() {
        Rect window = new Rect(0, 0, W, H);
        List<Rect> parts = List.of(new Rect(P, TITLE_Y - 1, CW, 10), new Rect(P, BAR_Y - 1, CW, LINE2_Y + 9 - BAR_Y + 1), search(),
                RiftListLayout.sort(), dir(), new Rect(P, CHIPS_Y, CW, CHIP_H), list(), footer());
        for (int i = 0; i < parts.size(); i++) {
            assertTrue(parts.get(i).inside(window), "part " + i + " inside");
            for (int j = i + 1; j < parts.size(); j++) assertTrue(!parts.get(i).overlaps(parts.get(j)), "parts " + i + " and " + j + " overlap");
        }
        // the sort menu opens below its button and stays in the window
        assertTrue(TOOLS_Y + TOOLS_H + 1 + RiftListLogic.SORTS.length * 11 + 1 <= H);
        // the pop-up hint sits inside the list
        assertTrue(LIST_Y + LIST_H - TOAST_H - 2 >= LIST_Y);
    }

    @Test
    void rowColumnsFit() {
        for (boolean scrolls : new boolean[]{false, true}) {
            int rw = rowW(scrolls);
            Cols c = cols(rw);
            String at = scrolls ? "with the scrollbar" : "no scrollbar";
            assertTrue(c.nameW() >= NAME_MIN, at + ": name column " + c.nameW());
            assertTrue(c.nameX() >= KEYS_X + 12, at + ": name after the keys");
            assertTrue(c.nameX() + c.nameW() + COL_GAP <= c.fillX(), at + ": name before the fill bar");
            assertTrue(c.fillX() + FILL_W <= c.whereX(), at + ": fill bar before where");
            assertTrue(c.whereX() + WHERE_W < c.actsX(), at + ": where before the hover actions");
            assertTrue(c.actsX() + ACTS_W <= rw, at + ": actions inside the row");
        }
    }

    @Test
    void headerTextsFit() {
        for (int t = 0; t < 4; t++) {
            String title = lang("item.draconicascension." + VaultLogic.TIER_NAMES[t] + "_rift_tablet");
            String right = tr("paired", 24, 24);
            assertTrue(width(title) + width(right) + 8 <= CW, title);
        }
        assertTrue(width(lang("block.draconicascension.rift_terminal")) + width(tr("this_dim")) + 8 <= CW);
        // the charge numbers leave a real bar
        for (long cap : new long[]{2_000_000L, 128_000_000L, 999_000_000L}) {
            String nums = tr("op", NumberFormat.shortNum(cap - 1), NumberFormat.shortNum(cap));
            assertTrue(CW - width(nums) - BAR_GAP >= BAR_MIN, nums);
        }
        // the cost line (its own line, not trimmed)
        assertTrue(width(tr("open_cost", NumberFormat.shortNum(999_000L), 16)) <= CW);
        // the terminal's status line (#119), every state, at a big draw
        for (String k : new String[]{"ready", "no_power", "too_far", "near"})
            assertTrue(width("\u2714 " + tr("status." + k, NumberFormat.shortNum(999_000L))) <= CW, k);
    }

    @Test
    void toolsAndChipsFit() {
        assertTrue(width(tr("search")) <= searchW() - 16, "search hint");
        for (String k : RiftListLogic.SORTS) {
            String s = tr("sort", tr("sort." + k));
            assertTrue(width(s) <= SORT_W - 14, s + " on the sort button");
            assertTrue(width(tr("sort." + k)) + 12 <= SORT_W, k + " in the sort menu");
        }
        int sum = 0;
        for (String f : RiftListLogic.FILTERS) {
            String label = f.equals("all") ? tr("filter.all") : lang("vault.draconicascension.scope." + f);
            sum += chipW(width(label), width("999")) + CHIP_GAP;
        }
        assertTrue(sum <= CW, "chips with 3-digit counts: " + sum);
    }

    @Test
    void rowTextsFit() {
        Cols c = cols(rowW(true));
        // slots under the fill bar, up to the most a channel can have
        String slots = tr("slots", NumberFormat.full(VaultLogic.MAX_SLOTS), NumberFormat.full(VaultLogic.MAX_SLOTS));
        assertTrue(width(slots) <= FILL_W, slots);
        // where: the short refusals, the vanilla dimensions, distances up to the world border
        for (String why : new String[]{"no_access", "dimension", "reach", "charge", "power", "gone"}) {
            String s = tr("why." + why);
            assertTrue(width(s) <= WHERE_W, s);
        }
        for (String d : new String[]{"minecraft:overworld", "minecraft:the_nether", "minecraft:the_end"}) {
            String s = RiftListLogic.dimName(d);
            assertTrue(width(s) <= WHERE_W, s);
        }
        // distances up to 9,999 km show whole; farther ones are trimmed (the row tooltip has the distance)
        assertTrue(width(tr("dist", NumberFormat.full(9_999_999L))) <= WHERE_W, "9,999,999 m");
        assertTrue(width(tr("no_vault")) <= WHERE_W);
        // a tier name and a 10-letter player name side by side (Personal); a longer name is trimmed, full in the row tooltip
        for (int t = 0; t < 4; t++) {
            String tier = lang("vault.draconicascension.tier." + VaultLogic.TIER_NAMES[t]);
            // both in the row's one font (#327: not the pixel font's tier with the smooth font's W's)
            assertTrue(FontWidths.widestLine(tier, "W".repeat(10)) + 3 <= c.nameW(), tier + " + owner");
        }
        // #328: a Tank row's kind took the owner's room ("Draconic Tank" left about 7 wide letters), so it says "Tank" in
        // the tier's colour
        assertTrue(FontWidths.widestLine(lang("vault.draconicascension.tier.draconic") + " " + tr("tank.word"), "W".repeat(10)) + 3 > c.nameW(),
                "the issue's cut");
        assertTrue(FontWidths.widestLine(tr("tank.word"), "W".repeat(10)) + 3 <= c.nameW(), "Tank + owner");
        // a channel name of 18 wide letters in the pixel font, 15 in the smooth font (#327: its W is 8 px as drawn, not
        // the 7 the old measure gave; the fill bar and "where" columns need their width for the pixel font's numbers)
        assertTrue(FontWidths.pixel("W".repeat(18)) <= c.nameW(), "18 letters of name, pixel font");
        assertTrue(FontWidths.smooth("W".repeat(15)) <= c.nameW(), "15 letters of name, smooth font");
        // section headings
        for (RiftListLogic.Section s : RiftListLogic.Section.values()) {
            String t = tr("sect." + s.id).toUpperCase(Locale.ROOT);
            assertTrue(width(t) + 10 <= rowW(true), t);
        }
    }

    @Test
    void footerAndMenuFit() {
        String rmb = tr("key.rmb"), sneak = tr("key.sneak");
        int rmbW = keyW(width(rmb)), sneakW = keyW(width(sneak));
        int rightPart = width(" " + tr("foot.list")) + rmbW + KEY_GAP + sneakW;
        assertTrue(rightPart <= CW / 2, "footer right half: " + rightPart);
        // the left half shows the reopen hint; with no vault opened yet it is not cut
        assertTrue(rmbW + width(" " + tr("foot.reopens", tr("foot.last"))) <= CW / 2, "footer left half");
        // the key caps and the texts fit the footer's height (9 px text in a 10 px cap, inside the 11 px footer)
        assertTrue(1 + 10 <= FOOT_H + 1 && FOOT_Y + 1 + 10 <= H, "footer height");
        for (String k : new String[]{"menu.open", "pin", "unpin", "rename", "unpair"}) assertTrue(width(tr(k)) + 12 <= W, k);
        assertTrue(width(tr("menu.open_cost", NumberFormat.shortNum(999_000L))) + 12 <= W);
    }

    @Test
    void clickMessagesFitThePopUp() {
        String name = "W".repeat(12);
        String[] msgs = {tr("msg.search"), tr("msg.sort_open"), tr("msg.sort_closed"), tr("msg.sorted", tr("sort.dist")),
                tr("msg.sorted_rev", tr("sort.dist")), tr("msg.filter_all", 999), tr("msg.filter_all_one", 1), tr("msg.filter_scope", 999, lang("vault.draconicascension.scope.personal")),
                tr("msg.filter_scope_one", 1, lang("vault.draconicascension.scope.personal")),
                tr("msg.filter_none", lang("vault.draconicascension.scope.personal")), tr("msg.label_cleared"), tr("msg.rename_cancelled"),
                tr("msg.opening", name), tr("msg.pinned", name), tr("msg.unpinned", name), tr("msg.unpaired", name), tr("msg.menu", name),
                tr("msg.menu_closed"), tr("msg.label_saved", name), tr("scroll"), tr("unpair.arm", name)};
        for (String m : msgs) assertTrue(width(m) <= CW - 16, m + " (" + width(m) + ")");
    }
}
