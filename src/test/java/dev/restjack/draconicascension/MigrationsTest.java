package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Migrations (#145). The table checks guard every future line; the rest is the template for a removal's own test:
 * copy a case, swap the fake data for the real old save, and keep the "nothing lost" check.
 */
class MigrationsTest {
    // DA tier scale, as in RiftLogic / VaultLogic
    static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3;

    @Test
    void blockMovesAreValid() {
        for (var e : Migrations.blocks().entrySet()) {
            String old = e.getKey(), to = e.getValue().to();
            assertFalse(Renames.table().containsKey(old), old + " is in Renames and in Migrations");
            assertNotEquals(old, to, old + " moves to itself");
            if (to.contains(":")) continue; // another mod's block: checked in game by LoadMigrations.moved
            assertNull(Migrations.block(to), old + " moves to a block that is itself moved");
            assertFalse(Renames.table().containsKey(to), old + " moves to an old (renamed) name");
        }
    }

    /** #129: every old inverted light and lamp loads as the plain one of its tier, in the other redstone mode. */
    @Test
    void invertedLightsLoadAsThePlainLightInTheOtherMode() {
        java.util.Set<String> modes = new java.util.HashSet<>();
        for (var m : dev.restjack.draconicascension.ui.RedstoneControl.LIGHT.modes()) modes.add(m.id);
        int lines = 0;
        for (String t : dev.restjack.draconicascension.deco.DecoIds.LIGHT_TIERS) {
            var id = t.equals(dev.restjack.draconicascension.deco.DecoIds.RAINBOW) ? dev.restjack.draconicascension.deco.DecoIds.rainbowIds()
                    : dev.restjack.draconicascension.deco.DecoIds.ids(t);
            assertEquals(new Migrations.BlockMove(id.get("light"), Map.of("mode", "with_signal")), Migrations.block(id.get("inv_light")), t + " light");
            assertTrue(Migrations.hidden(id.get("inv_light")));
            assertFalse(Migrations.hidden(id.get("light")));
            lines++;
            if (!id.containsKey("inv_lamp")) continue;
            assertEquals(new Migrations.BlockMove(id.get("lamp"), Map.of("mode", "without_signal")), Migrations.block(id.get("inv_lamp")), t + " lamp");
            lines++;
        }
        assertEquals(9, lines, "5 lights (4 tiers and rainbow) and 4 lamps");
        for (var move : Migrations.blocks().values())
            if (move.state().containsKey("mode")) assertTrue(modes.contains(move.state().get("mode")), move + ": not a light mode");
    }

    /** #107: the Rift Meter hands its data to a Monitor; its old names (Rift Relay, Rift Alarm) follow it. */
    @Test
    void riftMeterIsHandedOverToTheMonitor() {
        assertEquals(Map.of("rift_meter", "core_monitor"), Migrations.handovers());
        assertEquals(new Migrations.BlockMove("core_monitor", Map.of()), Migrations.block("rift_meter"));
        assertTrue(Migrations.hidden("rift_meter"));
        assertFalse(Migrations.hidden("core_monitor"));
        assertEquals(List.of("rift_meter"), Migrations.handedOverInto("core_monitor"));
        assertEquals(List.of(), Migrations.handedOverInto("rift_meter"));
        assertNull(Migrations.merge("rift_meter"), "a handover is not also a merge");
    }

    /**
     * #128: the Creative Rift Void Crystal merged into the Creative Rift Crystal (Void mode). A merge is not also a
     * rename or a block move, its item is hidden, and the new block is never itself moved or renamed.
     */
    @Test
    void creativeVoidCrystalMergesIntoTheCreativeRiftCrystal() {
        assertEquals(new Migrations.Merge("creative_rift_crystal", "void"), Migrations.merge("creative_rift_void_crystal"));
        assertEquals(List.of("creative_rift_void_crystal"), Migrations.mergedInto("creative_rift_crystal"));
        assertTrue(Migrations.hidden("creative_rift_void_crystal"), "old item: no tab, no JEI, no recipe");
        assertFalse(Migrations.hidden("creative_rift_crystal"));
        for (var e : Migrations.merges().entrySet()) {
            assertFalse(Renames.table().containsKey(e.getKey()), e.getKey() + " is also a rename");
            assertNull(Migrations.block(e.getKey()), e.getKey() + " is also a block move");
            assertNull(Migrations.merge(e.getValue().to()), e.getKey() + " merges into a merged block");
            assertFalse(Renames.table().containsKey(e.getValue().to()), e.getKey() + " merges into an old (renamed) name");
        }
    }

    @Test
    void stateLinesParse() {
        assertEquals(Map.of("mode", "off_with_signal", "lit", "true"), Migrations.parseState("mode=off_with_signal", "lit=true"));
        assertThrows(IllegalArgumentException.class, () -> Migrations.parseState("mode"));
        assertThrows(IllegalArgumentException.class, () -> Migrations.parseState("=x"));
        assertThrows(IllegalArgumentException.class, () -> Migrations.parseState("a=1", "a=2"));
    }

    /** Template, setting to setting: an old watch list 0..5 loses "energy level" (5); it loads as the default (0). */
    @Test
    void removedSettingLoadsAsItsNewValue() {
        int count = 5, fallback = 0, energyLevel = 5;
        assertEquals(0, Migrations.setting(energyLevel, count, fallback, energyLevel, 0), "the removed value maps to its new one");
        for (int kept = 0; kept < count; kept++) assertEquals(kept, Migrations.setting(kept, count, fallback), "kept values keep their number");
        assertEquals(fallback, Migrations.setting(42, count, fallback), "a broken value loads as the fallback");
        assertEquals(fallback, Migrations.setting(-1, count, fallback));
    }

    /** Template, removed slot: items go into the kept slots; what does not fit comes back to drop. None vanish. */
    @Test
    void removedSlotItemsAreNeverLost() {
        // fake inventory: 2 kept slots of up to 64, "stacks" are counts (0 = empty)
        int[] kept = {60, 0};
        List<Integer> removed = List.of(10, 0, 64, 64);
        int before = kept[0] + kept[1] + removed.stream().mapToInt(Integer::intValue).sum();
        List<Integer> left = Migrations.rehome(removed, n -> {
            for (int s = 0; s < kept.length && n > 0; s++) {
                int put = Math.min(64 - kept[s], n);
                kept[s] += put;
                n -= put;
            }
            return n;
        }, n -> n == 0);
        assertArrayEquals(new int[]{64, 64}, kept, "kept slots filled first");
        int after = kept[0] + kept[1] + left.stream().mapToInt(Integer::intValue).sum();
        assertEquals(before, after, "nothing lost: kept + dropped = before");
        assertEquals(List.of(6, 64), new ArrayList<>(left), "what did not fit is handed back to drop");
    }

    /** Tier rule: a Wyvern-based ladder (Compact Core, Rift Magnet) gains Drake as a new int; saved 0..2 keep their tier. */
    @Test
    void newLowerTierKeepsSavedInts() {
        int[] before = {WYVERN, DRACONIC, CHAOTIC};
        int[] after = {WYVERN, DRACONIC, CHAOTIC, DRAKE};
        for (int saved = 0; saved < before.length; saved++)
            assertEquals(Migrations.tierOf(saved, before), Migrations.tierOf(saved, after), "saved " + saved + " keeps its tier");
        assertEquals(3, Migrations.codeOf(DRAKE, after), "Drake is saved as the next free int");
        assertEquals(-1, Migrations.codeOf(DRAKE, before), "no Drake before");
        for (int tier = DRAKE; tier <= CHAOTIC; tier++) assertEquals(tier, Migrations.tierOf(Migrations.codeOf(tier, after), after), "round trip");
        assertEquals(WYVERN, Migrations.tierOf(9, after), "a broken int reads as what 0 always meant");
    }

    @Test
    void channelLogIsDroppedOnLoad() {
        // #93: the channel log left every screen; old saves drop its key (RiftData step 2 uses this list)
        assertEquals(List.of("log"), Migrations.dropped("rift_channel"));
        assertEquals(List.of(), Migrations.dropped("no_such_data"), "nothing dropped elsewhere");
        assertThrows(UnsupportedOperationException.class, () -> Migrations.dropped("rift_channel").add("x"), "read-only");
    }

    @Test
    void riftAlertMutesAreDroppedOnLoad() {
        // #95: the Rift Crystal's chat alerts are gone; the players' mutes in the Rift data drop (RiftData step 3)
        assertEquals(List.of("mutes"), Migrations.dropped("rift_data"));
        assertEquals(List.of("log"), Migrations.dropped("rift_channel"), "the channel's own list is separate");
    }

    @Test
    void vaultMessageSwitchesMoveToTheScreensSection() {
        // #130: an old client file's [riftVault] statusLine / popupHints pair becomes [screens] messages
        assertNull(Migrations.vaultMessages(false, true), "the old defaults: nothing to move");
        assertEquals(dev.restjack.draconicascension.ui.MessageStyle.LINE, Migrations.vaultMessages(true, false));
        assertEquals(dev.restjack.draconicascension.ui.MessageStyle.BOTH, Migrations.vaultMessages(true, true));
        assertEquals(dev.restjack.draconicascension.ui.MessageStyle.BOTH, Migrations.vaultMessages(false, false),
                "both off (a hand-edited file) showed both on the old screen");
        for (boolean line : new boolean[]{false, true})
            for (boolean popup : new boolean[]{false, true}) {
                var moved = Migrations.vaultMessages(line, popup);
                var shown = moved == null ? dev.restjack.draconicascension.ui.MessageStyle.DEFAULT : moved;
                // what the old screen showed: the line when its switch was on or the pop-ups were off; pop-ups when on or the line off
                assertEquals(line || !popup, shown.line(), "line " + line + " popup " + popup);
                assertEquals(popup || !line, shown.popup(), "line " + line + " popup " + popup);
            }
    }

    /**
     * #542: the retired quarry modules (Overclock, Safe Edges) stay registered for old worlds but are hidden: no
     * creative tab, no JEI entry, no Information page. The modules the quarry takes, and the Laser Drill's own Muffler
     * (retired in the quarry only), still show.
     */
    @Test
    void retiredQuarryModulesAreHidden() {
        assertTrue(Migrations.hidden("quarry_module_overclock"));
        assertTrue(Migrations.hidden("quarry_module_safe_edges"));
        assertNull(dev.restjack.draconicascension.compat.JeiInfo.family("quarry_module_overclock"), "no JEI page");
        assertFalse(Migrations.hidden("quarry_module_speed"));
        assertFalse(Migrations.hidden("quarry_module_auto_smelt"));
        assertFalse(Migrations.hidden("item_drake_laser_muffler"));
        assertEquals("quarry_module", dev.restjack.draconicascension.compat.JeiInfo.family("quarry_module_speed"));
        for (var k : dev.restjack.draconicascension.quarry.QuarryModules.Kind.values())
            if (k.own()) assertEquals(k.retired(), Migrations.hidden("quarry_module_" + k.key), k.key);
    }
}
