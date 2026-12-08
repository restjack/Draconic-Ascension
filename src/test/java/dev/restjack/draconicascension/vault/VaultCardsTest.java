package dev.restjack.draconicascension.vault;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Run 2g: upgrade card rules (card slots per tier, one stack card, tiers, Public, no item loss, the upgrade merge). */
class VaultCardsTest {
    static final VaultCards.Card D = VaultCards.Card.stack(0), W = VaultCards.Card.stack(1), DR = VaultCards.Card.stack(2),
            C = VaultCards.Card.stack(3), VOID = VaultCards.Card.of(VaultCards.Kind.VOID), COMPACT = VaultCards.Card.of(VaultCards.Kind.COMPACTING),
            PUSH = VaultCards.Card.of(VaultCards.Kind.PUSH_PULL);
    static final int[] SLOTS = VaultLogic.DEFAULT_CARD_SLOTS, STACK = VaultLogic.DEFAULT_STACK_CARD;

    static VaultCards.Card[] cards(VaultCards.Card... c) {
        return Arrays.copyOf(c, VaultLogic.MAX_CARDS);
    }

    @Test
    void socketsByTierAndNoneOnPublic() {
        for (int t = 0; t < VaultLogic.TIERS; t++) {
            assertEquals(t + 1, VaultCards.sockets(t, false, SLOTS));
            assertEquals(0, VaultCards.sockets(t, true, SLOTS), "Public channels can't hold cards");
        }
    }

    @Test
    void multiplierFromTheStackCard() {
        assertEquals(1, VaultCards.multiplier(cards(), 4, STACK), "a slot holds one stack without a card");
        assertEquals(4, VaultCards.multiplier(cards(D), 1, STACK));
        assertEquals(1024, VaultCards.multiplier(cards(VOID, C), 4, STACK));
        assertEquals(1, VaultCards.multiplier(cards(VOID, C), 1, STACK), "a card past the tier's sockets does nothing");
        assertEquals(64, VaultCards.multiplierWith(cards(D), 3, 0, DR, STACK), "swap in place");
        assertEquals(1, VaultCards.multiplierWith(cards(D), 3, 0, null, STACK), "taken out");
    }

    @Test
    void insertRules() {
        assertNull(VaultCards.insertRefusal(cards(), 1, 0, D, VaultLogic.DRAKE, false));
        assertEquals("public", VaultCards.insertRefusal(cards(), 4, 0, VOID, VaultLogic.CHAOTIC, true));
        assertEquals("locked", VaultCards.insertRefusal(cards(), 1, 1, VOID, VaultLogic.DRAKE, false), "Drake has one card slot");
        assertEquals("tier", VaultCards.insertRefusal(cards(), 2, 0, DR, VaultLogic.WYVERN, false), "needs a vault of its tier or higher");
        assertNull(VaultCards.insertRefusal(cards(), 4, 0, W, VaultLogic.CHAOTIC, false), "a lower stack card in a higher vault is fine");
        assertEquals("one_stack", VaultCards.insertRefusal(cards(D, null), 2, 1, W, VaultLogic.WYVERN, false), "one stack card per channel");
        assertNull(VaultCards.insertRefusal(cards(D, null), 2, 0, W, VaultLogic.WYVERN, false), "swap it in the same slot");
        assertEquals("have", VaultCards.insertRefusal(cards(VOID, null), 2, 1, VOID, VaultLogic.WYVERN, false));
        assertNull(VaultCards.insertRefusal(cards(VOID, null, null), 3, 1, PUSH, VaultLogic.DRACONIC, false));
        assertTrue(VaultCards.has(cards(VOID, COMPACT), 2, VaultCards.Kind.COMPACTING));
        assertFalse(VaultCards.has(cards(VOID, COMPACT), 1, VaultCards.Kind.COMPACTING), "only working sockets count");
        assertEquals("empty", VaultCards.takeRefusal(cards(), 1, 0));
    }

    @Test
    void itemNames() {
        assertEquals("drake_stack_card", D.itemName());
        assertEquals("chaotic_stack_card", C.itemName());
        assertEquals("push_pull_card", PUSH.itemName());
        assertEquals("remote_range_card", VaultCards.Card.of(VaultCards.Kind.REMOTE_RANGE).itemName());
        assertEquals(8, VaultCards.ALL.size());
        assertEquals(-1, VOID.tier(), "only stack cards have a tier");
    }

    /** No item loss: taking out or swapping a stack card is refused while a slot holds more than the new limit. */
    @Test
    void noLossCheck() {
        VaultModel<String> m = VaultModelTest.model(4, 16);
        m.insert(0, "stone", 1024, false);
        m.insert(1, "sword", 1, false);
        m.insert(2, "pearl", 200, false);
        assertEquals(-1, m.overCapacity(16));
        assertEquals(0, m.overCapacity(4), "1,024 stone is more than 4 stacks");
        m.extract(0, "stone", 1024 - 256, false);
        assertEquals(2, m.overCapacity(4), "256 stone fit 4 stacks; 200 pearls are over 4 x 16");
        m.extract(2, "pearl", 140, false);
        assertEquals(-1, m.overCapacity(4));
        assertEquals(0, m.overCapacity(1), "without a card: 256 stone are over one stack");
        m.extract(0, "stone", 192, false);
        assertEquals(2, m.overCapacity(1), "60 pearls are over 16");
        m.extract(2, "pearl", 44, false);
        assertEquals(-1, m.overCapacity(1), "the sword stays 1 a slot");
        assertTrue(VaultCards.freeCard(VaultKey.Scope.PERSONAL, true, false), "migration: a free card");
        assertFalse(VaultCards.freeCard(VaultKey.Scope.PUBLIC, true, false), "never on Public");
        assertFalse(VaultCards.freeCard(VaultKey.Scope.TEAM, false, false), "only when a slot is over one stack");
        assertFalse(VaultCards.freeCard(VaultKey.Scope.TEAM, true, true), "it already has a stack card");
    }

    /** Card clash on an upgrade (the owner, 2026-12-05): the stronger stack card stays, the extras go to the player. */
    @Test
    void mergeKeepsTheStrongerStackCard() {
        var m = VaultCards.merge(List.of(W, VOID), Arrays.asList(D, null, null), 3, c -> c);
        assertEquals(W, m.sockets().get(0), "the Wyvern card replaces the Drake one");
        assertEquals(VOID, m.sockets().get(1));
        assertEquals(List.of(D), m.extras());
        var keep = VaultCards.merge(List.of(D), Arrays.asList(DR, null, null), 3, c -> c);
        assertEquals(DR, keep.sockets().get(0));
        assertEquals(List.of(D), keep.extras(), "the weaker one goes to the player");
        var dup = VaultCards.merge(List.of(VOID, PUSH), Arrays.asList(VOID, null), 2, c -> c);
        assertEquals(List.of(VOID), dup.extras(), "one of each kind");
        assertEquals(PUSH, dup.sockets().get(1));
        var full = VaultCards.merge(Arrays.asList(D, VOID), Arrays.asList(null, null), 2, c -> c);
        assertEquals(D, full.sockets().get(0));
        assertEquals(VOID, full.sockets().get(1));
        var over = VaultCards.merge(List.of(COMPACT), Arrays.asList(W, VOID), 2, c -> c);
        assertEquals(List.of(COMPACT), over.extras(), "no free socket: to the player");
        // nothing is ever dropped
        int in = 0;
        for (var x : over.sockets()) if (x != null) in++;
        assertEquals(3, in + over.extras().size());
    }
}
