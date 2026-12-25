package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.Config;
import dev.restjack.draconicascension.ConfigFiles;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * #669: blocks with a built-in crystal ({@link WeaveBuiltIn}): their kinds and fixed ports, where to find one, the
 * {@code weaveBuiltIn} feature switch, the Binder's link rule and the block side of a link (changed, broken, checked).
 * The rules are plain Java, so a unit test checks them.
 * <p>
 * While the switch is off the Binder refuses new links (it can still unlink, #682) and existing links stay saved but
 * carry nothing: their ports read 0, give 0 and move nothing (the Relay gives each block 0 once when the switch goes
 * off). Switching it on again brings them back as they were.
 */
public final class WeaveBuiltIns {
    private WeaveBuiltIns() {}

    public static final String FEATURE = dev.restjack.draconicascension.Features.WEAVE_BUILT_IN;

    /**
     * One fixed port: its id (lang key part), its type ({@link WeaveSides#REDSTONE} or {@link WeaveSides#ITEMS}) and its
     * direction seen from the Weave: {@link WeaveSides#IN} the block gives to the Weave (a redstone signal, items out of
     * its store), {@link WeaveSides#OUT} the Weave gives to the block.
     */
    public record Port(String id, int type, int dir) {}

    /** A block kind's ports, in the order the Relay's screen lists them (index = the port number). */
    public record Kind(String id, List<Port> ports) {
        public Port port(int k) {
            return ports.get(k);
        }

        /** The lang key of port {@code k}'s name ({@code + ".info"}: what it does). */
        public String portKey(int k) {
            return "weave.draconicascension.builtin." + id + "." + ports.get(k).id();
        }
    }

    private static final Map<String, Kind> KINDS = new LinkedHashMap<>();

    /** Adds a kind (once per block type, at class load). */
    public static Kind kind(String id, Port... ports) {
        if (KINDS.containsKey(id)) throw new IllegalStateException("Duplicate Weave built-in kind " + id);
        Kind k = new Kind(id, List.of(ports));
        KINDS.put(id, k);
        return k;
    }

    /** The kind saved as {@code id}, or null (a kind from a newer version: the link loads with no ports). */
    public static @Nullable Kind kind(String id) {
        return KINDS.get(id);
    }

    /** Every kind, for tests and the lang check. */
    public static List<Kind> kinds() {
        return List.copyOf(KINDS.values());
    }

    /** Ward Crystal: redstone out while it turns mobs away (threat) and while its power is short; food in to its food store. */
    public static final int WARD_THREAT = 0, WARD_LOW = 1, WARD_FOOD = 2;
    public static final Kind WARD = kind("ward", new Port("threat", WeaveSides.REDSTONE, WeaveSides.IN),
            new Port("low_power", WeaveSides.REDSTONE, WeaveSides.IN), new Port("food", WeaveSides.ITEMS, WeaveSides.OUT));
    /** Crystal Quarry crystal: its held drops out, a redstone pause in, running or stopped out. */
    public static final int QUARRY_ITEMS = 0, QUARRY_PAUSE = 1, QUARRY_STATUS = 2;
    public static final Kind QUARRY = kind("quarry", new Port("items", WeaveSides.ITEMS, WeaveSides.IN),
            new Port("pause", WeaveSides.REDSTONE, WeaveSides.OUT), new Port("status", WeaveSides.REDSTONE, WeaveSides.IN));
    /**
     * Solar Crystal (part 2): redstone out while it makes power. No power port: Weave energy stays local (#228) and does
     * not cross a link, so the crystal's power still goes by crystal links or its output faces (an owner decision).
     */
    public static final int SOLAR_PRODUCING = 0;
    public static final Kind SOLAR = kind("solar", new Port("producing", WeaveSides.REDSTONE, WeaveSides.IN));
    /** Field Crystal (part 2): a signal on its colour counts as a redstone signal on the crystal; its Control setting decides. */
    public static final int FIELD_CONTROL = 0;
    public static final Kind FIELD = kind("field", new Port("control", WeaveSides.REDSTONE, WeaveSides.OUT));
    /**
     * Companion Charger (part 2): redstone out while it regrows or upgrades a companion. No power port: Weave energy
     * does not cross a link (#228), so the charger still takes power from a cable or crystal next to it.
     */
    public static final int CHARGER_GROWING = 0;
    public static final Kind CHARGER = kind("charger", new Port("growing", WeaveSides.REDSTONE, WeaveSides.IN));

    // ------------------------------------------------------------------ the switch

    /** #669: GameTests only, null in play: the switch for the length of {@link #withSwitchForTest} (never the shared config). */
    private static Boolean testSwitch;

    /** GameTests: runs {@code body} with the switch {@code on} or off, then lets the config decide again. */
    public static void withSwitchForTest(boolean on, Runnable body) {
        Boolean before = testSwitch;
        testSwitch = on;
        try {
            body.run();
        } finally {
            testSwitch = before;
        }
    }

    /** GameTests that span ticks: while any holds it, the switch reads on (never the shared config). */
    private static int testHolds;

    public static void holdOnForTest() {
        testHolds++;
    }

    public static void releaseForTest() {
        testHolds = Math.max(0, testHolds - 1);
    }

    /** The {@code weaveBuiltIn} switch (off while the common config is not loaded). */
    public static boolean enabled() {
        Boolean t = testSwitch;
        if (t != null) return t;
        if (testHolds > 0) return true;
        var v = Config.featureValue(FEATURE);
        return v != null && ConfigFiles.COMMON.isLoaded() && v.getAsBoolean();
    }

    // ------------------------------------------------------------------ finding one

    /** Finds the built-in node for a block whose state is held by another block entity (the quarry crystal: its controller). */
    @FunctionalInterface
    public interface Finder {
        @Nullable WeaveBuiltIn find(Level level, BlockPos pos);
    }

    private static final List<Finder> FINDERS = new CopyOnWriteArrayList<>();

    public static void register(Finder f) {
        FINDERS.add(f);
    }

    /** The built-in node at {@code pos} (loaded only), whatever the switch says; null for any other block. */
    public static @Nullable WeaveBuiltIn at(Level level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        if (level.getBlockEntity(pos) instanceof WeaveBuiltIn b) return b;
        for (Finder f : FINDERS) {
            WeaveBuiltIn b = f.find(level, pos);
            if (b != null) return b;
        }
        return null;
    }

    // ------------------------------------------------------------------ the Binder's rule

    /** What a Binder click from a saved Weave crystal onto a built-in block does. */
    public enum Link {
        /** The switch is off: refused. */
        OFF,
        /** The saved crystal is a Weave I/O or Tap: it makes a thread as before. */
        THREAD,
        /** Linked both ways to this Relay: unlinked. */
        UNLINK,
        /** Linked to another Relay that still lists it: refused (unlink it there first). */
        OTHER,
        /** The Relay has no free link slot. */
        FULL,
        /** Further than the lower of the two ranges. */
        FAR,
        /** Linked (or a one-way link made whole, #658). */
        MAKE
    }

    /**
     * The Binder's rule (#669). {@code relay}: the saved crystal is a Relay. {@code both}: the Relay and the block list
     * each other. {@code relayLists}: the Relay lists the block (it takes no new slot then). {@code other}: the block is
     * linked to another Relay that lists it back. {@code used} / {@code max}: the Relay's link slots.
     */
    public static Link decide(boolean on, boolean relay, boolean both, boolean relayLists, boolean other, int used, int max, boolean inRange) {
        if (!relay) return Link.THREAD;
        if (both) return Link.UNLINK; // #682: unlinking works while the switch is off
        if (!on) return Link.OFF;
        if (other) return Link.OTHER;
        if (!relayLists && used >= max) return Link.FULL;
        if (!inRange) return Link.FAR;
        return Link.MAKE;
    }

    /** The link's range check: the lower of the block's and the Relay's range ({@link WeaveLogic#linkInRange}). */
    public static boolean inRange(WeaveLogic.Tuning u, int blockTier, int relayTier, double distSq) {
        return WeaveLogic.linkInRange(u, blockTier, relayTier, distSq);
    }

    // ------------------------------------------------------------------ what the ports read

    /** A Ward Crystal's threat port stays on this long after it last turned a mob away. */
    public static final int THREAT_TICKS = 100;

    /** The Ward's threat port: 15 while it runs and turned a mob away in the last {@link #THREAT_TICKS} ticks. */
    public static int wardThreat(boolean active, long lastBlocked, long now) {
        return active && lastBlocked >= 0 && now - lastBlocked >= 0 && now - lastBlocked < THREAT_TICKS ? 15 : 0;
    }

    /** The Ward's low-power port: 15 while its power is short ({@link dev.restjack.draconicascension.ward.WardLogic#LOW}) or out (DOWN). */
    public static int wardLow(int state) {
        return state == dev.restjack.draconicascension.ward.WardLogic.LOW || state == dev.restjack.draconicascension.ward.WardLogic.DOWN ? 15 : 0;
    }

    /** The quarry's status port: 15 while it mines, loads its chunk or puts land back; 0 when stopped, waiting or done. */
    public static int quarryStatus(dev.restjack.draconicascension.quarry.QuarryMath.State s) {
        return switch (s) {
            case RUNNING, LOADING, RESTORING -> 15;
            default -> 0;
        };
    }

    /** The Solar Crystal's producing port: 15 while its output (OP a tick, set once a second) is above 0. */
    public static int solarProducing(long output) {
        return output > 0 ? 15 : 0;
    }

    /**
     * The Field Crystal's control port: the Weave's power on it counts as a redstone signal on the crystal, the same as
     * a wire next to it ({@code wired}); the crystal's own Control setting then decides (Always on ignores both).
     */
    public static boolean fieldSignal(boolean wired, int weavePower) {
        return wired || weavePower > 0;
    }

    /**
     * The Companion Charger's growing port: 15 while it regrows or upgrades a companion (with power); 0 when empty or
     * waiting. {@code status} is the name of its {@code CompanionChargerTile.Status} (a name, so a unit test needs no
     * block entity classes).
     */
    public static int chargerGrowing(String status) {
        return "GROWING".equals(status) || "UPGRADING".equals(status) ? 15 : 0;
    }

    /** A block with no tier of its own (the Companion Charger): counts as Chaotic, so the Relay's own range decides. */
    public static final int NO_TIER = 3;

    // ------------------------------------------------------------------ the block's side of a link

    /** The Relay {@code b} is linked to when it is loaded and lists {@code node} back; else null. */
    public static @Nullable WeaveTile relayOf(Level level, BlockPos node, WeaveBuiltIn b) {
        BlockPos r = b.weaveRelay();
        if (r == null || !level.isLoaded(r)) return null;
        return level.getBlockEntity(r) instanceof WeaveTile t && !t.isRemoved() && t.listsBuiltIn(node) ? t : null;
    }

    /** What a linked block's ports give changed, or it loaded: its Relay works its network out again. */
    public static void changed(Level level, BlockPos node, WeaveBuiltIn b) {
        if (level.isClientSide() || b.weaveRelay() == null) return;
        WeaveTile t = relayOf(level, node, b);
        if (t != null) t.markDirty();
    }

    /**
     * The block's block entity loaded (its chunk loaded again, #682): a new block entity starts with no Weave power, so
     * the Relay forgets what it last gave this block and gives it again on the next pass.
     */
    public static void loaded(Level level, BlockPos node, WeaveBuiltIn b) {
        if (level.isClientSide() || b.weaveRelay() == null) return;
        WeaveTile t = relayOf(level, node, b);
        if (t == null) return;
        t.forgetGiven(node);
        t.markDirty();
    }

    /** The block was broken: its Relay (when loaded) drops it; an unloaded Relay drops it when it next looks (#658). */
    public static void broken(Level level, BlockPos node, WeaveBuiltIn b) {
        if (level.isClientSide()) return;
        BlockPos r = b.weaveRelay();
        if (r != null && level.isLoaded(r) && level.getBlockEntity(r) instanceof WeaveTile t) t.dropBuiltIn(node);
        if (r != null) b.setWeaveRelay(null);
    }

    /** A slow check on the block (#658): its Relay is loaded and does not list it back, so the block forgets it. */
    public static void check(Level level, BlockPos node, WeaveBuiltIn b) {
        BlockPos r = b.weaveRelay();
        if (r == null || level.isClientSide() || !level.isLoaded(r)) return;
        if (!(level.getBlockEntity(r) instanceof WeaveTile t && t.listsBuiltIn(node))) b.setWeaveRelay(null);
    }
}
