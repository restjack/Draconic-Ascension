package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.Features;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.ward.WardLogic;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** #669: blocks with a built-in crystal on the Crystal Weave: the Binder's rule, the range, the ports and what they read. */
class WeaveBuiltInsTest {
    private static WeaveBuiltIns.Link decide(boolean on, boolean both, boolean relayLists, boolean other, int used, int max, boolean inRange) {
        return WeaveBuiltIns.decide(on, true, both, relayLists, other, used, max, inRange);
    }

    @Test
    void binderRule() {
        assertEquals(WeaveBuiltIns.Link.THREAD, WeaveBuiltIns.decide(true, false, false, false, false, 0, 4, true), "an I/O makes a thread, as before");
        assertEquals(WeaveBuiltIns.Link.THREAD, WeaveBuiltIns.decide(false, false, false, false, false, 0, 4, true), "the switch only covers Relays");
        assertEquals(WeaveBuiltIns.Link.OFF, decide(false, false, false, false, 0, 4, true), "switch off: refused");
        assertEquals(WeaveBuiltIns.Link.UNLINK, decide(false, true, true, false, 0, 4, true), "#682: switch off: the Binder still unlinks");
        assertEquals(WeaveBuiltIns.Link.MAKE, decide(true, false, false, false, 0, 4, true));
        assertEquals(WeaveBuiltIns.Link.UNLINK, decide(true, true, true, false, 4, 4, true), "linked both ways: unlinked, even when full");
        assertEquals(WeaveBuiltIns.Link.FULL, decide(true, false, false, false, 4, 4, true), "every link slot taken");
        assertEquals(WeaveBuiltIns.Link.MAKE, decide(true, false, true, false, 4, 4, true), "#658: one-way (the Relay lists it) is made whole, no new slot");
        assertEquals(WeaveBuiltIns.Link.OTHER, decide(true, false, false, true, 0, 4, true), "linked to another Relay");
        assertEquals(WeaveBuiltIns.Link.FAR, decide(true, false, false, false, 0, 4, false));
    }

    @Test
    void rangeIsTheLowerTier() {
        WeaveLogic.Tuning u = WeaveLogic.DEFAULT;
        int drake = u.range()[0], chaotic = u.range()[3];
        assertTrue(drake < chaotic);
        assertTrue(WeaveBuiltIns.inRange(u, 0, 3, (double) drake * drake), "a Drake block reaches a Chaotic Relay at the Drake range");
        assertFalse(WeaveBuiltIns.inRange(u, 0, 3, (double) (drake + 1) * (drake + 1)), "but no further");
        assertFalse(WeaveBuiltIns.inRange(u, 3, 0, (double) (drake + 1) * (drake + 1)), "a Drake Relay limits a Chaotic block the same way");
        assertTrue(WeaveBuiltIns.inRange(u, 4, 3, (double) chaotic * chaotic), "a Creative block counts as Chaotic");
    }

    @Test
    void fixedPorts() {
        WeaveBuiltIns.Kind w = WeaveBuiltIns.WARD, q = WeaveBuiltIns.QUARRY;
        assertSame(w, WeaveBuiltIns.kind("ward"));
        assertSame(q, WeaveBuiltIns.kind("quarry"));
        assertNull(WeaveBuiltIns.kind("nope"), "an unknown kind loads as nothing");
        assertEquals(new WeaveBuiltIns.Port("threat", WeaveSides.REDSTONE, WeaveSides.IN), w.port(WeaveBuiltIns.WARD_THREAT));
        assertEquals(new WeaveBuiltIns.Port("low_power", WeaveSides.REDSTONE, WeaveSides.IN), w.port(WeaveBuiltIns.WARD_LOW));
        assertEquals(new WeaveBuiltIns.Port("food", WeaveSides.ITEMS, WeaveSides.OUT), w.port(WeaveBuiltIns.WARD_FOOD));
        assertEquals(new WeaveBuiltIns.Port("items", WeaveSides.ITEMS, WeaveSides.IN), q.port(WeaveBuiltIns.QUARRY_ITEMS));
        assertEquals(new WeaveBuiltIns.Port("pause", WeaveSides.REDSTONE, WeaveSides.OUT), q.port(WeaveBuiltIns.QUARRY_PAUSE));
        assertEquals(new WeaveBuiltIns.Port("status", WeaveSides.REDSTONE, WeaveSides.IN), q.port(WeaveBuiltIns.QUARRY_STATUS));
        assertEquals("weave.draconicascension.builtin.ward.low_power", w.portKey(WeaveBuiltIns.WARD_LOW));
        assertThrows(IllegalStateException.class, () -> WeaveBuiltIns.kind("ward", new WeaveBuiltIns.Port("x", 0, 0)), "a kind id is used once");
    }

    @Test
    void everyPortHasItsWords() throws Exception {
        String lang = Files.readString(Path.of("src/main/resources/assets/draconicascension/lang/en_us.json"));
        for (WeaveBuiltIns.Kind k : WeaveBuiltIns.kinds())
            for (int i = 0; i < k.ports().size(); i++)
                for (String key : new String[]{k.portKey(i), k.portKey(i) + ".info"})
                    assertTrue(lang.contains("\"" + key + "\""), "missing " + key);
    }

    @Test
    void wardPorts() {
        assertEquals(15, WeaveBuiltIns.wardThreat(true, 100, 100), "a mob turned away just now");
        assertEquals(15, WeaveBuiltIns.wardThreat(true, 100, 100 + WeaveBuiltIns.THREAT_TICKS - 1));
        assertEquals(0, WeaveBuiltIns.wardThreat(true, 100, 100 + WeaveBuiltIns.THREAT_TICKS), "5 seconds later it goes off");
        assertEquals(0, WeaveBuiltIns.wardThreat(true, -1, 5), "never");
        assertEquals(0, WeaveBuiltIns.wardThreat(false, 100, 100), "a ward that is down warns of nothing");
        assertEquals(0, WeaveBuiltIns.wardThreat(true, 200, 100), "a time from before a world reload does not count");
        assertEquals(0, WeaveBuiltIns.wardLow(WardLogic.RUN));
        assertEquals(15, WeaveBuiltIns.wardLow(WardLogic.LOW));
        assertEquals(15, WeaveBuiltIns.wardLow(WardLogic.DOWN));
        assertEquals(0, WeaveBuiltIns.wardLow(WardLogic.OFF), "switched off by its own redstone is not low power");
    }

    @Test
    void quarryStatus() {
        Set<QuarryMath.State> on = new HashSet<>();
        for (QuarryMath.State s : QuarryMath.State.values()) if (WeaveBuiltIns.quarryStatus(s) == 15) on.add(s);
        assertEquals(Set.of(QuarryMath.State.RUNNING, QuarryMath.State.LOADING, QuarryMath.State.RESTORING), on);
    }

    @Test
    void partTwoPorts() {
        assertSame(WeaveBuiltIns.SOLAR, WeaveBuiltIns.kind("solar"));
        assertSame(WeaveBuiltIns.FIELD, WeaveBuiltIns.kind("field"));
        assertSame(WeaveBuiltIns.CHARGER, WeaveBuiltIns.kind("charger"));
        assertEquals(List.of(new WeaveBuiltIns.Port("producing", WeaveSides.REDSTONE, WeaveSides.IN)), WeaveBuiltIns.SOLAR.ports(),
                "the Solar Crystal gives redstone only: no power port while Weave energy does not cross links (#228)");
        assertEquals(List.of(new WeaveBuiltIns.Port("control", WeaveSides.REDSTONE, WeaveSides.OUT)), WeaveBuiltIns.FIELD.ports());
        assertEquals(List.of(new WeaveBuiltIns.Port("growing", WeaveSides.REDSTONE, WeaveSides.IN)), WeaveBuiltIns.CHARGER.ports(),
                "the charger gives its status: no power port while Weave energy does not cross links (#228)");
        for (WeaveBuiltIns.Kind k : WeaveBuiltIns.kinds())
            for (WeaveBuiltIns.Port p : k.ports())
                assertNotEquals(WeaveSides.ENERGY, p.type(), k.id() + "." + p.id() + ": a built-in port never carries energy over a link");
    }

    @Test
    void solarProducing() {
        assertEquals(0, WeaveBuiltIns.solarProducing(0), "night, no sky or switched off");
        assertEquals(15, WeaveBuiltIns.solarProducing(1));
        assertEquals(15, WeaveBuiltIns.solarProducing(Long.MAX_VALUE));
        assertEquals(0, WeaveBuiltIns.solarProducing(-5), "never a negative output");
    }

    @Test
    void fieldControlIsARedstoneSignal() {
        assertFalse(WeaveBuiltIns.fieldSignal(false, 0));
        assertTrue(WeaveBuiltIns.fieldSignal(false, 1), "any power on the colour is a signal");
        assertTrue(WeaveBuiltIns.fieldSignal(true, 0), "a wire next to it still counts");
        assertTrue(WeaveBuiltIns.fieldSignal(true, 15));
        // the crystal's own Control setting then decides, as for a wire
        assertTrue(FieldLogic.redstoneAllows(FieldLogic.RS_IGNORE, WeaveBuiltIns.fieldSignal(false, 15)), "Always on ignores it");
        assertTrue(FieldLogic.redstoneAllows(FieldLogic.RS_NEED_SIGNAL, WeaveBuiltIns.fieldSignal(false, 15)), "With signal: the Weave turns it on");
        assertFalse(FieldLogic.redstoneAllows(FieldLogic.RS_NEED_SIGNAL, WeaveBuiltIns.fieldSignal(false, 0)));
        assertFalse(FieldLogic.redstoneAllows(FieldLogic.RS_NEED_NO_SIGNAL, WeaveBuiltIns.fieldSignal(false, 15)), "Without signal: the Weave turns it off");
        assertTrue(FieldLogic.redstoneAllows(FieldLogic.RS_NEED_NO_SIGNAL, WeaveBuiltIns.fieldSignal(false, 0)));
    }

    @Test
    void chargerGrowing() {
        // CompanionChargerTile.Status by name (the block entity classes are not on the unit test classpath)
        Set<String> on = new HashSet<>();
        for (String s : List.of("EMPTY", "GROWING", "UPGRADING", "NEEDS_MATERIAL", "NO_POWER", "NO_SPACE", "LIMIT", "REFUSED"))
            if (WeaveBuiltIns.chargerGrowing(s) == 15) on.add(s);
        assertEquals(Set.of("GROWING", "UPGRADING"), on, "only while it regrows or upgrades with power");
        WeaveLogic.Tuning u = WeaveLogic.DEFAULT;
        int drake = u.range()[0], chaotic = u.range()[3];
        assertTrue(WeaveBuiltIns.inRange(u, WeaveBuiltIns.NO_TIER, 3, (double) chaotic * chaotic), "no tier of its own: a Chaotic Relay's range");
        assertFalse(WeaveBuiltIns.inRange(u, WeaveBuiltIns.NO_TIER, 0, (double) (drake + 1) * (drake + 1)), "a Drake Relay's range limits it");
    }

    @Test
    void theSwitch() {
        Features.Feature f = Features.get(WeaveBuiltIns.FEATURE);
        assertNotNull(f);
        assertFalse(f.defaultOn(), "a new switch is off until the owner tries it");
        assertTrue(Features.NO_RECIPE.contains(WeaveBuiltIns.FEATURE));
        boolean[] seen = new boolean[2];
        WeaveBuiltIns.withSwitchForTest(true, () -> seen[0] = WeaveBuiltIns.enabled());
        WeaveBuiltIns.withSwitchForTest(false, () -> seen[1] = WeaveBuiltIns.enabled());
        assertTrue(seen[0]);
        assertFalse(seen[1]);
    }
}
