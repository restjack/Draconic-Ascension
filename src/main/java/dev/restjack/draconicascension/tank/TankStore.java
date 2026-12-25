package dev.restjack.draconicascension.tank;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * A tank channel's fluids (#11), generic over the fluid so unit tests use plain strings: a row of slots, each one fluid
 * and an amount in mB, up to {@link #capacity()} each. A slot may be locked to a fluid (#1): it keeps that fluid when
 * empty and takes no other. Each slot has an overflow mode (#2), which the channel applies (Stop, Void, Spill). A slot
 * whose fluid could not be read (its mod is gone) keeps its raw data and takes part in nothing.
 * <p>
 * The slot count only grows (lowering the config never deletes fluid); amounts over a lowered capacity stay until taken.
 */
public final class TankStore<F> {
    public static final class Slot<F> {
        public F fluid;
        public long amount;
        /** Locked to this fluid (#1), or null. */
        public F lock;
        public int overflow = TankLogic.STOP;
        /** The saved data of a fluid that could not be read; the slot is then frozen and written back as it was. */
        public Object raw;

        boolean empty() {
            return fluid == null || amount <= 0;
        }

        /** The fluid this slot holds or is kept for. */
        public F shown() {
            return fluid != null && amount > 0 ? fluid : lock;
        }
    }

    private final List<Slot<F>> slots = new ArrayList<>();
    private long capacity;

    public TankStore(int slots, long capacity) {
        grow(slots);
        this.capacity = capacity;
    }

    public int size() {
        return slots.size();
    }

    public Slot<F> slot(int i) {
        return slots.get(i);
    }

    public long capacity() {
        return capacity;
    }

    public void setCapacity(long c) {
        capacity = Math.max(0, c);
    }

    /** Adds slots up to {@code n}; never removes any. */
    public void grow(int n) {
        while (slots.size() < n) slots.add(new Slot<>());
    }

    public long used() {
        long u = 0;
        for (Slot<F> s : slots) if (s.raw == null) u += Math.max(0, s.amount);
        return u;
    }

    public long total() {
        return capacity * slots.size();
    }

    public boolean full() {
        for (Slot<F> s : slots) if (s.raw == null && (s.empty() || s.amount < capacity)) return false;
        return true;
    }

    /** The slot {@code fluid} goes into: the one holding it, else an empty slot kept for it, else an empty free slot; -1 = none. */
    public int target(F fluid) {
        if (fluid == null) return -1;
        for (int i = 0; i < slots.size(); i++) {
            Slot<F> s = slots.get(i);
            if (s.raw == null && !s.empty() && fluid.equals(s.fluid)) return i;
        }
        for (int i = 0; i < slots.size(); i++) {
            Slot<F> s = slots.get(i);
            if (s.raw == null && s.empty() && fluid.equals(s.lock)) return i;
        }
        for (int i = 0; i < slots.size(); i++) {
            Slot<F> s = slots.get(i);
            if (s.raw == null && s.empty() && s.lock == null) return i;
        }
        return -1;
    }

    /** May slot {@code i} take {@code fluid}? */
    public boolean accepts(int i, F fluid) {
        if (fluid == null || i < 0 || i >= slots.size()) return false;
        Slot<F> s = slots.get(i);
        if (s.raw != null) return false;
        if (s.lock != null && !s.lock.equals(fluid)) return false;
        return s.empty() || fluid.equals(s.fluid);
    }

    /** Puts up to {@code amount} of {@code fluid} into its slot; returns what went in (overflow is the caller's: {@link #overflowFor}). */
    public long fill(F fluid, long amount, boolean simulate) {
        return fill(target(fluid), fluid, amount, simulate);
    }

    public long fill(int i, F fluid, long amount, boolean simulate) {
        if (amount <= 0 || !accepts(i, fluid)) return 0;
        Slot<F> s = slots.get(i);
        long room = Math.max(0, capacity - (s.empty() ? 0 : s.amount));
        long in = Math.min(room, amount);
        if (in > 0 && !simulate) {
            if (s.empty()) {
                s.fluid = fluid;
                s.amount = 0;
            }
            s.amount += in;
        }
        return in;
    }

    /** The overflow mode for {@code fluid} (the mode of the slot it would go into), Stop when there is none. */
    public int overflowFor(F fluid) {
        int i = target(fluid);
        return i < 0 ? TankLogic.STOP : slots.get(i).overflow;
    }

    /** Takes up to {@code amount} of {@code fluid} (from any slot holding it). */
    public long drain(F fluid, long amount, boolean simulate) {
        if (fluid == null || amount <= 0) return 0;
        long out = 0;
        for (int i = 0; i < slots.size() && out < amount; i++) {
            Slot<F> s = slots.get(i);
            if (s.raw == null && !s.empty() && fluid.equals(s.fluid)) out += drain(i, amount - out, simulate);
        }
        return out;
    }

    /** Takes up to {@code amount} from slot {@code i}. */
    public long drain(int i, long amount, boolean simulate) {
        if (i < 0 || i >= slots.size() || amount <= 0) return 0;
        Slot<F> s = slots.get(i);
        if (s.raw != null || s.empty()) return 0;
        long out = Math.min(amount, s.amount);
        if (!simulate) {
            s.amount -= out;
            if (s.amount <= 0) {
                s.amount = 0;
                s.fluid = null;
            }
        }
        return out;
    }

    /** Locks slot {@code i} to its fluid, or unlocks it (#1). Locking an empty, free slot does nothing (false). */
    public boolean toggleLock(int i) {
        if (i < 0 || i >= slots.size()) return false;
        Slot<F> s = slots.get(i);
        if (s.raw != null) return false;
        if (s.lock != null) {
            s.lock = null;
            return true;
        }
        if (s.empty()) return false;
        s.lock = s.fluid;
        return true;
    }

    public void setOverflow(int i, int mode) {
        if (i >= 0 && i < slots.size()) slots.get(i).overflow = Math.floorMod(mode, TankLogic.OVERFLOWS);
    }

    /**
     * Fullest first, then kept slots, then empty ones (the Sort action); amounts and locks travel with their slot.
     * Frozen slots (#675) go last in their old order, so the order is a true sort for any slot count. Returns where
     * each slot went: {@code to[old] = new}, for settings that name a slot by its number.
     */
    public int[] sort() {
        Integer[] order = new Integer[slots.size()];
        for (int i = 0; i < order.length; i++) order[i] = i;
        java.util.Arrays.sort(order, (x, y) -> {
            Slot<F> a = slots.get(x), b = slots.get(y);
            if (a.raw != null || b.raw != null) return Boolean.compare(a.raw != null, b.raw != null);
            int c = Long.compare(b.empty() ? -1 : b.amount, a.empty() ? -1 : a.amount);
            if (c != 0) return c;
            return Boolean.compare(b.lock != null, a.lock != null);
        });
        List<Slot<F>> was = new ArrayList<>(slots);
        int[] to = new int[order.length];
        for (int i = 0; i < order.length; i++) {
            slots.set(i, was.get(order[i]));
            to[order[i]] = i;
        }
        return to;
    }

    // ------------------------------------------------------------------ snapshots (transactions)

    /** A copy of every slot, for rolling back a transaction. */
    public Object[] snapshot() {
        Object[] out = new Object[slots.size()];
        for (int i = 0; i < slots.size(); i++) {
            Slot<F> s = slots.get(i);
            out[i] = new Object[]{s.fluid, s.amount, s.lock, s.overflow, s.raw};
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    public void restore(Object[] snap) {
        for (int i = 0; i < snap.length && i < slots.size(); i++) {
            Object[] v = (Object[]) snap[i];
            Slot<F> s = slots.get(i);
            s.fluid = (F) v[0];
            s.amount = (Long) v[1];
            s.lock = (F) v[2];
            s.overflow = (Integer) v[3];
            s.raw = v[4];
        }
    }

    /** #386: do the slots still match {@code snap} (from {@link #snapshot})? */
    public boolean matches(Object[] snap) {
        if (snap.length != slots.size()) return false;
        for (int i = 0; i < snap.length; i++) {
            Object[] v = (Object[]) snap[i];
            Slot<F> s = slots.get(i);
            if (!Objects.equals(s.fluid, v[0]) || s.amount != (Long) v[1] || !Objects.equals(s.lock, v[2])
                    || s.overflow != (Integer) v[3] || s.raw != v[4]) return false;
        }
        return true;
    }
}
