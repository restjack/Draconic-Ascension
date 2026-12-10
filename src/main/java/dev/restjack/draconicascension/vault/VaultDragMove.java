package dev.restjack.draconicascension.vault;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * #297: Shift + drag in the Rift Vault screen. Hold Shift, press the left button and move over slots: every stack the
 * cursor passes over moves as if it were shift-clicked (vault to player, player to vault).
 * <p>
 * The client side gathers the slots: each menu slot at most once per drag, sent in small batches (not one packet a
 * frame). The server side ({@link #distinct}) keeps each slot once and caps a batch; {@code VaultMenu.quickMoves} then
 * runs every slot through the same shift-click as a single click, so locks, pins, slot memory and the channel's rules
 * all hold.
 * <p>
 * Another mod's drag (Mouse Tweaks does the same for vanilla slots) and vanilla's own first shift-click go through the
 * screen's {@code slotClicked}: {@link #foreignClick} marks that slot done, and refuses a second click on a slot this
 * drag already has, so no slot ever moves twice in one drag, whoever got there first.
 * <p>
 * Plain Java (no Minecraft types), so the unit test runs without a game.
 */
public final class VaultDragMove {
    /** Most slots one batch packet may carry; the server reads no more. */
    public static final int MAX_BATCH = 64;
    /** A batch goes out once this many slots wait... */
    public static final int SEND_AT = 12;
    /** ...or once the oldest waiting slot is this old. */
    public static final long SEND_AFTER_MS = 100;
    /** Distance in screen pixels between two looks along the mouse's path (a slot is 16 wide). */
    public static final double STEP = 4;

    private final Set<Integer> done = new HashSet<>();
    private final List<Integer> pending = new ArrayList<>();
    private long firstPendingAt;
    private boolean active;

    /** A new drag: nothing done yet. */
    public void start() {
        active = true;
        done.clear();
        pending.clear();
    }

    public boolean active() {
        return active;
    }

    /**
     * The cursor is over menu slot {@code slot} during the drag: queues it unless this drag has it already. Returns true
     * when it was queued.
     */
    public boolean offer(int slot, long now) {
        if (!active || slot < 0 || !done.add(slot)) return false;
        if (pending.isEmpty()) firstPendingAt = now;
        pending.add(slot);
        return true;
    }

    /**
     * A shift-click on {@code slot} this drag did not send (vanilla's first click, another mod's drag). Returns true
     * when the click may go ahead: no drag, or the slot's first move this drag. False: this drag has the slot already.
     */
    public boolean foreignClick(int slot) {
        return !active || done.add(slot);
    }

    /** The slots to send now (a full batch, or one that waited long enough), or an empty array. */
    public int[] due(long now) {
        if (pending.isEmpty() || pending.size() < SEND_AT && now - firstPendingAt < SEND_AFTER_MS) return new int[0];
        return take();
    }

    /** Ends the drag; returns what is still waiting (the last batch). */
    public int[] finish() {
        active = false;
        int[] out = take();
        done.clear();
        return out;
    }

    private int[] take() {
        int n = Math.min(pending.size(), MAX_BATCH);
        int[] out = new int[n];
        for (int i = 0; i < n; i++) out[i] = pending.get(i);
        pending.subList(0, n).clear();
        if (!pending.isEmpty()) firstPendingAt = Long.MIN_VALUE / 2; // the rest is due at once
        return out;
    }

    /**
     * Points from ({@code x0}, {@code y0}) to ({@code x1}, {@code y1}) every {@link #STEP} pixels, the end point last,
     * so slots the mouse crossed between two frames count too. A path of length 0 is the end point alone.
     */
    public static List<double[]> path(double x0, double y0, double x1, double y1) {
        double dx = x1 - x0, dy = y1 - y0;
        int n = (int) Math.min(200, Math.ceil(Math.sqrt(dx * dx + dy * dy) / STEP));
        List<double[]> out = new ArrayList<>(n + 1);
        for (int i = 1; i < n; i++) out.add(new double[]{x0 + dx * i / n, y0 + dy * i / n});
        out.add(new double[]{x1, y1});
        return out;
    }

    /** Server: the slot numbers in [0, {@code size}), each once, in the order sent, at most {@link #MAX_BATCH}. */
    public static int[] distinct(int[] slots, int size) {
        Set<Integer> seen = new LinkedHashSet<>();
        for (int s : slots) {
            if (seen.size() >= MAX_BATCH) break;
            if (s >= 0 && s < size) seen.add(s);
        }
        return seen.stream().mapToInt(Integer::intValue).toArray();
    }
}
