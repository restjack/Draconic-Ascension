package dev.restjack.draconicascension.spawner;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Soul Spawner upgrade cards (#313), no Minecraft types so the unit tests can run them. The Rift Vault's card pattern
 * ({@code VaultCards}): one item per kind, a tier sets how many card slots work, one of each kind, a card in a slot the
 * tier lacks does nothing (it is never lost: it can still be taken out), the rules in one plain class.
 * <ul>
 * <li>Speed: shorter waits between spawns ({@code speedDelayPercent} of the tier's).</li>
 * <li>Count: more mobs each spawn ({@code countPercent} of the tier's, at least one more).</li>
 * <li>Range: a wider spawn area ({@code rangeSpawnArea} blocks around) and a longer player check.</li>
 * <li>No player: no player needed nearby. Only does something where the server sets a {@code playerRange}.</li>
 * <li>Light: ignores the mob's spawn rules (light, ground). Only does something where {@code ignoreSpawnRules} is off.</li>
 * </ul>
 * Each card in use adds its {@code costPercent} to the OP every mob costs, as the tier's own cost is per mob. A card that
 * does nothing on this spawner costs nothing.
 * <p>
 * Old saves: no cards = the tier's numbers exactly. The tiers need no player by default ({@code playerRange} 0), so old
 * worlds spawn as before.
 */
public final class SpawnerUpgrades {
    private SpawnerUpgrades() {}

    /** Card slots on the screen (the most any tier may have). */
    public static final int MAX_SLOTS = 5;

    public enum Kind {
        SPEED, COUNT, RANGE, NO_PLAYER, LIGHT;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** The config key's start: {@code speed}, {@code noPlayer}... ({@code <it>CostPercent}). */
        public String configId() {
            return this == NO_PLAYER ? "noPlayer" : id();
        }

        /** Item id path: {@code spawner_speed_card}... */
        public String itemName() {
            return "spawner_" + id() + "_card";
        }

        public static Kind of(String id) {
            for (Kind k : values()) if (k.id().equals(id)) return k;
            return null;
        }
    }

    /**
     * The upgrade numbers ({@code [soulSpawner.upgrades]} and each tier's {@code upgradeSlots} / {@code playerRange}).
     *
     * @param slots              working card slots per tier (0 .. {@link #MAX_SLOTS})
     * @param playerRange        per tier: a player must be this close (blocks); 0 = none needed (the default)
     * @param speedDelayPercent  the Speed card's waits, in percent of the tier's
     * @param countPercent       the Count card's mobs each spawn, in percent of the tier's
     * @param rangeSpawnArea     the Range card's spawn area: blocks around on X and Z (the tier's: 4)
     * @param rangePlayerPercent the Range card's player check, in percent of the tier's {@code playerRange}
     * @param costPercent        extra OP a mob per card in use, by {@link Kind} order
     */
    public record Tuning(int[] slots, int[] playerRange, int speedDelayPercent, int countPercent, int rangeSpawnArea,
                         int rangePlayerPercent, int[] costPercent) {
        /** The plan's numbers (docs/plans/soul-spawner-screen.md, #313). */
        public static final Tuning DEFAULT = new Tuning(new int[]{2, 3, 5}, new int[]{0, 0, 0}, 75, 125, 6, 200,
                new int[]{25, 25, 10, 50, 25});

        public int cost(Kind k) {
            return k.ordinal() < costPercent.length ? Math.max(0, costPercent[k.ordinal()]) : 0;
        }
    }

    /** Working card slots of a tier, 0 .. {@link #MAX_SLOTS}. */
    public static int slots(int tier, Tuning up) {
        return SpawnerLogic.clamp(up.slots()[SpawnerLogic.tier(tier)], 0, MAX_SLOTS);
    }

    /**
     * Why {@code kind} may not go into {@code slot}, or null when it may. "locked": the tier has fewer working slots;
     * "have": another slot holds one of that kind already. {@code cards} holds the kinds in each slot (null = empty).
     */
    public static String insertRefusal(Kind[] cards, int slots, int slot, Kind kind) {
        if (kind == null) return "not";
        if (slot < 0 || slot >= Math.min(slots, MAX_SLOTS)) return "locked";
        for (int i = 0; i < cards.length; i++) if (i != slot && cards[i] == kind) return "have";
        return null;
    }

    /** The kinds in working slots (a card past the tier's slots does nothing). */
    public static Set<Kind> active(Kind[] cards, int slots) {
        Set<Kind> on = EnumSet.noneOf(Kind.class);
        for (int i = 0; i < Math.min(slots, cards.length); i++) if (cards[i] != null) on.add(cards[i]);
        return on;
    }

    /**
     * What a spawner does with its cards: the delays, mobs each spawn, the spawn area (blocks around), the player
     * check (0 = none), whether spawn rules are ignored, and the extra OP a mob in percent.
     */
    public record Effect(int minDelay, int maxDelay, int perSpawn, int spawnRange, int playerRange, boolean ignoreRules, int costPercent) {
        /** OP for one mob: the tier's cost plus the cards' percent, rounded up. */
        public long cost(long base) {
            if (base <= 0 || costPercent <= 0) return Math.max(0, base);
            return (base * (100L + costPercent) + 99) / 100;
        }

        /** Average mobs a second when nothing caps it. */
        public double mobsPerSecond() {
            return SpawnerLogic.mobsPerSecond(minDelay, maxDelay, perSpawn);
        }
    }

    /** The effect of the cards {@code on} on a spawner of {@code tier}. With no cards: the tier's numbers exactly. */
    public static Effect effect(Set<Kind> on, int tier, SpawnerLogic.Tuning u, Tuning up) {
        int t = SpawnerLogic.tier(tier);
        int min = Math.max(1, u.minDelay()[t]), max = Math.max(min, u.maxDelay()[t]);
        int per = u.perSpawn()[t];
        int range = SpawnerLogic.SPAWN_RANGE;
        int player = Math.max(0, up.playerRange()[t]);
        boolean ignore = u.ignoreSpawnRules()[t];
        int cost = 0;
        if (on.contains(Kind.SPEED)) {
            min = scaleDelay(min, up.speedDelayPercent());
            max = Math.max(min, scaleDelay(max, up.speedDelayPercent()));
            cost += up.cost(Kind.SPEED);
        }
        if (on.contains(Kind.COUNT)) {
            per = scaleCount(per, up.countPercent());
            cost += up.cost(Kind.COUNT);
        }
        if (on.contains(Kind.RANGE)) {
            range = Math.max(range, SpawnerLogic.clamp(up.rangeSpawnArea(), 1, MAX_RANGE));
            if (player > 0) player = (int) Math.min(MAX_PLAYER_RANGE, (long) player * Math.max(100, up.rangePlayerPercent()) / 100);
            cost += up.cost(Kind.RANGE);
        }
        if (on.contains(Kind.NO_PLAYER) && player > 0) { // only where a player is needed
            player = 0;
            cost += up.cost(Kind.NO_PLAYER);
        }
        if (on.contains(Kind.LIGHT) && !ignore) { // only where spawn rules are on
            ignore = true;
            cost += up.cost(Kind.LIGHT);
        }
        return new Effect(min, max, per, range, player, ignore, cost);
    }

    /** The widest spawn area the Range card gives (blocks around), whatever the config says. */
    public static final int MAX_RANGE = 16;
    /** The longest player check (blocks). */
    public static final int MAX_PLAYER_RANGE = 256;

    /** A delay at {@code percent} of itself, at least 1 tick (100 or more: unchanged). */
    public static int scaleDelay(int ticks, int percent) {
        if (percent >= 100) return ticks;
        return Math.max(1, (int) Math.round(ticks * Math.max(1, percent) / 100.0));
    }

    /** Mobs each spawn at {@code percent} of the tier's, rounded down but at least one more (100 or less: unchanged). */
    public static int scaleCount(int mobs, int percent) {
        if (percent <= 100) return mobs;
        return Math.min(MAX_COUNT, Math.max(mobs + 1, (int) ((long) mobs * percent / 100)));
    }

    /** The most mobs one spawn may make with the Count card. */
    public static final int MAX_COUNT = 256;
}
