package dev.restjack.draconicascension.tablet;

import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.pedestal.PedestalPoint;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The tablet <-> pedestal sync (job 07): a three-way merge of two point lists, with no Minecraft classes so the tests
 * can run it. Points keep the same UUID on both sides. {@code synced} is the set of UUIDs both sides had after the last
 * sync, so a point that one side no longer has was deleted there and goes from the other side too, instead of coming
 * back.
 * <ul>
 *   <li>On both sides, fields differ: the newer edit wins (a tie: the pedestal's).</li>
 *   <li>On one side only, in {@code synced}: deleted on the other side, so it is deleted here too.</li>
 *   <li>On one side only, not in {@code synced}: new, copied across with the same UUID. A new tablet point at the same
 *       place as a new pedestal point is kept once: the tablet point takes the pedestal's UUID.</li>
 *   <li>The pedestal's point cap (0 = unlimited) is respected; what does not fit is counted in {@code skipped} and
 *       tried again next time.</li>
 * </ul>
 * A first sync ({@code synced} empty) is a plain union, with no deletions. Nothing is changed in place: the caller
 * applies the {@link Result}.
 */
public final class TabletSync {
    private TabletSync() {}

    /**
     * What to do to both lists. {@code toPedestal} / {@code toTablet}: copies to add. {@code deleteFromTablet} /
     * {@code deleteFromPedestal}: ids to remove. {@code editTablet} / {@code editPedestal}: id (after any retag) -> the point whose
     * fields to copy onto that side's point. {@code retag}: tablet id -> the pedestal id the tablet point takes.
     * {@code synced}: the new set of shared ids.
     */
    public record Result(List<PedestalPoint> toPedestal, List<PedestalPoint> toTablet, Set<UUID> deleteFromTablet,
                         Set<UUID> deleteFromPedestal, Map<UUID, PedestalPoint> editTablet, Map<UUID, PedestalPoint> editPedestal,
                         Map<UUID, UUID> retag, Set<UUID> synced, int skipped) {
        /** Points removed on either side. */
        public int removed() {
            return deleteFromTablet.size() + deleteFromPedestal.size();
        }

        public boolean nothing() {
            return toPedestal.isEmpty() && toTablet.isEmpty() && removed() == 0 && editTablet.isEmpty() && editPedestal.isEmpty() && retag.isEmpty();
        }
    }

    public static Result merge(List<PedestalPoint> tablet, List<PedestalPoint> pedestal, Set<UUID> synced, int pedestalCap) {
        Set<UUID> was = synced == null ? Set.of() : synced;
        Map<UUID, PedestalPoint> t = byId(tablet), p = byId(pedestal);
        List<PedestalPoint> toPedestal = new ArrayList<>(), toTablet = new ArrayList<>();
        Set<UUID> delT = new LinkedHashSet<>(), delP = new LinkedHashSet<>();
        Map<UUID, PedestalPoint> editT = new LinkedHashMap<>(), editP = new LinkedHashMap<>();
        Map<UUID, UUID> retag = new LinkedHashMap<>();
        Set<UUID> now = new LinkedHashSet<>();

        // new pedestal points (not shared before): a new tablet point at the same place pairs with one of them
        List<PedestalPoint> newOnPedestal = new ArrayList<>();
        for (PedestalPoint q : pedestal) if (!t.containsKey(q.id) && !was.contains(q.id)) newOnPedestal.add(q);
        Set<UUID> paired = new HashSet<>();

        for (PedestalPoint a : tablet) {
            PedestalPoint b = p.get(a.id);
            if (b == null && !was.contains(a.id)) {
                for (PedestalPoint q : newOnPedestal) {
                    if (!paired.contains(q.id) && a.samePlace(q)) {
                        b = q;
                        paired.add(q.id);
                        retag.put(a.id, q.id);
                        break;
                    }
                }
            }
            if (b != null) {
                if (!a.sameFields(b)) {
                    if (a.editedAt() > b.editedAt()) editP.put(b.id, a);
                    else editT.put(b.id, b);
                }
                now.add(b.id);
            } else if (was.contains(a.id)) {
                delT.add(a.id); // the pedestal deleted it
            }
        }

        // the pedestal's points the tablet deleted since the last sync (they go, so they make room first)
        for (PedestalPoint b : pedestal) if (!t.containsKey(b.id) && !paired.contains(b.id) && was.contains(b.id)) delP.add(b.id);
        int kept = pedestal.size() - delP.size(), skipped = 0;
        for (PedestalPoint a : tablet) {
            if (p.containsKey(a.id) || was.contains(a.id) || retag.containsKey(a.id)) continue;
            if (!PedestalLogic.roomForPoint(kept + toPedestal.size(), pedestalCap)) {
                skipped++; // new on the tablet, but the pedestal is full: tried again next time
                continue;
            }
            toPedestal.add(a.copy(a.id));
            now.add(a.id);
        }
        for (PedestalPoint b : pedestal) {
            if (t.containsKey(b.id) || paired.contains(b.id) || was.contains(b.id)) continue;
            toTablet.add(b.copy(b.id)); // new on the pedestal
            now.add(b.id);
        }
        return new Result(toPedestal, toTablet, delT, delP, editT, editP, retag, now, skipped);
    }

    private static Map<UUID, PedestalPoint> byId(List<PedestalPoint> list) {
        Map<UUID, PedestalPoint> m = new HashMap<>();
        for (PedestalPoint q : list) m.put(q.id, q);
        return m;
    }

    /**
     * Applies a result to the tablet's list (in place): deletions, retags, edits, additions. The pedestal side is
     * applied by the server (names made unique, empty spots filled), see {@code TabletService}.
     */
    public static void applyToTablet(List<PedestalPoint> tablet, Result r) {
        tablet.removeIf(q -> r.deleteFromTablet().contains(q.id));
        for (int i = 0; i < tablet.size(); i++) {
            PedestalPoint q = tablet.get(i);
            UUID to = r.retag().get(q.id);
            if (to != null) {
                PedestalPoint n = q.copy(to);
                tablet.set(i, n);
                q = n;
            }
            PedestalPoint src = r.editTablet().get(q.id);
            if (src != null) q.copyFields(src);
        }
        tablet.addAll(r.toTablet());
    }
}
