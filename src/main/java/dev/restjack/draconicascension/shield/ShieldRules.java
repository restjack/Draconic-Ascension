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
 * Step 2: {@link Facts#friend} (the wearer's team mates and the pets of the wearer or the team, per {@link Friends}) pass
 * through; a projectile the shield would stop bounces back at its shooter instead ({@link Action#REFLECT}) when reflect
 * is on and the projectile can be sent back ({@link Facts#reflectable}); the knockback pulse ({@link #pulsePushes})
 * also pushes neutral mobs such as wolves.
 */
public final class ShieldRules {
    private ShieldRules() {}

    /** What kind of thing it is. NEUTRAL: a mob that may turn on you (a wolf, a bee); the pulse pushes it, the standing shield doesn't. */
    public enum Kind { HOSTILE, NEUTRAL, PROJECTILE, OTHER }

    /** What the shield does to it. REFLECT: step 2, the projectile flies back at its shooter. */
    public enum Action { PASS, PUSH_OUT, STOP, REFLECT }

    /**
     * One entity near a shield.
     *
     * @param kind           hostile mob, projectile (thrown items too) or anything else
     * @param blockListed    on the block list (for a projectile: its type or its shooter's)
     * @param ownedByWearer  a projectile the wearer shot or threw
     * @param fromPlayer     a projectile a player shot or threw (not the wearer)
     * @param playerMayHarm  that player may harm the wearer (server PvP on, teams allow)
     * @param friend         a friend the shield lets through (a team mate, a pet of the wearer or the team; for a
     *                       projectile, its shooter is one)
     * @param reflectable    a projectile that can be sent back: a living shooter in range, and a kind that makes sense
     *                       (arrows, fireballs, wind charges, snowballs, llama spit; not potions, eggs, pearls, a
     *                       player's trident)
     */
    public record Facts(Kind kind, boolean blockListed, boolean ownedByWearer, boolean fromPlayer, boolean playerMayHarm, boolean friend,
                        boolean reflectable) {
        public Facts(Kind kind, boolean blockListed, boolean ownedByWearer, boolean fromPlayer, boolean playerMayHarm, boolean friend) {
            this(kind, blockListed, ownedByWearer, fromPlayer, playerMayHarm, friend, false);
        }
    }

    public static Action decide(Facts f, boolean pvp) {
        if (f.blockListed() || f.friend()) return Action.PASS;
        return switch (f.kind()) {
            case HOSTILE -> Action.PUSH_OUT;
            case PROJECTILE -> f.ownedByWearer() || f.fromPlayer() && !(pvp && f.playerMayHarm()) ? Action.PASS : Action.STOP;
            case NEUTRAL, OTHER -> Action.PASS;
        };
    }

    /** Step 2: as {@link #decide(Facts, boolean)}, but a stopped projectile is reflected when {@code reflect} is on and it can be. */
    public static Action decide(Facts f, boolean pvp, boolean reflect) {
        Action a = decide(f, pvp);
        return a == Action.STOP && reflect && f.reflectable() ? Action.REFLECT : a;
    }

    /** Step 2: the knockback pulse pushes hostile and neutral mobs, never friends, listed ones, players or projectiles. */
    public static boolean pulsePushes(Facts f) {
        return !f.blockListed() && !f.friend() && (f.kind() == Kind.HOSTILE || f.kind() == Kind.NEUTRAL);
    }

    /**
     * #506: the edge hurts only hostile mobs it pushes out: never friends, listed mobs (bosses), neutral or passive
     * mobs, players or projectiles.
     */
    public static boolean edgeHurts(Facts f) {
        return f.kind() == Kind.HOSTILE && !f.blockListed() && !f.friend();
    }

    /**
     * #509: may a projectile the shield lets be ({@link Action#PASS}) leave the sphere from inside? Only a listed one
     * (bosses' shots), and, with "My shots pass" on ({@code myShots}: the gauntlet's setting and the server's), the
     * wearer's own and a friend's. Everything else, other players' shots too, is stopped at the edge.
     */
    public static boolean passesOut(Facts f, boolean myShots) {
        if (f.blockListed()) return true;
        return myShots && (f.ownedByWearer() || f.friend());
    }

    // ------------------------------------------------------------------ friends (step 2)

    /**
     * Who passes as a friend, one gauntlet's setting: bit {@link #TEAM} (players on the wearer's team and their shots)
     * and bit {@link #PETS} (tamed animals owned by the wearer or the team). The wearer is always a friend of their own
     * shield. A gauntlet that was never set uses the server's defaults.
     */
    public static final class Friends {
        private Friends() {}

        public static final int NONE = 0, TEAM = 1, PETS = 2, BOTH = TEAM | PETS;

        /** The server default: team and pets as the config says. */
        public static int of(boolean team, boolean pets) {
            return (team ? TEAM : 0) | (pets ? PETS : 0);
        }

        /** The options key's order: team and pets, pets only, team only, nobody, then around again. */
        public static int next(int friends) {
            return switch (friends & BOTH) {
                case BOTH -> PETS;
                case PETS -> TEAM;
                case TEAM -> NONE;
                default -> BOTH;
            };
        }

        /** Lang key part: both, pets, team, none. */
        public static String id(int friends) {
            return switch (friends & BOTH) {
                case BOTH -> "both";
                case PETS -> "pets";
                case TEAM -> "team";
                default -> "none";
            };
        }

        /**
         * Is it a friend? {@code teamPlayer}: another player on the wearer's team. {@code petOwner}: a tamed animal
         * whose owner is the wearer ({@code petOfWearer}) or on the wearer's team ({@code petOfTeam}).
         */
        public static boolean friend(int friends, boolean teamPlayer, boolean petOfWearer, boolean petOfTeam) {
            if (teamPlayer && (friends & TEAM) != 0) return true;
            return (petOfWearer || petOfTeam) && (friends & PETS) != 0;
        }
    }

    /**
     * A melee hit on the wearer switches the shield to active, unless the attacker is on the block list or is a player
     * the shield ignores (the same PvP rule as for their arrows).
     */
    public static boolean meleeActivates(boolean blockListed, boolean fromPlayer, boolean playerMayHarm, boolean pvp) {
        return meleeActivates(blockListed, false, fromPlayer, playerMayHarm, pvp);
    }

    /** Step 2: a friend's hit (a team mate, a pet) never wakes the shield either. */
    public static boolean meleeActivates(boolean blockListed, boolean friend, boolean fromPlayer, boolean playerMayHarm, boolean pvp) {
        if (blockListed || friend) return false;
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
