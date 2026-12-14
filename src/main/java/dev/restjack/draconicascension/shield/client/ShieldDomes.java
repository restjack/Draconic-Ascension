package dev.restjack.draconicascension.shield.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.gadget.client.LookGeo;
import dev.restjack.draconicascension.shield.ShieldMath;
import dev.restjack.draconicascension.shield.ShieldNet;
import dev.restjack.draconicascension.ui.ScreenClock;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayDeque;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Shield Gauntlet's dome (#500): a see-through sphere in the gauntlet's tier colour around each player whose shield
 * is up, faint in standby and brighter while active. The server sends each wearer's mode, tier and radius only when
 * they change ({@link ShieldNet.Dome}); this keeps them by entity id and draws them after the translucent particles,
 * like DA's other world marks.
 * <p>
 * #506, the energy-shield look. Each dome is drawn in layers:
 * <ul>
 *   <li><b>Shell</b>: the faint tinted sphere ({@code debugQuads}), brighter toward its outline (a cheap fresnel: each
 *       point's alpha grows as the surface turns side-on to the camera) with a slow shimmer. Seen from outside, only
 *       the near half is drawn, so the ground under the dome is tinted once, like the ground around it.</li>
 *   <li><b>Grid</b>: DA's own hex energy grid ({@code textures/misc/shield_hex.png}, made by
 *       {@code tools/make_shield_gauntlet.py}) over the same sphere, emissive ({@code eyes}), drifting slowly up and
 *       around, also brighter toward the outline. Not on a broken shield.</li>
 *   <li><b>Ground ring</b>: a bright band where the dome meets the ground (planted, or a wearer standing on the ground):
 *       a soft ring on the floor and a short glow up the wall.</li>
 *   <li><b>Anchor</b> (planted only, nothing placed): a pulsing ring on the ground at the middle and a beam of light up
 *       from it.</li>
 *   <li>The hit ripple (step 3), as before.</li>
 *   <li><b>Countdown</b> (#509, a planted dome with a time limit): a ring on the ground around the anchor that shrinks
 *       from a full circle to nothing as the dome's time runs out, over a faint full ring.</li>
 * </ul>
 * #509: the whole sphere is drawn, the part under the ground at {@value #UNDER} of its brightness (it shows in holes
 * and caves); a dome planted in the air has no ground and shows its lower half like its top.
 * The gauntlet's Ground ring setting off ({@link ShieldNet.Dome#groundOff}): no ring, and shell and grid fade out over
 * the last {@value #GROUND_FADE} blocks above the ground, so the dome leaves no circle on the floor. The wearer's own
 * look setting ({@link ShieldNet.Dome#ownLook}) applies to their own view, with this computer's setting
 * ({@code LookConfig.shieldDome}); the fainter of the two wins.
 * <p>
 * Cost: per dome {@value #LON} x {@value #LAT} quads for the shell and at most as many for the grid (each grid quad is
 * sent in both windings, as the {@code eyes} pipeline culls back faces; one of the two is drawn), {@value #RING} x 3
 * quads of ground ring and a few for the anchor; two batches a frame. Only domes within {@value #DRAW_RANGE} blocks
 * of the camera, nothing while no shield is up. No allocation per vertex: the per-point shading goes into arrays made
 * once.
 * <p>
 * Step 3: a planted dome stays at its own middle, also while its wearer is out of sight; the server sends it again every
 * two seconds, and one not heard of for {@value #PLANTED_STALE} ticks is dropped. A broken shield shows as a faint grey
 * dome until it is back. A hit makes a ripple: a small ring on the dome's edge that grows and fades in
 * {@value #RIPPLE_TICKS} ticks (at most {@value #MAX_RIPPLES} at once, {@value #RIPPLE_SEG} quads each).
 */
public final class ShieldDomes {
    private ShieldDomes() {}

    static final int LON = 24, LAT = 12;
    static final double DRAW_RANGE = 96;
    /** Shell alpha: standby faint, active brighter; a broken shield fainter still, in grey. */
    static final int STANDBY_ALPHA = 0x18, ACTIVE_ALPHA = 0x48, BROKEN_ALPHA = 0x10, BROKEN_RGB = 0x808080;
    /** #506: grid alpha (the texture's own alpha on top), ground ring and anchor alpha, standby / active. */
    static final int GRID_STANDBY = 0x70, GRID_ACTIVE = 0xD0, RIM_STANDBY = 0x70, RIM_ACTIVE = 0xC0, ANCHOR_ALPHA = 0xA0;
    /** #506: the grid's tiles around the sphere and from top to bottom; its drift (tiles a tick) around and up. */
    static final float U_TILES = 8, V_TILES = 4, DRIFT_U = 0.0012F, DRIFT_V = -0.004F;
    /** #506: with the ground ring off, shell and grid fade out over this many blocks above the ground. */
    static final float GROUND_FADE = 1.25F;
    /**
     * #509: the part of the sphere under the ground is drawn at this share of its brightness: the shield is a full sphere
     * (mobs can't come in from below either), so it shows faintly in a dug hole or a cave, without a bright bowl through
     * the floor. Blocks hide it where there is no hole.
     */
    static final float UNDER = 0.3F;
    /** #506: the ground ring's segments, its width on the floor and its glow up the wall (blocks). */
    static final int RING = 48;
    static final float RIM_IN = 0.45F, RIM_OUT = 0.06F, RIM_UP = 0.5F, LIFT = 0.02F;
    /** #506: the anchor's ring radius and width, the beam's half width and height (at most the dome's radius). */
    static final float ANCHOR_R = 0.55F, ANCHOR_W = 0.12F, BEAM_W = 0.14F, BEAM_H = 3.5F;
    /** #509: the countdown ring's radius and width, its bright and faint alpha. */
    static final float TIMER_R = 1.05F, TIMER_W = 0.14F;
    static final int TIMER_ALPHA = 0xD0, TIMER_FAINT = 0x30;
    /** A planted dome not sent again for this long (ticks) is gone (its wearer left, or this player walked away). */
    static final int PLANTED_STALE = 120;
    /** A ripple's life (ticks), how many are kept, its ring's segments, start and end size and alpha. */
    static final int RIPPLE_TICKS = 10, MAX_RIPPLES = 24, RIPPLE_SEG = 12, RIPPLE_ALPHA = 0xA0;
    static final float RIPPLE_FROM = 0.25F, RIPPLE_TO = 1.4F, RIPPLE_WIDTH = 0.12F;

    static final Identifier HEX = Identifier.fromNamespaceAndPath(MODID, "textures/misc/shield_hex.png");
    /** Emissive, see-through, no depth write; made once. */
    static final RenderType GRID = RenderTypes.eyes(HEX);

    /** A dome and the game time it was last heard of. */
    private record Known(ShieldNet.Dome dome, long heard) {}

    /** A ripple on {@code entity}'s dome at a point of its edge, from game time {@code start}. */
    private record Hit(int entity, float x, float y, float z, long start) {}

    private static final Int2ObjectOpenHashMap<Known> DOMES = new Int2ObjectOpenHashMap<>();
    private static final ArrayDeque<Hit> RIPPLES = new ArrayDeque<>();
    private static ClientLevel level;

    /** The sphere's unit points, made once: [lat][lon] of {x, y, z}. */
    private static final float[][][] UNIT = new float[LAT + 1][LON + 1][];
    /** #506: each point's shimmer phase, made once. */
    private static final float[][] PHASE = new float[LAT + 1][LON + 1];
    /** #506: scratch, refilled for each dome: each point's brightness (0-1), and which quads face the camera. */
    private static final float[][] SHADE = new float[LAT + 1][LON + 1];
    private static final boolean[][] FACING = new boolean[LAT][LON];
    /** The ripple's and the ground ring's unit circles, made once. */
    private static final float[] COS = new float[RIPPLE_SEG + 1], SIN = new float[RIPPLE_SEG + 1];
    private static final float[] RCOS = new float[RING + 1], RSIN = new float[RING + 1];
    /** #506: the dome being drawn: its middle (camera-relative), radius, and how far the ground is below the middle (NaN: none). */
    private static float mx, my, mz, rad, drop;

    static {
        for (int i = 0; i <= LAT; i++) {
            double phi = Math.PI * i / LAT;
            for (int j = 0; j <= LON; j++) {
                double theta = 2 * Math.PI * j / LON;
                UNIT[i][j] = new float[]{(float) (Math.sin(phi) * Math.cos(theta)), (float) Math.cos(phi), (float) (Math.sin(phi) * Math.sin(theta))};
                PHASE[i][j] = (float) ((i * 7.31 + (j % LON) * 3.17) % (2 * Math.PI));
            }
        }
        for (int i = 0; i <= RIPPLE_SEG; i++) {
            COS[i] = (float) Math.cos(2 * Math.PI * i / RIPPLE_SEG);
            SIN[i] = (float) Math.sin(2 * Math.PI * i / RIPPLE_SEG);
        }
        for (int i = 0; i <= RING; i++) {
            RCOS[i] = (float) Math.cos(2 * Math.PI * i / RING);
            RSIN[i] = (float) Math.sin(2 * Math.PI * i / RING);
        }
    }

    /** A new world or dimension: the ids belong to the old one. True when it was new. */
    private static boolean newLevel(ClientLevel now) {
        if (now == level) return false;
        DOMES.clear();
        RIPPLES.clear();
        level = now;
        return true;
    }

    static void receive(ShieldNet.Dome dome) {
        ClientLevel now = Minecraft.getInstance().level;
        newLevel(now);
        boolean shown = dome.radius() > 0 && (dome.modeEnum() != ShieldMath.Mode.OFF || dome.broken());
        if (!shown) DOMES.remove(dome.entity());
        else DOMES.put(dome.entity(), new Known(dome, now == null ? 0 : ScreenClock.ticks(now.getGameTime())));
    }

    static void ripple(ShieldNet.Ripple r) {
        ClientLevel now = Minecraft.getInstance().level;
        newLevel(now);
        if (now == null || !DOMES.containsKey(r.entity())) return;
        if (RIPPLES.size() >= MAX_RIPPLES) RIPPLES.pollFirst();
        RIPPLES.addLast(new Hit(r.entity(), r.x(), r.y(), r.z(), ScreenClock.ticks(now.getGameTime())));
    }

    static void clear() {
        DOMES.clear();
        RIPPLES.clear();
        level = null;
    }

    /** How many domes are known (tests and the bench). */
    public static int count() {
        return DOMES.size();
    }

    /** Where a known dome's middle is this frame, or null when it can't be drawn (its wearer is gone). */
    private static Vec3 middle(ClientLevel lv, ShieldNet.Dome d, float partial) {
        if (d.planted()) return new Vec3(d.x(), d.y(), d.z());
        Entity e = lv.getEntity(d.entity());
        return e == null || e.isRemoved() ? null : e.getPosition(partial).add(0, e.getBbHeight() / 2, 0);
    }

    /**
     * #506: sets {@link #mx}, {@link #my}, {@link #mz} (camera-relative), {@link #rad} and {@link #drop} for {@code d}.
     * False when it can't be drawn now (its wearer is gone, or it is too far away).
     */
    private static boolean place(ClientLevel lv, ShieldNet.Dome d, float partial, Vec3 cam) {
        double x, y, z;
        float dr;
        if (d.planted()) {
            x = d.x();
            y = d.y();
            z = d.z();
            dr = d.drop() > 0 ? d.drop() : Float.NaN;
        } else {
            Entity e = lv.getEntity(d.entity());
            if (e == null || e.isRemoved()) return false;
            float h = e.getBbHeight() / 2;
            x = Mth.lerp(partial, e.xo, e.getX());
            y = Mth.lerp(partial, e.yo, e.getY()) + h;
            z = Mth.lerp(partial, e.zo, e.getZ());
            dr = e.onGround() ? h : Float.NaN;
        }
        double reach = DRAW_RANGE + d.radius();
        double dx = x - cam.x, dy = y - cam.y, dz = z - cam.z;
        if (dx * dx + dy * dy + dz * dz > reach * reach) return false;
        mx = (float) dx;
        my = (float) dy;
        mz = (float) dz;
        rad = d.radius();
        drop = dr;
        return true;
    }

    /** The look this computer draws {@code d} with: its setting for own / other domes, and for your own the gauntlet's too. */
    private static ShieldMath.DomeLook look(Minecraft mc, ShieldNet.Dome d) {
        boolean own = mc.player != null && mc.player.getId() == d.entity();
        ShieldMath.DomeLook look = LookConfig.shieldDome(own);
        return own ? look.fainter(d.ownLook()) : look;
    }

    static void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
        if (DOMES.isEmpty()) {
            RIPPLES.clear();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || newLevel(mc.level)) return;
        long now = ScreenClock.ticks(mc.level.getGameTime());
        float partial = ScreenClock.partialTick(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        float time = (now % 24000L) + partial;
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        PoseStack.Pose pose = event.getPoseStack().last();
        // pass 1: shells, ground rings, anchors and ripples (one see-through colour batch)
        VertexConsumer vc = null;
        var it = DOMES.int2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            Known k = it.next().getValue();
            ShieldNet.Dome d = k.dome();
            if (d.planted() ? now - k.heard() > PLANTED_STALE : mc.level.getEntity(d.entity()) == null) {
                it.remove();
                continue;
            }
            if (!place(mc.level, d, partial, cam)) continue;
            ShieldMath.DomeLook look = look(mc, d);
            boolean active = d.modeEnum() == ShieldMath.Mode.ACTIVE;
            int alpha = look.alpha(d.broken() ? BROKEN_ALPHA : active ? ACTIVE_ALPHA : STANDBY_ALPHA);
            if (alpha <= 0) continue;
            int rgb = d.broken() ? BROKEN_RGB : LookGeo.C[ShieldMath.look(d.tier())];
            if (vc == null) vc = source.getBuffer(RenderTypes.debugQuads());
            shade(time, d.groundOff());
            shell(vc, pose, rgb, alpha);
            if (d.broken()) continue;
            int lite = lighten(rgb, 0.35F);
            if (!d.groundOff()) rim(vc, pose, lite, look.alpha(active ? RIM_ACTIVE : RIM_STANDBY));
            if (d.planted()) anchor(vc, pose, lite, look.alpha(Math.round(ANCHOR_ALPHA * (0.75F + 0.25F * Mth.sin(time * 0.2F)))), time);
            if (d.planted() && d.total() > 0) {
                float left = d.left() - (now - k.heard()) - partial;
                timer(vc, pose, lite, look.alpha(TIMER_ALPHA), look.alpha(TIMER_FAINT), Mth.clamp(left / d.total(), 0F, 1F));
            }
        }
        for (var rit = RIPPLES.iterator(); rit.hasNext(); ) {
            Hit h = rit.next();
            float age = now - h.start() + partial;
            Known k = DOMES.get(h.entity());
            if (age >= RIPPLE_TICKS || k == null) {
                rit.remove();
                continue;
            }
            Vec3 c = middle(mc.level, k.dome(), partial);
            if (c == null) continue;
            int alpha = look(mc, k.dome()).alpha(Math.round(RIPPLE_ALPHA * (1 - age / RIPPLE_TICKS)));
            if (alpha <= 0) continue;
            int argb = alpha << 24 | LookGeo.C[ShieldMath.look(k.dome().tier())];
            if (vc == null) vc = source.getBuffer(RenderTypes.debugQuads());
            float size = RIPPLE_FROM + (RIPPLE_TO - RIPPLE_FROM) * age / RIPPLE_TICKS;
            // a dome that goes with its wearer moves: keep the hit's direction from the middle (close enough for half a second)
            Vec3 n = new Vec3(h.x(), h.y(), h.z()).subtract(c).normalize();
            Vec3 at = c.add(n.scale(k.dome().radius()));
            ripple(vc, pose, at.subtract(cam), n, size, argb);
        }
        if (vc != null) source.endBatch(RenderTypes.debugQuads());
        // pass 2: the hex grid (its own textured batch)
        VertexConsumer grid = null;
        float du = (time * DRIFT_U) % 1F, dv = (time * DRIFT_V) % 1F;
        it = DOMES.int2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            ShieldNet.Dome d = it.next().getValue().dome();
            if (d.broken() || !place(mc.level, d, partial, cam)) continue;
            int alpha = look(mc, d).alpha(d.modeEnum() == ShieldMath.Mode.ACTIVE ? GRID_ACTIVE : GRID_STANDBY);
            if (alpha <= 0) continue;
            if (grid == null) grid = source.getBuffer(GRID);
            shade(time, d.groundOff());
            grid(grid, pose, lighten(LookGeo.C[ShieldMath.look(d.tier())], 0.3F), alpha, du, dv);
        }
        if (grid != null) source.endBatch(GRID);
    }

    // ------------------------------------------------------------------ #506 shading

    /**
     * Fills {@link #SHADE} and {@link #FACING} for the dome in {@link #mx}..{@link #drop}: each point brighter as the
     * surface turns side-on to the camera, a slow shimmer, and with {@code groundOff} a fade to nothing at the ground.
     * Seen from outside, only the quads facing the camera are drawn.
     */
    private static void shade(float time, boolean groundOff) {
        boolean inside = mx * mx + my * my + mz * mz < rad * rad;
        float ground = Float.isNaN(drop) ? -rad : -drop;
        for (int i = 0; i <= LAT; i++) {
            for (int j = 0; j <= LON; j++) {
                float[] u = UNIT[i][j];
                float px = mx + u[0] * rad, py = my + u[1] * rad, pz = mz + u[2] * rad;
                float len = Mth.sqrt(px * px + py * py + pz * pz);
                float ndv = len < 1e-4F ? 1 : Math.abs(u[0] * px + u[1] * py + u[2] * pz) / len;
                float side = 1 - ndv;
                float s = (0.35F + 0.65F * side * side) * (0.85F + 0.15F * Mth.sin(time * 0.12F + PHASE[i][j]));
                float above = u[1] * rad - ground; // blocks above the ground (or the sphere's bottom)
                if (above < 0) s *= UNDER; // #509: the full sphere, faint under the ground
                else if (groundOff && above < GROUND_FADE) s *= UNDER + (1 - UNDER) * above / GROUND_FADE;
                SHADE[i][j] = s;
            }
        }
        for (int i = 0; i < LAT; i++) {
            for (int j = 0; j < LON; j++) {
                if (inside) {
                    FACING[i][j] = true;
                    continue;
                }
                float[] a = UNIT[i][j], b = UNIT[i + 1][j + 1];
                float nx = a[0] + b[0], ny = a[1] + b[1], nz = a[2] + b[2];
                // the quad faces the camera when its outward normal points back at it (the camera is at the origin)
                FACING[i][j] = nx * (mx + nx * rad / 2) + ny * (my + ny * rad / 2) + nz * (mz + nz * rad / 2) < 0;
            }
        }
    }

    private static int lighten(int rgb, float t) {
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        return Math.round(r + (255 - r) * t) << 16 | Math.round(g + (255 - g) * t) << 8 | Math.round(b + (255 - b) * t);
    }

    private static int argb(int alpha, float shade, int rgb) {
        return Math.max(0, Math.min(255, Math.round(alpha * shade))) << 24 | rgb;
    }

    // ------------------------------------------------------------------ layers

    /** The tinted shell: the quads that face the camera (all of them from inside). */
    private static void shell(VertexConsumer vc, PoseStack.Pose p, int rgb, int alpha) {
        for (int i = 0; i < LAT; i++) {
            for (int j = 0; j < LON; j++) {
                if (!FACING[i][j]) continue;
                if (SHADE[i][j] + SHADE[i + 1][j] + SHADE[i + 1][j + 1] + SHADE[i][j + 1] <= 0) continue;
                v(vc, p, i, j, argb(alpha, SHADE[i][j], rgb));
                v(vc, p, i + 1, j, argb(alpha, SHADE[i + 1][j], rgb));
                v(vc, p, i + 1, j + 1, argb(alpha, SHADE[i + 1][j + 1], rgb));
                v(vc, p, i, j + 1, argb(alpha, SHADE[i][j + 1], rgb));
            }
        }
    }

    private static void v(VertexConsumer vc, PoseStack.Pose p, int i, int j, int c) {
        float[] u = UNIT[i][j];
        vc.addVertex(p, mx + u[0] * rad, my + u[1] * rad, mz + u[2] * rad).setColor(c);
    }

    /** The hex grid: each facing quad in both windings (the pipeline culls back faces, so one is drawn). */
    private static void grid(VertexConsumer vc, PoseStack.Pose p, int rgb, int alpha, float du, float dv) {
        for (int i = 0; i < LAT; i++) {
            for (int j = 0; j < LON; j++) {
                if (!FACING[i][j]) continue;
                if (SHADE[i][j] + SHADE[i + 1][j] + SHADE[i + 1][j + 1] + SHADE[i][j + 1] <= 0) continue;
                g(vc, p, i, j, rgb, alpha, du, dv);
                g(vc, p, i + 1, j, rgb, alpha, du, dv);
                g(vc, p, i + 1, j + 1, rgb, alpha, du, dv);
                g(vc, p, i, j + 1, rgb, alpha, du, dv);
                g(vc, p, i, j, rgb, alpha, du, dv);
                g(vc, p, i, j + 1, rgb, alpha, du, dv);
                g(vc, p, i + 1, j + 1, rgb, alpha, du, dv);
                g(vc, p, i + 1, j, rgb, alpha, du, dv);
            }
        }
    }

    private static void g(VertexConsumer vc, PoseStack.Pose p, int i, int j, int rgb, int alpha, float du, float dv) {
        float[] u = UNIT[i][j];
        vc.addVertex(p, mx + u[0] * rad, my + u[1] * rad, mz + u[2] * rad).setColor(argb(alpha, SHADE[i][j], rgb))
                .setUv(j * U_TILES / LON + du, i * V_TILES / LAT + dv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LookGeo.FULL_BRIGHT)
                .setNormal(p, u[0], u[1], u[2]);
    }

    /**
     * The ground ring where the dome meets the ground ({@link #drop} under the middle): a band on the floor, bright at
     * the wall and fading inward (and a little outward), and a glow up the wall. Nothing when there is no ground under
     * the dome or it is lower than the dome reaches.
     */
    private static void rim(VertexConsumer vc, PoseStack.Pose p, int rgb, int alpha) {
        if (alpha <= 0 || Float.isNaN(drop) || drop >= rad - 0.05F) return;
        float y = my - drop + LIFT;
        float rr = Mth.sqrt(rad * rad - drop * drop);
        float up = Math.min(RIM_UP, rad - drop);
        float hy = drop - up, rUp = Mth.sqrt(Math.max(0, rad * rad - hy * hy));
        int bright = alpha << 24 | rgb, none = rgb;
        for (int k = 0; k < RING; k++) {
            ringQuad(vc, p, y, Math.max(0, rr - RIM_IN), rr, k, none, bright);
            ringQuad(vc, p, y, rr, rr + RIM_OUT, k, bright, none);
            // the wall glow: from the ring on the floor up the sphere
            float c0 = RCOS[k], s0 = RSIN[k], c1 = RCOS[k + 1], s1 = RSIN[k + 1];
            vc.addVertex(p, mx + c0 * rr, y, mz + s0 * rr).setColor(bright);
            vc.addVertex(p, mx + c1 * rr, y, mz + s1 * rr).setColor(bright);
            vc.addVertex(p, mx + c1 * rUp, y + up, mz + s1 * rUp).setColor(none);
            vc.addVertex(p, mx + c0 * rUp, y + up, mz + s0 * rUp).setColor(none);
        }
    }

    /** One segment of a flat ring at height {@code y}, from radius {@code r0} (colour {@code c0}) to {@code r1} ({@code c1}). */
    private static void ringQuad(VertexConsumer vc, PoseStack.Pose p, float y, float r0, float r1, int k, int c0, int c1) {
        vc.addVertex(p, mx + RCOS[k] * r0, y, mz + RSIN[k] * r0).setColor(c0);
        vc.addVertex(p, mx + RCOS[k] * r1, y, mz + RSIN[k] * r1).setColor(c1);
        vc.addVertex(p, mx + RCOS[k + 1] * r1, y, mz + RSIN[k + 1] * r1).setColor(c1);
        vc.addVertex(p, mx + RCOS[k + 1] * r0, y, mz + RSIN[k + 1] * r0).setColor(c0);
    }

    /**
     * A planted dome's anchor at its middle on the ground: a pulsing ring with a soft glow inside, and a beam of light
     * (two crossed quads) fading upward. Render only; nothing is placed.
     */
    private static void anchor(VertexConsumer vc, PoseStack.Pose p, int rgb, int alpha, float time) {
        if (alpha <= 0) return;
        float y = Float.isNaN(drop) ? my - Math.min(rad, 0.9F) + LIFT : my - drop + LIFT;
        int bright = alpha << 24 | rgb, soft = (alpha / 3) << 24 | rgb, none = rgb;
        float r = ANCHOR_R * (0.92F + 0.08F * Mth.sin(time * 0.2F));
        for (int k = 0; k < RING; k += 2) {
            int k2 = Math.min(RING, k + 2);
            anchorQuad(vc, p, y, r - ANCHOR_W, r, k, k2, soft, bright);
            anchorQuad(vc, p, y, r, r + ANCHOR_W, k, k2, bright, none);
            anchorQuad(vc, p, y, 0, r - ANCHOR_W, k, k2, soft, soft);
        }
        float h = Math.min(BEAM_H, rad);
        for (int a = 0; a < 2; a++) {
            float ox = a == 0 ? BEAM_W : 0, oz = a == 0 ? 0 : BEAM_W;
            vc.addVertex(p, mx - ox, y, mz - oz).setColor(bright);
            vc.addVertex(p, mx + ox, y, mz + oz).setColor(bright);
            vc.addVertex(p, mx + ox, y + h, mz + oz).setColor(none);
            vc.addVertex(p, mx - ox, y + h, mz - oz).setColor(none);
        }
    }

    /**
     * #509: a planted dome's countdown: a faint full ring around the anchor on the ground, and over it a bright arc that
     * covers {@code part} of the circle (1: all the time is left, 0: none).
     */
    private static void timer(VertexConsumer vc, PoseStack.Pose p, int rgb, int alpha, int faint, float part) {
        if (alpha <= 0) return;
        float y = (Float.isNaN(drop) ? my - Math.min(rad, 0.9F) + LIFT : my - drop + LIFT) + 0.005F;
        int bright = alpha << 24 | rgb, soft = faint << 24 | rgb;
        int lit = Math.round(part * RING);
        for (int k = 0; k < RING; k++) ringQuad(vc, p, y, TIMER_R, TIMER_R + TIMER_W, k, k < lit ? bright : soft, k < lit ? bright : soft);
    }

    private static void anchorQuad(VertexConsumer vc, PoseStack.Pose p, float y, float r0, float r1, int k, int k2, int c0, int c1) {
        vc.addVertex(p, mx + RCOS[k] * r0, y, mz + RSIN[k] * r0).setColor(c0);
        vc.addVertex(p, mx + RCOS[k] * r1, y, mz + RSIN[k] * r1).setColor(c1);
        vc.addVertex(p, mx + RCOS[k2] * r1, y, mz + RSIN[k2] * r1).setColor(c1);
        vc.addVertex(p, mx + RCOS[k2] * r0, y, mz + RSIN[k2] * r0).setColor(c0);
    }

    /** A flat ring of {@value #RIPPLE_SEG} quads at {@code at} (camera-relative), facing {@code n}, {@code size} across. */
    private static void ripple(VertexConsumer vc, PoseStack.Pose p, Vec3 at, Vec3 n, float size, int c) {
        Vec3 a = Math.abs(n.y) < 0.9 ? new Vec3(0, 1, 0).cross(n).normalize() : new Vec3(1, 0, 0).cross(n).normalize();
        Vec3 b = n.cross(a);
        float outer = size / 2, inner = Math.max(0, outer - RIPPLE_WIDTH);
        for (int i = 0; i < RIPPLE_SEG; i++) {
            ringV(vc, p, at, a, b, inner, COS[i], SIN[i], c);
            ringV(vc, p, at, a, b, outer, COS[i], SIN[i], c);
            ringV(vc, p, at, a, b, outer, COS[i + 1], SIN[i + 1], c);
            ringV(vc, p, at, a, b, inner, COS[i + 1], SIN[i + 1], c);
        }
    }

    private static void ringV(VertexConsumer vc, PoseStack.Pose p, Vec3 at, Vec3 a, Vec3 b, float r, float cos, float sin, int c) {
        vc.addVertex(p, (float) (at.x + (a.x * cos + b.x * sin) * r), (float) (at.y + (a.y * cos + b.y * sin) * r),
                (float) (at.z + (a.z * cos + b.z * sin) * r)).setColor(c);
    }
}
