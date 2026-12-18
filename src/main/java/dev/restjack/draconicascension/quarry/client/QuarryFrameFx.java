package dev.restjack.draconicascension.quarry.client;

import codechicken.lib.vec.Vector3;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.lance.client.BeamAnchor;
import dev.restjack.draconicascension.quarry.QuarryBorder;
import dev.restjack.draconicascension.quarry.QuarryFrame;
import dev.restjack.draconicascension.quarry.QuarryLookCost;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarrySwarm;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.rift.client.RiftBeamBatch;
import dev.restjack.draconicascension.rift.client.RiftBeamFX;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The Crystal Quarry's animation on the client: #521's "Swarm" look ({@link QuarrySwarm} has the maths and the look; it
 * replaced #511 part 3's frame of pylons, rails and gantry). One of these per quarry whose controller the client has;
 * nothing per block. Every beam is a Rift beam in one shared batch ({@link RiftBeamBatch}, #427: one DE effect and one
 * draw a frame for every quarry's beams), aimed once a client tick from the controller's tick
 * ({@link QuarryTile.FxHook#tick}); a beam not aimed fades out within a few ticks. Sparks are vanilla particles, only in
 * Full, a few a second a head and only within {@value #SPARK_FAR} blocks.
 * <p>
 * The heads' blocks come from the server every few ticks (#526, {@link QuarryTile.FxHook#heads}); each head's cluster
 * eases over to its block. Culled: nothing is aimed when the camera is more than {@value #FAR} blocks from the crystal
 * and from every head.
 * <p>
 * Part 5: with the screen's Beacon switch on, a tall beam over the working chunk (#521's status colours), seen up to
 * {@value #WAYPOINT_FAR} blocks, whatever the animation setting. #526: a mined block's break sound and particles
 * ({@link #broke}).
 */
public final class QuarryFrameFx implements QuarryTile.FxHook {
    public static final QuarryFrameFx INSTANCE = new QuarryFrameFx();

    private QuarryFrameFx() {}

    /** Camera distance past which nothing is drawn, and past which no sparks are made, in blocks. */
    static final double FAR = 160, SPARK_FAR = 64;
    /** Ore flash: the glow lasts this many ticks (gold sparks twice as long); at most {@value #ORES} at a time per quarry. */
    static final int ORE_LIFE = 24, ORES = 6;
    /** #527 redesign: a put-back block's beam lasts this many ticks, and starts this high over the block. */
    static final int PLACE_LIFE = 8, PLACE_HIGH = 6;
    static final int ORE_RGB = 0xFFD54A, BEACON_HEIGHT = 96;
    /** Part 5: the waypoint beacon over the working chunk (the screen's Beacon switch): its height and how far it shows. */
    static final int WAYPOINT_HEIGHT = 160;
    static final double WAYPOINT_FAR = 512;
    /** Heads drawn at most (the most a tier has). */
    static final int HEADS = 3;

    private static final Map<BlockPos, Fx> ALL = new HashMap<>();
    private static @Nullable RiftBeamBatch<BeamAnchor> batch;
    private static @Nullable BeamAnchor anchor;
    private static @Nullable ClientLevel batchLevel, tickLevel;

    // ------------------------------------------------------------------ hooks

    @Override
    public void tick(QuarryTile t) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || t.getLevel() != level) return;
        QuarryGhost.seen(t); // #578: the build helper keeps unformed controllers
        QuarryHum.tick(t, level); // #585: the running sounds
        QuarryRingFx.show(t, ScreenClock.ticks(level.getGameTime())); // #585: the progress ring
        Fx fx = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Fx());
        fx.seen = ScreenClock.ticks(level.getGameTime());
        fx.tick(t, level);
    }

    /** #578: the build helper's outline for a while. */
    @Override
    public void ghost(QuarryTile t) {
        QuarryGhost.used(t);
    }

    @Override
    public void ore(QuarryTile t, BlockPos at) {
        if (!LookConfig.quarryFrame().extras()) return;
        Fx fx = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Fx());
        if (fx.ores.size() >= ORES) fx.ores.remove(0);
        long now = t.getLevel() == null ? 0 : ScreenClock.ticks(t.getLevel().getGameTime());
        fx.ores.add(new Ore(at.immutable(), now, new Slot()));
        fx.oreAt = now;
    }

    /** #527 redesign: a block put back: the head's beam on it for {@value #PLACE_LIFE} ticks (at most {@value #ORES} at a time). */
    @Override
    public void place(QuarryTile t, BlockPos at) {
        if (LookConfig.quarryFrame() == QuarryFrame.Look.OFF) return; // #574: Full and Light (Off: the head's beam only)
        Fx fx = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Fx());
        if (fx.places.size() >= ORES) fx.places.remove(0);
        long now = t.getLevel() == null ? 0 : ScreenClock.ticks(t.getLevel().getGameTime());
        fx.places.add(new Place(at.immutable(), now, new Slot()));
    }

    /** #526: the block each head mines now: each head's cluster (or beam) eases over to it. */
    @Override
    public void heads(QuarryTile t, long[] at) {
        Fx fx = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Fx());
        fx.aim(at);
    }

    /** #574: which heads put land back now: their shards, beams and arc turn teal. */
    @Override
    public void restoring(QuarryTile t, boolean[] restoring) {
        Fx fx = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Fx());
        for (int k = 0; k < fx.restoring.length; k++) fx.restoring[k] = k < restoring.length && restoring[k];
    }

    /**
     * #526: a head mined a block: its own break sound (stone like stone, dirt like dirt) at the quarry's Sound volume,
     * and its break particles: Full the game's own effect, Light (#592) a few ({@link QuarryLookCost#breakParticles}), Off
     * none. The server sends at most one a head every {@link QuarryFrame#BREAK_GAP} ticks, with that head's block in the
     * heads update (#557).
     */
    @Override
    public void broke(QuarryTile t, BlockPos at, net.minecraft.world.level.block.state.BlockState state) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || t.getLevel() != level || state.isAir()) return;
        var me = Minecraft.getInstance().player; // #557: it comes with the heads update now, sent a bit wider
        if (me != null && me.distanceToSqr(at.getCenter()) > QuarryFrame.BREAK_RANGE * QuarryFrame.BREAK_RANGE) return;
        QuarryFrame.Look look = LookConfig.quarryFrame();
        if (LookConfig.benchNoBreakParticles) look = QuarryFrame.Look.OFF; // #592: the bench's step without them
        int n = QuarryLookCost.breakParticles(look);
        if (n >= QuarryLookCost.VANILLA_BREAK) level.addDestroyBlockEffect(at, state);
        else if (n > 0) {
            var rnd = level.getRandom();
            BlockParticleOption bits = new BlockParticleOption(ParticleTypes.BLOCK, state);
            for (int i = 0; i < n; i++) {
                double dx = rnd.nextDouble() - 0.5, dy = rnd.nextDouble() - 0.5, dz = rnd.nextDouble() - 0.5;
                level.addParticle(bits, at.getX() + 0.5 + dx * 0.8, at.getY() + 0.5 + dy * 0.8, at.getZ() + 0.5 + dz * 0.8, dx * 0.2, dy * 0.2 + 0.1, dz * 0.2);
            }
        }
        var sound = state.getSoundType();
        float v = dev.restjack.draconicascension.quarry.QuarryVolume.scale((sound.getVolume() + 1.0F) / 4.0F, volume(t));
        if (v > 0) level.playLocalSound(at, sound.getBreakSound(), SoundSource.BLOCKS, v, sound.getPitch() * 0.8F, false);
    }

    /** The job finished: the swarm turns green, the shards fly home, then (Full) a beam goes up for 10 s. */
    @Override
    public void finish(QuarryTile t) {
        Fx fx = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Fx());
        fx.finishAt = t.getLevel() == null ? 0 : ScreenClock.ticks(t.getLevel().getGameTime());
        fx.aim(new long[0]);
    }

    /** Once a client tick: drops quarries no longer ticking here, and the batch when none is left. */
    static void clientTick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != tickLevel) {
            clear();
            tickLevel = level;
        }
        if (level == null) return;
        long now = ScreenClock.ticks(level.getGameTime());
        ALL.values().removeIf(f -> now - f.seen > 5 || now < f.seen);
        if (ALL.isEmpty()) endBatch();
    }

    /** Drops everything (logout, level change). */
    static void clear() {
        ALL.clear();
        QuarryCrystalBody.clear();
        QuarryHum.clear(); // #585
        QuarryRingFx.clear();
        endBatch();
        anchor = null;
        batchLevel = null;
    }

    private static void endBatch() {
        if (batch != null) batch.remove();
        batch = null;
    }

    private static @Nullable RiftBeamBatch<BeamAnchor> batch(ClientLevel level) {
        if (anchor == null || batchLevel != level) {
            endBatch();
            anchor = new BeamAnchor();
            batchLevel = level;
        }
        if (batch == null || !batch.isAlive()) batch = RiftBeamBatch.create(level, anchor);
        return batch;
    }

    /** #530: the quarry's Sound volume in percent (synced). */
    static int volume(QuarryTile t) {
        return t.volume.get();
    }

    // ------------------------------------------------------------------ one beam

    /** A beam kept from tick to tick (a new one when its old one faded). */
    static final class Slot {
        private @Nullable RiftBeamFX<BeamAnchor> fx;
        private final Vector3 a = new Vector3(), b = new Vector3();

        void feed(RiftBeamBatch<BeamAnchor> batch, double ax, double ay, double az, double bx, double by, double bz, int rgb, float width, float power) {
            feed(batch, ax, ay, az, bx, by, bz, rgb, width, power, true, true);
        }

        /** #592: with a glowing cap only at the ends asked for (an arc's joints have none). */
        void feed(RiftBeamBatch<BeamAnchor> batch, double ax, double ay, double az, double bx, double by, double bz, int rgb, float width, float power,
                  boolean capFrom, boolean capTo) {
            double dx = bx - ax, dy = by - ay, dz = bz - az;
            if (dx * dx + dy * dy + dz * dz < 1.0E-4 || power <= 0.01F) return;
            if (fx == null || !fx.isAlive()) fx = batch.beam();
            a.set(ax, ay, az);
            b.set(bx, by, bz);
            fx.aim(a, b, rgb, width, power, capFrom, capTo);
        }
    }

    private static Slot[] slots(int n) {
        Slot[] s = new Slot[n];
        for (int i = 0; i < n; i++) s[i] = new Slot();
        return s;
    }

    private record Ore(BlockPos at, long start, Slot glow) {}

    /** #527 redesign: a block put back, and its beam. */
    private record Place(BlockPos at, long start, Slot beam) {}

    /**
     * #526: where one head works: the block it mines (from the server, every few ticks), eased over a few ticks so the
     * head glides from block to block (#557: {@link QuarryFrame#aimStep}, on the block before the next update, where its
     * break effect plays). Unset while the head mines nothing.
     */
    static final class Aim {
        double x, y, z;
        boolean set;
        long target = QuarryFrame.NO_HEAD;

        /** One client tick toward the target; false while there is none. */
        boolean step() {
            if (target == QuarryFrame.NO_HEAD) {
                set = false;
                return false;
            }
            double tx = BlockPos.getX(target) + 0.5, ty = BlockPos.getY(target) + 0.5, tz = BlockPos.getZ(target) + 0.5;
            if (!set) {
                x = tx;
                y = ty;
                z = tz;
                set = true;
            } else {
                x = QuarryFrame.aimStep(x, tx);
                y = QuarryFrame.aimStep(y, ty);
                z = QuarryFrame.aimStep(z, tz);
            }
            return true;
        }
    }

    // ------------------------------------------------------------------ one quarry

    static final class Fx {
        long seen;
        /** The piece being mined ({@link QuarryTile#framePiece}) and the tag it came from; its corners' ground, read once a piece. */
        int @Nullable [] piece;
        private Object pieceFrom;
        private final int[] cornerY = new int[4];
        private int midY;
        private boolean measured;
        /** #556: the deepest layer a head has mined on this piece (from the heads' blocks), for the corner beams. */
        private int depth = QuarryBorder.NO_DEPTH;
        /** Each head's block, its cluster's flight (0 home .. 1 at its head) and the point it hovers over (kept to fly home from). */
        final Aim[] aims = {new Aim(), new Aim(), new Aim()};
        /** #574: each head puts land back now (teal). */
        final boolean[] restoring = new boolean[HEADS];
        private final float[] out = new float[HEADS];
        private final double[][] hover = new double[HEADS][];
        /** #592: scratch reused every tick (no new arrays a tick): the crystal's spot, a cluster's spot, an arc's points, the frame's beams, two spark points. */
        private final double[] home = new double[3], at = new double[3], spark0 = new double[3], spark1 = new double[3];
        private final double[][] arcPoints = new double[QuarrySwarm.ARC_FULL + 1][3], frameBeams = new double[8][6];
        private double spin, orbit;
        /** #585: the crystal pulse's clock, faster at higher speed. */
        private double pulse;
        long finishAt = Long.MIN_VALUE, oreAt = Long.MIN_VALUE;
        final List<Ore> ores = new ArrayList<>();
        final List<Place> places = new ArrayList<>();
        private final Slot[] crystal = slots(9), shards = slots(HEADS * QuarrySwarm.SHARDS), rays = slots(HEADS * QuarrySwarm.SHARDS),
                markers = slots(8), arcs = slots(HEADS * QuarrySwarm.ARC_FULL), lasers = slots(HEADS);
        private final Slot beacon = new Slot(), waypoint = new Slot();

        void aim(long[] at) {
            for (int k = 0; k < aims.length; k++) aims[k].target = k < at.length ? at[k] : QuarryFrame.NO_HEAD;
        }

        void tick(QuarryTile t, ClientLevel level) {
            QuarryFrame.Look look = LookConfig.quarryFrame();
            long now = ScreenClock.ticks(level.getGameTime());
            BlockPos c = t.getBlockPos();
            Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().position();
            adopt(t, level);
            boolean running = QuarryFrame.working(t.stateNow()), low = t.lowPower.get(); // #574: Restore works the heads too
            long f = finishAt == Long.MIN_VALUE ? -1 : now - finishAt;
            if (f < 0 || f > QuarrySwarm.FLY_TICKS + QuarryFrame.BEACON_TICKS) finishAt = Long.MIN_VALUE;
            boolean finishing = finishAt != Long.MIN_VALUE;
            double[] home = this.home;
            home[0] = c.getX() + 0.5;
            home[1] = c.getY() + QuarrySwarm.CRYSTAL_HIGH;
            home[2] = c.getZ() + 0.5;
            double sumOut = 0;
            for (int h = 0; h < HEADS; h++) {
                Aim a = aims[h];
                a.step();
                if (a.target != QuarryFrame.NO_HEAD) depth = QuarryBorder.deeper(depth, BlockPos.getY(a.target)); // #556
                if (a.set) { // #592: the same array each tick
                    if (hover[h] == null) hover[h] = new double[3];
                    hover[h][0] = a.x;
                    hover[h][1] = a.y + QuarrySwarm.HOVER;
                    hover[h][2] = a.z;
                }
                out[h] = hover[h] == null ? 0 : QuarrySwarm.fly(out[h], a.set && t.jobOn.get() && !finishing);
                sumOut += out[h];
            }
            spin += QuarrySwarm.spinRate(running, low);
            pulse += running ? dev.restjack.draconicascension.quarry.QuarryRing.pulseRate( // #585
                    dev.restjack.draconicascension.quarry.QuarryModules.speedFactor(t.effects(), t.activeModules()), t.activeHeads(), t.extraHeadPercent()) : 1;
            orbit += QuarrySwarm.orbitRate(low);
            RiftBeamBatch<BeamAnchor> b = null;
            int[] p = piece;
            // part 5: the waypoint beacon over the working chunk, whatever the animation setting (the owner switched it on);
            // #535: in #521's status colours, and green over the controller once the job is done
            boolean beaconDone = t.beacon.get() && !t.jobOn.get() && t.finished.get();
            if (t.beacon.get() && (p != null && t.jobOn.get() || beaconDone)) {
                double mx = beaconDone ? c.getX() + 0.5 : (p[0] + p[2] + 1) / 2.0, mz = beaconDone ? c.getZ() + 0.5 : (p[1] + p[3] + 1) / 2.0;
                double y = !beaconDone && measured ? midY + 1 : c.getY() + 2;
                if (cam.distanceToSqr(mx, y, mz) < WAYPOINT_FAR * WAYPOINT_FAR) {
                    b = batch(level);
                    if (b == null) return;
                    waypoint.feed(b, mx, y, mz, mx, y + WAYPOINT_HEIGHT, mz, QuarryFrame.beaconRgb(t.stateNow(), low), 0.3F, 1F);
                }
            }
            boolean near = cam.distanceToSqr(home[0], home[1], home[2]) < FAR * FAR;
            for (int h = 0; h < HEADS && !near; h++) near = out[h] > 0 && cam.distanceToSqr(hover[h][0], hover[h][1], hover[h][2]) < FAR * FAR;
            if (near && (t.jobOn.get() || finishing || sumOut > 0)) {
                if (b == null) b = batch(level);
                if (b == null) return;
                if (look == QuarryFrame.Look.OFF) lasers(b, running);
                else swarm(t, level, b, look, now, home, sumOut, running, low, finishing, f, cam);
            }
            if (!ores.isEmpty()) {
                if (b == null) b = batch(level);
                if (b != null) ores(b, now);
            }
            if (!places.isEmpty()) {
                if (b == null) b = batch(level);
                if (b != null) places(b, now);
            }
        }

        /** Off: each head's beam only, from over its block down onto it. */
        private void lasers(RiftBeamBatch<BeamAnchor> b, boolean running) {
            if (!running) return;
            for (int h = 0; h < HEADS; h++) {
                Aim a = aims[h];
                if (a.set) lasers[h].feed(b, a.x, a.y + QuarrySwarm.HOVER, a.z, a.x, a.y, a.z, QuarryFrame.laserRgb(restoring[h]), 0.05F, 1F);
            }
        }

        /** Full and Light: the crystal, the chunk's frame (#556), each head's shards and beams, its link arc (#558); Full: sparks and the finish beam. */
        private void swarm(QuarryTile t, ClientLevel level, RiftBeamBatch<BeamAnchor> b, QuarryFrame.Look look, long now, double[] home,
                           double sumOut, boolean running, boolean low, boolean finishing, long f, Vec3 cam) {
            int rgb = QuarrySwarm.rgb(finishing, low);
            double size = QuarrySwarm.crystalSize(pulse, running, sumOut); // #585: its own clock, faster at higher speed
            crystal(b, home, size, rgb);
            QuarryCrystalBody.show(this, home[0], home[1], home[2], size, spin, rgb, now); // #555: its body keeps clouds behind it
            if (finishing && look.extras() && f >= QuarrySwarm.FLY_TICKS) { // the shards are home: a beam goes up for 10 s
                float fade = Math.min(1, (QuarrySwarm.FLY_TICKS + QuarryFrame.BEACON_TICKS - f) / 20F);
                beacon.feed(b, home[0], home[1] + QuarrySwarm.CRYSTAL_SIZE, home[2], home[0], home[1] + BEACON_HEIGHT, home[2], QuarryFrame.GREEN, 0.22F,
                        Math.max(0.05F, fade));
            }
            int[] p = piece;
            if (p != null && measured && t.jobOn.get()) markers(b, look, p, rgb);
            boolean sparks = look.extras() && QuarrySwarm.sparkShows(now, low) && now % QuarrySwarm.SPARK_GAP == 0;
            for (int h = 0; h < HEADS; h++) {
                if (out[h] <= 0 || hover[h] == null) continue;
                double[] at = QuarrySwarm.curveInto(home, hover[h], QuarryFrame.ease(out[h]), this.at);
                Aim a = aims[h];
                boolean working = out[h] >= 1 && running && a.set;
                int hr = QuarryFrame.headRgb(rgb, restoring[h], low, finishing); // #574
                if (look == QuarryFrame.Look.LIGHT) { // #592: one shard over the block and one laser down onto it
                    double sy = at[1] + 0.15 * Math.sin(orbit * 2);
                    shards[h * QuarrySwarm.SHARDS].feed(b, at[0], sy - 0.3, at[2], at[0], sy + 0.3, at[2], hr, 0.12F, 1F);
                    if (working) lasers[h].feed(b, at[0], sy - 0.3, at[2], a.x, a.y, a.z, hr, 0.05F, 0.9F);
                    arc(b, look, h, home, at, now, low, hr);
                    continue;
                }
                for (int k = 0; k < QuarrySwarm.SHARDS; k++) {
                    double ang = QuarrySwarm.shardAngle(orbit + h, k);
                    double sx = at[0] + Math.cos(ang) * QuarrySwarm.ORBIT, sz = at[2] + Math.sin(ang) * QuarrySwarm.ORBIT;
                    double sy = at[1] + 0.15 * Math.sin(orbit * 2 + k);
                    int i = h * QuarrySwarm.SHARDS + k;
                    shards[i].feed(b, sx, sy - 0.3, sz, sx, sy + 0.3, sz, hr, 0.12F, 1F);
                    if (working) rays[i].feed(b, sx, sy - 0.3, sz, a.x, a.y, a.z, hr, 0.03F, 0.9F);
                }
                arc(b, look, h, home, at, now, low, hr);
                if (sparks && out[h] >= 1 && cam.distanceToSqr(at[0], at[1], at[2]) < SPARK_FAR * SPARK_FAR) sparks(level, h, home, working, now, hr);
            }
        }

        /** #558: head {@code h}'s curved energy arc from the crystal out to its shards (Full and Light; {@link QuarrySwarm#arcPower}). */
        private void arc(RiftBeamBatch<BeamAnchor> b, QuarryFrame.Look look, int h, double[] home, double[] at, long now, boolean low, int rgb) {
            int n = QuarrySwarm.arcSegments(look);
            double[][] p = arcPoints;
            QuarrySwarm.arcInto(home, at, n, p);
            for (int i = 0; i < n; i++) { // #592: caps only at the arc's two outer ends
                arcs[h * QuarrySwarm.ARC_FULL + i].feed(b, p[i][0], p[i][1], p[i][2], p[i + 1][0], p[i + 1][1], p[i + 1][2], rgb,
                        QuarrySwarm.ARC_WIDTH, QuarrySwarm.arcPower(look, now, i, n, low), QuarryLookCost.arcCapStart(i, n), QuarryLookCost.arcCapEnd(i, n));
            }
        }

        /** The big crystal: a glowing core and eight edges (an eight-sided crystal), turning. */
        private void crystal(RiftBeamBatch<BeamAnchor> b, double[] at, double size, int rgb) {
            double x = at[0], y = at[1], z = at[2], r = size * QuarrySwarm.WAIST;
            double core = size * QuarrySwarm.CORE_SPAN; // #558: thinner and shorter, so its end glows stay inside the crystal
            crystal[0].feed(b, x, y - core, z, x, y + core, z, rgb, (float) (QuarrySwarm.CORE_WIDTH * size), 1F);
            for (int i = 0; i < 4; i++) {
                double ang = spin + i * Math.PI / 2;
                double ex = x + Math.cos(ang) * r, ez = z + Math.sin(ang) * r;
                crystal[1 + i].feed(b, x, y + size, z, ex, y, ez, rgb, 0.05F, 0.9F);
                crystal[5 + i].feed(b, ex, y, ez, x, y - size, z, rgb, 0.05F, 0.9F);
            }
        }

        /**
         * #556: the frame round the chunk being mined ({@link QuarryBorder}): its four edges at one height over the highest
         * corner ground, and a beam down each corner to the layer being mined now (in place of #521's corner brackets).
         * #592: Light draws the edges only ({@link QuarryLookCost#frameBeams}).
         */
        private void markers(RiftBeamBatch<BeamAnchor> b, QuarryFrame.Look look, int[] p, int rgb) {
            double[][] beams = frameBeams;
            int n = Math.min(QuarryBorder.beamsInto(p, QuarryBorder.topY(cornerY), depth, beams), QuarryLookCost.frameBeams(look));
            for (int i = 0; i < n && i < markers.length; i++) {
                double[] e = beams[i];
                markers[i].feed(b, e[0], e[1], e[2], e[3], e[4], e[5], rgb, 0.06F, 0.9F);
            }
        }

        /** Full: a spark where the head's beams hit, and one drifting home along the tether (gold after an ore). */
        private void sparks(ClientLevel level, int h, double[] home, boolean working, long now, int rgb) {
            var rnd = level.getRandom();
            Aim a = aims[h];
            if (working) level.addParticle(ParticleTypes.ELECTRIC_SPARK, a.x, a.y + 0.5, a.z, (rnd.nextDouble() - 0.5) * 0.2, 0.1, (rnd.nextDouble() - 0.5) * 0.2);
            double g = rnd.nextDouble() * 0.9;
            double[] p0 = QuarrySwarm.curveInto(hover[h], home, g, spark0), p1 = QuarrySwarm.curveInto(hover[h], home, g + 0.1, spark1);
            boolean gold = oreAt != Long.MIN_VALUE && now - oreAt < ORE_LIFE * 2 && (now / QuarrySwarm.SPARK_GAP) % 2 == 0;
            level.addParticle(new DustParticleOptions(gold ? ORE_RGB : rgb, 0.8F), p0[0], p0[1], p0[2],
                    (p1[0] - p0[0]) * 0.12, (p1[1] - p0[1]) * 0.12, (p1[2] - p0[2]) * 0.12);
        }

        /** #527 redesign: each block put back gets a beam from above down onto it. */
        private void places(RiftBeamBatch<BeamAnchor> b, long now) {
            Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().position();
            for (Iterator<Place> it = places.iterator(); it.hasNext(); ) {
                Place o = it.next();
                long age = now - o.start();
                if (age < 0 || age >= PLACE_LIFE) {
                    it.remove();
                    continue;
                }
                if (cam.distanceToSqr(o.at().getCenter()) > FAR * FAR) continue;
                double x = o.at().getX() + 0.5, y = o.at().getY() + 1.0, z = o.at().getZ() + 0.5;
                o.beam().feed(b, x, y + PLACE_HIGH, z, x, y, z, QuarryFrame.TEAL, 0.05F, 1F - age / (float) PLACE_LIFE); // #574
            }
        }

        /** Takes the piece from the controller's synced frame tag; its corners' ground is read again for a new piece. */
        private void adopt(QuarryTile t, ClientLevel level) {
            var tag = t.frame.get();
            if (tag != pieceFrom) {
                pieceFrom = tag;
                int[] next = QuarryTile.framePiece(tag);
                if (next == null || piece == null || next[0] != piece[0] || next[1] != piece[1] || next[2] != piece[2] || next[3] != piece[3]) {
                    measured = false;
                    depth = QuarryBorder.NO_DEPTH; // #556: a new piece is dug from its top
                }
                piece = next;
            }
            if (piece != null && !measured) measure(level, piece);
        }

        /**
         * The ground at each corner of piece {@code p}: the higher of the corner inside and the spot just outside it, so a
         * dug piece's markers stay at the land's height (8 heightmap reads, once a piece); the middle for the waypoint.
         */
        private void measure(ClientLevel level, int[] p) {
            if (!level.hasChunk(p[0] >> 4, p[1] >> 4)) return;
            int[][] in = {{p[0], p[1]}, {p[2], p[1]}, {p[2], p[3]}, {p[0], p[3]}};
            int[][] outside = {{p[0] - 1, p[1] - 1}, {p[2] + 1, p[1] - 1}, {p[2] + 1, p[3] + 1}, {p[0] - 1, p[3] + 1}};
            for (int i = 0; i < 4; i++) {
                int g = ground(level, in[i][0], in[i][1], p[5]);
                cornerY[i] = Math.min(Math.max(g, ground(level, outside[i][0], outside[i][1], g)), p[4] + 1);
            }
            midY = Math.min(ground(level, (p[0] + p[2]) / 2, (p[1] + p[3]) / 2, p[5]), p[4] + 1);
            measured = true;
        }

        private static int ground(ClientLevel level, int x, int z, int fallback) {
            return level.hasChunk(x >> 4, z >> 4) ? level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) : fallback;
        }

        /** Ore flashes: the ore glows for a moment (Full; gold sparks then mix into the tether). */
        private void ores(RiftBeamBatch<BeamAnchor> b, long now) {
            Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().position();
            for (Iterator<Ore> it = ores.iterator(); it.hasNext(); ) {
                Ore o = it.next();
                long age = now - o.start();
                if (age < 0 || age >= ORE_LIFE) {
                    it.remove();
                    continue;
                }
                if (cam.distanceToSqr(o.at().getCenter()) > FAR * FAR) continue;
                double x = o.at().getX() + 0.5, y = o.at().getY() + 0.5, z = o.at().getZ() + 0.5;
                float k = age / (float) ORE_LIFE;
                if (age < ORE_LIFE / 2) o.glow().feed(b, x, y - 0.5, z, x, y + 0.5, z, ORE_RGB, 0.4F, 1 - k * 2);
            }
        }
    }
}
