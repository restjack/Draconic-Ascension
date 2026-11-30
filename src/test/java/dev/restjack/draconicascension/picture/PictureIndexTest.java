package dev.restjack.draconicascension.picture;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PictureIndexTest {
    private static final String A = "00000000-0000-4000-8000-00000000000a", B = "00000000-0000-4000-8000-00000000000b",
            C = "00000000-0000-4000-8000-00000000000c";

    @Test
    void evictsLeastRecentlySeenFirst() {
        List<PictureIndex.Item> items = List.of(new PictureIndex.Item(A, 30, 10), new PictureIndex.Item(B, 10, 10),
                new PictureIndex.Item(C, 20, 10));
        assertEquals(List.of(), PictureIndex.evict(items, 3, 30));
        assertEquals(List.of(B), PictureIndex.evict(items, 2, 1000));
        assertEquals(List.of(B, C), PictureIndex.evict(items, 1, 1000));
        assertEquals(List.of(B, C), PictureIndex.evict(items, 100, 15), "bytes cap");
        assertEquals(List.of(B, C, A), PictureIndex.evict(items, 0, 1000));
    }

    @Test
    void roundTripAndBadInput() {
        PictureIndex idx = new PictureIndex();
        PictureIndex.Entry e = idx.make(A);
        e.taken = 5;
        e.seen = 7;
        e.bytes = 30_000;
        e.dim = "minecraft:the_nether";
        e.x = 1;
        e.y = 2;
        e.z = -3;
        e.dark = 9;
        e.sky = true;
        e.refresh = true;
        e.has = true;
        idx.setShown("owner-1", false);
        JsonObject j = JsonParser.parseString(idx.toJson().toString()).getAsJsonObject();
        j.getAsJsonObject("pics").add("../evil", new JsonObject()); // never a file name
        PictureIndex back = PictureIndex.fromJson(j);
        assertEquals(1, back.size());
        PictureIndex.Entry b = back.get(A);
        assertEquals(5, b.taken);
        assertEquals(7, b.seen);
        assertEquals("minecraft:the_nether", b.dim);
        assertEquals(-3, b.z);
        assertEquals(9, b.dark);
        assertTrue(b.sky && b.refresh && b.has);
        assertFalse(back.shown("owner-1"));
        assertTrue(back.shown("owner-2"));
        assertEquals(0, PictureIndex.fromJson(null).size());
    }

    @Test
    void itemsSkipRefreshOnlyEntries() {
        PictureIndex idx = new PictureIndex();
        idx.make(A).has = true;
        idx.make(B).refresh = true;
        assertEquals(1, idx.items().size());
        assertEquals(A, idx.items().get(0).id());
    }

    @Test
    void lruUnloadsTheOldest() {
        PictureIndex.Lru<String> lru = new PictureIndex.Lru<>();
        lru.touch("a", 0);
        lru.touch("b", 1);
        lru.touch("c", 2);
        lru.touch("a", 3); // drawn again
        assertEquals(List.of("b"), lru.over(2, 10_000, 1000));
        assertEquals(2, lru.size());
        assertEquals(List.of("c", "a"), lru.over(0, 10_000, 1000));
    }

    @Test
    void lruKeepsWhatWasJustDrawn() {
        PictureIndex.Lru<String> lru = new PictureIndex.Lru<>();
        lru.touch("a", 0);
        lru.touch("b", 900);
        lru.touch("c", 950);
        assertEquals(List.of("a"), lru.over(1, 1000, 500), "b and c were drawn in the last half second");
        assertEquals(2, lru.size());
    }
}
