package dev.restjack.draconicascension.spawner;

import dev.restjack.draconicascension.chaoscrop.CropLogic;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.StatusState;

import java.util.Set;

/**
 * Soul Spawner maths (#16), with no Minecraft classes so the unit tests can run it.
 * <p>
 * Tiers 0 Wyvern, 1 Draconic, 2 Chaotic, above Draconic Evolution's Stabilized Spawner (which has its own Basic to
 * Chaotic core tiers). A kit swaps DE's spawner, of any core tier, for the Wyvern Soul Spawner in place and gives DE's
 * core back; then one kit per step. Numbers: docs/plans/spawner-tiers.md, all in the server config ({@link SpawnerConfig}).
 */
public final class SpawnerLogic {
    private SpawnerLogic() {}

    public static final String[] TIER_NAMES = {"wyvern", "draconic", "chaotic"};
    public static final int WYVERN = 0, DRACONIC = 1, CHAOTIC = 2, TIERS = 3;
    /** The kit ladder's step below Wyvern: Draconic Evolution's Stabilized Spawner, any core tier. */
    public static final int DE_SPAWNER = -1;

    /** A spawn always costs at least this much health (as the Mob Grinder's kill cost). */
    public static final float MIN_HEALTH = 5F;
    /** Spawn area: this many blocks around the spawner on X and Z (DE's spawner: 4, a 9x9 area). */
    public static final int SPAWN_RANGE = 4;
    /** Spawn area height: one block below to one above the spawner (DE's spawner: 3 high). */
    public static final int SPAWN_DOWN = 1, SPAWN_UP = 1;
    /** The local cap counts the soul's mob type in the spawn area plus this many blocks every way. */
    public static final int CAP_MARGIN = 4;
    /** The nearby cap counts every mob within this many blocks. */
    public static final int NEARBY_RADIUS = 16;
    /** Ticks to wait before trying again when a spawn could not happen (capped, no power, no room). */
    public static final int RETRY_TICKS = 20;
    /** Most tries for one batch: this many per mob wanted (a try fails on a blocked or warded spot). */
    public static final int TRIES_PER_MOB = 2;

    // ------------------------------------------------------------------ status (screen, Jade, tests)

    /** Status codes: the tile's synced status ({@link SpawnerStatus}, #227: the enum holds the words and states). */
    public static final int ST_NO_SOUL = SpawnerStatus.NO_SOUL.code, ST_RUNNING = SpawnerStatus.RUNNING.code,
            ST_NO_POWER = SpawnerStatus.NO_POWER.code, ST_OFF = SpawnerStatus.OFF.code, ST_DISABLED = SpawnerStatus.DISABLED.code,
            ST_CAPPED = SpawnerStatus.CAPPED.code, ST_BLOCKED = SpawnerStatus.BLOCKED.code, ST_NO_PLAYER = SpawnerStatus.NO_PLAYER.code,
            ST_LIGHT = SpawnerStatus.LIGHT.code, ST_NO_ROOM = SpawnerStatus.NO_ROOM.code;

    /** The lang word of a status code; an unknown code reads as no soul. */
    public static String stateKey(int status) {
        return SpawnerStatus.of(status).id;
    }

    /** The status box state (#101): running = working; no soul, capped and the spawn-time waits = waiting; the rest = stopped. */
    public static StatusState statusState(int status) {
        return SpawnerStatus.of(status).state;
    }

    /**
     * #494: the full lang key of the status line. Stopped by the Control ({@link #ST_OFF}) it says what the Control panel
     * says ("Waiting for redstone (needs a signal)"), from the saved redstone code {@code rs}, as the other machines do (#487).
     */
    public static String lineKey(int status, int rs) {
        return status == ST_OFF ? REDSTONE.stopKey(rs) : SpawnerStatus.of(status).key();
    }

    /** #494: the colour of {@link #lineKey}. */
    public static StatusState lineState(int status, int rs) {
        return status == ST_OFF ? REDSTONE.stopState(rs) : statusState(status);
    }

    // ------------------------------------------------------------------ redstone and light (#227)

    /**
     * Redstone control (#227): Always on / With signal / Without signal. The saved int is Brandon's Core's redstone
     * mode index, the shared code (0 Always on, 1 With signal, 2 Without signal); a saved 3 (Always off, never offered
     * here) loads as Always on.
     */
    public static final RedstoneControl REDSTONE = new RedstoneControl(RedstoneControl.Mode.ALWAYS_ON,
            RedstoneControl.Mode.WITH_SIGNAL, RedstoneControl.Mode.WITHOUT_SIGNAL);

    /** The block's {@code active} light stays on this long after the last running tick (as the Chaos Crux, #266). */
    public static final int ACTIVE_HOLD = CropLogic.LIGHT_HOLD;

    /**
     * Is the spawner lit? While it runs now, or ran less than {@link #ACTIVE_HOLD} ticks ago ({@code lastRun} is the game
     * time of the last running tick, {@link Long#MIN_VALUE} for never). A power edge or a redstone clock no longer
     * relights the area every retry.
     */
    public static boolean lit(boolean runningNow, long lastRun, long now) {
        return runningNow || (lastRun != Long.MIN_VALUE && now - lastRun < ACTIVE_HOLD);
    }

    // ------------------------------------------------------------------ tuning

    /**
     * Every number the config sets. Per tier (3): delay range, mobs per spawn, local cap, OP per health point, buffer,
     * input, spawn rules ignored. For all tiers: the nearby cap, the per-dimension tick budget, the vanilla category
     * cap switch and how long spawned mobs are kept from despawning.
     */
    public record Tuning(int[] minDelay, int[] maxDelay, int[] perSpawn, int[] localCap, int[] opPerHealth,
                         long[] buffer, long[] input, boolean[] ignoreSpawnRules,
                         int maxMobsNearby, int maxSpawnsPerTick, boolean obeyMobCap, int keepSeconds) {
        /** The plan's numbers: about 75-80% of the same tier Mob Grinder's kill rate. */
        public static final Tuning DEFAULT = new Tuning(
                new int[]{40, 20, 10},
                new int[]{80, 40, 30},
                new int[]{12, 16, 24},
                new int[]{36, 48, 72},
                new int[]{50, 80, 128},
                new long[]{2_000_000L, 8_000_000L, 32_000_000L},
                new long[]{128_000L, 512_000L, 2_000_000L},
                new boolean[]{true, true, true},
                100, 200, false, 30);
    }

    public static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    public static int tier(int t) {
        return clamp(t, 0, TIERS - 1);
    }

    // ------------------------------------------------------------------ timing

    /**
     * The next delay in ticks, from {@code min} to {@code max} inclusive. {@code roll} is a random number in [0, 1).
     * A max below the min counts as the min (a config typo never stops the spawner).
     */
    public static int pickDelay(int min, int max, double roll) {
        int lo = Math.max(1, min), hi = Math.max(lo, max);
        double r = Math.max(0, Math.min(roll, 0.999_999_999));
        return lo + (int) Math.floor(r * (hi - lo + 1));
    }

    /** Average mobs a second when nothing caps it: mobs per spawn over the average delay. */
    public static double mobsPerSecond(int min, int max, int perSpawn) {
        int lo = Math.max(1, min), hi = Math.max(lo, max);
        return Math.max(0, perSpawn) * 20.0 / ((lo + hi) / 2.0);
    }

    // ------------------------------------------------------------------ power

    /** OP to make one mob with this much health (at least {@link #MIN_HEALTH} points). */
    public static long spawnCost(float health, int opPerHealth) {
        return (long) Math.ceil(Math.max(MIN_HEALTH, health) * (double) Math.max(0, opPerHealth));
    }

    // ------------------------------------------------------------------ caps

    /**
     * How many mobs one spawn may make, and why it is fewer: {@code count} and the status that goes with it.
     * <ul>
     * <li>local: mobs of the soul's type near the spawner, against the tier's local cap;</li>
     * <li>nearby: every mob within {@link #NEARBY_RADIUS}, against {@code maxMobsNearby};</li>
     * <li>budget: spawns left this tick in this dimension ({@code maxSpawnsPerTick});</li>
     * <li>power: whole mobs the stored OP pays for.</li>
     * </ul>
     * A full cap gives {@link #ST_CAPPED}, no OP for even one mob {@link #ST_NO_POWER}. An empty budget gives
     * {@link #ST_RUNNING} with 0: the spawner tries again next tick.
     */
    public static Batch batch(int perSpawn, int local, int localCap, int nearby, int nearbyCap, int budget, long stored, long costEach) {
        int room = Math.min(Math.max(0, localCap - local), Math.max(0, nearbyCap - nearby));
        if (room <= 0) return new Batch(0, ST_CAPPED);
        long afford = costEach <= 0 ? Long.MAX_VALUE : Math.max(0, stored) / costEach;
        if (afford <= 0) return new Batch(0, ST_NO_POWER);
        long n = Math.min(Math.min(Math.max(0, perSpawn), room), Math.min(afford, Math.max(0, budget)));
        return new Batch((int) n, ST_RUNNING);
    }

    /** One spawn's size and status, from {@link #batch}. */
    public record Batch(int count, int status) {}

    // ------------------------------------------------------------------ the player's mob cap (#314)

    /**
     * The local cap a spawner uses (#314): the player's setting {@code set}, from 1 to the tier's {@code localCap} in the
     * config. {@code set} 0 (or less) means "not set": the config's number, so old saves keep today's cap. A config
     * lowered below a saved setting wins.
     */
    public static int capFor(int set, int configCap) {
        int max = Math.max(1, configCap);
        return set <= 0 ? max : clamp(set, 1, max);
    }

    /**
     * What the tile saves for a cap the player picked (#314): clamped to 1 .. {@code configCap}, and 0 ("follow the
     * config") at the config's own number, so a spawner left at the top keeps following the server's setting.
     */
    public static int storeCap(int value, int configCap) {
        int max = Math.max(1, configCap);
        int v = clamp(value, 1, max);
        return v == max ? 0 : v;
    }

    /**
     * The vanilla category cap ({@code obeyMobCap}): a natural spawn of this category may happen while the dimension's
     * count is below {@code maxPerChunk x chunks / 289} (vanilla's NaturalSpawner rule).
     */
    public static boolean underCategoryCap(int count, int maxPerChunk, int spawnableChunks) {
        return count < (long) Math.max(0, maxPerChunk) * Math.max(0, spawnableChunks) / 289;
    }

    /**
     * The per-dimension spawn budget for one game tick ({@code maxSpawnsPerTick}). Many spawners in one dimension
     * share it; once it is used up, the rest wait a tick. One instance per dimension, server thread only.
     */
    public static final class TickBudget {
        private long tick = Long.MIN_VALUE;
        private int used;

        /** Takes up to {@code want} spawns at game time {@code now}; returns how many were given. */
        public int take(long now, int want, int max) {
            if (now != tick) {
                tick = now;
                used = 0;
            }
            int give = Math.max(0, Math.min(want, max - used));
            used += give;
            return give;
        }

        /** Spawns left at game time {@code now}. */
        public int left(long now, int max) {
            return now != tick ? Math.max(0, max) : Math.max(0, max - used);
        }
    }

    // ------------------------------------------------------------------ souls

    /**
     * Draconic Evolution's soul list (DE's {@code spawnerList} / {@code spawnerListWhiteList}), checked when spawning:
     * a whitelist lets only the listed mobs spawn, a blacklist stops the listed ones.
     */
    public static boolean allowedByList(String mobId, Set<String> list, boolean whitelist) {
        return whitelist == list.contains(mobId);
    }

    /**
     * DA's own list ({@code blockedMobs}, part 2): is this mob id on it? An entry is a mob id ({@code minecraft:wither})
     * or a whole mod ({@code somemod:*}). Case and spaces around an entry do not matter; blank entries are skipped.
     */
    public static boolean blockedByServer(String mobId, java.util.Collection<String> blocked) {
        String id = mobId.toLowerCase(java.util.Locale.ROOT);
        int colon = id.indexOf(':');
        String mod = colon < 0 ? "minecraft" : id.substring(0, colon);
        if (colon < 0) id = "minecraft:" + id;
        for (String raw : blocked) {
            if (raw == null) continue;
            String e = raw.trim().toLowerCase(java.util.Locale.ROOT);
            if (e.isEmpty()) continue;
            if (e.endsWith(":*")) {
                if (e.substring(0, e.length() - 2).equals(mod)) return true;
            } else if ((e.indexOf(':') < 0 ? "minecraft:" + e : e).equals(id)) {
                return true;
            }
        }
        return false;
    }

    /** Boss souls spawn only when DE's {@code allowBossSouls} is on. */
    public static boolean allowedBoss(boolean boss, boolean allowBossSouls) {
        return !boss || allowBossSouls;
    }

    /** Is a mob spawned at game time {@code spawnedAt} still kept from despawning at {@code now}? */
    public static boolean kept(long spawnedAt, long now, int keepSeconds) {
        return spawnedAt >= 0 && now >= spawnedAt && now - spawnedAt < (long) Math.max(0, keepSeconds) * 20;
    }

    // ------------------------------------------------------------------ kits

    /**
     * Why a kit can't be used on this spawner (lang key suffix under {@code msg.draconicascension.soul_spawner_kit}), or
     * "" if it can. {@code kitTier} is the tier it makes (0 Wyvern .. 2 Chaotic); {@code have} the spawner's tier, or
     * {@link #DE_SPAWNER} for DE's Stabilized Spawner. A kit takes only the step just below it.
     */
    public static String refusal(int kitTier, int have) {
        if (have >= kitTier) return "already";
        if (have < kitTier - 1) return "too_low";
        return "";
    }

    /** DE's cores by DE's spawner tier (Basic, Wyvern, Draconic, Chaotic): the one a kit gives back. */
    public static final String[] DE_CORES = {"draconium_core", "wyvern_core", "awakened_core", "chaotic_core"};

    /** The DE core (item id in draconicevolution) given back for DE's spawner tier, by its ordinal. */
    public static String deCore(int deTier) {
        return DE_CORES[clamp(deTier, 0, DE_CORES.length - 1)];
    }
}
