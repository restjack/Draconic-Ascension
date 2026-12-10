package dev.restjack.draconicascension.weave;

import java.util.List;

/**
 * #189: Weave Threads, the plain rules (no Minecraft, unit-tested). A thread joins a Weave I/O or Tap to one face of a
 * block nearby and works like one of its sides (the same types, directions and settings). The Crystal Binder makes
 * it: sneak-click the crystal, then click the face. Threads replace the Wireless, Item and Fluid Cards.
 * <ul>
 *     <li>{@link #smart}: what a new thread does, from the block and the face clicked.</li>
 *     <li>{@link #colour}: its colour: the one a thread to the same kind of block and face already uses, else the
 *     colour of an opposite end on the network, else a free one.</li>
 *     <li>{@link #speed}: threads move at most at the server's thread speed (Half by default).</li>
 *     <li>{@link #cardEnd}: where an old card goes when a save from before threads loads.</li>
 *     <li>{@link #checkDue}: when a thread's block is checked again for claims and Ward Crystals (#192).</li>
 * </ul>
 */
public final class WeaveThreads {
    private WeaveThreads() {}

    /** Face kinds for the "same block and face" colour reuse: bottom, top, a side. */
    public static final int BOTTOM = 0, TOP = 1, SIDE = 2;
    /** The fuel filter a furnace's side thread gets (coal and charcoal). */
    public static final String FUEL_TAG = "#minecraft:coals";

    /** A face (Direction ordinal: 0 down, 1 up, 2..5 the sides) as a face kind. */
    public static int faceKind(int face) {
        return face == 0 ? BOTTOM : face == 1 ? TOP : SIDE;
    }

    /** What the clicked block offers on the clicked face. {@code redstone}: 0 nothing, 1 gives power (lever), 2 takes power (lamp). */
    public record Block(boolean furnace, boolean items, boolean fluids, int redstone) {}

    /** A new thread's one end: type ({@link WeaveSides#ITEMS} ...), direction (In takes from the block, Out gives to it), and a fuel filter. */
    public record End(int type, int dir, boolean fuel) {}

    /** Why no thread could be made: the block takes nothing over a thread, or wants redstone Out (a thread can't power a block). */
    public static final End NOTHING = new End(-1, -1, false), NEEDS_POWER = new End(WeaveSides.REDSTONE, WeaveSides.OUT, false);

    /**
     * The smart default (#189): a furnace's top gets items Out (its input), its bottom items In (takes the output), a
     * side items Out with a fuel filter; another block with items: items In; a tank: fluids Out; a lever, button or
     * sensor: redstone In. A lamp or door ({@link #NEEDS_POWER}) and a block with nothing ({@link #NOTHING}) get no thread.
     */
    public static End smart(Block b, int face) {
        if (b.furnace() && b.items()) {
            int k = faceKind(face);
            return k == TOP ? new End(WeaveSides.ITEMS, WeaveSides.OUT, false) : k == BOTTOM ? new End(WeaveSides.ITEMS, WeaveSides.IN, false)
                    : new End(WeaveSides.ITEMS, WeaveSides.OUT, true);
        }
        if (b.items()) return new End(WeaveSides.ITEMS, WeaveSides.IN, false);
        if (b.fluids()) return new End(WeaveSides.FLUIDS, WeaveSides.OUT, false);
        if (b.redstone() == 1) return new End(WeaveSides.REDSTONE, WeaveSides.IN, false);
        if (b.redstone() == 2) return NEEDS_POWER;
        return NOTHING;
    }

    /** One end already on the network, for {@link #colour}: its block (description id; "" for a side), face kind, type, direction and colour. */
    public record Used(String block, int faceKind, boolean thread, int type, int dir, int colour) {}

    /**
     * A new thread end's colour: a thread to the same block and face kind with the same type and direction keeps its
     * colour (a row of furnaces shares one channel); else, unless it has a fuel filter, the colour of an end of the same
     * type going the other way on a different kind of block (so a furnace's top and bottom never share one); else
     * {@code free}. Colours above the tier ({@code allowed} false) are skipped.
     */
    public static int colour(String block, int face, End e, List<Used> used, java.util.function.IntPredicate allowed, int free) {
        int k = faceKind(face);
        for (Used u : used)
            if (u.thread() && u.block().equals(block) && u.faceKind() == k && u.type() == e.type() && u.dir() == e.dir() && allowed.test(u.colour()))
                return u.colour();
        if (!e.fuel())
            for (Used u : used)
                if (u.type() == e.type() && u.dir() != e.dir() && !u.block().equals(block) && allowed.test(u.colour())) return u.colour();
        return free;
    }

    /** A thread's speed: never faster than {@code cap} (speeds count up as they get slower: Max 0, Half 1, ...). */
    public static int speed(int wanted, int cap) {
        return Math.max(WeaveSides.speed(wanted), WeaveSides.speed(cap));
    }

    /** May a thread use this mode? Items and fluids any; redstone only Off or In (a thread reads a block's power but can't give it). */
    public static boolean modeAllowed(int type, int mode) {
        return type != WeaveSides.REDSTONE || mode == WeaveSides.OFF || mode == WeaveSides.MODE_IN;
    }

    /** Scroll with the Binder on a threaded face: Off, In, Out, back to Off ({@code d} 1 forward, -1 back); redstone Off and In. */
    public static int scrollMode(int type, int mode, int d) {
        int[] steps = type == WeaveSides.REDSTONE ? new int[]{WeaveSides.OFF, WeaveSides.MODE_IN}
                : new int[]{WeaveSides.OFF, WeaveSides.MODE_IN, WeaveSides.MODE_OUT};
        if (mode == WeaveSides.BOTH) return d > 0 ? WeaveSides.OFF : WeaveSides.MODE_IN; // Both steps on to Off, or back to In
        int at = 0;
        for (int i = 0; i < steps.length; i++) if (steps[i] == mode) at = i;
        return steps[Math.floorMod(at + (d > 0 ? 1 : -1), steps.length)];
    }

    /**
     * Old saves (#189): a Wireless, Item or Fluid Card in an I/O becomes a thread end. Returns {type, direction}: a
     * redstone card reads its block (redstone In); an item or fluid card is In when it took from its block, else Out
     * (Stock stays on the Out end with its amount).
     */
    public static int[] cardEnd(String kind, int flowMode) {
        int type = WeaveCard.ITEM.equals(kind) ? WeaveSides.ITEMS : WeaveCard.FLUID.equals(kind) ? WeaveSides.FLUIDS : WeaveSides.REDSTONE;
        int dir = type == WeaveSides.REDSTONE ? WeaveSides.IN : WeaveSides.oldDirection(false, false, flowMode);
        return new int[]{type, dir};
    }

    // ------------------------------------------------------------------ protection re-check (#192)

    /** #192: the soonest a Ward Crystal change makes the threads check again (ticks): at most once a second. */
    public static final int WARD_GAP = 20;

    /**
     * #192: should an I/O's threads be checked for claims and Ward Crystals now? On the slow timer ({@code nextAt}),
     * or when a Ward Crystal turned on, off, loaded or went ({@code wardsNow} differs from what the last check saw),
     * but never twice within {@link #WARD_GAP} ticks of the last check ({@code lastAt}).
     */
    public static boolean checkDue(long now, long nextAt, long lastAt, long wardsSeen, long wardsNow) {
        return now >= nextAt || wardsNow != wardsSeen && now - lastAt >= WARD_GAP;
    }

    /** #192: the first check after a crystal loads: within a second, spread by position so a chunk's crystals don't all check on one tick. */
    public static long firstCheck(long now, long seed) {
        return now + Math.floorMod(seed, WARD_GAP);
    }

    /** #192: config seconds between checks as ticks (at least one second). */
    public static int checkTicks(int seconds) {
        return Math.max(1, seconds) * 20;
    }
}
