package dev.restjack.draconicascension.shield;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static dev.restjack.draconicascension.shield.ShieldRules.Action.*;
import static dev.restjack.draconicascension.shield.ShieldRules.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

/** #500: who the Shield Gauntlet acts on, and its block list. */
class ShieldRulesTest {
    static ShieldRules.Facts f(ShieldRules.Kind k, boolean listed, boolean mine, boolean fromPlayer, boolean mayHarm) {
        return new ShieldRules.Facts(k, listed, mine, fromPlayer, mayHarm, false);
    }

    @Test
    void hostileMobsArePushedOut() {
        assertEquals(PUSH_OUT, ShieldRules.decide(f(HOSTILE, false, false, false, false), false));
        assertEquals(PASS, ShieldRules.decide(f(HOSTILE, true, false, false, false), false), "a listed boss walks in");
        assertEquals(PASS, ShieldRules.decide(f(OTHER, false, false, false, false), false), "cows, villagers, players");
    }

    @Test
    void projectiles() {
        assertEquals(STOP, ShieldRules.decide(f(PROJECTILE, false, false, false, false), false), "a skeleton's arrow");
        assertEquals(PASS, ShieldRules.decide(f(PROJECTILE, false, true, false, false), false), "the wearer's own");
        assertEquals(PASS, ShieldRules.decide(f(PROJECTILE, true, false, false, false), false), "a listed one (a boss's)");
        assertEquals(PASS, ShieldRules.decide(f(PROJECTILE, false, false, true, true), false), "PvP setting off: players' shots pass");
        assertEquals(STOP, ShieldRules.decide(f(PROJECTILE, false, false, true, true), true), "PvP setting on and allowed");
        assertEquals(PASS, ShieldRules.decide(f(PROJECTILE, false, false, true, false), true), "PvP setting on, but server PvP or teams say no");
    }

    @Test
    void friendsPass() {
        assertEquals(PASS, ShieldRules.decide(new ShieldRules.Facts(HOSTILE, false, false, false, false, true), false));
        assertEquals(PASS, ShieldRules.decide(new ShieldRules.Facts(PROJECTILE, false, false, false, false, true), false));
    }

    @Test
    void meleeWakesTheShield() {
        assertTrue(ShieldRules.meleeActivates(false, false, false, false), "a zombie hits");
        assertFalse(ShieldRules.meleeActivates(true, false, false, false), "a listed boss");
        assertFalse(ShieldRules.meleeActivates(false, true, true, false), "a player, PvP setting off");
        assertTrue(ShieldRules.meleeActivates(false, true, true, true), "a player, PvP setting on and allowed");
        assertFalse(ShieldRules.meleeActivates(false, true, false, true), "a team mate");
    }

    @Test
    void blockList() {
        ShieldRules.BlockList bl = ShieldRules.parse(List.of("#c:bosses", " Zombie ", "draconicevolution:draconic_guardian", "", "bad id!", "#"));
        assertEquals(Set.of("minecraft:zombie", "draconicevolution:draconic_guardian"), bl.ids());
        assertEquals(Set.of("c:bosses"), bl.tags());
        assertEquals(List.of("bad id!", "#"), ShieldRules.bad(List.of("#c:bosses", "bad id!", "#", " ")));
        assertTrue(bl.matches("minecraft:zombie", t -> false));
        assertTrue(bl.matches("minecraft:wither", t -> t.equals("c:bosses")));
        assertFalse(bl.matches("minecraft:skeleton", t -> false));
        assertTrue(ShieldRules.BlockList.NONE.isEmpty());
        ShieldRules.BlockList d = ShieldRules.parse(ShieldRules.DEFAULT_BLOCK_LIST);
        assertTrue(d.tags().contains("c:bosses"), "bosses push through by default");
        assertTrue(d.ids().contains("draconicevolution:draconic_guardian"));
    }
}
