package dev.restjack.draconicascension;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.function.Consumer;

/**
 * #462: sends a value to the players near a block only when it changed, or to a player who just came near (or logged
 * in again: a new player object). A player who walks away is forgotten, so coming back sends it again. No Minecraft
 * types, so the unit test can load it.
 */
public final class SendOnChange<P> {
    private long[] last;
    private Set<P> got = Collections.newSetFromMap(new IdentityHashMap<>());

    /** Sends {@code now} to each of {@code near} that does not have it yet; returns how many got it. */
    public int push(Collection<? extends P> near, long[] now, Consumer<P> send) {
        if (!Arrays.equals(now, last)) {
            last = now.clone();
            got.clear();
        }
        Set<P> keep = Collections.newSetFromMap(new IdentityHashMap<>());
        int sent = 0;
        for (P p : near) {
            if (!got.contains(p)) {
                send.accept(p);
                sent++;
            }
            keep.add(p);
        }
        got = keep;
        return sent;
    }

    /** Forget everything: the next push sends to everyone near. */
    public void reset() {
        last = null;
        got.clear();
    }
}
