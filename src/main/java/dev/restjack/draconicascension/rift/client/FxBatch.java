package dev.restjack.draconicascension.rift.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * #427: the members of one batched effect ({@link RiftBeamBatch}), in the order they were added. Dead members are
 * skipped at once and dropped on the next {@link #prune}. Plain Java, so the tests can check it without a game.
 */
public final class FxBatch<T> {
    private final List<T> members = new ArrayList<>();
    private final Predicate<T> dead;

    /** {@code alive} says whether a member still shows. */
    public FxBatch(Predicate<T> alive) {
        this.dead = alive.negate();
    }

    public void add(T member) {
        members.add(member);
    }

    /** Drops the members that are no longer alive. */
    public void prune() {
        members.removeIf(dead);
    }

    /** Members held, dead ones not yet pruned included. */
    public int size() {
        return members.size();
    }

    /** The member at {@code i} if it is still alive, else null. */
    public T live(int i) {
        T m = members.get(i);
        return dead.test(m) ? null : m;
    }

    public void clear() {
        members.clear();
    }
}
