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

    // ------------------------------------------------------------------ step 2

    static ShieldRules.Facts shot(boolean reflectable) {
        return new ShieldRules.Facts(PROJECTILE, false, false, false, false, false, reflectable);
    }

    @Test
    void reflect() {
        assertEquals(REFLECT, ShieldRules.decide(shot(true), false, true), "a skeleton's arrow goes back");
        assertEquals(STOP, ShieldRules.decide(shot(true), false, false), "reflect off: stopped");
        assertEquals(STOP, ShieldRules.decide(shot(false), false, true), "a potion or pearl: stopped");
        assertEquals(PASS, ShieldRules.decide(new ShieldRules.Facts(PROJECTILE, false, true, false, false, false, true), false, true), "own shot");
        assertEquals(PASS, ShieldRules.decide(new ShieldRules.Facts(PROJECTILE, false, false, false, false, true, true), false, true), "a friend's shot");
        assertEquals(PASS, ShieldRules.decide(new ShieldRules.Facts(PROJECTILE, true, false, false, false, false, true), false, true), "a boss's");
        assertEquals(PUSH_OUT, ShieldRules.decide(f(HOSTILE, false, false, false, false), false, true), "mobs are not reflected");
    }

    @Test
    void pulse() {
        assertTrue(ShieldRules.pulsePushes(f(HOSTILE, false, false, false, false)));
        assertTrue(ShieldRules.pulsePushes(f(NEUTRAL, false, false, false, false)), "an untamed wolf");
        assertFalse(ShieldRules.pulsePushes(new ShieldRules.Facts(NEUTRAL, false, false, false, false, true)), "a tamed wolf (a friend)");
        assertFalse(ShieldRules.pulsePushes(f(HOSTILE, true, false, false, false)), "a listed boss");
        assertFalse(ShieldRules.pulsePushes(f(OTHER, false, false, false, false)), "cows, villagers, players");
        assertFalse(ShieldRules.pulsePushes(f(PROJECTILE, false, false, false, false)));
        assertEquals(PASS, ShieldRules.decide(f(NEUTRAL, false, false, false, false), false), "the standing shield leaves neutral mobs");
    }

    @Test
    void friendsSetting() {
        int b = ShieldRules.Friends.BOTH;
        assertEquals(b, ShieldRules.Friends.of(true, true));
        assertEquals(ShieldRules.Friends.PETS, ShieldRules.Friends.of(false, true));
        assertEquals(ShieldRules.Friends.NONE, ShieldRules.Friends.of(false, false));
        assertEquals(List.of("pets", "team", "none", "both"), List.of(ShieldRules.Friends.id(ShieldRules.Friends.next(b)),
                ShieldRules.Friends.id(ShieldRules.Friends.next(ShieldRules.Friends.PETS)), ShieldRules.Friends.id(ShieldRules.Friends.next(ShieldRules.Friends.TEAM)),
                ShieldRules.Friends.id(ShieldRules.Friends.next(ShieldRules.Friends.NONE))), "the options key's order");
        assertTrue(ShieldRules.Friends.friend(b, true, false, false), "a team mate");
        assertTrue(ShieldRules.Friends.friend(b, false, true, false), "my pet");
        assertTrue(ShieldRules.Friends.friend(b, false, false, true), "a team mate's pet");
        assertFalse(ShieldRules.Friends.friend(ShieldRules.Friends.PETS, true, false, false), "pets only: a team mate is not");
        assertFalse(ShieldRules.Friends.friend(ShieldRules.Friends.TEAM, false, true, false), "team only: a pet is not");
        assertFalse(ShieldRules.Friends.friend(b, false, false, false), "a stranger or a stranger's pet");
        assertFalse(ShieldRules.meleeActivates(false, true, false, false, false), "a friend's hit doesn't wake it");
        assertTrue(ShieldRules.meleeActivates(false, false, false, false, false));
    }

    /** #506: the edge hurts hostile mobs only: never friends, listed mobs, neutral or passive mobs, or projectiles. */
    @Test
    void edgeHurtsHostilesOnly() {
        assertTrue(ShieldRules.edgeHurts(new ShieldRules.Facts(ShieldRules.Kind.HOSTILE, false, false, false, false, false)));
        assertFalse(ShieldRules.edgeHurts(new ShieldRules.Facts(ShieldRules.Kind.HOSTILE, true, false, false, false, false)), "listed");
        assertFalse(ShieldRules.edgeHurts(new ShieldRules.Facts(ShieldRules.Kind.HOSTILE, false, false, false, false, true)), "a friend");
        assertFalse(ShieldRules.edgeHurts(new ShieldRules.Facts(ShieldRules.Kind.NEUTRAL, false, false, false, false, false)), "neutral");
        assertFalse(ShieldRules.edgeHurts(new ShieldRules.Facts(ShieldRules.Kind.OTHER, false, false, false, false, false)), "passive");
        assertFalse(ShieldRules.edgeHurts(new ShieldRules.Facts(ShieldRules.Kind.PROJECTILE, false, false, false, false, false)), "a projectile");
    }

    /** #509: going out, only listed shots and, with My shots pass, the wearer's and friends'. */
    @Test
    void passesOut() {
        ShieldRules.Facts own = new ShieldRules.Facts(PROJECTILE, false, true, false, false, false);
        ShieldRules.Facts friend = new ShieldRules.Facts(PROJECTILE, false, false, true, false, true);
        ShieldRules.Facts stranger = new ShieldRules.Facts(PROJECTILE, false, false, true, false, false);
        ShieldRules.Facts boss = new ShieldRules.Facts(PROJECTILE, true, false, false, false, false);
        assertTrue(ShieldRules.passesOut(own, true));
        assertFalse(ShieldRules.passesOut(own, false), "My shots pass off");
        assertTrue(ShieldRules.passesOut(friend, true));
        assertFalse(ShieldRules.passesOut(friend, false));
        assertFalse(ShieldRules.passesOut(stranger, true), "another player's shot from inside stops");
        assertTrue(ShieldRules.passesOut(boss, false), "listed");
    }
}
