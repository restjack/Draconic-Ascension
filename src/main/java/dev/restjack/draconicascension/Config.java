package dev.restjack.draconicascension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import dev.restjack.draconicascension.ward.WardLogic;
import net.neoforged.fml.event.config.ModConfigEvent;

import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** config/draconicascension-common.toml, plus the recipe condition {"type": "draconicascension:config", "key": "..."}. */
public final class Config {
    private Config() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.COMMON;

    // ------------------------------------------------------------------ Ward Crystal (DA 1.2.0). Every number owner may tune.
    private static final String[] TIERS = {"drake", "wyvern", "draconic", "chaotic"};
    private static final int[] D_RANGE = {1, 3, 7, 12}, D_BUDGET = {9, 25, 100, 300}, D_LOADED = {0, 2, 6, 12};
    public static final ModConfigSpec.IntValue[] WARD_RANGE = new ModConfigSpec.IntValue[4], WARD_BUDGET = new ModConfigSpec.IntValue[4],
            WARD_LOADED = new ModConfigSpec.IntValue[4];
    public static final ModConfigSpec.LongValue WARD_PER_CHUNK, WARD_OWN_LOAD, WARD_EXTRA_LOAD, WARD_CLEAR;
    public static final ModConfigSpec.IntValue WARD_PASSIVE, WARD_TP_LEAVE, WARD_TP_ENTER, WARD_TP_PLAYER, WARD_GRIEF_PICK, WARD_GRIEF_BLAST,
            WARD_GRACE, WARD_RESTART, WARD_SERVER_CAP;
    public static final ModConfigSpec.BooleanValue WARD_LOADING, WARD_CLAIMS, WARD_PLAYER_LOCK, WARD_OVERLAP;
    public static final ModConfigSpec.DoubleValue WARD_MULT;

    static {
        B.comment("Ward Crystal: protects chosen chunks, paid from the Draconic crystal network.", ConfigFiles.LIVE).push("wardCrystal");
        for (int i = 0; i < 4; i++) {
            B.push(TIERS[i]);
            WARD_RANGE[i] = B.comment("Reach in chunks around the crystal (1 = 3x3, 3 = 7x7, 7 = 15x15, 12 = 25x25).", ConfigFiles.WORLD_RESTART).worldRestart()
                    .defineInRange("range", D_RANGE[i], 0, 32);
            WARD_BUDGET[i] = B.comment("Most chunks one crystal can ward (its own chunk included).", ConfigFiles.WORLD_RESTART).worldRestart()
                    .defineInRange("maxChunks", D_BUDGET[i], 1, 4225);
            WARD_LOADED[i] = B.comment("Extra chunks it may keep loaded (besides its own), when chunk loading is on.", ConfigFiles.WORLD_RESTART).worldRestart()
                    .defineInRange("extraLoadedChunks", D_LOADED[i], 0, 256);
            B.pop();
        }
        WARD_PER_CHUNK = B.comment("OP per tick for every warded chunk (same on every tier).").defineInRange("opPerChunk", 1000L, 0L, 1_000_000_000L);
        B.comment("Surcharges, percent of opPerChunk, added per warded chunk while the option is on.").push("surchargePercent");
        WARD_PASSIVE = B.comment("Block passive, water and ambient spawns.").defineInRange("passive", 50, 0, 10_000);
        WARD_TP_LEAVE = B.comment("Endermen and shulkers can't leave.").defineInRange("teleportLeave", 50, 0, 10_000);
        WARD_TP_ENTER = B.comment("Endermen and shulkers can't come in.").defineInRange("teleportEnter", 25, 0, 10_000);
        WARD_TP_PLAYER = B.comment("Players: lock ender pearls and chorus fruit.").defineInRange("teleportPlayers", 25, 0, 10_000);
        WARD_GRIEF_PICK = B.comment("No enderman block pickup (and other mob griefing).").defineInRange("griefPickup", 15, 0, 10_000);
        WARD_GRIEF_BLAST = B.comment("No creeper / ghast / wither block damage.").defineInRange("griefBlast", 15, 0, 10_000);
        B.pop();
        WARD_OWN_LOAD = B.comment("OP per tick to keep the crystal's own chunk loaded (chunk loading on).").defineInRange("opOwnChunkLoaded", 2000L, 0L, 1_000_000_000L);
        WARD_EXTRA_LOAD = B.comment("OP per tick for each extra loaded chunk.").defineInRange("opPerExtraLoadedChunk", 20_000L, 0L, 1_000_000_000L);
        WARD_CLEAR = B.comment("One-time OP per warded chunk for 'clear hostiles when the ward starts'.").defineInRange("opClearPerChunk", 250_000L, 0L, 1_000_000_000_000L);
        WARD_MULT = B.comment("Multiplies every OP cost above.").defineInRange("costMultiplier", 1.0, 0.0, 100.0);
        WARD_GRACE = B.comment("Grace buffer: seconds of the current draw the crystal holds, so the ward survives a short power gap.").defineInRange("graceSeconds", 30, 1, 3600);
        WARD_RESTART = B.comment("After the ward drops, it restarts once the buffer is this full (percent).").defineInRange("restartPercent", 25, 1, 100);
        WARD_LOADING = B.comment("Allow wards to keep chunks loaded at all (each ward still has its own toggle, which starts off).").define("allowChunkLoading", true);
        WARD_SERVER_CAP = B.comment("Most chunks all wards together may keep loaded (own chunks included).",
                "Lowering it unloads chunks over the new cap within a second (extra chunks before a crystal's own).").defineInRange("maxLoadedChunksServer", 64, 0, 4096);
        WARD_CLAIMS = B.comment("Wards can't cover another FTB team's claimed chunks.").define("respectClaims", true);
        WARD_PLAYER_LOCK = B.comment("Allow the 'Players: lock pearls and chorus fruit' option.").define("allowPlayerTeleportLock", true);
        WARD_OVERLAP = B.comment("Let two Ward Crystals ward the same chunk (both pay, cost split). Off: painting a chunk another crystal",
                "already wards is refused. Overlaps that already exist in a world are left alone.").define("allowOverlap", false);
        B.pop();
    }

    // ------------------------------------------------------------------ Server-log lines (#93, #122): AuditLog
    public static final ModConfigSpec.BooleanValue AUDIT_RIFT, AUDIT_CELESTIAL;

    static {
        B.comment("Audit log: server-log lines for who changed what. They go to the server log only; no screen shows them.", ConfigFiles.LIVE).push(AuditLog.SECTION);
        AUDIT_RIFT = B.comment("Rift channels: made, joined, left, renamed, visibility, balancing, roles, owner, members switched on or off.")
                .define("riftChannels", AuditLog.Area.RIFT_CHANNELS.defaultOn);
        AUDIT_CELESTIAL = B.comment("Celestial Manipulator: who changed the time, weather, weather lock or time speed, and its settings.",
                "On by default: these changes reach the whole server.").define("celestial", AuditLog.Area.CELESTIAL.defaultOn);
        B.pop();
    }

    // ------------------------------------------------------------------ Decorative blocks that connect (#71): deco.JoinSides
    public static final ModConfigSpec.BooleanValue DECO_CONNECT;

    static {
        B.comment("Decorative blocks: Rift lamps, Rift rune stone and polished stone join the same block next to them into one",
                "larger piece; crystal lanterns stack into pillars; Glyph Tiles in a filled square join into one rune (#363).", ConfigFiles.LIVE).push("decorativeBlocks");
        DECO_CONNECT = B.comment("true (default): blocks join when they are placed or something next to them changes.",
                "false: new and changed blocks stay single (the old look). Lanterns already standing on lanterns stay standing.")
                .define("connect", true);
        B.pop();
    }

    // ------------------------------------------------------------------ Feature switches (job 15), built from Features.
    /** The [features] values by key (crusherOreRecipes too: it moved in from the top level in #165). */
    private static final Map<String, ModConfigSpec.BooleanValue> FEATURE_VALUES = new LinkedHashMap<>();
    /** Config screen name of a feature switch: this + key; + ".tooltip.warning" is the /reload note. */
    public static final String FEATURE_LANG = "draconicascension.configuration.features.";

    static {
        B.comment("Feature switches. Off: that feature's recipes don't load, so it can't be crafted and JEI doesn't show its recipes.",
                "Items and placed blocks keep working, and ops can still /give them. Change a value, save, then run /reload",
                "(a pack with disableConfigWatcher in fml.toml reads this file only at startup: use /da feature <key> on|off, then /reload).",
                "What each switch covers and its default: docs/FEATURES.md in the mod's repository.",
                "features.wardCrystal only gates the Ward Crystal recipes;",
                "the [wardCrystal] section holds its numbers.",
                "Removing Draconic Ascension from a world: items in Rift Vaults are lost with it. Run /da export (or /da export all)",
                "first to move them into vanilla shulker boxes and barrels. Rift Tank fluids, liquid XP and power can't be moved.").push("features");
        for (Features.Feature f : Features.ALL) {
            // own lang key: several feature keys are also section names in other files (rift, sensor, pedestal...)
            FEATURE_VALUES.put(f.key(), B.comment(f.items()).translation(FEATURE_LANG + f.key()).define(f.key(), f.defaultOn()));
        }
        B.pop();
    }

    /**
     * Top-level: which one-time updates this file has had ({@link FeatureMigration}); missing in a file from before
     * 1.11.0. #673: its default is the current version, so the config screen's Reset can't run the updates again.
     */
    public static final ModConfigSpec.ConfigValue<Integer> CONFIG_VERSION = ConfigBuilders.versionMark(B.comment(
                    "Draconic Ascension's own record of the one-time updates this file has had. Leave it as it is.",
                    "1 (1.11.0): the 14 features that were off by default were switched on once; a switch turned off since stays off."),
            FeatureMigration.VERSION_KEY, FeatureMigration.CURRENT);

    /** Draconium ore in other mods' crushers: features.crusherOreRecipes (at the top level of the file before #165). */
    public static final ModConfigSpec.BooleanValue CRUSHER_ORE_RECIPES = FEATURE_VALUES.get(Features.CRUSHER_ORE_RECIPES);

    /** The config value behind a feature switch, or null for an unknown key. */
    public static ModConfigSpec.BooleanValue featureValue(String key) {
        return FEATURE_VALUES.get(key);
    }

    /** The current Ward Crystal numbers; rebuilt when the config loads or reloads. */
    private static volatile WardLogic.Tuning wardTuning = WardLogic.Tuning.DEFAULT;

    /** On a client connected to another server: that server's numbers (TuningSync, #165), else this game's own config. */
    public static WardLogic.Tuning ward() {
        var s = serverWard;
        return s != null ? s : wardTuning;
    }

    /** This game's own Ward Crystal numbers, read from its own file (what TuningSync sends). */
    public static WardLogic.Tuning ownWard() {
        return wardTuning;
    }

    // The server's numbers, set only on a client playing on another server (TuningSync); null = use our own.
    private static volatile WardLogic.Tuning serverWard;

    /** TuningSync: the server's Ward Crystal numbers, or null to go back to our own (on disconnect). */
    public static void useServerWard(WardLogic.Tuning t) {
        serverWard = t;
    }

    private static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.COMMON) return;
        AuditLog.set(AuditLog.Area.RIFT_CHANNELS, AUDIT_RIFT.get());
        AuditLog.set(AuditLog.Area.CELESTIAL, AUDIT_CELESTIAL.get());
        int[] r = new int[4], b = new int[4], l = new int[4];
        for (int i = 0; i < 4; i++) {
            r[i] = WARD_RANGE[i].get();
            // a crystal never needs more chunks than its reach holds
            b[i] = Math.min(WARD_BUDGET[i].get(), (2 * r[i] + 1) * (2 * r[i] + 1));
            l[i] = WARD_LOADED[i].get();
        }
        WardLogic.Tuning t = new WardLogic.Tuning(r, b, l, WARD_PER_CHUNK.get(), WARD_PASSIVE.get(), WARD_TP_LEAVE.get(),
                WARD_TP_ENTER.get(), WARD_TP_PLAYER.get(), WARD_GRIEF_PICK.get(), WARD_GRIEF_BLAST.get(), WARD_OWN_LOAD.get(), WARD_EXTRA_LOAD.get(),
                WARD_CLEAR.get(), WARD_GRACE.get(), WARD_RESTART.get(), WARD_SERVER_CAP.get(), WARD_LOADING.get(), WARD_CLAIMS.get(),
                WARD_PLAYER_LOCK.get(), WARD_MULT.get(), WARD_OVERLAP.get());
        wardTuning = t;
        DraconicAscension.LOG.info("Ward Crystal config: range {} maxChunks {} extraLoaded {} | {} OP/t per chunk x{} | surcharges passive {}% teleportLeave {}% "
                        + "teleportEnter {}% teleportPlayers {}% griefPickup {}% griefBlast {}% | own chunk {} OP/t, extra loaded {} OP/t, clear {} OP/chunk | "
                        + "grace {} s, restart {}% | chunk loading {} (server cap {}) | respectClaims {} playerTeleportLock {} allowOverlap {}",
                Arrays.toString(r), Arrays.toString(b), Arrays.toString(l), t.perChunk(), t.costMultiplier(), t.passivePct(),
                t.tpLeavePct(), t.tpEnterPct(), t.tpPlayerPct(), t.griefPickPct(), t.griefBlastPct(), t.ownChunkLoad(), t.extraChunkLoad(),
                t.clearPerChunk(), t.graceSeconds(), t.restartPercent(), t.loadingAllowed(), t.serverLoadedCap(), t.respectClaims(), t.playerLockAllowed(), t.allowOverlap());
        for (int i = 0; i < 4; i++)
            if (WARD_BUDGET[i].get() > b[i])
                DraconicAscension.LOG.warn("Ward Crystal {}: maxChunks {} is more than its reach holds; using {}", TIERS[i], WARD_BUDGET[i].get(), b[i]);
    }

    /** Every switch the recipe condition knows, built from {@link Features#ALL}. */
    private static final Map<String, BooleanSupplier> SWITCHES = switches();

    private static Map<String, BooleanSupplier> switches() {
        Map<String, BooleanSupplier> m = new HashMap<>();
        for (Features.Feature f : Features.ALL)
            m.put(f.key(), FEATURE_VALUES.get(f.key())::getAsBoolean);
        return Map.copyOf(m);
    }

    public record Condition(String key) implements ICondition {
        public static final MapCodec<Condition> CODEC = RecordCodecBuilder.mapCodec(b ->
                b.group(Codec.STRING.fieldOf("key").forGetter(Condition::key)).apply(b, Condition::new));

        @Override
        public boolean test(IContext context) {
            // an unknown key counts as on (FeatureSwitchesTest catches typo keys in our own recipes)
            BooleanSupplier s = SWITCHES.get(key);
            return s == null || s.getAsBoolean();
        }

        @Override
        public MapCodec<? extends ICondition> codec() { return CODEC; }
    }

    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, DraconicAscension.MODID);

    static {
        CONDITIONS.register("config", () -> Condition.CODEC);
    }

    static void register(IEventBus modBus) {
        CONDITIONS.register(modBus);
        modBus.addListener(ModConfigEvent.Loading.class, Config::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, Config::onConfig);
    }
}
