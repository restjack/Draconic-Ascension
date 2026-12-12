package dev.restjack.draconicascension.rift.client;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/** #427: the members of one batched beam effect: kept in order, dead ones skipped at once and dropped on prune. */
class FxBatchTest {
    private static List<String> drawn(FxBatch<String> batch) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < batch.size(); i++) {
            String m = batch.live(i);
            if (m != null) out.add(m);
        }
        return out;
    }

    @Test
    void drawsEveryLiveMemberOnceInTheOrderAdded() {
        Set<String> dead = new HashSet<>();
        FxBatch<String> batch = new FxBatch<>(m -> !dead.contains(m));
        for (int i = 0; i < 200; i++) batch.add("beam" + i);
        List<String> out = drawn(batch);
        assertEquals(200, out.size());
        for (int i = 0; i < 200; i++) assertEquals("beam" + i, out.get(i));
    }

    @Test
    void deadMembersAreSkippedAtOnceAndDroppedOnPrune() {
        Set<String> dead = new HashSet<>();
        FxBatch<String> batch = new FxBatch<>(m -> !dead.contains(m));
        batch.add("a");
        batch.add("b");
        batch.add("c");
        dead.add("b");
        assertNull(batch.live(1), "a beam that died is not drawn even before the next tick prunes it");
        assertEquals(List.of("a", "c"), drawn(batch));
        assertEquals(3, batch.size());
        batch.prune();
        assertEquals(2, batch.size());
        assertSame("c", batch.live(1));
    }

    @Test
    void aWholeWaveCanDieAndANewOneTakeItsPlace() {
        // the bench: 200 beams fade together, then 200 new ones are fired into the same batch
        Set<String> dead = new HashSet<>();
        FxBatch<String> batch = new FxBatch<>(m -> !dead.contains(m));
        for (int i = 0; i < 200; i++) batch.add("old" + i);
        for (int i = 0; i < 200; i++) dead.add("old" + i);
        for (int i = 0; i < 200; i++) batch.add("new" + i);
        assertEquals(200, drawn(batch).size());
        batch.prune();
        assertEquals(200, batch.size());
        assertEquals("new0", batch.live(0));
        batch.clear();
        assertEquals(0, batch.size());
    }
}
