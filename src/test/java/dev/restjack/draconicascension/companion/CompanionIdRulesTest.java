package dev.restjack.draconicascension.companion;

import static org.junit.jupiter.api.Assertions.*;

import dev.restjack.draconicascension.companion.CompanionIdRules.Entry;
import dev.restjack.draconicascension.companion.CompanionIdRules.State;
import dev.restjack.draconicascension.companion.CompanionIdRules.Verdict;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * #613 part 3: the no-duplicate list's rules ({@link CompanionIdRules}): each move gives the new holder the next
 * generation, an older copy is refused, a creature out in a loaded chunk always wins, the newest valid holder wins when
 * nothing can be checked, and nothing is lost to a rolled-back list or a crash between saves.
 */
class CompanionIdRulesTest {
    private static final UUID OWNER = new UUID(1, 1), OTHER = new UUID(2, 2);

    @Test
    void newIdIsAcceptedAndListed() {
        assertEquals(Verdict.OK, CompanionIdRules.check(null, 0, false, false), "not on the list: new, or from before it");
        Entry e = CompanionIdRules.move(null, 0, State.ALIVE, OWNER);
        assertEquals(new Entry(State.ALIVE, 1, OWNER), e);
    }

    @Test
    void theWholeLoopBumpsTheGeneration() {
        // placed (item gen 0) -> alive 1 -> picked up: item 2 -> placed: alive 3 -> died: core 4 -> ritual: seed 5 -> regrown: alive 6
        Entry e = CompanionIdRules.move(null, 0, State.ALIVE, OWNER);
        long[] gens = new long[5];
        State[] path = {State.ITEM, State.ALIVE, State.CORE, State.SEED, State.ALIVE};
        for (int i = 0; i < path.length; i++) {
            // a creature moves itself (picked up, died) with no check; an item, core or seed is checked first
            if (e.state() != State.ALIVE) assertEquals(Verdict.OK, CompanionIdRules.check(e, e.gen(), false, false), "the current holder may move: " + path[i]);
            e = CompanionIdRules.move(e, e.gen(), path[i], null);
            gens[i] = e.gen();
        }
        assertArrayEquals(new long[]{2, 3, 4, 5, 6}, gens);
        assertEquals(State.ALIVE, e.state());
        assertEquals(OWNER, e.owner(), "the owner stays when a move names none");
    }

    @Test
    void aCopyOfALiveCompanionIsRefused() {
        Entry alive = new Entry(State.ALIVE, 3, OWNER);
        assertEquals(Verdict.ALIVE_ELSEWHERE, CompanionIdRules.check(alive, 2, false, false), "the item it was placed from");
        assertEquals(Verdict.ALIVE_ELSEWHERE, CompanionIdRules.check(alive, 3, false, false), "a copy of its own data");
        assertEquals(Verdict.ALIVE_ELSEWHERE, CompanionIdRules.check(null, 9, true, false), "out in a loaded chunk: always refused");
        assertEquals(Verdict.ALIVE_ELSEWHERE, CompanionIdRules.check(new Entry(State.CORE, 5, OWNER), 5, true, false),
                "a loaded creature beats the list");
    }

    @Test
    void anOldCopyIsRefusedTheNewestWins() {
        Entry seed = new Entry(State.SEED, 5, OWNER);
        assertEquals(Verdict.OK, CompanionIdRules.check(seed, 5, false, false), "the seed itself");
        assertEquals(Verdict.STALE_COPY, CompanionIdRules.check(seed, 4, false, false), "the core it came from (a copy)");
        // two copies of the same core: whichever moves first wins, the other is then one behind
        Entry core = new Entry(State.CORE, 4, OWNER);
        assertEquals(Verdict.OK, CompanionIdRules.check(core, 4, false, false));
        Entry after = CompanionIdRules.move(core, 4, State.SEED, null);
        assertEquals(Verdict.STALE_COPY, CompanionIdRules.check(after, 4, false, false), "the second copy");
    }

    @Test
    void nothingIsLostToARolledBackList() {
        // the list is older than the holder (a backup of the world data): the holder is newer, so it wins
        assertEquals(Verdict.OK, CompanionIdRules.check(new Entry(State.CORE, 2, OWNER), 7, false, false));
        assertEquals(Verdict.OK, CompanionIdRules.check(new Entry(State.ALIVE, 2, OWNER), 7, false, false));
        assertEquals(8, CompanionIdRules.move(new Entry(State.CORE, 2, OWNER), 7, State.SEED, null).gen(), "the next number is above both");
    }

    @Test
    void aCreatureThatIsVerifiablyGoneLetsItsItemBack() {
        // a crash after placing: the list says out (3), the player still has the item (2); its chunk is loaded and empty
        Entry alive = new Entry(State.ALIVE, 3, OWNER);
        assertEquals(Verdict.OK, CompanionIdRules.check(alive, 2, false, true));
        assertEquals(Verdict.ALIVE_ELSEWHERE, CompanionIdRules.check(alive, 1, false, true), "an older copy still not");
        assertEquals(Verdict.ALIVE_ELSEWHERE, CompanionIdRules.check(alive, 2, false, false), "not checkable: refused");
        // removed by a command: the same
        Entry gone = CompanionIdRules.removed(alive, 3);
        assertEquals(new Entry(State.GONE, 3, OWNER), gone);
        assertEquals(Verdict.OK, CompanionIdRules.check(gone, 2, false, false));
        assertEquals(Verdict.STALE_COPY, CompanionIdRules.check(gone, 1, false, false));
    }

    @Test
    void removedOnlyCountsForTheCurrentCreature() {
        Entry item = new Entry(State.ITEM, 4, OWNER);
        assertSame(item, CompanionIdRules.removed(item, 3), "picked up: the creature leaving changes nothing");
        Entry alive = new Entry(State.ALIVE, 6, OWNER);
        assertSame(alive, CompanionIdRules.removed(alive, 5), "an old copy leaving changes nothing");
        assertNull(CompanionIdRules.removed(null, 1));
    }

    @Test
    void adoptingALoadedCreature() {
        assertEquals(new Entry(State.ALIVE, 0, OWNER), CompanionIdRules.adopt(null, 0, OWNER), "from before the list");
        assertEquals(new Entry(State.ALIVE, 3, OWNER), CompanionIdRules.adopt(new Entry(State.ALIVE, 3, OWNER), 3, null), "itself");
        assertEquals(new Entry(State.ALIVE, 3, OWNER), CompanionIdRules.adopt(new Entry(State.GONE, 3, OWNER), 3, OWNER), "back after a removal");
        assertNull(CompanionIdRules.adopt(new Entry(State.CORE, 4, OWNER), 3, OWNER), "it died since: an old copy");
        assertNull(CompanionIdRules.adopt(new Entry(State.ALIVE, 5, OWNER), 3, OWNER), "a newer one is out: an old copy");
        assertEquals(new Entry(State.ALIVE, 9, OWNER), CompanionIdRules.adopt(new Entry(State.SEED, 5, OWNER), 9, OWNER), "newer than the list");
    }

    @Test
    void limitCountsOnlyLiveCompanionsOfThatOwner() {
        List<Entry> all = List.of(new Entry(State.ALIVE, 1, OWNER), new Entry(State.ALIVE, 2, OWNER), new Entry(State.CORE, 3, OWNER),
                new Entry(State.GONE, 1, OWNER), new Entry(State.ALIVE, 1, OTHER), new Entry(State.ALIVE, 1, null));
        assertEquals(2, CompanionIdRules.aliveOwned(all, OWNER));
        assertEquals(1, CompanionIdRules.aliveOwned(all, OTHER));
    }

    @Test
    void statesSaveByName() {
        for (State s : State.values()) assertEquals(s, State.fromId(s.id));
        assertEquals(State.GONE, State.fromId("nonsense"), "an unknown state never counts as out");
    }
}
