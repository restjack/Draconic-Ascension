package dev.restjack.draconicascension.bench.client;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.GLX;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.bench.BenchPlan;
import dev.restjack.draconicascension.bench.FrameStats;
import dev.restjack.draconicascension.bench.PerfPlan;
import dev.restjack.draconicascension.bench.PerfWorld;
import dev.restjack.draconicascension.deco.DecoCrystal;
import dev.restjack.draconicascension.deco.DecoCrystalBlock;
import dev.restjack.draconicascension.lance.client.LanceBeams;
import dev.restjack.draconicascension.quarry.QuarryFrame;
import net.minecraft.SharedConstants;
import net.minecraft.client.CameraType;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Dev tool (#223): the client FPS bench. Does nothing unless the game starts with the system property
 * {@link BenchPlan#PROPERTY} = true ({@code tools/run_client_bench.py}, or {@code gradlew runClient -Pbench}).
 * <p>
 * At the first title screen it sets a {@link BenchPlan#WIDTH} x {@link BenchPlan#HEIGHT} window, turns vsync off and the
 * frame limit to unlimited, fixes the render distance, FOV and the inactivity limit (the AFK cap would hold the game at
 * 30 FPS after a minute), makes a new superflat creative world ({@link BenchPlan#WORLD}, made again each run), holds the
 * player still in the air and runs each {@link BenchPlan#steps() step}: place the step's crystals ({@link BenchPlan#layout}),
 * wait until the client has them, warm up, then record every frame's time. It writes
 * {@code bench/bench-<date>.json} in the game folder, puts the player's options back as they were, and quits.
 * The window stays visible: a hidden window is throttled. The far-look step sets "Animated range" to 0 for this run
 * only ({@link LookConfig#benchAnimatedRange}); the config file is never changed.
 * <p>
 * #382: with {@link PerfPlan#PROPERTY} set ({@code -Pbench_perf=<kinds>}) the steps are {@link PerfPlan} kinds instead
 * of crystals: each clears the last kind, builds 200 of its own ({@link PerfWorld}, bound to the bench player where the
 * kind asks), and is measured the same way. The lance kind holds 200 Chaos Lance beams instead of placing blocks.
 */
public final class ClientBench {
    private enum Phase { OFF, START, LOADING, PLACE, WARMUP, RECORD, SHOT_WIDE, SHOT_CLOSE, DONE }

    /** #359: the shot run ({@link BenchPlan#SHOTS_PROPERTY}): side-by-side shots of the switches instead of measured steps. */
    private static boolean shots;
    /** Frames since the current shot phase began; the close camera is on while true. */
    private static int shotFrames;
    private static boolean close;
    private static final JsonArray SHOTS = new JsonArray();
    /** Shot run: seconds to wait after the blocks are seen (chunk meshes and block entities settle), and frames per shot phase. */
    private static final int SHOT_SETTLE_SECONDS = 4, SHOT_FRAMES = 20;

    private static Phase phase = Phase.OFF;
    private static List<BenchPlan.Step> steps;
    /** The current step's spots ({@link BenchPlan#spots}): a crystal, or null for air. */
    private static List<BenchPlan.Crystal> spots = List.of();
    private static int step = -1;
    private static long phaseStart, lastFrame;
    private static boolean placeConfirmed;
    private static double[] frames = new double[4096];
    private static int frameCount;
    /** Top face of the ground at (0, 0), found on the server once the world is there; MIN_VALUE until then. */
    private static volatile int ground = Integer.MIN_VALUE;
    private static Saved saved;
    private static final JsonArray RESULTS = new JsonArray();
    private static int ticksInWorld;
    /** #382: the per-kind run's kinds (null in the crystal bench), the kind built last, and the lance beams to hold. */
    private static List<PerfPlan.Kind> perfKinds;
    private static PerfPlan.Kind lastKind;
    private static List<double[]> beams = List.of();

    private ClientBench() {}

    /** True when this run is a bench run. */
    public static boolean requested() {
        return Boolean.getBoolean(BenchPlan.PROPERTY);
    }

    public static void register() {
        if (!requested()) return; // normal play: no listeners at all
        NeoForge.EVENT_BUS.addListener(ClientBench::onInit);
        NeoForge.EVENT_BUS.addListener(ClientBench::onTick);
        NeoForge.EVENT_BUS.addListener(ClientBench::onFrame);
        NeoForge.EVENT_BUS.addListener(ClientBench::onOpaqueBlocks);
    }

    /** The player's options the bench changes, to put back at the end. */
    private record Saved(boolean vsync, int maxFps, int renderDistance, int fov, double fovEffect, InactivityFpsLimit inactivity,
                         boolean pauseOnLostFocus, boolean bob, CameraType camera, boolean fullscreen, CloudStatus clouds) {
        static Saved of(Minecraft mc) {
            Options o = mc.options;
            return new Saved(o.enableVsync().get(), o.framerateLimit().get(), o.renderDistance().get(), o.fov().get(),
                    o.fovEffectScale().get(), o.inactivityFpsLimit().get(), o.pauseOnLostFocus, o.bobView().get(),
                    o.getCameraType(), mc.getWindow().isFullscreen(), o.cloudStatus().get());
        }

        void restore(Minecraft mc) {
            Options o = mc.options;
            o.enableVsync().set(vsync);
            o.framerateLimit().set(maxFps);
            o.renderDistance().set(renderDistance);
            o.fov().set(fov);
            o.fovEffectScale().set(fovEffect);
            o.inactivityFpsLimit().set(inactivity);
            o.pauseOnLostFocus = pauseOnLostFocus;
            o.bobView().set(bob);
            o.setCameraType(camera);
            o.cloudStatus().set(clouds);
            o.hideGui = false;
            o.save();
        }
    }

    /** The first title screen: start on the next client tick (not inside the screen's own init). */
    private static void onInit(ScreenEvent.Init.Post event) {
        if (phase == Phase.OFF && event.getScreen() instanceof TitleScreen) phase = Phase.START;
    }

    /** Window and options for the bench, then a new superflat world. */
    private static void start(Minecraft mc, TitleScreen title) {
        shots = Boolean.getBoolean(BenchPlan.SHOTS_PROPERTY);
        steps = shots ? BenchPlan.shotSteps() : BenchPlan.steps();
        if (shots) dev.restjack.draconicascension.ui.ScreenClock.fix(true); // #359: every crystal stands still, so two shots differ only by the switch
        try {
            saved = Saved.of(mc);
            if (saved.fullscreen) mc.getWindow().toggleFullScreen();
            mc.getWindow().setWindowed(BenchPlan.WIDTH, BenchPlan.HEIGHT);
            Options o = mc.options;
            o.enableVsync().set(false);
            o.framerateLimit().set(Options.UNLIMITED_FRAMERATE_CUTOFF);
            o.renderDistance().set(BenchPlan.RENDER_DISTANCE);
            o.fov().set(BenchPlan.FOV);
            o.fovEffectScale().set(0.0);
            o.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
            o.pauseOnLostFocus = false;
            o.bobView().set(false);
            o.setCameraType(CameraType.FIRST_PERSON);
            if (shots) o.cloudStatus().set(CloudStatus.OFF); // #376: clouds drift with the game time; the shot run hides them
            String perf = System.getProperty(PerfPlan.PROPERTY);
            if (!shots && perf != null) { // #382: the per-kind steps
                perfKinds = PerfPlan.select(perf, false);
                steps = perfKinds.stream().map(k -> new BenchPlan.Step(k.name(), 0, null, null)).toList();
            }
            DraconicAscension.LOG.info("FPS bench: making the world {}", BenchPlan.WORLD);
            phase = Phase.LOADING;
            makeFlatWorld(mc, title, BenchPlan.WORLD, 223L);
        } catch (Exception e) {
            DraconicAscension.LOG.error("FPS bench failed to start", e);
            finish(mc);
        }
    }

    /**
     * A new superflat creative world (peaceful, no structures), deleted first if it is there; the game loads it next.
     * Shared by the bench and the smoke run (#384, {@link ClientSmoke}).
     */
    static void makeFlatWorld(Minecraft mc, Screen back, String name, long seed) throws java.io.IOException {
        if (mc.getLevelSource().levelExists(name)) {
            try (var access = mc.getLevelSource().createAccess(name)) {
                access.deleteLevel();
            }
        }
        LevelSettings settings = new LevelSettings(name, GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true, WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(name, settings, new WorldOptions(seed, false, false),
                WorldPresets::createFlatWorldDimensions, back);
    }

    private static void onTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (phase == Phase.OFF || phase == Phase.DONE) return;
        if (phase == Phase.START) {
            if (ClientSmoke.busy()) return; // #384: the smoke run goes first, then the bench starts from the title screen
            if (mc.screen instanceof TitleScreen title) start(mc, title);
            return;
        }
        if (mc.player == null || mc.level == null) return;
        if (phase == Phase.LOADING) {
            if (mc.screen != null || ++ticksInWorld < 20) return;
            IntegratedServer server = mc.getSingleplayerServer();
            if (server == null) {
                DraconicAscension.LOG.error("FPS bench: no local server");
                finish(mc);
                return;
            }
            server.execute(() -> setUpWorld(server));
            phase = Phase.PLACE;
            step = -1;
        }
        if (ground == Integer.MIN_VALUE) return;
        hold(mc);
        if (!beams.isEmpty()) LanceBeams.benchHold(beams); // #382: fired again as the last ones fade
        if (phase == Phase.PLACE) {
            long now = System.nanoTime();
            if (step < 0) nextStep(mc);
            else if (placed(mc) || seconds(now) > BenchPlan.PLACE_TIMEOUT_SECONDS) {
                placeConfirmed = placed(mc);
                if (!placeConfirmed) DraconicAscension.LOG.warn("FPS bench: the client did not see every block of {} in time", steps.get(step).name());
                phase = Phase.WARMUP;
                phaseStart = now;
            }
        }
    }

    /** Server thread: still time and weather, no mobs, then the ground height at (0, 0). */
    private static void setUpWorld(IntegratedServer server) {
        ServerLevel level = server.overworld();
        GameRules rules = level.getGameRules();
        rules.set(GameRules.ADVANCE_TIME, false, server);
        rules.set(GameRules.ADVANCE_WEATHER, false, server);
        rules.set(GameRules.SPAWN_MOBS, false, server);
        try {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "time set noon");
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack().withSuppressedOutput(), "weather clear");
        } catch (RuntimeException e) {
            DraconicAscension.LOG.warn("FPS bench: could not set the time or weather", e);
        }
        ground = level.getHeight(Heightmap.Types.WORLD_SURFACE, 0, 0);
    }

    /** The player stays in the air at the bench's camera, flying, the screen clear and the HUD hidden. */
    private static void hold(Minecraft mc) {
        var p = mc.player;
        if (!p.getAbilities().flying) {
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
        }
        double eye = p.getEyeHeight();
        if (close) p.snapTo(BenchPlan.CLOSE_EYE[0], ground + BenchPlan.CLOSE_EYE[1] - eye, BenchPlan.CLOSE_EYE[2], BenchPlan.YAW, BenchPlan.CLOSE_PITCH);
        else p.snapTo(0.5, ground + BenchPlan.EYE_HEIGHT - eye, 0.5, BenchPlan.YAW, BenchPlan.PITCH);
        p.setDeltaMovement(Vec3.ZERO);
        p.setYHeadRot(BenchPlan.YAW);
        mc.options.hideGui = true;
        if (mc.screen != null) mc.setScreen(null); // a pause menu or chat would sit over the crystals
    }

    private static void nextStep(Minecraft mc) {
        step++;
        LookConfig.benchAnimatedRange = null;
        LookConfig.benchBatchedDraws = null;
        LookConfig.benchGpuSteel = null;
        LookConfig.benchGpuGlass = null;
        LookConfig.benchSolarGlass = null;
        LookConfig.benchQuarryFrame = null; // #591
        LookConfig.benchNoBreakParticles = false; // #592
        LookConfig.benchCoreGpuShell = null; // #596
        close = false;
        if (step >= steps.size()) {
            finish(mc);
            return;
        }
        BenchPlan.Step s = steps.get(step);
        if (perfKinds != null) {
            perfStep(mc, perfKinds.get(step));
            return;
        }
        LookConfig.benchAnimatedRange = s.animatedRange();
        LookConfig.benchBatchedDraws = s.batchedDraws();
        LookConfig.benchGpuSteel = s.gpuSteel();
        LookConfig.benchGpuGlass = s.gpuGlass();
        LookConfig.benchSolarGlass = s.solarGlass(); // #431
        List<BenchPlan.Crystal> place = BenchPlan.spots(s), layout = BenchPlan.layout(BenchPlan.MAX_CRYSTALS);
        spots = place;
        DraconicAscension.LOG.info("FPS bench: step {} of {}, {} ({} crystals, {}, animated range {}, batched draws {}, GPU steel {}, GPU glass {})",
                step + 1, steps.size(), s.name(), BenchPlan.crystals(s).size(), s.mix(), LookConfig.animatedRange(), LookConfig.batchedDraws(),
                LookConfig.gpuSteel(), LookConfig.gpuGlass());
        IntegratedServer server = mc.getSingleplayerServer();
        int y = ground;
        server.execute(() -> {
            ServerLevel level = server.overworld();
            for (int i = 0; i < place.size(); i++) {
                BenchPlan.Crystal c = place.get(i), spot = layout.get(i);
                level.setBlock(new BlockPos(spot.x(), y, spot.z()), c != null ? state(c) : Blocks.AIR.defaultBlockState(), 3);
            }
        });
        phase = Phase.PLACE;
        phaseStart = System.nanoTime();
    }

    /** #382: clears the last kind and builds this one on the local server; the lance kind holds beams instead. */
    private static void perfStep(Minecraft mc, PerfPlan.Kind k) {
        PerfPlan.Kind prev = lastKind;
        lastKind = k;
        BlockPos origin = new BlockPos(0, ground, 0);
        LanceBeams.clear();
        beams = k.work() == PerfPlan.Work.LANCE_BEAMS ? lanceBeams(k) : List.of();
        DraconicAscension.LOG.info("FPS bench: step {} of {}, kind {} ({} units, {} blocks): {}", step + 1, steps.size(), k.name(), k.count(),
                PerfPlan.layout(k).size(), k.what());
        // #591: the working quarries' swarm look for this kind only (the config file is never changed)
        LookConfig.benchQuarryFrame = k.work().quarries() ? QuarryFrame.Look.valueOf(k.work().quarryLook()) : null;
        LookConfig.benchNoBreakParticles = !k.work().breakParticles(); // #592
        LookConfig.benchCoreGpuShell = PerfPlan.gpuShell(k) ? Boolean.TRUE : null; // #596: the core's GPU shell for this kind only
        IntegratedServer server = mc.getSingleplayerServer();
        UUID id = mc.player.getUUID();
        server.execute(() -> {
            ServerLevel level = server.overworld();
            if (prev != null) PerfWorld.clear(level, prev, origin);
            int failed = PerfWorld.place(level, k, origin);
            var p = server.getPlayerList().getPlayer(id);
            if (p != null) PerfWorld.bind(level, k, origin, p);
            if (failed > 0) DraconicAscension.LOG.warn("FPS bench: {} of {}'s setblock lines failed", failed, k.name());
            if (k.work().quarries()) DraconicAscension.LOG.info("FPS bench: {} of {} quarries at work", PerfWorld.work(level, k, origin), k.count());
            if (k.work() == PerfPlan.Work.DE) DraconicAscension.LOG.info("FPS bench: {} of {} Draconic units set up", PerfWorld.work(level, k, origin), k.count()); // #518
        });
        phase = Phase.PLACE;
        phaseStart = System.nanoTime();
    }

    /** #382: one lance beam per unit spot, straight up 12 blocks from the ground, the tier turning. */
    private static List<double[]> lanceBeams(PerfPlan.Kind k) {
        List<double[]> out = new ArrayList<>();
        List<int[]> spots = PerfPlan.positions(k.spacing(), k.count());
        for (int i = 0; i < spots.size(); i++) {
            double x = spots.get(i)[0] + 0.5, z = spots.get(i)[1] + 0.5;
            out.add(new double[]{x, ground + 0.5, z, x, ground + 12.5, z, i % 4});
        }
        return out;
    }

    /** The block state for a crystal: Rift, Field and Solar by tier; Decorative in the tier colour, every other one Animated (#361), the rest Still. */
    private static BlockState state(BenchPlan.Crystal c) {
        Identifier id = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, c.blockId());
        Block block = BuiltInRegistries.BLOCK.getValue(id);
        BlockState st = block.defaultBlockState();
        if (c.kind() == BenchPlan.Kind.DECORATIVE && st.hasProperty(DecoCrystalBlock.MOTION)) {
            st = st.setValue(DecoCrystalBlock.TIER, DecoCrystal.Tier.values()[c.tier()])
                    .setValue(DecoCrystalBlock.MOTION, c.spins() ? DecoCrystal.Motion.SPIN : DecoCrystal.Motion.STILL);
        }
        return st;
    }

    /** True when the client's world has this step's blocks: the step's crystal on each spot that has one, air on the rest. */
    private static boolean placed(Minecraft mc) {
        if (perfKinds != null) { // #382: every block of the kind where it belongs
            PerfPlan.Kind k = perfKinds.get(step);
            return PerfWorld.present(mc.level, k, new BlockPos(0, ground, 0)) == PerfPlan.layout(k).size();
        }
        List<BenchPlan.Crystal> layout = BenchPlan.layout(BenchPlan.MAX_CRYSTALS);
        for (int i = 0; i < spots.size(); i++) {
            BenchPlan.Crystal c = spots.get(i), spot = layout.get(i);
            BlockState st = mc.level.getBlockState(new BlockPos(spot.x(), ground, spot.z()));
            if (c == null ? !st.isAir() : !same(st, state(c))) return false;
        }
        return true;
    }

    /** The same block, and for a Decorative crystal the same look (a step may only turn Still crystals Animated). */
    private static boolean same(BlockState a, BlockState b) {
        return a.getBlock() == b.getBlock() && (!b.hasProperty(DecoCrystalBlock.MOTION) || a.getValue(DecoCrystalBlock.MOTION) == b.getValue(DecoCrystalBlock.MOTION));
    }

    private static double seconds(long now) {
        return (now - phaseStart) / 1e9;
    }

    /**
     * #376 shot run: vanilla's {@code GameTime} shader uniform (what turns the End-portal starfield in the Rift crystal's
     * portal disc) comes from the level's game time, which runs on even with daylight stopped. Before the block entities
     * draw, write the uniform again from {@link dev.restjack.draconicascension.ui.ScreenClock}, so every shot has the
     * same starfield. Only in the shot run; normal play and the measured bench never get here.
     */
    private static void onOpaqueBlocks(RenderLevelStageEvent.AfterOpaqueBlocks event) {
        if (!shots || !dev.restjack.draconicascension.ui.ScreenClock.fixed()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long t = dev.restjack.draconicascension.ui.ScreenClock.ticks(mc.level.getGameTime());
        Options o = mc.options;
        mc.gameRenderer.getGlobalSettingsUniform().update(mc.getWindow().getWidth(), mc.getWindow().getHeight(), o.glintStrength().get(), t,
                DeltaTracker.ZERO, o.getMenuBackgroundBlurriness(), mc.gameRenderer.getMainCamera().position(),
                o.textureFiltering().get() == net.minecraft.client.TextureFilteringMethod.RGSS);
        shaderTime = dev.restjack.draconicascension.ui.ScreenClock.shaderTime(t, 0F);
    }

    /** #376: the starfield's shader time the last shot frame used (the same in every shot). */
    private static float shaderTime = Float.NaN;

    /** Every frame: its time while recording; the warm-up and record clocks. */
    private static void onFrame(RenderFrameEvent.Post event) {
        long now = System.nanoTime();
        long last = lastFrame;
        lastFrame = now;
        if (shots) {
            shotFrame(Minecraft.getInstance(), now);
            return;
        }
        if (phase == Phase.WARMUP && seconds(now) >= BenchPlan.WARMUP_SECONDS) {
            phase = Phase.RECORD;
            phaseStart = now;
            frameCount = 0;
            return;
        }
        if (phase != Phase.RECORD) return;
        if (last > 0) {
            if (frameCount == frames.length) frames = Arrays.copyOf(frames, frames.length * 2);
            frames[frameCount++] = (now - last) / 1e6;
        }
        if (seconds(now) >= BenchPlan.RECORD_SECONDS) {
            record(Minecraft.getInstance());
            nextStep(Minecraft.getInstance());
        }
    }

    /**
     * #359 shot run: after the blocks settle, the bench camera's shot (with the old-against-new vertex check on its
     * frame), then the close camera's shot, then the next step. Each shot is taken a few frames into its phase, so the
     * camera move and the check's frame are done.
     */
    private static void shotFrame(Minecraft mc, long now) {
        if (phase == Phase.WARMUP && seconds(now) >= SHOT_SETTLE_SECONDS) {
            phase = Phase.SHOT_WIDE;
            shotFrames = 0;
            return;
        }
        if (phase != Phase.SHOT_WIDE && phase != Phase.SHOT_CLOSE) return;
        shotFrames++;
        if (phase == Phase.SHOT_WIDE && shotFrames == SHOT_FRAMES - 2) dev.restjack.draconicascension.client.SteelDraw.requestCheck();
        if (phase == Phase.SHOT_CLOSE && shotFrames == SHOT_FRAMES * 3) { // the shot's file is written off thread: give it time
            nextStep(mc);
            return;
        }
        if (shotFrames != SHOT_FRAMES) return;
        BenchPlan.Step s = steps.get(step);
        String file = s.name() + (phase == Phase.SHOT_WIDE ? "_wide" : "_close") + ".png";
        net.minecraft.client.Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(), 1, msg -> {});
        DraconicAscension.LOG.info("FPS bench: shot {}", file);
        if (phase == Phase.SHOT_WIDE) {
            JsonObject o = new JsonObject();
            o.addProperty("name", s.name());
            o.addProperty("crystals", BenchPlan.crystals(s).size());
            o.addProperty("animatedRange", LookConfig.animatedRange());
            o.addProperty("gpuSteel", LookConfig.gpuSteel());
            o.addProperty("gpuGlass", LookConfig.gpuGlass());
            o.addProperty("solarGlass", LookConfig.solarGpuGlass()); // #431
            o.addProperty("check", String.valueOf(dev.restjack.draconicascension.client.SteelDraw.lastCheck));
            o.addProperty("blocksSeen", placeConfirmed);
            o.addProperty("shaderTime", shaderTime);
            SHOTS.add(o);
            dev.restjack.draconicascension.client.SteelDraw.lastCheck = null;
            close = true;
            hold(mc);
            phase = Phase.SHOT_CLOSE;
            shotFrames = 0;
        }
    }

    private static void record(Minecraft mc) {
        BenchPlan.Step s = steps.get(step);
        FrameStats f = FrameStats.of(frames, frameCount);
        JsonObject o = new JsonObject();
        o.addProperty("name", s.name());
        if (perfKinds != null) { // #382
            PerfPlan.Kind k = perfKinds.get(step);
            o.addProperty("kind", k.name());
            o.addProperty("what", k.what());
            o.addProperty("units", k.count());
            o.addProperty("blocks", PerfPlan.layout(k).size());
        }
        List<BenchPlan.Crystal> placed = BenchPlan.crystals(s);
        o.addProperty("crystals", placed.size());
        o.addProperty("mix", s.mix().name().toLowerCase());
        JsonObject kinds = new JsonObject();
        for (BenchPlan.Kind k : BenchPlan.Kind.values()) kinds.addProperty(k.name().toLowerCase(), 0);
        int spinning = 0;
        for (BenchPlan.Crystal c : placed) {
            String k = c.kind().name().toLowerCase();
            kinds.addProperty(k, kinds.get(k).getAsInt() + 1);
            if (c.spins()) spinning++;
        }
        o.add("kinds", kinds);
        o.addProperty("decorativeSpinning", spinning);
        o.addProperty("decorativeStill", kinds.get("decorative").getAsInt() - spinning); // #365: in the chunk mesh
        o.addProperty("avgFps", round(f.avgFps()));
        o.addProperty("low1Fps", round(f.low1Fps()));
        o.addProperty("medianMs", round(f.medianMs()));
        o.addProperty("p99Ms", round(f.p99Ms()));
        o.addProperty("maxMs", round(f.maxMs()));
        o.addProperty("frames", f.frames());
        o.addProperty("seconds", round(f.seconds()));
        JsonObject set = new JsonObject();
        set.addProperty("animatedRange", LookConfig.animatedRange());
        set.addProperty("animatedRangeFrom", s.animatedRange() == null ? "config" : "bench (this run only)");
        set.addProperty("animatedCrystals", LookConfig.animatedCrystals());
        set.addProperty("batchedDraws", LookConfig.batchedDraws());
        set.addProperty("batchedDrawsFrom", s.batchedDraws() == null ? "config" : "bench (this run only)");
        set.addProperty("gpuSteel", LookConfig.gpuSteel()); // #359
        set.addProperty("gpuSteelFrom", s.gpuSteel() == null ? "config" : "bench (this run only)");
        set.addProperty("gpuGlass", LookConfig.gpuGlass());
        set.addProperty("gpuGlassFrom", s.gpuGlass() == null ? "config" : "bench (this run only)");
        set.addProperty("solarGlass", LookConfig.solarGpuGlass()); // #431
        set.addProperty("solarGlassFrom", s.solarGlass() == null ? "rule (GPU steel or GPU glass)" : "bench (this run only)");
        set.addProperty("vsync", mc.options.enableVsync().get());
        set.addProperty("maxFps", mc.options.framerateLimit().get() >= Options.UNLIMITED_FRAMERATE_CUTOFF ? "unlimited" : String.valueOf(mc.options.framerateLimit().get()));
        set.addProperty("renderDistance", mc.options.renderDistance().get());
        set.addProperty("fov", mc.options.fov().get());
        set.addProperty("warmupSeconds", BenchPlan.WARMUP_SECONDS);
        set.addProperty("recordSeconds", BenchPlan.RECORD_SECONDS);
        set.addProperty("blocksSeen", placeConfirmed);
        set.addProperty("quarryAnimation", LookConfig.quarryFrame().name()); // #591
        set.addProperty("quarryAnimationFrom", LookConfig.benchQuarryFrame == null ? "config" : "bench (this run only)");
        set.addProperty("quarryBreakParticles", !LookConfig.benchNoBreakParticles); // #592
        set.addProperty("coreGpuShell", LookConfig.coreGpuShell()); // #596
        set.addProperty("coreGpuShellFrom", LookConfig.benchCoreGpuShell == null ? "config" : "bench (this run only)");
        o.add("settings", set);
        RESULTS.add(o);
        DraconicAscension.LOG.info("FPS bench: {} avg {} FPS, 1% low {} FPS, median {} ms, p99 {} ms ({} frames)", s.name(),
                round(f.avgFps()), round(f.low1Fps()), round(f.medianMs()), round(f.p99Ms()), f.frames());
    }

    private static double round(double v) {
        return Math.round(v * 100) / 100.0;
    }

    private static String modVersion(String id) {
        return ModList.get().getModContainerById(id).map(c -> c.getModInfo().getVersion().toString()).orElse("");
    }

    private static JsonObject top(Minecraft mc) {
        JsonObject o = new JsonObject();
        o.addProperty("tool", "draconicascension client FPS bench (#223)");
        o.addProperty("format", 1);
        o.addProperty("date", LocalDateTime.now().withNano(0).toString());
        o.addProperty("minecraft", SharedConstants.getCurrentVersion().name());
        o.addProperty("neoforge", modVersion("neoforge"));
        o.addProperty("mod", modVersion(DraconicAscension.MODID));
        o.addProperty("draconicEvolution", modVersion("draconicevolution"));
        o.addProperty("commit", System.getProperty(BenchPlan.COMMIT_PROPERTY, ""));
        JsonObject gpu = new JsonObject();
        try {
            var d = RenderSystem.getDevice();
            gpu.addProperty("renderer", d.getRenderer());
            gpu.addProperty("vendor", d.getVendor());
            gpu.addProperty("version", d.getVersion());
            gpu.addProperty("backend", d.getBackendName());
        } catch (RuntimeException e) {
            gpu.addProperty("error", String.valueOf(e.getMessage()));
        }
        o.add("gpu", gpu);
        try {
            o.addProperty("cpu", GLX._getCpuInfo());
        } catch (RuntimeException e) {
            o.addProperty("cpu", "");
        }
        o.addProperty("java", System.getProperty("java.version"));
        JsonObject win = new JsonObject();
        win.addProperty("width", mc.getWindow().getWidth());
        win.addProperty("height", mc.getWindow().getHeight());
        o.add("window", win);
        JsonObject cam = new JsonObject();
        cam.addProperty("eyeHeight", BenchPlan.EYE_HEIGHT);
        cam.addProperty("yaw", BenchPlan.YAW);
        cam.addProperty("pitch", BenchPlan.PITCH);
        cam.addProperty("ringCenterZ", BenchPlan.CENTER_Z);
        o.add("camera", cam);
        o.addProperty("perf", perfKinds != null); // #382: the per-kind steps
        o.add("steps", RESULTS);
        return o;
    }

    /** Writes the results (if any step ran), puts the options back and quits. */
    private static void finish(Minecraft mc) {
        if (phase == Phase.DONE) return;
        phase = Phase.DONE;
        LookConfig.benchAnimatedRange = null;
        LookConfig.benchBatchedDraws = null;
        LookConfig.benchGpuSteel = null;
        LookConfig.benchGpuGlass = null;
        LookConfig.benchSolarGlass = null;
        LookConfig.benchCoreGpuShell = null; // #596
        beams = List.of();
        LanceBeams.clear();
        if (shots) {
            dev.restjack.draconicascension.ui.ScreenClock.fix(false);
            try {
                Path dir = mc.gameDirectory.toPath().resolve("bench");
                Files.createDirectories(dir);
                Path out = dir.resolve("shots-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".json");
                JsonObject top = top(mc);
                top.remove("steps");
                top.add("shots", SHOTS);
                top.addProperty("complete", SHOTS.size() == steps.size());
                Files.writeString(out, new GsonBuilder().setPrettyPrinting().create().toJson(top));
                DraconicAscension.LOG.info("FPS bench: wrote {}", out);
            } catch (Exception e) {
                DraconicAscension.LOG.error("FPS bench: could not write the shot list", e);
            }
        }
        if (!shots) try {
            Path dir = mc.gameDirectory.toPath().resolve("bench");
            Files.createDirectories(dir);
            Path out = dir.resolve("bench-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".json");
            JsonObject top = top(mc);
            top.addProperty("complete", RESULTS.size() == steps.size());
            Files.writeString(out, new GsonBuilder().setPrettyPrinting().create().toJson(top));
            DraconicAscension.LOG.info("FPS bench: wrote {}", out);
        } catch (Exception e) {
            DraconicAscension.LOG.error("FPS bench: could not write the results", e);
        }
        try {
            if (saved != null) saved.restore(mc);
        } catch (RuntimeException e) {
            DraconicAscension.LOG.error("FPS bench: could not put the options back", e);
        }
        DraconicAscension.LOG.info("FPS bench: done, quitting");
        mc.stop();
    }
}
