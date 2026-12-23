package dev.restjack.draconicascension.laserdrill;

import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * #608: what the player is told about a Rift Link. When drops fall back from the linked container to the player (or
 * the ground), the action bar says why ("Rift Link: out of range"), at most once every {@link #REASON_GAP} ticks for
 * each reason. The strip's Chest tile and the drill's tooltip show the link's reach and whether it is reachable now
 * ({@link LaserLinkLine}). No game classes here, for the unit tests.
 */
public final class LaserLinkInfo {
    private LaserLinkInfo() {}

    /** Ticks before the same fallback reason is said again (5 seconds). */
    public static final int REASON_GAP = 100;

    static final String REACH = "msg.draconicascension.laser_drill.reach.";

    /**
     * The action bar note for a delivery that fell back, or null when everything went in. A Rift Vault has its own
     * words where they differ (full, gone, no access); a vault is never "not loaded" (a channel is not a block).
     */
    public static @Nullable String reasonKey(@Nullable LaserDrillLink.Status status, boolean vault) {
        if (status == null) return null;
        return switch (status) {
            case SENT -> null;
            case FULL -> vault ? "msg.draconicascension.laser_drill.link.vault_full" : "msg.draconicascension.laser_drill.link.full";
            case GONE -> vault ? "msg.draconicascension.laser_drill.link.vault_gone" : "msg.draconicascension.laser_drill.link.gone";
            // "not_allowed" is the linking refusal ("You may not use that container."), so the fallback has its own words
            case NOT_ALLOWED -> vault ? "msg.draconicascension.laser_drill.link.vault_no_access" : "msg.draconicascension.laser_drill.link.no_access";
            case TOO_FAR -> "msg.draconicascension.laser_drill.link.too_far";
            case OTHER_DIMENSION -> "msg.draconicascension.laser_drill.link.other_dimension";
            case UNLOADED -> "msg.draconicascension.laser_drill.link.unloaded";
            case NO_POWER -> "msg.draconicascension.laser_drill.link.no_power";
        };
    }

    /**
     * Is {@code status} due to be said at {@code now}: never said, or last said {@link #REASON_GAP} ticks ago or more
     * (or the clock went back). Marks it said when it is.
     */
    public static boolean due(Map<LaserDrillLink.Status, Long> last, LaserDrillLink.Status status, long now) {
        Long then = last.get(status);
        if (then != null && now - then < REASON_GAP && now >= then) return false;
        last.put(status, now);
        return true;
    }

    /** Where a link stands now, as the client can see it. */
    public enum Now {
        /** A Rift Vault the tier reaches from anywhere (or reaches in this case by the chest rules, from another dimension). */
        ANYWHERE,
        /** Reachable here: a Rift Vault, or a container whose area is loaded here. */
        OK,
        /** Reachable, but its area isn't loaded for this player (another player or a chunk loader may still keep it). */
        MAYBE_UNLOADED,
        /** #608 round 2: a container in another dimension the tier reaches; it still needs its area loaded there. */
        ELSEWHERE,
        TOO_FAR,
        OTHER_DIMENSION
    }

    /**
     * Where the link stands for a drill of {@code tier}: {@code distanceSq} from the player in the same dimension,
     * {@code loaded} whether its area is loaded here (ignored for a vault the tier reaches anywhere).
     */
    public static Now now(LaserDrillMath.Extras x, int tier, boolean vault, boolean sameDimension, double distanceSq, boolean loaded) {
        if (vault && LaserDrillMath.vaultAnywhere(x, tier)) return Now.ANYWHERE;
        return switch (LaserDrillMath.reach(x, tier, vault, sameDimension, distanceSq)) {
            case TOO_FAR -> Now.TOO_FAR;
            case OTHER_DIMENSION -> Now.OTHER_DIMENSION;
            case OK -> !sameDimension ? (vault ? Now.ANYWHERE : Now.ELSEWHERE) : vault || loaded ? Now.OK : Now.MAYBE_UNLOADED;
        };
    }

    /**
     * The reach's key (#608 round 2): "anywhere" (a vault the tier reaches anywhere); for a container "this dimension",
     * "any dimension (fee per item)" or "any dimension"; with a server's distance limit "N blocks" (same dimension
     * only) or "N blocks, or another dimension". #643: a Rift Vault never pays the fee, so it gets the no-fee words.
     */
    public static String rangeKey(LaserDrillMath.Extras x, int tier, boolean vault) {
        if (vault && LaserDrillMath.vaultAnywhere(x, tier)) return REACH + "range.anywhere";
        return containerKey(x, tier, !vault);
    }

    /** A plain container's reach key for {@code tier}; {@code fee}: name the cross-dimension fee (false: a vault or a tank). */
    static String containerKey(LaserDrillMath.Extras x, int tier, boolean fee) {
        boolean limited = LaserDrillMath.limit(x, tier) > 0;
        return REACH + switch (LaserDrillMath.dimensions(x, tier)) {
            case SAME -> limited ? "range.blocks" : "range.dimension";
            case ANY_WITH_FEE -> !fee ? (limited ? "range.blocks_any" : "range.any") : limited ? "range.blocks_any_fee" : "range.any_fee";
            case ANY -> limited ? "range.blocks_any" : "range.any";
        };
    }

    /** #645: drill tiers that share one reach: its key ({@link #rangeKey} words), its distance limit (0: none) and the tiers. */
    public record Group(String key, int limit, java.util.List<Integer> tiers) {}

    /**
     * #645: the server's reach rules for a plain container, Drake to Chaotic, tiers with the same reach in one group (the
     * module tooltip and JEI pages, so they follow the config like the drill's own reach line). {@code fee}: name the
     * cross-dimension fee (the Tank Link pays none).
     */
    public static java.util.List<Group> groups(LaserDrillMath.Extras x, boolean fee) {
        java.util.Map<String, java.util.List<Integer>> by = new java.util.LinkedHashMap<>();
        java.util.Map<String, Integer> limits = new java.util.HashMap<>();
        for (int t = 0; t < LaserDrillMath.TIERS; t++) {
            String key = containerKey(x, t, fee);
            int limit = LaserDrillMath.limit(x, t);
            String id = key + "|" + limit;
            by.computeIfAbsent(id, k -> new java.util.ArrayList<>()).add(t);
            limits.put(id, limit);
        }
        java.util.List<Group> out = new java.util.ArrayList<>();
        by.forEach((id, tiers) -> out.add(new Group(id.substring(0, id.indexOf('|')), limits.get(id), java.util.List.copyOf(tiers))));
        return out;
    }

    /** #645: no tier has a distance limit. */
    public static boolean noLimit(LaserDrillMath.Extras x) {
        for (int t = 0; t < LaserDrillMath.TIERS; t++) if (LaserDrillMath.limit(x, t) > 0) return false;
        return true;
    }

    /** #645: the tiers whose drills reach a linked Rift Vault from anywhere (config {@code linkVaultAnywhere}). */
    public static java.util.List<Integer> vaultAnywhereTiers(LaserDrillMath.Extras x) {
        java.util.List<Integer> out = new java.util.ArrayList<>();
        for (int t = 0; t < LaserDrillMath.TIERS; t++) if (LaserDrillMath.vaultAnywhere(x, t)) out.add(t);
        return out;
    }
}
