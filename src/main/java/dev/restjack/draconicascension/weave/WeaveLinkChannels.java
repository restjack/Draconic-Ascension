package dev.restjack.draconicascension.weave;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Which channels cross each link of a Weave network (#188), for the Binder strands and Jade. A channel is a type
 * (items, fluids, redstone) and a colour. It crosses a link when an In end and an Out end of that channel are on
 * opposite sides of the link: cut the link and the network falls in two parts, one with the In and one with the Out.
 * The strand then runs from the In's part to the Out's part (both ways when each part has both).
 * <p>
 * A link on a loop does not split the network. It shows every channel with an In and an Out on two different
 * crystals, both ways, since the network can route either way round. Plain Java, no Minecraft.
 * <p>
 * #228: energy never crosses a link (Weave energy is local: a crystal's own sides and threads), so energy ends are
 * left out here and links never show or list energy. Energy threads keep their own look (#321).
 */
public final class WeaveLinkChannels {
    private WeaveLinkChannels() {}

    /** The most strands drawn on one link; the rest show as "+N". */
    public static final int MAX_DRAWN = 8;
    /** The order of types on a link: items, fluids, then redstone; by type id (energy, #321, never crosses a link: #228). */
    private static final int[] TYPE_RANK = {3, 0, 1, 2};

    /** One end on a crystal: a side direction or a card that is on. {@code type}: {@link WeaveSides#REDSTONE} etc.; {@code colour}: a dye id. */
    public record End(int type, int colour, boolean in) {}

    /** One channel on one link: {@code ab} = it flows from the link's first crystal to its second, {@code ba} the other way. */
    public record Strand(int type, int colour, boolean ab, boolean ba) {
        /** Bit 0 ab, bit 1 ba. */
        public int flags() {
            return (ab ? 1 : 0) | (ba ? 2 : 0);
        }

        public static Strand of(int type, int colour, int flags) {
            return new Strand(type, colour, (flags & 1) != 0, (flags & 2) != 0);
        }
    }

    /**
     * {@code n} crystals (0..n-1), {@code links} as pairs {a, b}, {@code ends.get(i)} the ends on crystal i. Returns,
     * for each link in the same order, its strands: items, fluids, redstone, each in the jewel order of the colours.
     */
    public static List<List<Strand>> compute(int n, int[][] links, List<List<End>> ends) {
        List<List<int[]>> adj = new ArrayList<>(); // neighbour, link index
        for (int i = 0; i < n; i++) adj.add(new ArrayList<>());
        for (int k = 0; k < links.length; k++) {
            adj.get(links[k][0]).add(new int[]{links[k][1], k});
            adj.get(links[k][1]).add(new int[]{links[k][0], k});
        }
        List<List<Strand>> out = new ArrayList<>();
        for (int k = 0; k < links.length; k++) {
            int a = links[k][0], b = links[k][1];
            boolean[] sideA = reach(n, adj, a, k);
            List<Strand> l = new ArrayList<>();
            if (sideA[b]) { // on a loop: any In and Out on two different crystals
                boolean[] all = reach(n, adj, a, -1);
                for (int[] ch : channels(ends, all)) {
                    if (inOutApart(ends, all, ch[0], ch[1])) l.add(new Strand(ch[0], ch[1], true, true));
                }
            } else {
                boolean[] sideB = reach(n, adj, b, k);
                boolean[] both = new boolean[n];
                for (int i = 0; i < n; i++) both[i] = sideA[i] || sideB[i];
                for (int[] ch : channels(ends, both)) {
                    boolean ab = has(ends, sideA, ch[0], ch[1], true) && has(ends, sideB, ch[0], ch[1], false);
                    boolean ba = has(ends, sideB, ch[0], ch[1], true) && has(ends, sideA, ch[0], ch[1], false);
                    if (ab || ba) l.add(new Strand(ch[0], ch[1], ab, ba));
                }
            }
            l.sort(Comparator.comparingInt((Strand s) -> TYPE_RANK[Math.clamp(s.type(), 0, WeaveSides.TYPES - 1)]).thenComparingInt(s -> WeaveLogic.slotOf(s.colour())));
            out.add(l);
        }
        return out;
    }

    /** The crystals reached from {@code from} without crossing link {@code skip} (-1: none skipped). */
    private static boolean[] reach(int n, List<List<int[]>> adj, int from, int skip) {
        boolean[] seen = new boolean[n];
        ArrayDeque<Integer> q = new ArrayDeque<>();
        seen[from] = true;
        q.add(from);
        while (!q.isEmpty()) {
            int i = q.poll();
            for (int[] e : adj.get(i)) {
                if (e[1] == skip || seen[e[0]]) continue;
                seen[e[0]] = true;
                q.add(e[0]);
            }
        }
        return seen;
    }

    /** Every (type, colour) with an end on the crystals in {@code part}, once; never energy (#228). */
    private static List<int[]> channels(List<List<End>> ends, boolean[] part) {
        List<int[]> l = new ArrayList<>();
        boolean[] seen = new boolean[WeaveSides.TYPES * WeaveLogic.COLOURS];
        for (int i = 0; i < part.length; i++) {
            if (!part[i] || i >= ends.size()) continue;
            for (End e : ends.get(i)) {
                if (!crossesLinks(e.type()) || e.colour() < 0 || e.colour() >= WeaveLogic.COLOURS) continue;
                int key = e.type() * WeaveLogic.COLOURS + e.colour();
                if (!seen[key]) {
                    seen[key] = true;
                    l.add(new int[]{e.type(), e.colour()});
                }
            }
        }
        return l;
    }

    /** #228: the types links carry: items, fluids and redstone. Energy stays on its crystal; unknown types never cross. */
    public static boolean crossesLinks(int type) {
        return type == WeaveSides.ITEMS || type == WeaveSides.FLUIDS || type == WeaveSides.REDSTONE;
    }

    private static boolean has(List<List<End>> ends, boolean[] part, int type, int colour, boolean in) {
        for (int i = 0; i < part.length; i++) {
            if (!part[i] || i >= ends.size()) continue;
            for (End e : ends.get(i)) if (e.type() == type && e.colour() == colour && e.in() == in) return true;
        }
        return false;
    }

    /** An In and an Out of the channel on two different crystals. */
    private static boolean inOutApart(List<List<End>> ends, boolean[] part, int type, int colour) {
        for (int i = 0; i < part.length; i++) {
            if (!part[i] || i >= ends.size()) continue;
            boolean in = false;
            for (End e : ends.get(i)) in |= e.type() == type && e.colour() == colour && e.in();
            if (!in) continue;
            for (int j = 0; j < part.length; j++) {
                if (j == i || !part[j] || j >= ends.size()) continue;
                for (End e : ends.get(j)) if (e.type() == type && e.colour() == colour && !e.in()) return true;
            }
        }
        return false;
    }
}
