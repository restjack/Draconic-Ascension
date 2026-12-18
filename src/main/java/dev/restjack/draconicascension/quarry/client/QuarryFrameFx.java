package dev.restjack.draconicascension.quarry.client;

import codechicken.lib.vec.Vector3;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.lance.client.BeamAnchor;
import dev.restjack.draconicascension.quarry.QuarryFrame;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.rift.client.RiftBeamBatch;
import dev.restjack.draconicascension.rift.client.RiftBeamFX;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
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
 * #511 part 3: the Crystal Quarry's frame on the client ({@link QuarryFrame} has the maths and the look). One of these
 * per quarry whose controller the client has; nothing per block. Every beam is a Rift beam in one shared batch
 * ({@link RiftBeamBatch}, #427: one DE effect and one draw a frame for every quarry's beams), aimed once a client tick
 * from the controller's tick ({@link QuarryTile.FxHook#tick}); a beam not aimed fades out within a few ticks.
 * <p>
 * Culled: nothing is aimed when the camera is more than {@value #FAR} blocks from the piece (the controller for the
 * beacon), or when the piece's chunk is not loaded here (out of render distance: just skipped).
 * <p>
 * Part 5: with the screen's Beacon switch on, a tall beam over the working chunk (cyan while it works, orange while it
 * waits), seen up to {@value #WAYPOINT_FAR} blocks, whatever the animation setting.
 * <p>
 * Sound: a quiet piston sound when the frame folds and unfolds, as a block sound (it follows the client's Blocks
 * volume); at the quarry's Sound volume (#530, {@link #volume}).
 */
public final class QuarryFrameFx implements QuarryTile.FxHook {
    public static final QuarryFrameFx INSTANCE = new QuarryFrameFx();

    private QuarryFrameFx() {}

    /** Camera to piece (or controller) distance past which nothing is drawn, in blocks. */
    static final double FAR = 160;
    /** Ore flash: the glow and the beam home last this many ticks; at most {@value #ORES} at a time per quarry. */
    static final int ORE_LIFE = 24, ORES = 6;
    /** #527 redesign: a put-back block's beam lasts this many ticks, and starts this high over the block without a frame. */
    static final int PLACE_LIFE = 8, PLACE_HIGH = 6;
    static final int ORE_RGB = 0xFFD54A, BEACON_HEIGHT = 96;
    /** Part 5: the waypoint beacon over the working chunk (the screen's Beacon switch): its height and how far it shows. */
    static final int WAYPOINT_HEIGHT = 160;
    static final double WAYPOINT_FAR = 512;

    private static final Map<BlockPos, Fx> ALL = new HashMap<>();
    private static @Nullable RiftBeamBatch<BeamAnchor> batch;
    private static @Nullable BeamAnchor anchor;
    private static @Nullable ClientLevel batchLevel, tickLevel;

    // ------------------------------------------------------------------ hooks

    @Override
    public void tick(QuarryTile t) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || t.getLevel() != level) return;
        Fx fx = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Fx());
        fx.seen = ScreenClock.ticks(level.getGameTime());
        fx.tick(t, level);
    }

    @Override
    public void ore(QuarryTile t, BlockPos at) {
        if (!LookConfig.quarryFrame().extras()) return;
        Fx fx = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Fx());
        if (fx.ores.size() >= ORES) fx.ores.remove(0);
        long now = t.getLevel() == null ? 0 : ScreenClock.ticks(t.getLevel().getGameTime());
        fx.ores.add(new Ore(at.immutable(), now, new Slot(), new Slot()));
    }

    /** #527 redesign: a block put back: the head's beam on it for {@value #PLACE_LIFE} ticks (at most {@value #ORES} at a time). */
    @Override
    public void place(QuarryTile t, BlockPos at) {
        if (!LookConfig.quarryFrame().extras()) return;
        Fx fx = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Fx());
        if (fx.places.size() >= ORES) fx.places.remove(0);
        long now = t.getLevel() == null ? 0 : ScreenClock.ticks(t.getLevel().getGameTime());
        fx.places.add(new Place(at.immutable(), now, new Slot()));
    }

    /** #526: the block each head mines now: each head's beam eases over to it. */
    @Override
    public void heads(QuarryTile t, long[] at) {
        Fx fx = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Fx());
        fx.aim(at);
    }

    /**
     * #526: a head mined a block: its own break sound (stone like stone, dirt like dirt) at the quarry's Sound volume,
     * and its break particles unless the Quarry animation is Off. The server sends at most one a head every
     * {@link QuarryFrame#BREAK_GAP} ticks.
     */
    @Override
    public void broke(QuarryTile t, BlockPos at, net.minecraft.world.level.block.state.BlockState state) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || t.getLevel() != level || state.isAir()) return;
        if (LookConfig.quarryFrame() != QuarryFrame.Look.OFF) level.addDestroyBlockEffect(at, state);
        var sound = state.getSoundType();
        float v = dev.restjack.draconicascension.quarry.QuarryVolume.scale((sound.getVolume() + 1.0F) / 4.0F, volume(t));
        if (v > 0) level.playLocalSound(at, sound.getBreakSound(), SoundSource.BLOCKS, v, sound.getPitch() * 0.8F, false);
    }

    @Override
    public void finish(QuarryTile t) {
        if (!LookConfig.quarryFrame().extras()) return;
        Fx fx = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Fx());
        fx.finishAt = t.getLevel() == null ? 0 : ScreenClock.ticks(t.getLevel().getGameTime());
        fx.finishPiece = fx.piece;
        fx.finishY = fx.frameY;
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

    /** #530: the quarry's Sound volume in percent (synced): the fold and walk sounds play at it. */
    static int volume(QuarryTile t) {
        return t.volume.get();
    }

    // ------------------------------------------------------------------ #528 / #525: rail height and feet

    /**
     * Reads the ground for piece {@code p} once (13 heightmap reads, {@link QuarryFrame#groundSpots}): each corner's into
     * {@code ground}, and returns the rail height from the highest ground inside or on the ring just outside it (#528:
     * a dug piece's inside is the pit floor; the ring keeps the land's height). Spots in chunks not loaded here are
     * skipped; NaN while the piece's own chunk is not loaded.
     */
    static double measureGround(ClientLevel level, int[] p, int[] ground) {
        if (!level.hasChunk(p[0] >> 4, p[1] >> 4)) return Double.NaN;
        int[][] at = QuarryFrame.groundSpots(p[0], p[1], p[2], p[3]);
        int top = Integer.MIN_VALUE;
        for (int i = 0; i < at.length; i++) {
            boolean loaded = level.hasChunk(at[i][0] >> 4, at[i][1] >> 4);
            int g = loaded ? level.getHeight(Heightmap.Types.WORLD_SURFACE, at[i][0], at[i][1]) : Integer.MIN_VALUE;
            if (i < 4) ground[i] = loaded ? g : p[5];
            if (loaded) top = Math.max(top, g);
        }
        return QuarryFrame.railY(top, p[4]);
    }

    /** #525: the pylons' feet from the corners' ground and the layer being mined (no world read). */
    static void feet(double[] foot, int[] ground, int layer, int @Nullable [] p, double frameY) {
        if (p == null) return;
        for (int i = 0; i < 4; i++) foot[i] = QuarryFrame.foot(ground[i], layer, p[5], frameY);
    }

    // ------------------------------------------------------------------ one beam

    /** A beam kept from tick to tick (a new one when its old one faded). */
    static final class Slot {
        private @Nullable RiftBeamFX<BeamAnchor> fx;
        private final Vector3 a = new Vector3(), b = new Vector3();

        void feed(RiftBeamBatch<BeamAnchor> batch, double ax, double ay, double az, double bx, double by, double bz, int rgb, float width, float power) {
            double dx = bx - ax, dy = by - ay, dz = bz - az;
            if (dx * dx + dy * dy + dz * dz < 1.0E-4 || power <= 0.01F) return;
            if (fx == null || !fx.isAlive()) fx = batch.beam();
            a.set(ax, ay, az);
            b.set(bx, by, bz);
            fx.aim(a, b, rgb, width, power);
        }
    }

    private record Ore(BlockPos at, long start, Slot glow, Slot home) {}

    /**
     * #526: where one head's beam ends: the block it mines (from the server, every few ticks), eased over a few ticks
     * so the beam glides from block to block. Unset while the head mines nothing.
     */
    static final class Aim {
        static final double EASE = 0.35;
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
                x += (tx - x) * EASE;
                y += (ty - y) * EASE;
                z += (tz - z) * EASE;
            }
            return true;
        }
    }

    /** #527 redesign: a block put back, and its beam. */
    private record Place(BlockPos at, long start, Slot beam) {}

    // ------------------------------------------------------------------ one quarry

    static final class Fx {
        long seen;
        /** The piece shown ({@link QuarryTile#framePiece}) and the tag it came from. */
        int @Nullable [] piece;
        private Object pieceFrom;
        /**
         * The frame's rail height and each pylon's foot. The rail height and the corners' ground are read once a piece
         * (from the heightmap here, #528: with the ring outside the piece); the feet are worked out again (no world
         * read) when the layer being mined changes (#525: they follow the pit down).
         */
        double frameY;
        private final double[] foot = new double[4];
        private final int[] ground = new int[4];
        private int layer = QuarryFrame.NO_LAYER;
        private boolean measured;
        /** A move: from this point (x, y, z: the last piece's middle, or the controller) since {@code moveStart}. */
        private double @Nullable [] moveFrom;
        private long moveStart = Long.MIN_VALUE;
        private int walk;
        private boolean unfoldSounded;
        long finishAt = Long.MIN_VALUE;
        int @Nullable [] finishPiece;
        double finishY;
        final List<Ore> ores = new ArrayList<>();
        final List<Place> places = new ArrayList<>();

        /** Part 4b: a frame for each Extra Head's piece. */
        final List<HeadFx> heads = new ArrayList<>();
        /** #526: each head's beam end, built-in head first. */
        final Aim[] aims = {new Aim(), new Aim(), new Aim()};

        void aim(long[] at) {
            for (int k = 0; k < aims.length; k++) aims[k].target = k < at.length ? at[k] : QuarryFrame.NO_HEAD;
        }
        private final Slot[] pylons = slots(4), crystals = slots(4), rails = slots(4), scanLine = slots(4);
        private final Slot gantry = new Slot(), laser = new Slot(), scanLight = new Slot(), beacon = new Slot(), waypoint = new Slot();

        private static Slot[] slots(int n) {
            Slot[] s = new Slot[n];
            for (int i = 0; i < n; i++) s[i] = new Slot();
            return s;
        }

        void tick(QuarryTile t, ClientLevel level) {
            QuarryFrame.Look look = LookConfig.quarryFrame();
            long now = ScreenClock.ticks(level.getGameTime());
            BlockPos c = t.getBlockPos();
            Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().position();
            adopt(t, level, look, now);
            for (Aim a : aims) a.step(); // #526
            RiftBeamBatch<BeamAnchor> b = null;
            boolean low = t.lowPower.get();
            // the finish: green, folding into the controller, then the beacon (FULL only)
            boolean finishing = false;
            if (finishAt != Long.MIN_VALUE && look.extras()) {
                long f = now - finishAt;
                if (f < 0 || f > QuarryFrame.GREEN_TICKS + QuarryFrame.FOLD_TICKS + QuarryFrame.BEACON_TICKS) finishAt = Long.MIN_VALUE;
                else if (cam.distanceToSqr(c.getCenter()) < FAR * FAR * 4) {
                    b = batch(level);
                    if (b == null) return;
                    finishing = f < QuarryFrame.GREEN_TICKS + QuarryFrame.FOLD_TICKS;
                    if (finishing && finishPiece != null) {
                        float size = f < QuarryFrame.GREEN_TICKS ? 1 : 1 - QuarryFrame.ease((f - QuarryFrame.GREEN_TICKS) / (float) QuarryFrame.FOLD_TICKS);
                        double[] to = {c.getX() + 0.5, c.getY() + 1.5, c.getZ() + 0.5};
                        drawFrame(b, finishPiece, finishY, size, to, QuarryFrame.GREEN, QuarryFrame.GREEN);
                    }
                    if (f >= QuarryFrame.GREEN_TICKS) {
                        float fade = Math.min(1, (QuarryFrame.GREEN_TICKS + QuarryFrame.FOLD_TICKS + QuarryFrame.BEACON_TICKS - f) / 20F);
                        double x = c.getX() + 0.5, z = c.getZ() + 0.5, y = c.getY() + 2;
                        beacon.feed(b, x, y, z, x, y + BEACON_HEIGHT, z, QuarryFrame.GREEN, 0.22F, Math.max(0.05F, fade));
                    }
                }
            }
            int[] p = piece;
            // part 5: the waypoint beacon over the working chunk, whatever the animation setting (the owner switched it on);
            // #535: in #521's status colours, and green over the controller once the job is done
            boolean beaconDone = t.beacon.get() && !t.jobOn.get() && t.finished.get();
            if (t.beacon.get() && (p != null && t.jobOn.get() || beaconDone)) {
                double mx = beaconDone ? c.getX() + 0.5 : (p[0] + p[2] + 1) / 2.0, mz = beaconDone ? c.getZ() + 0.5 : (p[1] + p[3] + 1) / 2.0;
                double y = !beaconDone && measured ? frameY : c.getY() + 2;
                if (cam.distanceToSqr(mx, y, mz) < WAYPOINT_FAR * WAYPOINT_FAR) {
                    if (b == null) b = batch(level);
                    if (b == null) return;
                    waypoint.feed(b, mx, y, mz, mx, y + WAYPOINT_HEIGHT, mz, QuarryFrame.beaconRgb(t.stateNow(), low), 0.3F, 1F);
                }
            }
            if (p != null && t.jobOn.get() && !finishing && measured) {
                double mx = (p[0] + p[2] + 1) / 2.0, mz = (p[1] + p[3] + 1) / 2.0;
                if (cam.distanceToSqr(mx, frameY, mz) < FAR * FAR && level.hasChunk(p[0] >> 4, p[1] >> 4)) {
                    if (b == null) b = batch(level);
                    if (b == null) return;
                    QuarryFrame.Step step = moveStart == Long.MIN_VALUE || !look.extras() ? new QuarryFrame.Step(QuarryFrame.Phase.STAND, 1)
                            : QuarryFrame.walk(now - moveStart, walk);
                    sounds(t, level, step, now, mx, mz);
                    double[] mid = {mx, frameY, mz};
                    if (step.phase() == QuarryFrame.Phase.WALK && moveFrom != null) {
                        float k = QuarryFrame.ease(step.amount());
                        double[] at = {moveFrom[0] + (mx - moveFrom[0]) * k, moveFrom[1] + (frameY - moveFrom[1]) * k, moveFrom[2] + (mz - moveFrom[2]) * k};
                        folded(b, at, QuarryFrame.fillRgb(0));
                    } else if (step.phase() == QuarryFrame.Phase.FOLD && moveFrom != null && moveFrom.length > 3) {
                        // the old frame folding where it stood (its corners kept in moveFrom[3..])
                        int[] old = {(int) moveFrom[3], (int) moveFrom[4], (int) moveFrom[5], (int) moveFrom[6]};
                        drawFrame(b, old, moveFrom[1], 1 - QuarryFrame.ease(step.amount()), new double[]{moveFrom[0], moveFrom[1], moveFrom[2]},
                                QuarryFrame.PURPLE, QuarryFrame.fillRgb(QuarryFrame.FILL_STEPS));
                    } else {
                        float size = QuarryFrame.ease(step.size());
                        if (look.frame()) drawFrame(b, p, frameY, size, mid, QuarryFrame.PURPLE, QuarryFrame.fillRgb(t.fill.get()));
                        if (step.phase() == QuarryFrame.Phase.STAND) work(t, level, b, p, now, low, look);
                    }
                }
            }
            if (!heads.isEmpty() && t.jobOn.get() && !finishing) { // part 4b: the Extra Heads' frames, standing (no walk)
                for (HeadFx hf : heads) {
                    if (!hf.measure(level)) continue;
                    double mx = (hf.p[0] + hf.p[2] + 1) / 2.0, mz = (hf.p[1] + hf.p[3] + 1) / 2.0;
                    if (cam.distanceToSqr(mx, hf.frameY, mz) >= FAR * FAR) continue;
                    if (b == null) b = batch(level);
                    if (b == null) return;
                    int k = heads.indexOf(hf) + 1;
                    hf.draw(t, level, b, now, low, look, k < aims.length ? aims[k] : null);
                }
            }
            if (!ores.isEmpty()) {
                if (b == null) b = batch(level);
                if (b != null) ores(b, c, now);
            }
            if (!places.isEmpty()) {
                if (b == null) b = batch(level);
                if (b != null) places(b, now);
            }
        }

        /** #527 redesign: each block put back gets the head's beam from above (the frame's height, if known) down onto it. */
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
                double top = measured && frameY > y ? frameY - 0.15 : y + PLACE_HIGH;
                o.beam().feed(b, x, top, z, x, y, z, QuarryFrame.LASER, 0.05F, 1F - age / (float) PLACE_LIFE);
            }
        }

        /** Takes the piece from the controller's synced frame; a new one starts a move (FULL) from the old one. */
        private void adopt(QuarryTile t, ClientLevel level, QuarryFrame.Look look, long now) {
            var tag = t.frame.get();
            if (tag != pieceFrom) {
                boolean first = pieceFrom == null; // just came into view: no move, it stands where it is
                pieceFrom = tag;
                int[] next = QuarryTile.framePiece(tag);
                int ly = QuarryTile.frameLayer(tag);
                if (ly != layer) { // #525: the main head went down a layer: the feet follow
                    layer = ly;
                    if (measured) feet(foot, ground, layer, piece, frameY);
                }
                adoptHeads(QuarryTile.frameHeads(tag));
                if (!first && next != null && java.util.Arrays.equals(next, piece)) return; // part 4b: only an Extra Head's piece or fill changed
                int[] old = piece;
                double oldY = frameY;
                piece = next;
                measured = false;
                if (next != null && first) moveStart = Long.MIN_VALUE;
                else if (next != null) {
                    double nx = (next[0] + next[2] + 1) / 2.0, nz = (next[1] + next[3] + 1) / 2.0;
                    if (old != null && finishAt == Long.MIN_VALUE) { // the old frame folds, walks over and unfolds
                        double ox = (old[0] + old[2] + 1) / 2.0, oz = (old[1] + old[3] + 1) / 2.0;
                        moveFrom = new double[]{ox, oldY, oz, old[0], old[1], old[2], old[3]};
                        walk = QuarryFrame.walkTicks(Math.hypot(nx - ox, nz - oz));
                        moveStart = now;
                    } else { // a new job (or the next one after a finish): out of the controller, no fold first
                        BlockPos c = t.getBlockPos();
                        moveFrom = new double[]{c.getX() + 0.5, c.getY() + 1.5, c.getZ() + 0.5};
                        walk = QuarryFrame.walkTicks(Math.hypot(nx - c.getX() - 0.5, nz - c.getZ() - 0.5));
                        long from = finishAt != Long.MIN_VALUE ? finishAt + QuarryFrame.GREEN_TICKS + QuarryFrame.FOLD_TICKS : now;
                        moveStart = from - QuarryFrame.FOLD_TICKS;
                    }
                    unfoldSounded = false;
                }
            }
            if (piece != null && !measured) measure(level, piece);
        }

        /** Part 4b: the Extra Heads' pieces: a head on the same piece keeps its frame (and its measure); a new piece gets a new one. */
        private void adoptHeads(List<int[]> next) {
            List<HeadFx> out = new ArrayList<>(next.size());
            for (int[] p : next) {
                HeadFx keep = null;
                for (HeadFx h : heads)
                    if (h.p[0] == p[0] && h.p[1] == p[1] && h.p[2] == p[2] && h.p[3] == p[3] && h.p[4] == p[4] && h.p[5] == p[5]) keep = h;
                if (keep == null) keep = new HeadFx(p);
                else keep.update(p);
                out.add(keep);
            }
            heads.clear();
            heads.addAll(out);
        }

        /** The rail height and the pylons' feet ({@link #measureGround}). */
        private void measure(ClientLevel level, int[] p) {
            double y = measureGround(level, p, ground);
            if (Double.isNaN(y)) return;
            frameY = y;
            feet(foot, ground, layer, p, frameY);
            measured = true;
        }

        private void sounds(QuarryTile t, ClientLevel level, QuarryFrame.Step step, long now, double mx, double mz) {
            if (moveStart == Long.MIN_VALUE) return;
            long m = now - moveStart;
            if (m == 0 && moveFrom != null && moveFrom.length > 3) play(t, level, moveFrom[0], moveFrom[1], moveFrom[2], SoundEvents.PISTON_CONTRACT);
            if (step.phase() == QuarryFrame.Phase.UNFOLD && !unfoldSounded) {
                unfoldSounded = true;
                play(t, level, mx, frameY, mz, SoundEvents.PISTON_EXTEND);
            }
        }

        private static void play(QuarryTile t, ClientLevel level, double x, double y, double z, SoundEvent s) {
            level.playLocalSound(x, y, z, s, SoundSource.BLOCKS, QuarryFrame.walkVolume(volume(t)), 0.7F, false);
        }

        /**
         * Pylons, their crystals and the rails of piece {@code p} at rail height {@code y}, folded to {@code size} (1 open)
         * toward {@code to}. {@code body}: the pylons' colour; {@code crystal}: the crystals' colour.
         */
        private void drawFrame(RiftBeamBatch<BeamAnchor> b, int[] p, double y, float size, double[] to, int body, int crystal) {
            if (size <= 0.02F) return;
            double[][] corner = {{p[0] + 0.5, p[1] + 0.5}, {p[2] + 0.5, p[1] + 0.5}, {p[2] + 0.5, p[3] + 0.5}, {p[0] + 0.5, p[3] + 0.5}};
            double[][] at = new double[4][3];
            for (int i = 0; i < 4; i++) {
                at[i][0] = to[0] + (corner[i][0] - to[0]) * size;
                at[i][1] = to[1] + (y - to[1]) * size;
                at[i][2] = to[2] + (corner[i][1] - to[2]) * size;
            }
            for (int i = 0; i < 4; i++) {
                double footY = at[i][1] - (at[i][1] - foot[i]) * size;
                pylons[i].feed(b, at[i][0], footY, at[i][2], at[i][0], at[i][1], at[i][2], body, 0.07F, 0.6F);
                crystals[i].feed(b, at[i][0], at[i][1] - 0.6, at[i][2], at[i][0], at[i][1] + 0.9, at[i][2], crystal, 0.22F, 1F);
                double[] n = at[(i + 1) % 4];
                rails[i].feed(b, at[i][0], at[i][1], at[i][2], n[0], n[1], n[2], body, 0.05F, 0.8F);
            }
        }

        /** The walk: the four crystals folded together, moving. */
        private void folded(RiftBeamBatch<BeamAnchor> b, double[] at, int rgb) {
            for (int i = 0; i < 4; i++) {
                double ox = (i == 1 || i == 2 ? 0.35 : -0.35), oz = (i >= 2 ? 0.35 : -0.35);
                crystals[i].feed(b, at[0] + ox, at[1] - 0.6, at[2] + oz, at[0] + ox, at[1] + 0.9, at[2] + oz, rgb, 0.2F, 1F);
            }
        }

        /** The gantry and its head, the laser down to the block below it, the scan light and line. */
        private void work(QuarryTile t, ClientLevel level, RiftBeamBatch<BeamAnchor> b, int[] p, long now, boolean low, QuarryFrame.Look look) {
            double x0 = p[0], z0 = p[1], x1 = p[2] + 1, z1 = p[3] + 1, y = frameY;
            double gz = z0 + 0.5 + (z1 - z0 - 1) * QuarryFrame.gantry(now, low);
            double hx = x0 + 0.5 + (x1 - x0 - 1) * QuarryFrame.head(now, low);
            if (look.extras()) {
                gantry.feed(b, x0 + 0.5, y, gz, x1 - 0.5, y, gz, QuarryFrame.PURPLE, 0.06F, 0.9F);
                double[] s1 = QuarryFrame.round(x0 + 0.5, z0 + 0.5, x1 - 0.5, z1 - 0.5, QuarryFrame.scanLight(now, low));
                double[] s2 = QuarryFrame.round(x0 + 0.5, z0 + 0.5, x1 - 0.5, z1 - 0.5, QuarryFrame.scanLight(now, low) + 0.02F);
                scanLight.feed(b, s1[0], y + 0.05, s1[1], s2[0], y + 0.05, s2[1], QuarryFrame.SCAN, 0.09F, 1F);
                double sy = y - (y - p[5]) * QuarryFrame.scanLine(now, low);
                double[][] r = {{x0 + 0.5, z0 + 0.5}, {x1 - 0.5, z0 + 0.5}, {x1 - 0.5, z1 - 0.5}, {x0 + 0.5, z1 - 0.5}};
                for (int i = 0; i < 4; i++) {
                    double[] n = r[(i + 1) % 4];
                    scanLine[i].feed(b, r[i][0], sy, r[i][1], n[0], sy, n[1], QuarryFrame.SCAN, 0.03F, 0.5F);
                }
            }
            if (t.stateNow() != QuarryMath.State.RUNNING) return;
            Aim a = aims[0];
            if (a.set) { // #526: the beam ends on the block the head mines
                if (a.y < y - 0.3) laser.feed(b, a.x, y - 0.15, a.z, a.x, a.y, a.z, QuarryFrame.LASER, 0.05F, 1F);
                return;
            }
            int bx = (int) Math.floor(hx), bz = (int) Math.floor(gz);
            if (!level.hasChunk(bx >> 4, bz >> 4)) return;
            int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz);
            double ty = Math.max(p[5], Math.min(p[4] + 1, surface));
            if (ty >= y - 0.3) return;
            laser.feed(b, hx, y - 0.15, gz, hx, ty, gz, QuarryFrame.LASER, 0.05F, 1F);
        }

        /** Ore flashes: the ore glows, and a small beam runs from it home to the controller. */
        private void ores(RiftBeamBatch<BeamAnchor> b, BlockPos c, long now) {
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
                double hx = c.getX() + 0.5, hy = c.getY() + 1.5, hz = c.getZ() + 0.5;
                double k0 = QuarryFrame.ease(k), k1 = Math.min(1, k0 + 0.15);
                o.home().feed(b, x + (hx - x) * k0, y + (hy - y) * k0, z + (hz - z) * k0, x + (hx - x) * k1, y + (hy - y) * k1, z + (hz - z) * k1,
                        ORE_RGB, 0.06F, 1F);
            }
        }
    }

    /**
     * Part 4b: one Extra Head's frame: four pylons with crystals ({x0, z0, x1, z1, top, bottom, fill}: the fill colours them),
     * the rails, and its laser at work. It stands on its piece (no fold or walk). Light: frame and laser; Off: laser only.
     */
    static final class HeadFx {
        int[] p;
        double frameY;
        private final double[] foot = new double[4];
        private final int[] ground = new int[4];
        private boolean measured;
        private final Slot[] pylons = Fx.slots(4), crystals = Fx.slots(4), rails = Fx.slots(4);
        private final Slot laser = new Slot();

        HeadFx(int[] p) {
            this.p = p;
        }

        /** #525: the layer this head mines ({@code p[7]}; older tags have none). */
        private int layer() {
            return p.length > 7 ? p[7] : QuarryFrame.NO_LAYER;
        }

        /** A new tag for the same piece: the feet follow the layer (no world read). */
        void update(int[] next) {
            int old = layer();
            p = next;
            if (measured && layer() != old) feet(foot, ground, layer(), p, frameY);
        }

        /** The rail height and the feet, read once (from the heightmap here, #528: with the ring outside); false while its chunk is not loaded. */
        boolean measure(ClientLevel level) {
            if (measured) return true;
            double y = measureGround(level, p, ground);
            if (Double.isNaN(y)) return false;
            frameY = y;
            feet(foot, ground, layer(), p, frameY);
            measured = true;
            return true;
        }

        void draw(QuarryTile t, ClientLevel level, RiftBeamBatch<BeamAnchor> b, long now, boolean low, QuarryFrame.Look look, @Nullable Aim aim) {
            double y = frameY;
            if (look.frame()) {
                double[][] c = {{p[0] + 0.5, p[1] + 0.5}, {p[2] + 0.5, p[1] + 0.5}, {p[2] + 0.5, p[3] + 0.5}, {p[0] + 0.5, p[3] + 0.5}};
                int crystal = QuarryFrame.fillRgb(p.length > 6 ? p[6] : 0);
                for (int i = 0; i < 4; i++) {
                    pylons[i].feed(b, c[i][0], foot[i], c[i][1], c[i][0], y, c[i][1], QuarryFrame.PURPLE, 0.07F, 0.6F);
                    crystals[i].feed(b, c[i][0], y - 0.6, c[i][1], c[i][0], y + 0.9, c[i][1], crystal, 0.22F, 1F);
                    double[] n = c[(i + 1) % 4];
                    rails[i].feed(b, c[i][0], y, c[i][1], n[0], y, n[1], QuarryFrame.PURPLE, 0.05F, 0.8F);
                }
            }
            if (t.stateNow() != QuarryMath.State.RUNNING) return;
            if (aim != null && aim.set) { // #526: the beam ends on the block this head mines
                if (aim.y < y - 0.3) laser.feed(b, aim.x, y - 0.15, aim.z, aim.x, aim.y, aim.z, QuarryFrame.LASER, 0.05F, 1F);
                return;
            }
            double x0 = p[0], z0 = p[1], x1 = p[2] + 1, z1 = p[3] + 1;
            double gz = z0 + 0.5 + (z1 - z0 - 1) * QuarryFrame.gantry(now + 17, low);
            double hx = x0 + 0.5 + (x1 - x0 - 1) * QuarryFrame.head(now + 17, low);
            int bx = (int) Math.floor(hx), bz = (int) Math.floor(gz);
            if (!level.hasChunk(bx >> 4, bz >> 4)) return;
            int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz);
            double ty = Math.max(p[5], Math.min(p[4] + 1, surface));
            if (ty >= y - 0.3) return;
            laser.feed(b, hx, y - 0.15, gz, hx, ty, gz, QuarryFrame.LASER, 0.05F, 1F);
        }
    }
}
