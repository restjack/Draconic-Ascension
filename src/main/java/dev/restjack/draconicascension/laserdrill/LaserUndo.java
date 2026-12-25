package dev.restjack.draconicascension.laserdrill;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * #418: the Laser Drill's undo, the plain-Java part (unit tested): the history of a player's last digs and the rules for
 * putting a block back. The game side is {@link LaserDrillUndo}.
 * <p>
 * A <b>dig</b> is one hold of the use button: every block the beam breaks from pressing use until letting go (or a
 * pause of more than {@link #GAP_TICKS}) is one entry. An entry keeps only the position and block state of each broken
 * block, at most {@link #MAX_BLOCKS} (the first ones; the rest are not kept and the chat says so). Blocks that held
 * things (chests, machines) are never kept, only counted. The history keeps the last {@code undoDigs} entries (config,
 * default {@link #DEFAULT_DIGS}); an entry older than {@code undoMinutes} (config) goes.
 */
public final class LaserUndo {
    private LaserUndo() {}

    /** Config defaults and limits: digs kept (0 = undo off), minutes kept (0 = until logout). */
    public static final int DEFAULT_DIGS = 3, MAX_DIGS = 10, DEFAULT_MINUTES = 10, MAX_MINUTES = 1440;
    /** Most blocks one entry keeps (a 15x15 tunnel can break 14,400): about 50 KB an entry. */
    public static final int MAX_BLOCKS = 4096;
    /** A dig more than this many ticks after the last broken block starts a new entry, even while use is held. */
    public static final int GAP_TICKS = 40;
    /** The player must be within this many blocks of the dig's middle to undo it. */
    public static final int REACH = 64;
    /** The chat names at most this many kinds of block a list; the rest are "and N more". */
    public static final int LIST_MAX = 6;
    /** Ticks between two undos of one player (the server ignores clicks faster than this). */
    public static final int COOLDOWN = 10;

    // ------------------------------------------------------------------ the history

    /** One dig: where each kept block was and what it was ({@code S} is the game's block state). */
    public static final class Entry<S> {
        public final String dimension;
        private int[] xyz = new int[48];
        private Object[] states = new Object[16];
        private int size;
        /** Blocks that held things (never kept, never put back). */
        public int holders;
        /** More blocks broke than {@link #MAX_BLOCKS}: the rest were not kept. */
        public boolean truncated;
        /** Game time of the last block kept or counted. */
        long last;
        boolean open = true;
        /** Most blocks this entry keeps: {@link #MAX_BLOCKS}, or #438 an area restore's own cap. */
        final int cap;
        private int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        private int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        Entry(String dimension, long now) {
            this(dimension, now, MAX_BLOCKS);
        }

        /** #438: an entry that keeps up to {@code cap} blocks (an area restore's whole job). */
        Entry(String dimension, long now, int cap) {
            this.dimension = dimension;
            this.last = now;
            this.cap = Math.max(0, cap);
        }

        /** Blocks kept. */
        public int size() {
            return size;
        }

        public int x(int i) {
            return xyz[i * 3];
        }

        public int y(int i) {
            return xyz[i * 3 + 1];
        }

        public int z(int i) {
            return xyz[i * 3 + 2];
        }

        @SuppressWarnings("unchecked")
        public S state(int i) {
            return (S) states[i];
        }

        /** The middle of the kept blocks' box (block units), for the reach check; null when none are kept. */
        public double[] middle() {
            if (size == 0) return null;
            return new double[]{(minX + maxX + 1) / 2.0, (minY + maxY + 1) / 2.0, (minZ + maxZ + 1) / 2.0};
        }

        /** Game time this dig last changed. */
        public long last() {
            return last;
        }

        /** #438: half the kept blocks' box across (block units), for an area restore's reach check; 0 when none are kept. */
        public double halfSpan() {
            if (size == 0) return 0;
            double dx = maxX - minX + 1, dy = maxY - minY + 1, dz = maxZ - minZ + 1;
            return Math.sqrt(dx * dx + dy * dy + dz * dz) / 2;
        }

        boolean add(int x, int y, int z, S state) {
            if (size >= cap) {
                truncated = true;
                return false;
            }
            if (size == states.length) {
                states = Arrays.copyOf(states, Math.min(cap, size * 2));
                xyz = Arrays.copyOf(xyz, states.length * 3);
            }
            xyz[size * 3] = x;
            xyz[size * 3 + 1] = y;
            xyz[size * 3 + 2] = z;
            states[size++] = state;
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x);
            maxY = Math.max(maxY, y);
            maxZ = Math.max(maxZ, z);
            return true;
        }

        /** Nothing to put back and nothing to tell. */
        boolean empty() {
            return size == 0 && holders == 0;
        }
    }

    /** One player's last digs, newest last. Never saved: it goes when the player logs out. */
    public static final class History<S> {
        private final ArrayDeque<Entry<S>> entries = new ArrayDeque<>();

        /** The dig blocks go into now: the open one, or a new one (the oldest goes past {@code maxDigs}). */
        private Entry<S> open(long now, String dim, int maxDigs) {
            Entry<S> e = entries.peekLast();
            if (e != null && e.open && e.dimension.equals(dim) && now - e.last <= GAP_TICKS && now >= e.last) return e;
            if (e != null) {
                e.open = false;
                if (e.empty()) entries.removeLast();
            }
            e = new Entry<>(dim, now);
            entries.addLast(e);
            trim(maxDigs);
            return e;
        }

        /**
         * Keeps one broken block in the current dig. False when it was not kept: undo is off ({@code maxDigs} 0) or the
         * dig is full ({@link #MAX_BLOCKS}).
         */
        public boolean record(long now, String dim, int x, int y, int z, S state, int maxDigs) {
            if (maxDigs <= 0) {
                entries.clear();
                return false;
            }
            Entry<S> e = open(now, dim, maxDigs);
            e.last = now;
            return e.add(x, y, z, state);
        }

        /** Counts a broken block that held things (never put back) in the current dig. */
        public void holder(long now, String dim, int maxDigs) {
            if (maxDigs <= 0) {
                entries.clear();
                return;
            }
            Entry<S> e = open(now, dim, maxDigs);
            e.last = now;
            e.holders++;
        }

        /** Use let go: the dig is done; the next block starts a new one. */
        public void end() {
            Entry<S> e = entries.peekLast();
            if (e == null) return;
            e.open = false;
            if (e.empty()) entries.removeLast();
        }

        /** Drops the oldest digs past {@code maxDigs}. */
        public void trim(int maxDigs) {
            while (entries.size() > Math.max(0, maxDigs)) entries.removeFirst();
        }

        /** Drops digs older than {@code ttl} ticks ({@code ttl} 0: never). True when one went. */
        public boolean expire(long now, long ttl) {
            if (ttl <= 0) return false;
            boolean gone = false;
            for (Iterator<Entry<S>> it = entries.iterator(); it.hasNext(); ) {
                Entry<S> e = it.next();
                if (expired(e.last, now, ttl)) {
                    it.remove();
                    gone = true;
                }
            }
            return gone;
        }

        /** Takes the newest dig out (it is undone now), or null. */
        public Entry<S> pop() {
            end();
            return entries.pollLast();
        }

        /** The newest dig, or null. */
        public Entry<S> peek() {
            return entries.peekLast();
        }

        /** Digs that can be undone. */
        public int size() {
            return entries.size();
        }

        public void clear() {
            entries.clear();
        }
    }

    /** Is a dig last changed at {@code last} older than {@code ttl} ticks at {@code now} ({@code ttl} 0: never). */
    public static boolean expired(long last, long now, long ttl) {
        return ttl > 0 && now - last >= ttl;
    }

    /** The config's minutes in ticks (0 stays 0: until logout). */
    public static long ttlTicks(int minutes) {
        return Math.max(0, minutes) * 1200L;
    }

    // ------------------------------------------------------------------ putting a block back

    /**
     * Can a block be put back from its item: the block has an item of the same id that places it, and it is a block of
     * one part. Not: redstone wire (the item is "redstone"), crops (seeds), tripwire (string), or doors, beds and tall
     * plants (two parts). In creative those are put back too (no items needed).
     */
    public static boolean fromItem(String blockId, String itemId, boolean itemPlacesBlock, boolean twoParts) {
        return itemId != null && itemPlacesBlock && !twoParts && blockId.equals(itemId);
    }

    /**
     * The block to put back in place of {@code blockId} when the player has none of its own item: what it drops when
     * mined without Silk Touch, when that is a block (stone gives cobblestone, grass gives dirt). Never for an ore: an
     * ore needs the ore item. Null when there is none.
     */
    public static String standIn(String blockId, boolean ore) {
        if (ore) return null;
        return STAND_INS.get(blockId);
    }

    /** {@link #standIn}'s list: a block and the block its plain drop places. */
    static final Map<String, String> STAND_INS = Map.of(
            "minecraft:stone", "minecraft:cobblestone",
            "minecraft:deepslate", "minecraft:cobbled_deepslate",
            "minecraft:grass_block", "minecraft:dirt",
            "minecraft:podzol", "minecraft:dirt",
            "minecraft:mycelium", "minecraft:dirt",
            "minecraft:dirt_path", "minecraft:dirt",
            "minecraft:farmland", "minecraft:dirt");

    /**
     * Items one block takes: 2 for a double slab, else its count (candles, sea pickles, turtle eggs, snow layers,
     * petals; {@code count} 0 when it has none), at least 1.
     */
    public static int itemsFor(boolean doubleSlab, int count) {
        return doubleSlab ? 2 : Math.max(1, count);
    }

    /**
     * Is a block state property with this name growth (a crop's age, a sapling's stage, an egg's hatch): a block put
     * back from an item starts it again, as the item places it.
     */
    public static boolean growth(String property) {
        return property.equals("age") || property.equals("stage") || property.equals("hatch");
    }

    /**
     * Is the spot as the drill left it: air, or flowing (not source) water or lava that ran in. Anything else is
     * someone's change, and their change wins.
     */
    public static boolean spotFree(boolean air, boolean fluid, boolean source) {
        return air || fluid && !source;
    }

    /** Is the player ({@code dx, dy, dz} from the dig's middle) within {@link #REACH}. */
    public static boolean inReach(double dx, double dy, double dz) {
        return dx * dx + dy * dy + dz * dz <= (double) REACH * REACH;
    }

    /** May the player undo again: at least {@link #COOLDOWN} ticks since the last one ({@code last} MIN_VALUE: never). */
    public static boolean cooled(long last, long now) {
        return last == Long.MIN_VALUE || now - last >= COOLDOWN || now < last;
    }

    /** The order blocks go back in: lowest first, so sand and gravel land on what is under them. */
    public static List<Integer> order(Entry<?> e) {
        List<Integer> out = new ArrayList<>(e.size());
        for (int i = 0; i < e.size(); i++) out.add(i);
        out.sort(Comparator.comparingInt(e::y));
        return out;
    }

    /** Most-first, then first-seen, at most {@code max} of {@code counts} (for the chat's lists). */
    public static <K> List<Map.Entry<K, Integer>> top(Map<K, Integer> counts, int max) {
        List<Map.Entry<K, Integer>> all = new ArrayList<>(new LinkedHashMap<>(counts).entrySet());
        all.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        return all.subList(0, Math.min(Math.max(0, max), all.size()));
    }
}
