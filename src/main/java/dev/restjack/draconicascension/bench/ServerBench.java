package dev.restjack.draconicascension.bench;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.quarry.QuarryTile;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * Dev tool (#382): the dedicated-server tick check. Does nothing unless the server starts with the system property
 * {@link PerfPlan#SERVER_PROPERTY} ({@code gradlew runServer -Pserver_bench=<kinds>}; tools/run_server_bench.py sets up
 * a flat world for it). Once the server is up it stops the empty-server pause, time, weather, mobs and autosave,
 * force-loads the bench area, then per {@link PerfPlan.Kind}: clears the last kind, builds this one
 * ({@link PerfWorld}), binds it (a fake player owns the channel and the Weave), waits {@link PerfPlan#SERVER_WARMUP_TICKS},
 * and records the time of each server tick for {@link PerfPlan#SERVER_RECORD_TICKS} (MSPT: the tick's own work, from
 * NeoForge's tick start to its end, without the wait for the next tick). It writes {@code bench/server-<date>.json}
 * in the server folder and stops the server. No player needs to join.
 * <p>
 * #611, the working-quarry kinds: before the warm-up, the start step waits (at most {@link QuarryCheck#START_LIMIT_TICKS})
 * until every quarry has been seen at work once ({@link BenchQuarries#step}); a quarry's controller only ticks once its
 * chunk's entities have loaded, off the server thread. One never seen fails the run ("quarry X never started"), with no
 * numbers. The blocks each quarry did in the recording are counted, and a kind breaking {@link QuarryCheck#RULE} is
 * marked INVALID in its log line and the file.
 */
public final class ServerBench {
    private ServerBench() {}

    private enum Phase { OFF, PLACE, START, WARMUP, RECORD, DONE }

    private static Phase phase = Phase.OFF;
    private static List<PerfPlan.Kind> kinds;
    private static int index = -1, ticks, placedOk;
    /** #591: units at work after {@link PerfWorld#work} (the working quarries; 0 for the other kinds). */
    private static int working;
    /** False when a chunk of the kind's box would not tick block entities (then the numbers mean nothing). */
    private static boolean ticking;
    private static long tickStart;
    private static long[] times;
    /** #592: per recorded tick, the working quarries that began a new piece and the end-of-piece sweeps run ({@link TickMarks}). */
    private static int[] pieces, sweeps;
    /** #592: the working quarries' controllers, and their piece and sweep count at the last tick. */
    private static QuarryTile[] quarries = new QuarryTile[0];
    private static int[] lastPiece, lastSweeps, nowPiece, nowSweeps;
    /** #611: the working quarries' start step, the ticks it waited, and each quarry's blocks when the recording began. */
    private static QuarryCheck.Start start;
    private static int startTicks;
    private static long[] blocksAtStart;
    private static BlockPos origin;
    private static FakePlayer player;
    private static final JsonArray RESULTS = new JsonArray();
    /** #611: false once a kind was marked INVALID. */
    private static boolean allValid = true;

    public static boolean requested() {
        return System.getProperty(PerfPlan.SERVER_PROPERTY) != null;
    }

    public static void register() {
        if (!requested()) return; // normal play: no listeners at all
        NeoForge.EVENT_BUS.addListener(ServerBench::onStarted);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Pre e) -> tickStart = System.nanoTime());
        NeoForge.EVENT_BUS.addListener(ServerBench::onTick);
    }

    private static void command(MinecraftServer server, String line) {
        try {
            server.getCommands().getDispatcher().execute(line, server.createCommandSourceStack().withSuppressedOutput());
        } catch (Exception e) {
            DraconicAscension.LOG.warn("Server bench: {} failed: {}", line, e.getMessage());
        }
    }

    private static void onStarted(ServerStartedEvent e) {
        MinecraftServer server = e.getServer();
        try {
            kinds = PerfPlan.select(System.getProperty(PerfPlan.SERVER_PROPERTY), true);
        } catch (IllegalArgumentException ex) {
            DraconicAscension.LOG.error("Server bench failed: {}", ex.getMessage());
            server.halt(false);
            return;
        }
        if (server instanceof DedicatedServer d) d.setPauseWhenEmptySeconds(0); // an empty server would stop ticking after a minute
        ServerLevel level = server.overworld();
        GameRules rules = level.getGameRules();
        rules.set(GameRules.ADVANCE_TIME, false, server);
        rules.set(GameRules.ADVANCE_WEATHER, false, server);
        rules.set(GameRules.SPAWN_MOBS, false, server);
        command(server, "time set noon");
        command(server, "weather clear");
        command(server, "save-off"); // no autosave spike in a recording
        int[] b = PerfPlan.allBox();
        int x0 = PerfPlan.SERVER_ORIGIN_X, z0 = PerfPlan.SERVER_ORIGIN_Z;
        for (int cx = (x0 + b[0] - 16) >> 4; cx <= (x0 + b[3] + 16) >> 4; cx++)
            for (int cz = (z0 + b[2] - 16) >> 4; cz <= (z0 + b[5] + 16) >> 4; cz++) level.setChunkForced(cx, cz, true);
        origin = new BlockPos(x0, level.getHeight(Heightmap.Types.WORLD_SURFACE, x0, z0), z0);
        player = new FakePlayer(level, new GameProfile(UUID.nameUUIDFromBytes("da-server-bench".getBytes()), "da-bench"));
        DraconicAscension.LOG.info("Server bench: {} kinds, ground at y {}", kinds.size(), origin.getY());
        phase = Phase.PLACE;
    }

    private static void onTick(ServerTickEvent.Post e) {
        if (phase == Phase.OFF || phase == Phase.DONE) return;
        MinecraftServer server = e.getServer();
        ServerLevel level = server.overworld();
        switch (phase) {
            case PLACE -> {
                if (index >= 0) PerfWorld.clear(level, kinds.get(index), origin);
                if (++index >= kinds.size()) {
                    finish(server);
                    return;
                }
                PerfPlan.Kind k = kinds.get(index);
                int failed = PerfWorld.place(level, k, origin);
                PerfWorld.bind(level, k, origin, player);
                working = PerfWorld.work(level, k, origin); // #591: the working quarries' jobs
                placedOk = PerfWorld.present(level, k, origin);
                DraconicAscension.LOG.info("Server bench: kind {} of {}, {} ({} blocks, {} in place, {} lines failed)", index + 1, kinds.size(),
                        k.name(), PerfPlan.layout(k).size(), placedOk, failed);
                start = null;
                startTicks = 0;
                if (k.work().quarries()) { // #611: first every quarry seen at work
                    start = new QuarryCheck.Start(PerfPlan.QUARRY_JOBS.size(), QuarryCheck.START_LIMIT_TICKS);
                    phase = Phase.START;
                    ticks = 0;
                } else warmup();
            }
            case START -> {
                PerfPlan.Kind k = kinds.get(index);
                if (BenchQuarries.step(level, origin, start, ++ticks)) {
                    startTicks = ticks;
                    DraconicAscension.LOG.info("Server bench: {}: every quarry at work after {} ticks (first seen at work on ticks {})", k.name(), ticks,
                            Arrays.toString(start.seenTicks()));
                    warmup();
                } else if (start.timedOut(ticks)) {
                    DraconicAscension.LOG.error("Server bench failed: {}: {} within {} ticks; no numbers written", k.name(),
                            BenchQuarries.neverStarted(level, origin, start), QuarryCheck.START_LIMIT_TICKS);
                    phase = Phase.DONE;
                    server.halt(false);
                }
            }
            case WARMUP -> {
                if (++ticks >= PerfPlan.SERVER_WARMUP_TICKS) {
                    phase = Phase.RECORD;
                    ticks = 0;
                    ticking = ticking(level, kinds.get(index)); // #611: as the recording begins, not right after the build
                    blocksAtStart = start != null ? BenchQuarries.blocks(level, origin) : null;
                    times = new long[PerfPlan.SERVER_RECORD_TICKS];
                    pieces = new int[times.length];
                    sweeps = new int[times.length];
                    quarries = quarries(level, kinds.get(index));
                    lastPiece = new int[quarries.length];
                    lastSweeps = new int[quarries.length];
                    nowPiece = new int[quarries.length];
                    nowSweeps = new int[quarries.length];
                    marks(lastPiece, lastSweeps);
                }
            }
            case RECORD -> {
                times[ticks] = System.nanoTime() - tickStart;
                if (quarries.length > 0) { // #592: what the quarries did in this tick
                    marks(nowPiece, nowSweeps);
                    pieces[ticks] = TickMarks.changed(lastPiece, nowPiece);
                    sweeps[ticks] = TickMarks.grown(lastSweeps, nowSweeps);
                }
                ticks++;
                if (ticks >= times.length) {
                    record(kinds.get(index), level);
                    phase = Phase.PLACE;
                }
            }
            default -> {}
        }
    }

    /** The warm-up after the build (or, #611, after the start step). */
    private static void warmup() {
        phase = Phase.WARMUP;
        ticks = index == 0 ? -2 * PerfPlan.SERVER_WARMUP_TICKS : 0; // the first kind also waits for the fresh server to settle (JIT, chunk loading)
    }

    /** #592: the working quarries' controllers of kind {@code k} (none for the other kinds). */
    private static QuarryTile[] quarries(ServerLevel level, PerfPlan.Kind k) {
        if (!k.work().quarries()) return new QuarryTile[0];
        return PerfPlan.QUARRY_JOBS.stream().map(j -> level.getBlockEntity(origin.offset(j.x(), 0, j.z())))
                .filter(QuarryTile.class::isInstance).map(QuarryTile.class::cast).toArray(QuarryTile[]::new);
    }

    /** #592: each quarry's piece now (its synced frame tag, a new one each piece) and its sweeps so far. */
    private static void marks(int[] piece, int[] sweep) {
        for (int i = 0; i < quarries.length; i++) {
            piece[i] = System.identityHashCode(quarries[i].frame.get());
            sweep[i] = quarries[i].testSweeps;
        }
    }

    /**
     * True when every chunk of the kind's box ticks its blocks and block entities (force-loaded, simulated; #611: and its
     * entities loaded, as {@link BenchQuarries#ticksBlockEntities}).
     */
    private static boolean ticking(ServerLevel level, PerfPlan.Kind k) {
        int[] b = PerfPlan.box(k);
        if (b == null) return true;
        for (int cx = (origin.getX() + b[0]) >> 4; cx <= (origin.getX() + b[3]) >> 4; cx++)
            for (int cz = (origin.getZ() + b[2]) >> 4; cz <= (origin.getZ() + b[5]) >> 4; cz++)
                if (!BenchQuarries.ticksBlockEntities(level, new BlockPos(cx << 4, origin.getY(), cz << 4))) return false;
        return true;
    }

    /** {avg, median, p95, max} in ms of tick times in ns. */
    static double[] stats(long[] ns) {
        long[] a = ns.clone();
        Arrays.sort(a);
        double sum = 0;
        for (long v : a) sum += v;
        return new double[]{sum / a.length / 1e6, a[a.length / 2] / 1e6, a[(int) Math.ceil(a.length * 0.95) - 1] / 1e6, a[a.length - 1] / 1e6};
    }

    private static double round(double v) {
        return Math.round(v * 1000) / 1000.0;
    }

    private static void record(PerfPlan.Kind k, ServerLevel level) {
        double[] s = stats(times);
        JsonObject o = new JsonObject();
        o.addProperty("name", k.name());
        o.addProperty("what", k.what());
        o.addProperty("units", k.count());
        o.addProperty("blocks", PerfPlan.layout(k).size());
        o.addProperty("blocksInPlace", placedOk);
        if (k.work().quarries() || k.work() == PerfPlan.Work.DE) o.addProperty("unitsAtWork", working); // #591; #518 (ready, for an idle Draconic scene)
        o.addProperty("areaTicking", ticking);
        o.addProperty("avgMspt", round(s[0]));
        o.addProperty("medianMspt", round(s[1]));
        o.addProperty("p95Mspt", round(s[2]));
        o.addProperty("maxMspt", round(s[3]));
        o.addProperty("ticks", times.length);
        if (quarries.length > 0) { // #592: the slow ticks against the quarries' piece changes and sweeps
            TickMarks.Summary m = TickMarks.summarize(times, pieces, sweeps, TickMarks.SLOWEST);
            JsonObject q = new JsonObject();
            q.addProperty("markedTicks", m.markedTicks());
            q.addProperty("markedMaxMspt", round(m.markedMaxMs()));
            q.addProperty("otherMaxMspt", round(m.otherMaxMs()));
            JsonArray slow = new JsonArray();
            for (TickMarks.Tick t : m.slowest()) {
                JsonObject e = new JsonObject();
                e.addProperty("tick", t.tick());
                e.addProperty("mspt", round(t.ms()));
                e.addProperty("pieceChanges", t.pieces());
                e.addProperty("sweeps", t.sweeps());
                slow.add(e);
            }
            q.add("slowestTicks", slow);
            o.add("quarryTicks", q);
            DraconicAscension.LOG.info("Server bench: {} quarry ticks: {}", k.name(), TickMarks.text(m));
        }
        String invalid = "";
        if (blocksAtStart != null) { // #611: the blocks each quarry did in the recording, and the verdict
            long[] done = BenchQuarries.done(blocksAtStart, BenchQuarries.blocks(level, origin));
            QuarryCheck.Verdict v = QuarryCheck.blocks(done, PerfPlan.QUARRY_JOBS);
            o.addProperty("startTicks", startTicks);
            JsonArray each = new JsonArray();
            for (int i = 0; i < done.length; i++) {
                JsonObject e = new JsonObject();
                e.addProperty("quarry", QuarryCheck.name(i, PerfPlan.QUARRY_JOBS.get(i)));
                e.addProperty("blocks", done[i]);
                each.add(e);
            }
            o.add("quarryBlocks", each);
            o.addProperty("minerMedianBlocks", v.minerMedian());
            o.addProperty("valid", v.valid());
            o.addProperty("rule", QuarryCheck.RULE);
            if (!v.valid()) {
                JsonArray why = new JsonArray();
                v.why().forEach(why::add);
                o.add("invalid", why);
                invalid = " INVALID (" + String.join("; ", v.why()) + ")";
                allValid = false;
            }
            DraconicAscension.LOG.info("Server bench: {} blocks per quarry in the recording: {}", k.name(), Arrays.toString(done));
            blocksAtStart = null;
        }
        quarries = new QuarryTile[0];
        RESULTS.add(o);
        DraconicAscension.LOG.info("Server bench: {} avg {} ms, median {} ms, p95 {} ms, max {} ms{}", k.name(), round(s[0]), round(s[1]), round(s[2]), round(s[3]),
                invalid);
    }

    private static String modVersion(String id) {
        return ModList.get().getModContainerById(id).map(c -> c.getModInfo().getVersion().toString()).orElse("");
    }

    private static void finish(MinecraftServer server) {
        phase = Phase.DONE;
        try {
            JsonObject o = new JsonObject();
            o.addProperty("tool", "draconicascension server tick bench (#382)");
            o.addProperty("format", 1);
            o.addProperty("date", LocalDateTime.now().withNano(0).toString());
            o.addProperty("minecraft", SharedConstants.getCurrentVersion().name());
            o.addProperty("neoforge", modVersion("neoforge"));
            o.addProperty("mod", modVersion(DraconicAscension.MODID));
            o.addProperty("draconicEvolution", modVersion("draconicevolution"));
            o.addProperty("commit", System.getProperty(BenchPlan.COMMIT_PROPERTY, ""));
            o.addProperty("java", System.getProperty("java.version"));
            o.addProperty("cpus", Runtime.getRuntime().availableProcessors());
            o.addProperty("maxMemoryMb", Runtime.getRuntime().maxMemory() / (1024 * 1024));
            o.addProperty("warmupTicks", PerfPlan.SERVER_WARMUP_TICKS);
            o.addProperty("recordTicks", PerfPlan.SERVER_RECORD_TICKS);
            o.addProperty("complete", RESULTS.size() == kinds.size());
            o.addProperty("valid", allValid); // #611: false when a working-quarry kind broke QuarryCheck.RULE
            o.add("kinds", RESULTS);
            Path dir = server.getServerDirectory().resolve("bench");
            Files.createDirectories(dir);
            Path out = dir.resolve("server-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")) + ".json");
            Files.writeString(out, new GsonBuilder().setPrettyPrinting().create().toJson(o));
            DraconicAscension.LOG.info("Server bench: wrote {}", out);
        } catch (Exception ex) {
            DraconicAscension.LOG.error("Server bench: could not write the results", ex);
        }
        DraconicAscension.LOG.info("Server bench: done, stopping");
        server.halt(false);
    }
}
