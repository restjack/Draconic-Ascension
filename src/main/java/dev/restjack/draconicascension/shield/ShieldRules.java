package dev.restjack.draconicascension.shield;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Who the Shield Gauntlet's sphere acts on (#500), plain Java so {@code ShieldRulesTest} can check it. The server
 * describes each entity near a shield as {@link Facts}; {@link #decide} says what the shield does to it.
 * <p>
 * Step 1 rules: hostile mobs are pushed out; projectiles and thrown items are stopped, unless the wearer threw them or
 * a player did while the shield ignores players ({@code pvp} off, or PvP / teams don't allow it). Anything on the block
 * list (an entity id or tag; for a projectile its own type or its shooter's) passes, so bosses push through.
 * <p>
 * Later steps plug in here: {@link Facts#friend} (step 2: team mates, pets, a per-item list) and new {@link Action}s
 * (step 2: reflect).
 */
public final class ShieldRules {
    private ShieldRules() {}

    /** What kind of thing it is. */
    public enum Kind { HOSTILE, PROJECTILE, OTHER }

    /** What the shield does to it. */
    public enum Action { PASS, PUSH_OUT, STOP }

    /**
     * One entity near a shield.
     *
     * @param kind           hostile mob, projectile (thrown items too) or anything else
     * @param blockListed    on the block list (for a projectile: its type or its shooter's)
     * @param ownedByWearer  a projectile the wearer shot or threw
     * @param fromPlayer     a projectile a player shot or threw (not the wearer)
     * @param playerMayHarm  that player may harm the wearer (server PvP on, teams allow)
     * @param friend         step 2: a friend the shield lets through (always false in step 1)
     */
    public record Facts(Kind kind, boolean blockListed, boolean ownedByWearer, boolean fromPlayer, boolean playerMayHarm, boolean friend) {}

    public static Action decide(Facts f, boolean pvp) {
        if (f.blockListed() || f.friend()) return Action.PASS;
        return switch (f.kind()) {
            case HOSTILE -> Action.PUSH_OUT;
            case PROJECTILE -> f.ownedByWearer() || f.fromPlayer() && !(pvp && f.playerMayHarm()) ? Action.PASS : Action.STOP;
            case OTHER -> Action.PASS;
        };
    }

    /**
     * A melee hit on the wearer switches the shield to active, unless the attacker is on the block list or is a player
     * the shield ignores (the same PvP rule as for their arrows).
     */
    public static boolean meleeActivates(boolean blockListed, boolean fromPlayer, boolean playerMayHarm, boolean pvp) {
        if (blockListed) return false;
        return !fromPlayer || pvp && playerMayHarm;
    }

    // ------------------------------------------------------------------ block list

    /** Entity ids and tags (without the {@code #}) the shield ignores. */
    public record BlockList(Set<String> ids, Set<String> tags) {
        public static final BlockList NONE = new BlockList(Set.of(), Set.of());

        /** True when {@code id} is listed, or one of the listed tags holds it ({@code hasTag} asks the game). */
        public boolean matches(String id, Predicate<String> hasTag) {
            if (ids.contains(id)) return true;
            for (String t : tags) if (hasTag.test(t)) return true;
            return false;
        }

        public boolean isEmpty() {
            return ids.isEmpty() && tags.isEmpty();
        }
    }

    /** The default block list: the common bosses tag and Draconic Evolution's guardian, its wither and its shots. */
    public static final List<String> DEFAULT_BLOCK_LIST = List.of("#c:bosses", "draconicevolution:draconic_guardian",
            "draconicevolution:guardian_wither", "draconicevolution:guardian_projectile");

    /**
     * Reads config lines: {@code namespace:path} for an entity id, {@code #namespace:path} for a tag. A missing namespace
     * means {@code minecraft}. Blank or malformed lines are skipped ({@link #bad} lists them for the log).
     */
    public static BlockList parse(List<? extends String> lines) {
        Set<String> ids = new LinkedHashSet<>(), tags = new LinkedHashSet<>();
        for (String line : lines) {
            String id = id(line);
            if (id == null) continue;
            if (id.startsWith("#")) tags.add(id.substring(1));
            else ids.add(id);
        }
        return new BlockList(Set.copyOf(ids), Set.copyOf(tags));
    }

    /** The lines {@link #parse} skips. */
    public static List<String> bad(List<? extends String> lines) {
        List<String> out = new ArrayList<>();
        for (String line : lines) if (id(line) == null && line != null && !line.isBlank()) out.add(line);
        return out;
    }

    private static String id(String line) {
        if (line == null) return null;
        String s = line.trim().toLowerCase(Locale.ROOT);
        boolean tag = s.startsWith("#");
        if (tag) s = s.substring(1);
        if (s.isEmpty()) return null;
        if (!s.contains(":")) s = "minecraft:" + s;
        if (!s.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) return null;
        return tag ? "#" + s : s;
    }
}
