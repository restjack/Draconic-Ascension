package dev.restjack.draconicascension.vault;

/**
 * Moving a channel's items up a tier (job 19, run 2g), no Minecraft types. Upgrading a vault (Upgrade Kit or fusion)
 * moves its channel's items and cards to the same colours on the next tier, after a confirm. If the higher channel
 * already has items they merge; if they don't all fit, nothing moves and the upgrade is refused. All or nothing: the
 * items are only ever in one of the two channels.
 */
public final class VaultUpgrade {
    private VaultUpgrade() {}

    /**
     * Why the items of {@code from} can't move into {@code into}, or null when they all fit (nothing changes either
     * way). "unreadable": {@code from} has a locked slot (an item whose mod is gone: it stays where it is, so the move is
     * refused); "full": they don't all fit (slots, capacity or the data budget).
     */
    public static <K> String refusal(VaultModel<K> into, VaultModel<K> from) {
        for (int i = 0; i < from.size(); i++) if (from.isLocked(i)) return "unreadable";
        VaultModel.Snapshot snap = into.snapshot();
        try {
            return fill(into, from) ? null : "full";
        } finally {
            into.restore(snap);
        }
    }

    /**
     * Moves every item of {@code from} into {@code into}: into slots that hold the same item first, then empty ones.
     * All or nothing: when anything is left over (or {@code from} has a locked slot) both stay as they were and it
     * returns false. On success {@code from} is empty (its slot memory and pins stay: they are its own settings).
     */
    public static <K> boolean move(VaultModel<K> into, VaultModel<K> from) {
        if (refusal(into, from) != null) return false;
        VaultModel.Snapshot snap = into.snapshot();
        if (!fill(into, from)) {
            into.restore(snap);
            return false;
        }
        for (int i = 0; i < from.size(); i++) {
            K k = from.key(i);
            if (k != null) from.extract(i, k, from.count(i), false);
        }
        return true;
    }

    private static <K> boolean fill(VaultModel<K> into, VaultModel<K> from) {
        for (int i = 0; i < from.size(); i++) {
            K k = from.key(i);
            if (k == null) continue;
            int n = from.count(i);
            if (into.insert(k, n, false) < n) return false;
        }
        return true;
    }

    /** How many items {@code from} holds (for the confirm message). */
    public static long items(VaultModel<?> from) {
        return from.totalItems();
    }
}
