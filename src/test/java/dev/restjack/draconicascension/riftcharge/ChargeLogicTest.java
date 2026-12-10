package dev.restjack.draconicascension.riftcharge;

import dev.restjack.draconicascension.riftcharge.ChargeLogic.Allocation;
import dev.restjack.draconicascension.riftcharge.ChargeLogic.Candidate;
import dev.restjack.draconicascension.riftcharge.ChargeLogic.Group;
import dev.restjack.draconicascension.riftcharge.ChargeLogic.Item;
import dev.restjack.draconicascension.riftcharge.ChargeLogic.Reach;
import dev.restjack.draconicascension.riftcharge.ChargeLogic.Settings;
import dev.restjack.draconicascension.riftcharge.ChargeLogic.Switch;
import dev.restjack.draconicascension.ui.StatusState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static dev.restjack.draconicascension.riftcharge.ChargeLogic.key;
import static org.junit.jupiter.api.Assertions.*;

class ChargeLogicTest {

    private static long sum(List<Allocation> a) {
        return a.stream().mapToLong(Allocation::amount).sum();
    }

    @Test
    void primaryAloneWhenItKeepsUp() {
        var a = ChargeLogic.select(List.of(new Candidate(1, true, 0, true, 1000), new Candidate(2, false, 0, true, 1000)), 500);
        assertEquals(List.of(new Allocation(1, 500, true)), a);
    }

    @Test
    void backupCoversOnlyWhatIsMissing() {
        var a = ChargeLogic.select(List.of(new Candidate(1, true, 0, true, 300), new Candidate(2, false, 0, true, 1000)), 500);
        assertEquals(List.of(new Allocation(1, 300, true), new Allocation(2, 200, false)), a);
        assertEquals(500, sum(a));
    }

    @Test
    void onlyOnePrimaryIsUsedEvenIfItCantKeepUp() {
        var a = ChargeLogic.select(List.of(new Candidate(1, true, 0, true, 100), new Candidate(2, true, 1, true, 100),
                new Candidate(3, false, 5, true, 1000)), 500);
        assertEquals(2, a.get(0).id(), "higher priority number wins (#149)");
        assertEquals(2, a.size());
        assertEquals(3, a.get(1).id(), "the second primary is skipped, the backup covers the rest");
        assertEquals(500, sum(a));
    }

    @Test
    void offlineOrEmptyPrimaryFailsOverToBackupsByPriority() {
        var a = ChargeLogic.select(List.of(new Candidate(1, true, 0, false, 1000), new Candidate(2, false, 1, true, 1000),
                new Candidate(3, false, 3, true, 50), new Candidate(4, true, 0, true, 0)), 400);
        assertEquals(List.of(new Allocation(3, 50, false), new Allocation(2, 350, false)), a);
    }

    @Test
    void noDoubleChargingSameChargerTwice() {
        // two copies of one card in one charger: two slots, one charger id -> used once, never over its supply
        var a = ChargeLogic.select(List.of(new Candidate(7, true, 0, true, 100), new Candidate(7, false, 0, true, 100)), 1000);
        assertEquals(1, a.size());
        assertEquals(100, sum(a));
    }

    @Test
    void neverMoreThanNeedOrSupply() {
        var c = List.of(new Candidate(1, true, 0, true, 70), new Candidate(2, false, 0, true, 70), new Candidate(3, false, 1, true, 70));
        for (long need = 0; need < 300; need += 7) {
            var a = ChargeLogic.select(c, need);
            assertTrue(sum(a) <= need);
            assertEquals(Math.min(need, 210), sum(a));
            for (Allocation x : a) assertTrue(x.amount() > 0 && x.amount() <= 70);
        }
    }

    @Test
    void failoverAlerts() {
        assertEquals(Switch.TO_BACKUP, ChargeLogic.failover(1, true, 2, false, true));
        assertEquals(Switch.TO_PRIMARY, ChargeLogic.failover(2, false, 1, true, true));
        assertEquals(Switch.NONE, ChargeLogic.failover(1, true, 1, true, true));
        assertEquals(Switch.NONE, ChargeLogic.failover(ChargeLogic.NONE, false, 1, true, true), "starting is not a failover");
        assertEquals(Switch.LOST, ChargeLogic.failover(1, true, ChargeLogic.NONE, false, true));
        assertEquals(Switch.NONE, ChargeLogic.failover(1, true, ChargeLogic.NONE, false, false), "everything full: no alarm");
        assertEquals(Switch.NONE, ChargeLogic.failover(2, false, 3, false, true), "backup to backup is quiet");
    }

    @Test
    void feeMaths() {
        assertEquals(0, ChargeLogic.cost(0, 10));
        assertEquals(110, ChargeLogic.cost(100, 10));
        assertEquals(2, ChargeLogic.cost(1, 10), "a fee never rounds to free");
        assertEquals(100, ChargeLogic.cost(100, 0));
        for (long stored : new long[]{0, 1, 2, 109, 110, 111, 999_999, 1_000_000_007L}) {
            for (double fee : new double[]{0, 2.5, 10, 33}) {
                long d = ChargeLogic.affordable(stored, fee);
                assertTrue(ChargeLogic.cost(d, fee) <= stored, stored + " @ " + fee);
                assertTrue(ChargeLogic.cost(d + 1, fee) > stored, "largest affordable " + stored + " @ " + fee);
            }
        }
        assertEquals(15, ChargeLogic.feePercent(5, 10, true));
        assertEquals(5, ChargeLogic.feePercent(5, 10, false));
        assertEquals(0, ChargeLogic.upkeep(0, 50));
        assertEquals(150, ChargeLogic.upkeep(3, 50));
    }

    @Test
    void tiers() {
        assertArrayEquals(new String[]{"drake", "wyvern", "draconic", "chaotic"}, ChargeLogic.TIER_NAMES);
        assertEquals(Reach.NO_CARDS, ChargeLogic.cardReach(ChargeLogic.DRAKE, true));
        assertEquals(Reach.NO_CARDS, ChargeLogic.cardReach(ChargeLogic.WYVERN, true));
        assertEquals(Reach.OK, ChargeLogic.cardReach(ChargeLogic.DRACONIC, true), "Draconic: the whole dimension");
        assertEquals(Reach.OTHER_DIMENSION, ChargeLogic.cardReach(ChargeLogic.DRACONIC, false));
        assertEquals(Reach.OK, ChargeLogic.cardReach(ChargeLogic.CHAOTIC, false), "Chaotic: any dimension");
        assertFalse(ChargeLogic.canPair(ChargeLogic.WYVERN));
        assertTrue(ChargeLogic.canPair(ChargeLogic.CHAOTIC));
    }

    @Test
    void padAndArea() {
        int[] box = {-2, -1, -2, 2, 3, 2};
        assertTrue(ChargeLogic.onPad(0, 1, 0), "feet right above the charger");
        assertTrue(ChargeLogic.onPad(0, 0, 0), "a low pad puts the feet in its own space");
        assertFalse(ChargeLogic.onPad(1, 1, 0));
        assertFalse(ChargeLogic.onPad(0, 2, 0));
        assertTrue(ChargeLogic.local(ChargeLogic.DRAKE, box, 0, 1, 0), "every tier is a pad");
        assertFalse(ChargeLogic.local(ChargeLogic.DRAKE, box, 1, 1, 1), "Drake has no area");
        assertTrue(ChargeLogic.local(ChargeLogic.WYVERN, box, 2, 3, -2), "box edges are inside");
        assertFalse(ChargeLogic.local(ChargeLogic.WYVERN, box, 3, 0, 0));
        assertTrue(ChargeLogic.local(ChargeLogic.CHAOTIC, box, -1, -1, 1), "higher tiers keep the area");
    }

    @Test
    void pairing() {
        assertEquals(ChargeLogic.Pair.TIER_TOO_LOW, ChargeLogic.pair(ChargeLogic.WYVERN, 0, false, 8));
        assertEquals(ChargeLogic.Pair.PAIRED, ChargeLogic.pair(ChargeLogic.DRACONIC, 7, false, 8));
        assertEquals(ChargeLogic.Pair.FULL, ChargeLogic.pair(ChargeLogic.DRACONIC, 8, false, 8));
        assertEquals(ChargeLogic.Pair.REPAIRED, ChargeLogic.pair(ChargeLogic.CHAOTIC, 32, true, 32), "re-pairing replaces, even when full");
        String here = "minecraft:overworld|5", there = "minecraft:the_nether|5";
        assertTrue(ChargeLogic.cardCharges(2, 2, here, 42, here, 42));
        assertFalse(ChargeLogic.cardCharges(1, 2, here, 42, here, 42), "revoked card");
        assertFalse(ChargeLogic.cardCharges(2, 2, there, 42, here, 42), "card was paired at another charger since");
        assertFalse(ChargeLogic.cardCharges(2, 2, here, 41, here, 42), "another card took this player's entry");
    }

    private static Item it(Group g, int i, long stored, long cap, boolean battery) {
        return new Item(key(g, i), stored, cap, cap - stored, battery);
    }

    @Test
    void slotFilterAndOrder() {
        Item chest = it(Group.ARMOR, 2, 0, 100, false), ring = it(Group.CURIOS, 0, 0, 100, false),
                hot = it(Group.HOTBAR, 3, 50, 100, false), cap = it(Group.MAIN, 5, 0, 100, true),
                full = it(Group.MAIN, 6, 100, 100, false), off = it(Group.OFFHAND, 0, 90, 100, false);
        List<Item> all = List.of(hot, cap, chest, full, ring, off);
        Settings s = Settings.DEFAULT;
        assertEquals(List.of(chest, ring, off, hot), ChargeLogic.targets(all, s, false), "default order, batteries skipped, full items left out");
        assertEquals(List.of(ring, chest, off, hot), ChargeLogic.targets(all, s.withOrder(1), false), "Curios first");
        assertEquals(List.of(chest, ring, off, hot, cap), ChargeLogic.targets(all, s.withSkipBatteries(false), false));
        assertEquals(List.of(chest, ring, off, hot), ChargeLogic.targets(all, s.withSkipBatteries(false), true), "server forces skip");
        assertEquals(List.of(chest, ring), ChargeLogic.targets(all, s.withBelow(50), false), "below 50%: hot (50%) and off (90%) wait");
        assertEquals(List.of(chest, hot), ChargeLogic.targets(all, s.withPins(List.of(chest.key(), hot.key())), false), "pins");
        int noCurios = ChargeLogic.ALL_GROUPS & ~(1 << Group.CURIOS.ordinal());
        assertEquals(List.of(chest, off, hot), ChargeLogic.targets(all, s.withGroups(noCurios), false));
        assertTrue(ChargeLogic.targets(all, s.withPaused(true), false).isEmpty(), "pause all");
        assertEquals(200, ChargeLogic.need(ChargeLogic.targets(all, s, false), 200));
        assertEquals(260, ChargeLogic.need(ChargeLogic.targets(all, s, false), 10_000));
    }

    @Test
    void slotKeysRoundTrip() {
        for (Group g : Group.values()) for (int i : new int[]{0, 1, 40, 300}) {
            int k = key(g, i);
            assertEquals(g, ChargeLogic.groupOf(k));
            assertEquals(i, ChargeLogic.indexOf(k));
        }
    }

    @Test
    void revokeCodes() {
        assertTrue(ChargeLogic.cardValid(0, 0));
        assertFalse(ChargeLogic.cardValid(0, 1), "revoke bumps the owner's generation: every older card stops");
        assertTrue(ChargeLogic.cardValid(1, 1), "cards bound after the revoke work");
        assertEquals("0000-0000", ChargeLogic.codeText(0));
        assertEquals(ChargeLogic.codeText(0x1234_5678_9ABC_DEF0L), ChargeLogic.codeText(0x1234_5678_9ABC_DEF0L));
        assertNotEquals(ChargeLogic.codeText(1), ChargeLogic.codeText(2));
        assertEquals(9, ChargeLogic.codeText(-1L).length());
    }

    @Test
    void ownerControls() {
        assertTrue(ChargeLogic.accepts(ChargeLogic.ACCEPT_OWNER, true, false));
        assertFalse(ChargeLogic.accepts(ChargeLogic.ACCEPT_OWNER, false, true));
        assertTrue(ChargeLogic.accepts(ChargeLogic.ACCEPT_TEAM, false, true));
        assertFalse(ChargeLogic.accepts(ChargeLogic.ACCEPT_TEAM, false, false));
        assertTrue(ChargeLogic.accepts(ChargeLogic.ACCEPT_ANYONE, false, false));
        assertEquals(9, ChargeLogic.clampPriority(40));
        assertEquals(0, ChargeLogic.clampPriority(-3));
    }

    @Test
    void settingsClamp() {
        Settings s = Settings.DEFAULT.withBelow(0).withOrder(-1).withGroups(0xFFFF);
        assertEquals(1, s.below());
        assertEquals(ChargeLogic.ORDERS.length - 1, s.order());
        assertEquals(ChargeLogic.ALL_GROUPS, s.groups());
    }

    // ------------------------------------------------------------------ #108: one fee model, Transfuser slots

    private static final int PLAYER_CHARGE = 1; // RiftApi.Purpose.PLAYER_CHARGE.ordinal()

    @Test
    void riftFeeModelMatchesTheChannelRule() {
        var t = dev.restjack.draconicascension.rift.RiftLogic.Tuning.DEFAULT;
        // next door: base 2% x the tier's multiplier x playerCharge 1.5; higher tiers pay less
        assertEquals(3.0, ChargeLogic.riftHopFee(t, ChargeLogic.DRAKE, false, PLAYER_CHARGE), 1e-9);
        assertEquals(1.5, ChargeLogic.riftHopFee(t, ChargeLogic.DRACONIC, false, PLAYER_CHARGE), 1e-9);
        assertEquals(0.75, ChargeLogic.riftHopFee(t, ChargeLogic.CHAOTIC, false, PLAYER_CHARGE), 1e-9);
        // another dimension: the cross-dimension percent (8%) for a Chaotic charger, no upgrade factor
        assertEquals(3.0, ChargeLogic.riftHopFee(t, ChargeLogic.CHAOTIC, true, PLAYER_CHARGE), 1e-9);
        for (int tier = 0; tier < 4; tier++) {
            double same = ChargeLogic.riftHopFee(t, tier, false, PLAYER_CHARGE);
            assertEquals(dev.restjack.draconicascension.rift.RiftLogic.feePct(t,
                    new dev.restjack.draconicascension.rift.RiftLogic.End("a", 0, 0, 0, tier, false),
                    new dev.restjack.draconicascension.rift.RiftLogic.End("a", 0, 0, 0, tier, false), PLAYER_CHARGE, false), same, 1e-9,
                    "the same number the Rift engine uses for a draw next door");
        }
    }

    @Test
    void feeModelsBufferAndChannel() {
        // RIFT: buffer pays the hop (cross hop across dimensions); channel pays only the extra hop across dimensions
        assertEquals(1.5, ChargeLogic.bufferFee(ChargeLogic.FEE_RIFT, 10, 15, 1.5, 3, false));
        assertEquals(3, ChargeLogic.bufferFee(ChargeLogic.FEE_RIFT, 10, 15, 1.5, 3, true));
        assertEquals(0, ChargeLogic.channelExtra(ChargeLogic.FEE_RIFT, 15, 3, false));
        assertEquals(3, ChargeLogic.channelExtra(ChargeLogic.FEE_RIFT, 15, 3, true));
        // FLAT: the old numbers stay available
        assertEquals(10, ChargeLogic.bufferFee(ChargeLogic.FEE_FLAT, 10, 15, 1.5, 3, false));
        assertEquals(25, ChargeLogic.bufferFee(ChargeLogic.FEE_FLAT, 10, 15, 1.5, 3, true));
        assertEquals(0, ChargeLogic.channelExtra(ChargeLogic.FEE_FLAT, 15, 3, false));
        assertEquals(15, ChargeLogic.channelExtra(ChargeLogic.FEE_FLAT, 15, 3, true));
    }

    @Test
    void slotModes() {
        assertArrayEquals(new int[]{0, 0, 1, 1}, ChargeLogic.defaultModes());
        assertArrayEquals(ChargeLogic.defaultModes(), ChargeLogic.readModes(null), "no saved modes: the default");
        assertArrayEquals(new int[]{1, 0, 0, 1}, ChargeLogic.readModes(new int[]{1, 0, 0, 1}));
        assertArrayEquals(new int[]{0, 1, 1, 1}, ChargeLogic.readModes(new int[]{7, 1}), "broken value: Charge; short list: the rest default");
        assertEquals(List.of(2, 3), ChargeLogic.slotsIn(ChargeLogic.defaultModes(), ChargeLogic.MODE_DISCHARGE));
        assertEquals(List.of(0, 1), ChargeLogic.slotsIn(ChargeLogic.defaultModes(), ChargeLogic.MODE_CHARGE));
        assertEquals(ChargeLogic.MODE_CHARGE, ChargeLogic.oldSlotMode(ChargeLogic.OLD_CHARGE_SLOT));
        assertEquals(ChargeLogic.MODE_DISCHARGE, ChargeLogic.oldSlotMode(ChargeLogic.OLD_BATTERY_SLOT));
    }

    /** MigrationsTest style (#145): an old save's charge item stack and battery land in slots of their mode; kept + dropped = before. */
    @Test
    void oldSlotsMoveIntoTransfuserSlots() {
        String[] slots = {"tool", "battery", "", ""}; // after load: the old two in place
        int[] modes = ChargeLogic.defaultModes();
        java.util.List<String> moving = new java.util.ArrayList<>();
        // what ChargerTile.migrateOldSlots does: the battery leaves slot 1 (a charge slot now), 2 extra tools leave slot 0
        moving.add(slots[ChargeLogic.OLD_BATTERY_SLOT]);
        slots[ChargeLogic.OLD_BATTERY_SLOT] = "";
        java.util.List<String> extraTools = List.of("tool", "tool");
        java.util.List<String> dropped = new java.util.ArrayList<>();
        dropped.addAll(dev.restjack.draconicascension.Migrations.rehome(moving, st -> put(slots, ChargeLogic.slotsIn(modes, ChargeLogic.MODE_DISCHARGE), st), String::isEmpty));
        dropped.addAll(dev.restjack.draconicascension.Migrations.rehome(extraTools, st -> put(slots, ChargeLogic.slotsIn(modes, ChargeLogic.MODE_CHARGE), st), String::isEmpty));
        assertArrayEquals(new String[]{"tool", "tool", "battery", ""}, slots, "battery to the first discharge slot, one extra tool to the free charge slot");
        assertEquals(List.of("tool"), dropped, "the tool that did not fit drops; never into a slot of the other mode");
        long before = 4, after = java.util.Arrays.stream(slots).filter(x -> !x.isEmpty()).count() + dropped.size();
        assertEquals(before, after, "nothing lost");
    }

    private static String put(String[] slots, List<Integer> targets, String item) {
        for (int i : targets) if (slots[i].isEmpty()) {
            slots[i] = item;
            return "";
        }
        return item;
    }

    /** #179 (the #102 rule): every Charging page status and Charger card state is one of the shared states. */
    @Test
    void stateWordsUseTheSharedStates() {
        assertEquals(StatusState.WORKING, ChargeLogic.pageState("ACTIVE"));
        assertEquals(StatusState.WORKING, ChargeLogic.pageState("active"), "the tooltip passes it lower case");
        for (String s : new String[]{"STANDBY", "OFFLINE", "NO_POWER", "OUT_OF_RANGE"}) assertEquals(StatusState.WAITING, ChargeLogic.pageState(s), s);
        assertEquals(StatusState.STOPPED, ChargeLogic.pageState("NOT_CARRIED"));
        assertEquals(StatusState.STOPPED, ChargeLogic.pageState("REFUSED"));
        for (ChargeService.Status s : ChargeService.Status.values()) assertNotNull(ChargeLogic.pageState(s.name()));
        assertEquals(StatusState.WORKING, ChargeLogic.cardState("charging"));
        for (String s : new String[]{"ready", "away", "offline"}) assertEquals(StatusState.WAITING, ChargeLogic.cardState(s), s);
        assertEquals(StatusState.STOPPED, ChargeLogic.cardState("refused"));
    }

    /** #210: standby rows get their own grey idle mark (not offline's hourglass); a paused page waits, it is not stopped. */
    @Test
    void standbyIsIdleAndPausedWaits() {
        assertTrue(ChargeLogic.pageIdle("STANDBY"));
        assertTrue(ChargeLogic.pageIdle("standby"), "the tooltip passes it lower case");
        for (ChargeService.Status s : ChargeService.Status.values())
            if (!s.name().equals("STANDBY")) assertFalse(ChargeLogic.pageIdle(s.name()), s.name());
        assertEquals(StatusState.WAITING, ChargeLogic.PAUSED);
    }
}
