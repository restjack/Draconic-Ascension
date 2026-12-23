package dev.restjack.draconicascension.companion;

import java.util.Collection;
import java.util.UUID;

/**
 * The no-duplicate rules for Crystal Companion ids (#613 part 3), with no game types so {@code CompanionIdRulesTest}
 * covers them. {@link CompanionIds} keeps one {@link Entry} per id in the world's saved data.
 * <p>
 * Every holder of a companion (the creature, its item, its core, its seed) carries a <b>generation</b> number. Each
 * move from one holder to the next (placed, picked up, died, ritual, regrown) gives the new holder the next number and
 * writes it to the list, so any copy made before that move is one number behind and is refused. The rules:
 * <ol>
 * <li>An id that is not on the list is accepted (a new companion, or one from before the list) and added.</li>
 * <li>A creature with that id alive in a loaded chunk always refuses a second one.</li>
 * <li>A holder at least as new as the list's number is accepted: the newest valid move wins. A number above the list's
 * (a list rolled back with a backup) is accepted too, so nothing is ever lost to the list.</li>
 * <li>An older holder is refused: it is a copy. One exception: when the list says the creature is out but its last
 * known chunk is loaded and it is not there (or it was removed without dying), the holder it came from (one number
 * behind) may take its place, so a crash between saves never loses a companion.</li>
 * </ol>
 * Part 6: an op can <b>clear</b> a lost id ({@link #mayClear}, {@link #cleared}): the entry becomes {@link State#CLEARED},
 * and the first holder that moves after that takes over, at a number above every holder from before. So the lost holder,
 * if it ever turns up, is an old copy then: clearing can never make two. An op can also <b>adopt</b> a creature that is
 * an old copy (restored from an old backup, {@link #mayAdopt}): the list moves on to it.
 */
public final class CompanionIdRules {
    private CompanionIdRules() {}

    /** Where a companion is. */
    public enum State {
        /** Out in the world as a creature. */
        ALIVE("alive"),
        /** Picked up: its Crystal Companion item. */
        ITEM("item"),
        /** Died: its Dormant Crystal Core. */
        CORE("core"),
        /** Its Crystal Seed, ready for a Companion Charger. */
        SEED("seed"),
        /** The creature was removed from the world without dying (a command, another mod). */
        GONE("gone"),
        /** Part 6: an op cleared the id (its holder was lost); the next holder to move takes over. */
        CLEARED("cleared");

        public final String id;

        State(String id) {
            this.id = id;
        }

        public static State fromId(String id) {
            for (State s : values()) if (s.id.equals(id)) return s;
            return GONE;
        }
    }

    /**
     * One companion on the list.
     *
     * @param state where it is now
     * @param gen   the generation of its current holder
     * @param owner its owner's player id, or null when none is known
     */
    public record Entry(State state, long gen, UUID owner) {}

    /** What a check says. */
    public enum Verdict {
        /** Go ahead. */
        OK,
        /** It is out in the world already. */
        ALIVE_ELSEWHERE,
        /** This holder is an old copy: the companion has moved on to a newer one. */
        STALE_COPY
    }

    /**
     * May a holder of generation {@code holderGen} make a move for the companion {@code e} (null: not on the list)?
     *
     * @param aliveLoaded   a creature with this id is alive in a loaded chunk
     * @param verifiedGone  the list says ALIVE, but its last known chunk is loaded and the creature is not there
     */
    public static Verdict check(Entry e, long holderGen, boolean aliveLoaded, boolean verifiedGone) {
        if (aliveLoaded) return Verdict.ALIVE_ELSEWHERE;
        if (e == null) return Verdict.OK;
        return switch (e.state()) {
            case ALIVE -> verifiedGone && holderGen >= e.gen() - 1 ? Verdict.OK : holderGen > e.gen() ? Verdict.OK : Verdict.ALIVE_ELSEWHERE;
            case GONE -> holderGen >= e.gen() - 1 ? Verdict.OK : Verdict.STALE_COPY;
            case CLEARED -> Verdict.OK; // any holder may take over once; the move puts it above every older one
            default -> holderGen >= e.gen() ? Verdict.OK : Verdict.STALE_COPY;
        };
    }

    /** The entry after a move to {@code to} by a holder of {@code holderGen}; its gen is the new holder's. */
    public static Entry move(Entry e, long holderGen, State to, UUID owner) {
        long gen = Math.max(holderGen, e == null ? 0 : e.gen()) + 1;
        return new Entry(to, gen, owner != null ? owner : e == null ? null : e.owner());
    }

    /**
     * A creature of generation {@code entityGen} loaded from the world: the entry to keep, or null when the creature is
     * an old copy (the list moved on to a newer holder). A creature not on the list, or newer than it, is put on it.
     */
    public static Entry adopt(Entry e, long entityGen, UUID owner) {
        // part 6: a cleared id: the creature takes over, at a number above every holder from before (it must use the
        // entry's number as its own from now on)
        if (e != null && e.state() == State.CLEARED) return new Entry(State.ALIVE, Math.max(entityGen, e.gen()) + 1, owner != null ? owner : e.owner());
        if (e == null || entityGen > e.gen()) return new Entry(State.ALIVE, entityGen, owner);
        if (entityGen < e.gen()) return null;
        // the same generation: it is this holder (ALIVE), or it was marked gone and has come back
        return e.state() == State.ALIVE || e.state() == State.GONE ? new Entry(State.ALIVE, entityGen, owner != null ? owner : e.owner()) : null;
    }

    /**
     * #626: {@link #adopt} for a creature joining while {@code twinOut}: another creature with the same id, as new as
     * this one or newer, already joined and is out in a loaded chunk (only entity cloning makes one). The one that joined
     * first stays the companion; this one is an old copy (null).
     */
    public static Entry adopt(Entry e, long entityGen, UUID owner, boolean twinOut) {
        return twinOut ? null : adopt(e, entityGen, owner);
    }

    /**
     * #626: true when a creature of generation {@code entityGen} is an old copy by the list's entry {@code e} now: the
     * companion has moved on to a newer holder. Not for a cleared id (the next holder to move takes over) or an id not on
     * the list. Checked again before a pick-up and a death, so a creature whose first tick has not run yet is never
     * taken for the companion.
     */
    public static boolean oldCopy(Entry e, long entityGen) {
        return e != null && e.state() != State.CLEARED && e.gen() > entityGen;
    }

    /**
     * The entry after the creature of generation {@code entityGen} was removed from the world without dying, or
     * {@code e} unchanged when it had already moved on (picked up, died) or is a different holder.
     */
    public static Entry removed(Entry e, long entityGen) {
        if (e == null || e.state() != State.ALIVE || e.gen() != entityGen) return e;
        return new Entry(State.GONE, e.gen(), e.owner());
    }

    /** How many companions of {@code owner} the list has out in the world. */
    public static int aliveOwned(Collection<Entry> entries, UUID owner) {
        int n = 0;
        for (Entry e : entries) if (e.state() == State.ALIVE && owner.equals(e.owner())) n++;
        return n;
    }

    // ---- part 6: the op command ----

    /** What {@code /da companion clear} and {@code adopt} say. */
    public enum OpVerdict {
        /** Go ahead. */
        OK,
        /** The id is not on the list. */
        NOT_LISTED,
        /** Already cleared; the next holder to move takes over. */
        ALREADY_CLEARED,
        /** Its newest holder is still there (out in a loaded chunk, on the ground, in an online player's inventory). */
        HOLDER_EXISTS,
        /** Adopt: another creature with this id is out in a loaded chunk. */
        OTHER_OUT,
        /** Adopt: this creature is the companion's current holder already. */
        ALREADY_CURRENT
    }

    /**
     * May an op clear the id with entry {@code e}? {@code newestFound} is the highest generation of the holders found in
     * loaded places and online inventories, or -1 when none was found. A holder as new as the list's number is the
     * companion itself: clearing then is refused (it is not lost). Older holders found are copies and do not stop it.
     */
    public static OpVerdict mayClear(Entry e, long newestFound) {
        if (e == null) return OpVerdict.NOT_LISTED;
        if (e.state() == State.CLEARED) return OpVerdict.ALREADY_CLEARED;
        if (newestFound >= e.gen()) return OpVerdict.HOLDER_EXISTS;
        return OpVerdict.OK;
    }

    /** The entry after an op cleared it: the same number and owner, so the next move goes above it. */
    public static Entry cleared(Entry e) {
        return new Entry(State.CLEARED, e.gen(), e.owner());
    }

    /**
     * May an op adopt a creature that the list counts as an old copy ({@code stale}; the list's entry {@code e})?
     * {@code otherOut}: another creature with this id is out in a loaded chunk. {@code newestFound}: the highest
     * generation of the other holders found in loaded places and online inventories, -1 for none. A creature that is not
     * an old copy needs no adopting; one whose newer holder is still there is a real copy and stays one.
     */
    public static OpVerdict mayAdopt(Entry e, boolean stale, boolean otherOut, long newestFound) {
        if (otherOut) return OpVerdict.OTHER_OUT;
        if (!stale || e == null) return OpVerdict.ALREADY_CURRENT;
        if (e.state() != State.CLEARED && newestFound >= e.gen()) return OpVerdict.HOLDER_EXISTS;
        return OpVerdict.OK;
    }
}
