package dev.restjack.draconicascension.laserdrill;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * #478: Restore's preview, the plain-Java part (unit tested). What a fill would put down where the drill aims, or in
 * the marked area box, and whether the player has the blocks for it.
 * <p>
 * The spots come from the fill itself, run dry ({@code LaserDrillRestore.preview}): the same core rule, seed check,
 * guards and material rules, so the preview never has its own block rules. Each spot is the ways to fill it, best first
 * (an item and the block it puts down). {@link #plan} then takes the items as the fill's supply does: for each spot the
 * drill's store first (any of its ways), then the inventory, then the linked Rift Vault ({@code LaserDrillRestore.supply}).
 */
public final class RestorePlan {
    private RestorePlan() {}

    /** One kind of spot: the ways to fill it, best first; {@code items} and {@code blocks} go together (item i puts down block i). */
    public record Spot(List<String> items, List<String> blocks) {
        public Spot {
            items = List.copyOf(items);
            blocks = List.copyOf(blocks);
            if (items.isEmpty() || items.size() != blocks.size()) throw new IllegalArgumentException("a spot needs one block for each item");
        }
    }

    /**
     * The spots to fill, grouped by kind (a {@link Spot} and how many of it, in the order first met). A grid of a few
     * thousand spots has only a handful of kinds, so the area box's count stays small.
     */
    public static final class Spots {
        private final LinkedHashMap<Spot, Integer> counts = new LinkedHashMap<>();
        private int total;

        public void add(Spot s) {
            add(s, 1);
        }

        public void add(Spot s, int n) {
            if (n <= 0) return;
            counts.merge(s, n, Integer::sum);
            total += n;
        }

        public void addAll(Spots other) {
            for (var e : other.counts.entrySet()) add(e.getKey(), e.getValue());
        }

        public int total() {
            return total;
        }

        public Map<Spot, Integer> counts() {
            return java.util.Collections.unmodifiableMap(counts);
        }

        /** Every item any spot could use. */
        public Set<String> items() {
            Set<String> out = new LinkedHashSet<>();
            for (Spot s : counts.keySet()) out.addAll(s.items());
            return out;
        }
    }

    /**
     * Where the blocks come from, in the fill's order: the drill's store, the inventory, the linked Rift Vault (item id
     * to count). {@code vault} is null when Restore may not use a Vault (no Rift Link, Chest off, out of reach...).
     */
    public record Supply(Map<String, Integer> store, Map<String, Integer> inventory, Map<String, Integer> vault) {
        public static final Supply NONE = new Supply(Map.of(), Map.of(), null);

        public Supply {
            store = Map.copyOf(store);
            inventory = Map.copyOf(inventory);
            vault = vault == null ? null : Map.copyOf(vault);
        }

        public boolean hasVault() {
            return vault != null;
        }
    }

    /** One block the fill puts down, and how many. */
    public record Kind(String block, int count) {}

    /**
     * What a fill would do: {@code total} blocks, by kind (most first); {@code free}: Creative mode or the Creative drill
     * (no items); {@code shortBy}: spots with no item left for them; {@code haveStore}, {@code haveInventory},
     * {@code haveVault}: how many of the items these spots can use each place holds ({@code vault}: a Vault is usable).
     */
    public record Result(int total, List<Kind> kinds, boolean free, int shortBy, int haveStore, int haveInventory, int haveVault, boolean vault) {
        public static final Result EMPTY = new Result(0, List.of(), false, 0, 0, 0, 0, false);

        public Result {
            kinds = List.copyOf(kinds);
        }

        /** Every block the player has for this fill. */
        public long have() {
            return (long) haveStore + haveInventory + haveVault;
        }

        /** Not enough blocks: drawn red. */
        public boolean isShort() {
            return !free && shortBy > 0;
        }
    }

    /**
     * The plan for {@code spots} with {@code supply} (null: free). Each spot takes its item as the fill does: the store
     * first (the first of its ways the store has), then the inventory, then the Vault; the block counted is the one
     * that item puts down, or the first way's when none is left (that spot is short).
     */
    public static Result plan(Spots spots, Supply supply) {
        boolean free = supply == null;
        Map<String, Integer> store = free ? Map.of() : new LinkedHashMap<>(supply.store());
        Map<String, Integer> inv = free ? Map.of() : new LinkedHashMap<>(supply.inventory());
        Map<String, Integer> vault = free || supply.vault() == null ? Map.of() : new LinkedHashMap<>(supply.vault());
        Map<String, Integer> blocks = new LinkedHashMap<>();
        int shortBy = 0;
        for (var e : spots.counts().entrySet()) {
            Spot s = e.getKey();
            int need = e.getValue();
            if (free) {
                blocks.merge(s.blocks().getFirst(), need, Integer::sum);
                continue;
            }
            // a spot takes the first way its place has: so a run of the same spot takes the store's ways in order, then the inventory's...
            for (Map<String, Integer> from : List.of(store, inv, vault)) {
                for (int i = 0; i < s.items().size() && need > 0; i++) {
                    int have = from.getOrDefault(s.items().get(i), 0);
                    int take = Math.min(have, need);
                    if (take <= 0) continue;
                    from.put(s.items().get(i), have - take);
                    blocks.merge(s.blocks().get(i), take, Integer::sum);
                    need -= take;
                }
            }
            if (need > 0) {
                shortBy += need;
                blocks.merge(s.blocks().getFirst(), need, Integer::sum);
            }
        }
        List<Kind> kinds = new ArrayList<>();
        for (var e : blocks.entrySet()) kinds.add(new Kind(e.getKey(), e.getValue()));
        kinds.sort((a, b) -> a.count() != b.count() ? Integer.compare(b.count(), a.count()) : a.block().compareTo(b.block()));
        if (free) return new Result(spots.total(), kinds, true, 0, 0, 0, 0, false);
        Set<String> items = spots.items();
        return new Result(spots.total(), kinds, false, shortBy, sum(supply.store(), items), sum(supply.inventory(), items),
                supply.vault() == null ? 0 : sum(supply.vault(), items), supply.hasVault());
    }

    /** How many of {@code items} a place holds. */
    static int sum(Map<String, Integer> from, Set<String> items) {
        long n = 0;
        for (String id : items) n += Math.max(0, from.getOrDefault(id, 0));
        return (int) Math.min(Integer.MAX_VALUE, n);
    }

    /** How many kinds the strip names; the rest are "N more". */
    public static final int SHOWN_KINDS = 3;
    /** The most kinds a packet carries. */
    public static final int MAX_KINDS = 8;

    /** The first {@code n} kinds, and how many blocks the others add up to (the last number). */
    public static List<Kind> head(List<Kind> kinds, int n) {
        return kinds.subList(0, Math.min(Math.max(0, n), kinds.size()));
    }

    /** Blocks in the kinds past the first {@code n}. */
    public static int rest(List<Kind> kinds, int n) {
        int r = 0;
        for (int i = Math.max(0, n); i < kinds.size(); i++) r += kinds.get(i).count();
        return r;
    }

    /** A result cut to {@link #MAX_KINDS} kinds for the wire: the rest go into the last one kept. */
    public static List<Kind> forWire(List<Kind> kinds) {
        if (kinds.size() <= MAX_KINDS) return kinds;
        List<Kind> out = new ArrayList<>(kinds.subList(0, MAX_KINDS - 1));
        out.add(new Kind("", rest(kinds, MAX_KINDS - 1))); // "" = other blocks
        return out;
    }

    // ------------------------------------------------------------------ the area box's count

    /**
     * #478, area mode: the box's estimate, worked through a few columns a tick while the drill is held (as the area job
     * works: chunk by chunk, loaded chunks only, the seed copies made off the server thread). {@code box} is the box it
     * counts; {@code todo} the chunks left (chunk keys as {@link LaserRestore#chunkKey}, the first being worked on from
     * column {@code col}); {@code spots} what it found; {@code skipped} chunks not loaded or whose copy failed (the count
     * is then a low estimate); {@code waits} tries on a chunk whose copy is still being made.
     */
    public static final class AreaCount {
        public final LaserRestore.Area box;
        public final List<Long> todo;
        public int col, skipped, waits;
        public final int chunks;
        public final Spots spots = new Spots();
        public long doneAt = Long.MIN_VALUE;

        public AreaCount(LaserRestore.Area box) {
            this.box = box;
            this.todo = new ArrayList<>(LaserRestore.chunks(box.minX(), box.minZ(), box.maxX(), box.maxZ()));
            this.chunks = todo.size();
        }

        public boolean done() {
            return todo.isEmpty();
        }

        /** How far the count is, 0 to 100. */
        public int percent() {
            return LaserRestore.percent(chunks - todo.size(), chunks);
        }

        /** The same box: corners and dimension (a running job's progress doesn't matter). */
        public boolean sameBox(LaserRestore.Area other) {
            return other != null && box.dim().equals(other.dim()) && box.minX() == other.minX() && box.maxX() == other.maxX() && box.minY() == other.minY()
                    && box.maxY() == other.maxY() && box.minZ() == other.minZ() && box.maxZ() == other.maxZ();
        }
    }

    /**
     * #489: spots the hand grid's preview count looks at a tick, at most (about 1.5 ms of server time): a 15x15 grid 36
     * high is counted in 4 ticks.
     */
    public static final int SPOTS_PER_TICK = 2048;
    /**
     * Spots (columns times height) the area count looks at a tick, at most; at least one column. #489: 1,024 (was
     * 8,192, about 9 ms a tick in #486): a 64x64x32 box then takes about 6 s to count.
     */
    public static final int AREA_SPOTS_PER_TICK = 1024;
    /** A copy-waiting chunk goes to the back this many times, then counts as skipped. */
    public static final int AREA_WAITS = 200;
    /** A finished count of a running job is done again after this many ticks (the job fills the box meanwhile). */
    public static final int AREA_RECOUNT = 200;

    /** Columns of a box {@code height} blocks high the area count looks at in one tick. */
    public static int areaColumns(int height) {
        return Math.max(1, AREA_SPOTS_PER_TICK / Math.max(1, height));
    }
}
