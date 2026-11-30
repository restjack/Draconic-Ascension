package dev.restjack.draconicascension.tablet;

import dev.restjack.draconicascension.pedestal.PedestalPoint;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TabletSyncTest {
    private static final String OW = "minecraft:overworld";

    private static PedestalPoint pt(String name, int x, long created) {
        PedestalPoint p = new PedestalPoint(UUID.nameUUIDFromBytes((name + x).getBytes()), name, x, 64, 0, OW, 0, 0);
        p.created = created;
        return p;
    }

    private static List<PedestalPoint> list(PedestalPoint... ps) {
        List<PedestalPoint> l = new ArrayList<>();
        for (PedestalPoint p : ps) l.add(p.copy(p.id));
        return l;
    }

    private static Set<UUID> ids(PedestalPoint... ps) {
        Set<UUID> s = new HashSet<>();
        for (PedestalPoint p : ps) s.add(p.id);
        return s;
    }

    /** Applies a result to the pedestal side the simple way (the server also makes names unique and fills spots). */
    private static void applyToPedestal(List<PedestalPoint> ped, TabletSync.Result r) {
        ped.removeIf(q -> r.deleteFromPedestal().contains(q.id));
        for (PedestalPoint q : ped) {
            PedestalPoint src = r.editPedestal().get(q.id);
            if (src != null) q.copyFields(src);
        }
        ped.addAll(r.toPedestal());
    }

    private static Set<UUID> idsOf(List<PedestalPoint> l) {
        Set<UUID> s = new HashSet<>();
        for (PedestalPoint p : l) s.add(p.id);
        return s;
    }

    @Test
    void firstSyncIsAUnion() {
        PedestalPoint a = pt("A", 1, 1), b = pt("B", 2, 1), c = pt("C", 3, 1);
        List<PedestalPoint> tab = list(a, b), ped = list(b, c);
        TabletSync.Result r = TabletSync.merge(tab, ped, Set.of(), 0);
        assertEquals(0, r.removed());
        assertEquals(List.of(a.id), r.toPedestal().stream().map(p -> p.id).toList());
        assertEquals(List.of(c.id), r.toTablet().stream().map(p -> p.id).toList());
        assertEquals(ids(a, b, c), r.synced());
        TabletSync.applyToTablet(tab, r);
        applyToPedestal(ped, r);
        assertEquals(ids(a, b, c), idsOf(tab));
        assertEquals(ids(a, b, c), idsOf(ped));
        // a second sync with nothing changed does nothing
        assertTrue(TabletSync.merge(tab, ped, r.synced(), 0).nothing());
    }

    @Test
    void newOnEitherSide() {
        PedestalPoint a = pt("A", 1, 1), n1 = pt("New on tablet", 5, 2), n2 = pt("New on pedestal", 6, 2);
        TabletSync.Result r = TabletSync.merge(list(a, n1), list(a, n2), ids(a), 0);
        assertEquals(1, r.toPedestal().size());
        assertEquals(n1.id, r.toPedestal().get(0).id, "copied with the same UUID");
        assertEquals(n2.id, r.toTablet().get(0).id);
        assertEquals(0, r.removed());
    }

    @Test
    void deletedOnEitherSideSpreads() {
        PedestalPoint a = pt("A", 1, 1), b = pt("B", 2, 1), c = pt("C", 3, 1);
        Set<UUID> synced = ids(a, b, c);
        // the tablet deleted b, the pedestal deleted c
        List<PedestalPoint> tab = list(a, c), ped = list(a, b);
        TabletSync.Result r = TabletSync.merge(tab, ped, synced, 0);
        assertEquals(Set.of(b.id), r.deleteFromPedestal());
        assertEquals(Set.of(c.id), r.deleteFromTablet());
        assertTrue(r.toPedestal().isEmpty(), "deleted points don't come back");
        assertTrue(r.toTablet().isEmpty());
        TabletSync.applyToTablet(tab, r);
        applyToPedestal(ped, r);
        assertEquals(ids(a), idsOf(tab));
        assertEquals(ids(a), idsOf(ped));
        assertEquals(ids(a), r.synced());
        // and after that sync, nothing more happens
        assertTrue(TabletSync.merge(tab, ped, r.synced(), 0).nothing());
    }

    @Test
    void editOnBothSidesNewestWins() {
        PedestalPoint a = pt("A", 1, 1), b = pt("B", 2, 1);
        List<PedestalPoint> tab = list(a, b), ped = list(a, b);
        tab.get(0).name = "A from the tablet";
        tab.get(0).edited = 100;
        ped.get(0).name = "A from the pedestal";
        ped.get(0).edited = 200; // newer
        tab.get(1).fav = true;
        tab.get(1).edited = 300; // newer
        ped.get(1).icon = "minecraft:bell";
        ped.get(1).edited = 50;
        TabletSync.Result r = TabletSync.merge(tab, ped, ids(a, b), 0);
        assertEquals(Set.of(a.id), r.editTablet().keySet());
        assertEquals(Set.of(b.id), r.editPedestal().keySet());
        TabletSync.applyToTablet(tab, r);
        applyToPedestal(ped, r);
        assertEquals("A from the pedestal", tab.get(0).name);
        assertTrue(ped.get(1).fav);
        assertEquals("", ped.get(1).icon, "the whole newer point wins");
        assertTrue(TabletSync.merge(tab, ped, r.synced(), 0).nothing());
    }

    @Test
    void samePlaceWithDifferentUuidsIsKeptOnce() {
        PedestalPoint t = new PedestalPoint(UUID.randomUUID(), "Farm", 100.5, 64, 200.5, OW, 0, 0);
        PedestalPoint p = new PedestalPoint(UUID.randomUUID(), "Farm here", 100.2, 64, 200.9, OW, 0, 0);
        t.created = 10;
        p.created = 20;
        List<PedestalPoint> tab = list(t), ped = list(p);
        TabletSync.Result r = TabletSync.merge(tab, ped, Set.of(), 0);
        assertTrue(r.toPedestal().isEmpty());
        assertTrue(r.toTablet().isEmpty());
        assertEquals(p.id, r.retag().get(t.id), "the tablet takes the pedestal's UUID");
        TabletSync.applyToTablet(tab, r);
        assertEquals(1, tab.size());
        assertEquals(p.id, tab.get(0).id);
        assertEquals("Farm here", tab.get(0).name, "the newer one's fields");
        assertEquals(ids(p), r.synced());
    }

    @Test
    void pedestalCap() {
        PedestalPoint a = pt("A", 1, 1), b = pt("B", 2, 1), c = pt("C", 3, 1), d = pt("D", 4, 1);
        // the pedestal holds 3 at most: it has a; b and c fit, d doesn't
        TabletSync.Result r = TabletSync.merge(list(b, c, d), list(a), Set.of(), 3);
        assertEquals(2, r.toPedestal().size());
        assertEquals(1, r.skipped());
        assertFalse(r.synced().contains(d.id), "tried again next time");
        // a deletion on the pedestal side makes room first
        TabletSync.Result r2 = TabletSync.merge(list(b, c, d), list(a, b, c), ids(a, b, c), 3);
        assertEquals(Set.of(a.id), r2.deleteFromPedestal());
        assertEquals(List.of(d.id), r2.toPedestal().stream().map(q -> q.id).toList());
        assertEquals(0, r2.skipped());
        // unlimited
        assertEquals(0, TabletSync.merge(list(b, c, d), list(a), Set.of(), 0).skipped());
    }

    @Test
    void deletedThenSyncedStaysDeleted() {
        PedestalPoint a = pt("A", 1, 1), b = pt("B", 2, 1);
        List<PedestalPoint> tab = list(a, b), ped = list(a, b);
        TabletSync.Result first = TabletSync.merge(tab, ped, Set.of(), 0);
        tab.removeIf(q -> q.id.equals(b.id)); // deleted on the tablet after the first sync
        TabletSync.Result r = TabletSync.merge(tab, ped, first.synced(), 0);
        assertEquals(Set.of(b.id), r.deleteFromPedestal());
        applyToPedestal(ped, r);
        assertEquals(ids(a), idsOf(ped));
    }
}
