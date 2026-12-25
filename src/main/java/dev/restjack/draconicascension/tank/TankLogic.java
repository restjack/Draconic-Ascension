package dev.restjack.draconicascension.tank;

import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.vault.VaultLogic;

import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * Rift Tank rules (#11) without Minecraft types, so unit tests reach them: the tier numbers, the overflow, tank and side
 * modes, the comparator, the status line and the amount words. A tank's channel is a Vault key (scope, owner, three
 * colours, tier), kept in its own index, so a tank never sees a vault's items.
 * <p>
 * Drake and Wyvern channels stay in one dimension (the key carries the dimension). Draconic and Chaotic channels reach
 * every dimension; a tank outside the channel's home dimension pays OP for each mB that goes through it (#16).
 */
public final class TankLogic {
    private TankLogic() {}

    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3, TIERS = 4;
    public static final String[] TIER_NAMES = VaultLogic.TIER_NAMES;

    /**
     * Tier numbers (server config {@code [riftTank]}). {@code crossCost}: OP per mB a tank outside the channel's home
     * dimension pays (negative = the tier stays in its own dimension). {@code maxRate}: most mB a side moves each tick.
     */
    public record Tuning(int[] fluids, long[] mbPerFluid, int[] cardSlots, int[] maxRate, int[] crossCost, long[] buffer,
                         int opPerBucket, int pushInterval) {
        public int fluids(int tier) {
            return fluids[tier(tier)];
        }

        public long capacity(int tier) {
            return mbPerFluid[tier(tier)];
        }

        public boolean crosses(int tier) {
            return crossCost[tier(tier)] >= 0;
        }
    }

    public static final Tuning DEFAULT = new Tuning(new int[]{2, 4, 8, 16}, new long[]{64_000, 256_000, 1_024_000, 4_096_000},
            new int[]{1, 2, 3, 4}, new int[]{500, 1_000, 2_000, 4_000}, new int[]{-1, -1, 2, 1},
            new long[]{100_000, 400_000, 1_600_000, 6_400_000}, 100, 10);

    /** The store counts mB in a long; the config caps a fluid at this so totals never overflow. */
    public static final long MAX_MB_PER_FLUID = 1_000_000_000_000L;

    public static int tier(int t) {
        return Math.clamp(t, 0, TIERS - 1);
    }

    // ------------------------------------------------------------------ slots (#259)

    /** Card slots a tank has in its menu; a tier uses the first {@code Tuning.cardSlots} of them. */
    public static final int CARD_SLOTS = 4;

    /** The upgrade slot takes a kit of the next tier, so a Chaotic tank's is locked. */
    public static boolean upgradeSlotOpen(int tier) {
        return tier(tier) < TIERS - 1;
    }

    /** Card slot {@code j} (0 to 3) is one the tier has. */
    public static boolean cardSlotOpen(Tuning u, int tier, int j) {
        return j >= 0 && j < Math.min(CARD_SLOTS, u.cardSlots()[tier(tier)]);
    }

    /** A slot is shown usable when the tier has it, or while it still holds an item (so nothing is stuck in it). */
    public static boolean slotShown(boolean open, boolean holdsItem) {
        return open || holdsItem;
    }

    // ------------------------------------------------------------------ modes

    /** What a full slot does with more of its fluid (#2). */
    public static final int STOP = 0, VOID = 1, SPILL = 2, OVERFLOWS = 3;

    /** The tank's mode (#18, #20): Normal, Drain only (gives fluid, takes none), Cauldron (fills the cauldron below). */
    public static final int NORMAL = 0, DRAIN = 1, CAULDRON = 2, TANK_MODES = 3;

    /** Side modes are the Vault's (Off / In / Out / Both). */
    public static final int OFF = VaultLogic.OFF, IN = VaultLogic.INSERT, OUT = VaultLogic.EXTRACT, BOTH = VaultLogic.BOTH;

    /** A side's rate goes up and down in steps of this many mB a tick (#8). */
    public static final int RATE_STEP = 250;

    public static int cycle(int value, int count, boolean back) {
        return Math.floorMod(value + (back ? -1 : 1), count);
    }

    public static boolean mayInsert(int sideMode, int tankMode) {
        return tankMode != DRAIN && (sideMode == IN || sideMode == BOTH);
    }

    public static boolean mayExtract(int sideMode) {
        return sideMode == OUT || sideMode == BOTH;
    }

    /** A side's rate, kept between one step and the tier's most. */
    public static int rate(int rate, int max) {
        return Math.clamp(rate, RATE_STEP, Math.max(RATE_STEP, max));
    }

    // ------------------------------------------------------------------ numbers

    /** 0 when empty, else 1..15 by fill (as the Vault's comparator). */
    public static int comparator(long used, long capacity) {
        if (used <= 0 || capacity <= 0) return 0;
        return (int) Math.min(15, 1 + used * 14 / capacity);
    }

    public static int percent(long used, long capacity) {
        if (used <= 0 || capacity <= 0) return 0;
        return (int) Math.clamp(used * 100 / capacity, used > 0 ? 1 : 0, 100);
    }

    /**
     * #678: away from the channel's home: the tier crosses dimensions, the channel has a home, {@code dim} is another
     * dimension and no Rift Nexus link makes every dimension home.
     */
    public static boolean away(boolean crosses, String home, String dim, boolean nexus) {
        return crosses && !home.isEmpty() && !home.equals(dim) && !nexus;
    }

    /** #678: the channel's pool pays {@code cost} (nothing to pay is always paid). */
    public static boolean affords(long op, long cost) {
        return cost <= 0 || op >= cost;
    }

    /** OP a tank outside its channel's home dimension pays to move {@code mb}; 0 at home. */
    public static long crossCost(Tuning u, int tier, long mb, boolean away) {
        if (!away || mb <= 0) return 0;
        return Math.max(0, u.crossCost()[tier(tier)]) * mb;
    }

    /** Push / Pull card: OP for moving {@code mb} (per bucket, rounded up). */
    public static long pushCost(Tuning u, long mb) {
        return mb <= 0 ? 0 : (mb * u.opPerBucket() + 999) / 1000;
    }

    // ------------------------------------------------------------------ amounts (#3)

    public static final int UNIT_MB = 0, UNIT_B = 1, UNIT_KB = 2, UNITS = 3;

    /** "182,400 mB", "182.4 B", "0.18 kB". */
    public static String amount(long mb, int unit) {
        return switch (Math.floorMod(unit, UNITS)) {
            case UNIT_B -> trim(mb / 1000.0) + " B";
            case UNIT_KB -> trim(mb / 1_000_000.0) + " kB";
            default -> String.format(Locale.ROOT, "%,d mB", mb);
        };
    }

    private static String trim(double v) {
        String s = v >= 100 ? String.format(Locale.ROOT, "%,.0f", v) : v >= 10 ? String.format(Locale.ROOT, "%.1f", v)
                : String.format(Locale.ROOT, "%.2f", v);
        if (s.contains(".")) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s;
    }

    // ------------------------------------------------------------------ XP (#11)

    /** mB of liquid XP per point (the shared rate, {@code ui.XpMath}). */
    public static final int MB_PER_POINT = 20;

    /** Points of XP a channel holds: as much as one fluid slot would. */
    public static long xpCap(Tuning u, int tier) {
        return u.capacity(tier) / MB_PER_POINT;
    }

    /**
     * #674: the channel's XP after a screen Take or Store. The screen works in ints ({@code now} is the channel's XP
     * capped at {@code Integer.MAX_VALUE}), so only the change is applied: points above the int limit stay.
     */
    public static long xpAfter(long xp, int now, int after) {
        return Math.max(0, xp + ((long) after - now));
    }

    // ------------------------------------------------------------------ upgrade (#676)

    /** #676: no slot of {@code store} is locked or has an overflow mode other than Stop (its slot settings are as new). */
    public static <F> boolean slotSettingsNew(TankStore<F> store) {
        for (int i = 0; i < store.size(); i++) {
            TankStore.Slot<F> s = store.slot(i);
            if (s.lock != null || s.overflow != STOP) return false;
        }
        return true;
    }

    /** #676: OP an upgrade moves to the higher channel: what the old pool holds, up to the room left in the new pool. */
    public static long opMoved(long have, long upHas, long upCap) {
        return Math.max(0, Math.min(have, upCap - upHas));
    }

    // ------------------------------------------------------------------ Sort (#675)

    /**
     * #675: a slot number after a Sort moved the slots ({@code to[old] = new}, from {@code TankStore.sort}).
     * {@code oneBased}: the number counts from 1 and 0 means "none" (Show, comparator target); otherwise it counts from 0
     * (the picked slot, the Bucket Card's slot). A number past the slots stays as it is.
     */
    public static int movedSlot(int n, int[] to, boolean oneBased) {
        int i = oneBased ? n - 1 : n;
        if (i < 0 || i >= to.length) return n;
        return oneBased ? to[i] + 1 : to[i];
    }

    /**
     * #675: the Bucket Card's slot, following the fluid it was set to ({@code isIt}; null for a card set before #675):
     * the saved slot while it still shows that fluid, else the first slot that does (a Sort moved it), else the saved slot.
     */
    public static <F> int cardSlot(TankStore<F> store, int slot, @Nullable java.util.function.Predicate<F> isIt) {
        if (isIt == null) return slot;
        if (slot >= 0 && slot < store.size() && store.slot(slot).raw == null && store.slot(slot).shown() != null && isIt.test(store.slot(slot).shown())) return slot;
        for (int i = 0; i < store.size(); i++) {
            var s = store.slot(i);
            if (s.raw == null && s.shown() != null && isIt.test(s.shown())) return i;
        }
        return slot;
    }

    /** #675: the level history rows moved with their slots after a Sort; rows past the moved slots stay. */
    public static byte[][] movedRows(byte[][] rows, int[] to) {
        byte[][] out = rows.clone();
        for (int i = 0; i < to.length && i < rows.length; i++) if (to[i] < rows.length) out[to[i]] = rows[i];
        return out;
    }

    // ------------------------------------------------------------------ history (#17)

    /** The level graph keeps one sample a minute for the last hour. */
    public static final int SAMPLES = 60, SAMPLE_TICKS = 1200;

    /** #386: the history rows for {@code slots} slots (kept rows stay, new rows start at 0); the same array when it fits. */
    public static byte[][] historyRows(byte[][] h, int slots) {
        if (h.length == slots) return h;
        byte[][] out = new byte[slots][];
        for (int i = 0; i < slots; i++) out[i] = i < h.length ? h[i] : new byte[SAMPLES];
        return out;
    }

    /**
     * #386: writes one sample (fill percent per slot) at position {@code at} and says whether the saved history must be
     * written again. True when a byte changed, or when a row still holds more than one value (its order then depends on
     * the write position, which is saved too). A channel whose levels stayed the same for a full hour gives false: each
     * row is one value, so the position doesn't matter, and an idle channel no longer marks the world data changed every
     * minute. After a reload the position may then be off, which changes nothing in a row of one value.
     */
    public static boolean writeSample(byte[][] h, int at, int[] pct) {
        boolean dirty = false;
        for (int i = 0; i < h.length; i++) {
            byte[] row = h[i];
            byte b = (byte) pct[i];
            if (row[at] != b) {
                row[at] = b;
                dirty = true;
            }
            if (!dirty) for (byte o : row) if (o != b) {
                dirty = true;
                break;
            }
        }
        return dirty;
    }

    /**
     * #287: why the level graph draws nothing, as a lang key end: {@code "not_linked"} (no channel, so no history), or
     * {@code "empty"} (linked, but no slot held any fluid all hour); null when there is a line to draw. {@code rows} is
     * the fill percent per slot and sample.
     */
    public static @Nullable String historyNote(boolean linked, int[][] rows) {
        if (!linked) return "not_linked";
        for (int[] row : rows)
            for (int p : row)
                if (p > 0) return null;
        return "empty";
    }

    // ------------------------------------------------------------------ status

    public static final int ST_READY = 0, ST_NOT_LINKED = 1, ST_NO_POWER = 2, ST_FULL = 3, ST_OWNER_LEFT = 4, ST_DISABLED = 5,
            ST_IDLE = 6;
    public static final String[] STATUS_KEYS = {"ready", "not_linked", "no_power", "full", "owner_left", "disabled", "idle"};

    public static StatusState statusState(int st) {
        return switch (st) {
            case ST_READY -> StatusState.WORKING;
            case ST_NO_POWER, ST_FULL, ST_IDLE -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }

    /**
     * The tank's state: off by config, no channel, owner left the key's team (pipes stop), Push / Pull or the
     * dimension cost waiting for power, every slot full, or ready.
     */
    public static int status(boolean enabled, boolean linked, boolean ownerOk, boolean needsPower, boolean hasPower, boolean full) {
        if (!enabled) return ST_DISABLED;
        if (!linked) return ST_NOT_LINKED;
        if (!ownerOk) return ST_OWNER_LEFT;
        if (needsPower && !hasPower) return ST_NO_POWER;
        if (full) return ST_FULL;
        return ST_READY;
    }

    /** Ward alert (#14): the channel is past the set level (above, or below). */
    public static boolean alertBad(boolean above, int pct, int nowPct) {
        return above ? nowPct >= pct : nowPct <= pct;
    }

    /** #650: is the level back past the mark by the margin (2 points), so the alert may go out again? */
    public static boolean alertClear(boolean above, int pct, int nowPct) {
        int m = dev.restjack.draconicascension.ui.Alerts.MARGIN_PCT;
        return above ? nowPct <= pct - m : nowPct >= pct + m;
    }

    // ------------------------------------------------------------------ #462: the look, split

    /**
     * #462: splits the tank's look into the part that changes only with its settings and fluids ({@code [0]}, the look
     * JSON without the fill) and the fill, which moves while the contents change ({@code [1]}: each band's height, then
     * ripple, percent and slots used: {@code "h1,h2|rip|pct|used"}, "" when there is none). Sent as two values, so a
     * fill change no longer resends the whole look.
     */
    public static String[] splitLook(com.google.gson.JsonObject full) {
        com.google.gson.JsonObject o = full.deepCopy();
        if (!o.has("pct")) return new String[]{o.toString(), ""};
        StringBuilder h = new StringBuilder();
        com.google.gson.JsonArray ly = o.getAsJsonArray("ly");
        if (ly != null) for (int i = 0; i < ly.size(); i++) {
            com.google.gson.JsonObject b = ly.get(i).getAsJsonObject();
            if (i > 0) h.append(',');
            h.append(b.has("h") ? b.get("h").getAsInt() : 0);
            b.remove("h");
        }
        boolean rip = o.has("rip") && o.get("rip").getAsBoolean();
        int pct = o.get("pct").getAsInt(), used = o.has("used") ? o.get("used").getAsInt() : 0;
        o.remove("rip");
        o.remove("pct");
        o.remove("used");
        return new String[]{o.toString(), h + "|" + (rip ? 1 : 0) + "|" + pct + "|" + used};
    }

    /** #462: the whole look again from {@link #splitLook}'s two parts (what the renderer and Jade read). */
    public static String mergeLook(String look, String fill) {
        if (look.isEmpty() || fill.isEmpty()) return look;
        String[] p = fill.split("\\|", -1);
        if (p.length != 4) return look;
        try {
            com.google.gson.JsonObject o = com.google.gson.JsonParser.parseString(look).getAsJsonObject();
            com.google.gson.JsonArray ly = o.getAsJsonArray("ly");
            String[] h = p[0].isEmpty() ? new String[0] : p[0].split(",");
            if (ly != null) for (int i = 0; i < ly.size(); i++)
                ly.get(i).getAsJsonObject().addProperty("h", i < h.length ? Integer.parseInt(h[i]) : 0);
            o.addProperty("rip", p[1].equals("1"));
            o.addProperty("pct", Integer.parseInt(p[2]));
            o.addProperty("used", Integer.parseInt(p[3]));
            return o.toString();
        } catch (RuntimeException e) {
            return look;
        }
    }
}
