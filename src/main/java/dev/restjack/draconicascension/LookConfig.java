package dev.restjack.draconicascension;

import dev.restjack.draconicascension.celestial.CelestialLook;
import dev.restjack.draconicascension.drakegear.DrakeLook;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.quarry.QuarryFrame;
import dev.restjack.draconicascension.shield.ShieldMath;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * config/draconicascension-client.toml (#72): how some blocks look on this computer. Client only; a server never reads
 * it. Kept outside the block packages because their numbers are server configs only (DistSafetyTest).
 * <p>
 * The Celestial Manipulator's look: the spinning pendant (default) or the older ring-and-orb model, so both can be
 * compared in game. The change shows at once, also on placed blocks.
 * <p>
 * DA's screens (#79): "Smooth screen text" draws the text of DA's own screens with a smooth font (Roboto) instead of
 * Minecraft's pixel font ({@code ui.UiFont}). On by default (owner, 2026-12-08); false gives the pixel font; a screen picks it up the next time it opens.
 * <p>
 * "Animated crystals" (#174): DA's crystals draw with DA's crystal shader up close (default); false gives the plain
 * crystal texture everywhere, for slow computers or shader packs. Not a look choice: the plain texture is the fallback
 * the crystals also use far away. "Animated range" (#223): how far the shader reaches (48 blocks by default; 64 is the
 * old reach, the view distance). "Batched draws" (#260): many crystals in one draw (default); false gives the old draw per
 * crystal, to compare or if something looks wrong. "GPU steel" (#359): the crystals' still steel parts (rings, the Rift
 * rim, the Solar posts) sit in GPU buffers and are drawn with one matrix each (default); false writes their vertices
 * every frame, as before. "GPU glass" (#359, on by default since the owner's look check, 2026-12-18): the same for the
 * see-through parts (Rift tint, the far-look crystals); where they overlap, the draw order can differ (owner accepted);
 * false writes them every frame, as before. #431: the Solar Crystal's shell and gems go on the card with "GPU steel" or
 * "GPU glass", see {@link #solarGpuGlass}.
 * <p>
 * "Moving dashes" (#188): the Crystal Weave strands seen with a Crystal Binder move from In to Out (default); false
 * keeps them still.
 * <p>
 * "Drake gear look" (#180): DA's own 3D models for the Drake pickaxe, sword, bow and chestpiece (default), or Draconic
 * Evolution's modular models with DA's skins, as before. The change shows at once.
 * <p>
 * "Statue growl" (#377): a Dragon Bust or Dragon Head growls quietly when its redstone signal comes on (default); false
 * mutes it on this computer.
 * <p>
 * "Laser Drill sounds" (#420): FULL (default), QUIET or OFF for every Crystal Laser Drill sound this computer hears, the
 * player's own drill and other players' (break sounds, fizzle, hum, pings); QUIET plays them at "Quiet percent" (30).
 * It multiplies with the drill's own Volume and hum and with a Laser Muffler ({@code LaserDrillMath#heard}). The server
 * sends drill sounds as DA's own packet ({@code LaserDrillNet.Sound}) so this computer can turn them down.
 * <p>
 * "Own dome" and "Other players' domes" (#500 step 3): NORMAL (default), FAINT or HIDDEN for the Shield Gauntlet's dome
 * and its hit ripples ({@code ShieldDomes}). Only the look; the server does the shielding.
 * <p>
 * "Quarry animation" (#511 part 3): FULL (default), LIGHT or OFF for the Crystal Quarry's frame ({@link QuarryFrame}).
 * Only the look; the quarry mines the same.
 * <p>
 * "Kept rings" (#596): the Compact Energy Core's rings are built once per fill and kept, also while the core fills or
 * drains (default); false builds them every frame while it fills or drains, as before. The same look either way.
 * "GPU shell" (#596 follow-up, on by default since the owner's look check, 2026-12-18): the core's see-through shell on
 * the card, see {@link #coreGpuShell}.
 * <p>
 * A changed default only reaches a new client config file: NeoForge keeps the value a file already has.
 */
public final class LookConfig {
    private LookConfig() {}

    private static final ModConfigSpec.Builder B = ConfigBuilders.CLIENT;
    private static final ModConfigSpec.EnumValue<CelestialLook.Look> CELESTIAL;
    /** #79: the default of "Smooth screen text" (on since the owner's in-game check, 2026-12-08). */
    public static final boolean SMOOTH_TEXT_DEFAULT = true;
    private static final ModConfigSpec.BooleanValue SMOOTH_TEXT;
    /** #174: the default of "Animated crystals". */
    public static final boolean ANIMATED_CRYSTALS_DEFAULT = true;
    private static final ModConfigSpec.BooleanValue ANIMATED_CRYSTALS;
    /** #223: the default of "Animated range" (blocks); 64 is the old ramp, which ended at the view distance. */
    public static final int ANIMATED_RANGE_DEFAULT = 48;
    private static final ModConfigSpec.IntValue ANIMATED_RANGE;
    /** #260: the default of "Batched draws". */
    public static final boolean BATCHED_DRAWS_DEFAULT = true;
    private static final ModConfigSpec.BooleanValue BATCHED_DRAWS;
    /** #359: the default of "GPU steel" (the same look: the same maths on the graphics card). */
    public static final boolean GPU_STEEL_DEFAULT = true;
    private static final ModConfigSpec.BooleanValue GPU_STEEL;
    /**
     * #359 / #431: the default of "GPU glass" (on since the owner's look check, 2026-12-18; the draw order of overlapping
     * see-through parts can differ, see client/SteelDraw).
     */
    public static final boolean GPU_GLASS_DEFAULT = true;
    private static final ModConfigSpec.BooleanValue GPU_GLASS;
    /** #188: the default of "Moving dashes". */
    public static final boolean MOVING_DASHES_DEFAULT = true;
    private static final ModConfigSpec.BooleanValue MOVING_DASHES;
    private static final ModConfigSpec.EnumValue<DrakeLook> DRAKE_LOOK;
    /** #377: the default of "Statue growl". */
    public static final boolean STATUE_GROWL_DEFAULT = true;
    private static final ModConfigSpec.BooleanValue STATUE_GROWL;
    /** #420: "Laser Drill sounds" and its QUIET percent. */
    private static final ModConfigSpec.EnumValue<LaserDrillMath.HeardSounds> DRILL_SOUNDS;
    private static final ModConfigSpec.IntValue DRILL_QUIET;
    /** #500 step 3: how Shield Gauntlet domes look on this computer, your own and other players'. */
    private static final ModConfigSpec.EnumValue<ShieldMath.DomeLook> OWN_DOME, OTHER_DOMES;
    /** #511 part 3: the Crystal Quarry's frame animation. */
    private static final ModConfigSpec.EnumValue<QuarryFrame.Look> QUARRY_FRAME;
    /** #596: the default of "Kept rings" (the same look: the same vertices, kept instead of rebuilt). */
    public static final boolean CORE_KEPT_RINGS_DEFAULT = true;
    private static final ModConfigSpec.BooleanValue CORE_KEPT_RINGS;
    /**
     * #596 follow-up: the default of "GPU shell" (on since the owner's look check, 2026-12-18; the shell may draw in
     * another order against other glass).
     */
    public static final boolean CORE_GPU_SHELL_DEFAULT = true;
    private static final ModConfigSpec.BooleanValue CORE_GPU_SHELL;

    static {
        B.comment("Celestial Manipulator: how it looks on this computer.", ConfigFiles.LIVE).push("celestialManipulator");
        CELESTIAL = B.comment("PENDANT: a crystal pendant floating over the tier slab, turning with what the block does.",
                        "CLASSIC: the older model, a ring on four posts around a tier orb.")
                .defineEnum("look", CelestialLook.DEFAULT);
        B.pop();
        B.comment("Draconic Ascension screens: your own choices for every DA screen on this computer.", ConfigFiles.LIVE).push("screens"); // same section as ScreenConfig (#130); keep the comments equal
        SMOOTH_TEXT = B.comment("true (default): DA's own screens draw their text with a smooth font (Roboto). false: Minecraft's pixel font.",
                        "Draconic Evolution's, vanilla's and Jade's text stay pixel. A screen picks it up the next time it opens.")
                .define("smoothText", SMOOTH_TEXT_DEFAULT);
        B.pop();
        B.comment("Draconic Ascension crystals (Ward, Field, Solar and Rift crystals, Crystal Network Monitor, Fusion Conductor).", ConfigFiles.LIVE).push("crystals");
        ANIMATED_CRYSTALS = B.comment("true (default): the crystals draw with an animated shader up close (slow light veins in the tier colour).",
                        "false: the plain crystal texture everywhere, as far away. For slow computers or shader packs.")
                .define("animatedCrystals", ANIMATED_CRYSTALS_DEFAULT);
        ANIMATED_RANGE = B.comment("How far (blocks) the animated shader reaches; past it the crystals use the plain far look, which",
                        "is much cheaper with many crystals. The shader fades out over the same distance. 64 gives the old look.")
                .defineInRange("animatedRange", ANIMATED_RANGE_DEFAULT, 16, 64);
        BATCHED_DRAWS = B.comment("true (default): many crystals share one draw (faster with many crystals in view; the same look).",
                        "false: each crystal is drawn on its own, as before. To compare, or if something looks wrong.")
                .define("batchedDraws", BATCHED_DRAWS_DEFAULT);
        GPU_STEEL = B.comment("true (default): the still steel parts (rings, Rift rim, Solar posts) are kept on the graphics card and",
                        "only moved each frame (faster with many crystals; the same look), and the Solar Crystal's shell and gems (#431).",
                        "false: rebuilt every frame, as before.")
                .define("gpuSteel", GPU_STEEL_DEFAULT);
        GPU_GLASS = B.comment("true (default): the see-through parts (Rift tint, far crystals, the Solar Crystal's shell and gems) are kept on the",
                        "graphics card too (faster with many crystals). Where see-through parts overlap, they can draw in another order.",
                        "false: rebuilt every frame, as before (the Solar Crystal's shell and gems then follow gpuSteel, #431).",
                        "An existing config file keeps the value it has; only a new file gets this default.")
                .define("gpuGlass", GPU_GLASS_DEFAULT);
        B.pop();
        B.comment("Crystal Weave: the link strands you see while holding a Crystal Binder.", ConfigFiles.LIVE).push("weave");
        MOVING_DASHES = B.comment("true (default): the dashes on each strand move from the In end to the Out end.",
                        "false: they stand still.")
                .define("movingDashes", MOVING_DASHES_DEFAULT);
        B.pop();
        B.comment("Drake gear: the Drake pickaxe, sword, bow and chestpiece.", ConfigFiles.LIVE).push("drakeGear");
        DRAKE_LOOK = B.comment("OWN (default): Draconic Ascension's own 3D models, in the hand, on the ground, in a frame and worn.",
                        "DRACONIC: Draconic Evolution's modular tool models with the Drake skins (the older look).",
                        "The inventory icons are the same for both.")
                .defineEnum("drakeLook", DrakeLook.DEFAULT);
        B.pop();
        B.comment("Dragon Busts and Dragon Heads: their jaw moves while they get a redstone signal.", ConfigFiles.LIVE).push("dragonStatues");
        STATUE_GROWL = B.comment("true (default): a quiet growl when the signal comes on. false: no sound.")
                .define("statueGrowl", STATUE_GROWL_DEFAULT);
        B.pop();
        B.comment("Crystal Laser Drill: how loud drills sound on this computer, yours and other players'.", ConfigFiles.LIVE).push("laserDrill");
        DRILL_SOUNDS = B.comment("FULL (default): drill sounds as the drill and the server set them. QUIET: at the quiet percent below.",
                        "OFF: no drill sounds. Covers break sounds, the out-of-energy fizzle, the laser hum and the pings.",
                        "It multiplies with the drill's own Volume and hum and with a Laser Muffler.")
                .defineEnum("drillSounds", LaserDrillMath.HeardSounds.FULL);
        DRILL_QUIET = B.comment("QUIET plays drill sounds at this percent (30 by default; the Muffler is 20).")
                .defineInRange("drillQuietPercent", LaserDrillMath.QUIET_PERCENT, 0, 100);
        B.pop();
        B.comment("Shield Gauntlet: how the shield domes look on this computer. The shield works the same whatever you pick.", ConfigFiles.LIVE)
                .push("shieldGauntlet");
        OWN_DOME = B.comment("Your own dome. NORMAL (default), FAINT (about a third as strong) or HIDDEN (no dome and no ripples).")
                .defineEnum("ownDome", ShieldMath.DomeLook.NORMAL);
        OTHER_DOMES = B.comment("Other players' domes. NORMAL (default), FAINT or HIDDEN.").defineEnum("otherDomes", ShieldMath.DomeLook.NORMAL);
        B.pop();
        B.comment("Crystal Quarry: how a working quarry looks on this computer. It mines the same whatever you pick.", ConfigFiles.LIVE)
                .push("crystalQuarry");
        QUARRY_FRAME = B.comment("FULL (default): a big crystal over the controller sends out shard clusters as the mining heads, each",
                        "linked back to it by an energy arc; their beams meet on the block being mined, sparks drift home, ore",
                        "flashes and a beam on finish. LIGHT: cheaper: one shard and one laser a head, a short plain arc, the frame's",
                        "edges only, a few break particles, no sparks. OFF: each head's beam only, no break particles.")
                .defineEnum("frameAnimation", QuarryFrame.Look.DEFAULT);
        B.pop();
        B.comment("Compact Energy Core: how its orb and rings are drawn on this computer.", ConfigFiles.LIVE).push("compactCore");
        CORE_KEPT_RINGS = B.comment("true (default): the rings are built once for each fill and kept, also while the core fills or drains",
                        "(faster with many cores in view; the same look). false: rebuilt every frame while it fills or drains, as before.")
                .define("keptRings", CORE_KEPT_RINGS_DEFAULT);
        CORE_GPU_SHELL = B.comment("true (default): one see-through shell round the orb is kept on the graphics card and only moved and tinted",
                        "each frame (faster with many cores in view). Needs gpuSteel on. Where the shell overlaps glass, other core shells or",
                        "Solar Crystal glass, they can draw in another order. It is still left out past 32 blocks.",
                        "false: written every frame, sorted with the other see-through parts, as before.",
                        "An existing config file keeps the value it has; only a new file gets this default.")
                .define("gpuShell", CORE_GPU_SHELL_DEFAULT);
        B.pop();
    }

    /**
     * "Laser Drill sounds" (#420) as a percent: 100 (FULL, and while the file is not loaded), the quiet percent or 0.
     */
    public static int drillSoundPercent() {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? LaserDrillMath.clientPercent(DRILL_SOUNDS.get(), DRILL_QUIET.get()) : LaserDrillMath.MAX_VOLUME;
        } catch (RuntimeException e) {
            return LaserDrillMath.MAX_VOLUME;
        }
    }

    /** #500 step 3: the look of your own dome ({@code own}) or other players' domes; NORMAL while the file is not loaded. */
    public static ShieldMath.DomeLook shieldDome(boolean own) {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? (own ? OWN_DOME : OTHER_DOMES).get() : ShieldMath.DomeLook.NORMAL;
        } catch (RuntimeException e) {
            return ShieldMath.DomeLook.NORMAL;
        }
    }

    /** FPS bench only (#591, {@code bench.client.ClientBench}): "Quarry animation" for this run, null to follow the setting. Never saved. */
    public static QuarryFrame.Look benchQuarryFrame;
    /** FPS bench only (#592): true for a step that shows no quarry break particles, to measure their share. Never saved. */
    public static boolean benchNoBreakParticles;

    /** "Quarry animation" (#511 part 3); FULL while the file is not loaded. */
    public static QuarryFrame.Look quarryFrame() {
        if (benchQuarryFrame != null) return benchQuarryFrame;
        try {
            return ConfigFiles.CLIENT.isLoaded() ? QUARRY_FRAME.get() : QuarryFrame.Look.DEFAULT;
        } catch (RuntimeException e) {
            return QuarryFrame.Look.DEFAULT;
        }
    }

    /** "Statue growl" (#377); the default while the file is not loaded. */
    public static boolean statueGrowl() {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? STATUE_GROWL.get() : STATUE_GROWL_DEFAULT;
        } catch (RuntimeException e) {
            return STATUE_GROWL_DEFAULT;
        }
    }

    /** "Moving dashes" (#188); the default while the file is not loaded. */
    public static boolean movingDashes() {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? MOVING_DASHES.get() : MOVING_DASHES_DEFAULT;
        } catch (RuntimeException e) {
            return MOVING_DASHES_DEFAULT;
        }
    }

    /** "Drake gear look" (#180); the default while the file is not loaded (and on a server, which never loads it). */
    public static DrakeLook drakeLook() {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? DRAKE_LOOK.get() : DrakeLook.DEFAULT;
        } catch (RuntimeException e) {
            return DrakeLook.DEFAULT;
        }
    }

    /** "Animated crystals" (#174); the default while the file is not loaded. */
    public static boolean animatedCrystals() {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? ANIMATED_CRYSTALS.get() : ANIMATED_CRYSTALS_DEFAULT;
        } catch (RuntimeException e) {
            return ANIMATED_CRYSTALS_DEFAULT;
        }
    }

    /**
     * FPS bench only (#223, {@code bench.client.ClientBench}): "Animated range" for this run, null to follow the setting.
     * Never saved; it may be under the config's minimum (0 = the far look everywhere).
     */
    public static Integer benchAnimatedRange;

    /** "Animated range" (#223), in blocks; the default while the file is not loaded. */
    public static int animatedRange() {
        if (benchAnimatedRange != null) return benchAnimatedRange;
        try {
            return ConfigFiles.CLIENT.isLoaded() ? ANIMATED_RANGE.get() : ANIMATED_RANGE_DEFAULT;
        } catch (RuntimeException e) {
            return ANIMATED_RANGE_DEFAULT;
        }
    }

    /** FPS bench only (#260, {@code bench.client.ClientBench}): "Batched draws" for this run, null to follow the setting. Never saved. */
    public static Boolean benchBatchedDraws;

    /** "Batched draws" (#260); the default while the file is not loaded. */
    public static boolean batchedDraws() {
        if (benchBatchedDraws != null) return benchBatchedDraws;
        try {
            return ConfigFiles.CLIENT.isLoaded() ? BATCHED_DRAWS.get() : BATCHED_DRAWS_DEFAULT;
        } catch (RuntimeException e) {
            return BATCHED_DRAWS_DEFAULT;
        }
    }

    /** FPS bench only (#359): "GPU steel" / "GPU glass" for this run, null to follow the setting. Never saved. */
    public static Boolean benchGpuSteel, benchGpuGlass;

    /** "GPU steel" (#359); the default while the file is not loaded. */
    public static boolean gpuSteel() {
        if (benchGpuSteel != null) return benchGpuSteel;
        try {
            return ConfigFiles.CLIENT.isLoaded() ? GPU_STEEL.get() : GPU_STEEL_DEFAULT;
        } catch (RuntimeException e) {
            return GPU_STEEL_DEFAULT;
        }
    }

    /** FPS bench only (#431): the Solar Crystal's glass on the card for this run, null to follow {@link #solarGpuGlass}'s rule. */
    public static Boolean benchSolarGlass;

    /**
     * #431 (owner: "go on GPU glass for Solar Crystals"): the Solar Crystal's see-through shell and gems are drawn from
     * GPU buffers ({@code CachedGeo.submit} with glass on the card) whenever "GPU steel" or "GPU glass" is on. "GPU glass"
     * keeps its meaning for every other part. With both off the Solar glass is written every frame, as
     * before, so "GPU steel" off still gives the whole old path to compare.
     */
    public static boolean solarGpuGlass() {
        if (benchSolarGlass != null) return benchSolarGlass;
        return dev.restjack.draconicascension.client.SteelMath.solarGlassOnCard(gpuSteel(), gpuGlass());
    }

    /** FPS bench only (#596): "Kept rings" for this run, null to follow the setting. Never saved. */
    public static Boolean benchCoreKeptRings;

    /** "Kept rings" (#596); the default while the file is not loaded. */
    public static boolean coreKeptRings() {
        if (benchCoreKeptRings != null) return benchCoreKeptRings;
        try {
            return ConfigFiles.CLIENT.isLoaded() ? CORE_KEPT_RINGS.get() : CORE_KEPT_RINGS_DEFAULT;
        } catch (RuntimeException e) {
            return CORE_KEPT_RINGS_DEFAULT;
        }
    }

    /** FPS bench only (#596 follow-up): "GPU shell" for this run, null to follow its rule. Never saved. */
    public static Boolean benchCoreGpuShell;

    /**
     * "GPU shell" (#596 follow-up, on by default): the Compact Energy Core's see-through shell from GPU buffers, one
     * mesh placed by the pose and tinted per core ({@code CachedGeo.submitTinted} with glass on the card). On only with
     * "GPU steel" too ({@link dev.restjack.draconicascension.client.SteelMath#coreShellOnCard}), so "GPU steel" off
     * still gives the whole old path. The default while the file is not loaded.
     */
    public static boolean coreGpuShell() {
        if (benchCoreGpuShell != null) return benchCoreGpuShell;
        boolean on;
        try {
            on = ConfigFiles.CLIENT.isLoaded() ? CORE_GPU_SHELL.get() : CORE_GPU_SHELL_DEFAULT;
        } catch (RuntimeException e) {
            on = CORE_GPU_SHELL_DEFAULT;
        }
        return dev.restjack.draconicascension.client.SteelMath.coreShellOnCard(on, gpuSteel());
    }

    /** "GPU glass" (#359); the default while the file is not loaded. */
    public static boolean gpuGlass() {
        if (benchGpuGlass != null) return benchGpuGlass;
        try {
            return ConfigFiles.CLIENT.isLoaded() ? GPU_GLASS.get() : GPU_GLASS_DEFAULT;
        } catch (RuntimeException e) {
            return GPU_GLASS_DEFAULT;
        }
    }

    /**
     * Screen export only (#196: a "font=" request line), and #409 {@code /da devlook} in a dev run: the font for the
     * shots, null to follow the setting. Never saved.
     */
    public static Boolean exportSmooth;

    /** "Smooth screen text" (#79); the default while the file is not loaded. */
    public static boolean smoothText() {
        if (exportSmooth != null) return exportSmooth;
        try {
            return ConfigFiles.CLIENT.isLoaded() ? SMOOTH_TEXT.get() : SMOOTH_TEXT_DEFAULT;
        } catch (RuntimeException e) {
            return SMOOTH_TEXT_DEFAULT;
        }
    }

    /** The Celestial Manipulator's look; the default while the file is not loaded. */
    public static CelestialLook.Look celestial() {
        try {
            return ConfigFiles.CLIENT.isLoaded() ? CELESTIAL.get() : CelestialLook.DEFAULT;
        } catch (RuntimeException e) {
            return CelestialLook.DEFAULT;
        }
    }
}
