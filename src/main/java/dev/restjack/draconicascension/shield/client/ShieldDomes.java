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
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayDeque;

/**
 * The Shield Gauntlet's dome (#500): a see-through sphere in the gauntlet's tier colour around each player whose shield
 * is up, faint in standby and brighter while active. The server sends each wearer's mode, tier and radius only when
 * they change ({@link ShieldNet.Dome}); this keeps them by entity id and draws them after the translucent particles,
 * like DA's other world marks.
 * <p>
 * Cost: one sphere of {@value #LON} x {@value #LAT} quads a dome, one batch a frame; only domes within
 * {@value #DRAW_RANGE} blocks of the camera; nothing while no shield is up. A dome whose player is no longer in the
 * world is dropped (the server sends it again when the player is seen again).
 * <p>
 * Step 3: a planted dome stays at its own middle, also while its wearer is out of sight; the server sends it again every
 * two seconds, and one not heard of for {@value #PLANTED_STALE} ticks is dropped. A broken shield shows as a faint grey
 * dome until it is back. A hit makes a ripple: a small ring on the dome's edge that grows and fades in
 * {@value #RIPPLE_TICKS} ticks (at most {@value #MAX_RIPPLES} at once, {@value #RING} quads each). The client setting
 * ({@code LookConfig.shieldDome}: Normal, Faint, Hidden; one for your own dome, one for others') scales the dome and its
 * ripples.
 */
public final class ShieldDomes {
    private ShieldDomes() {}

    static final int LON = 24, LAT = 12;
    static final double DRAW_RANGE = 96;
    /** Alpha: standby faint, active brighter; a broken shield fainter still, in grey. */
    static final int STANDBY_ALPHA = 0x18, ACTIVE_ALPHA = 0x48, BROKEN_ALPHA = 0x10, BROKEN_RGB = 0x808080;
    /** A planted dome not sent again for this long (ticks) is gone (its wearer left, or this player walked away). */
    static final int PLANTED_STALE = 120;
    /** A ripple's life (ticks), how many are kept, its ring's segments, start and end size and alpha. */
    static final int RIPPLE_TICKS = 10, MAX_RIPPLES = 24, RING = 12, RIPPLE_ALPHA = 0xA0;
    static final float RIPPLE_FROM = 0.25F, RIPPLE_TO = 1.4F, RIPPLE_WIDTH = 0.12F;

    /** A dome and the game time it was last heard of. */
    private record Known(ShieldNet.Dome dome, long heard) {}

    /** A ripple on {@code entity}'s dome at a point of its edge, from game time {@code start}. */
    private record Hit(int entity, float x, float y, float z, long start) {}

    private static final Int2ObjectOpenHashMap<Known> DOMES = new Int2ObjectOpenHashMap<>();
    private static final ArrayDeque<Hit> RIPPLES = new ArrayDeque<>();
    private static ClientLevel level;

    /** The sphere's unit points, made once: [lat][lon] of {x, y, z}. */
    private static final float[][][] UNIT = new float[LAT + 1][LON + 1][];
    /** The ring's unit circle, made once. */
    private static final float[] COS = new float[RING + 1], SIN = new float[RING + 1];

    static {
        for (int i = 0; i <= LAT; i++) {
            double phi = Math.PI * i / LAT;
            for (int j = 0; j <= LON; j++) {
                double theta = 2 * Math.PI * j / LON;
                UNIT[i][j] = new float[]{(float) (Math.sin(phi) * Math.cos(theta)), (float) Math.cos(phi), (float) (Math.sin(phi) * Math.sin(theta))};
            }
        }
        for (int i = 0; i <= RING; i++) {
            COS[i] = (float) Math.cos(2 * Math.PI * i / RING);
            SIN[i] = (float) Math.sin(2 * Math.PI * i / RING);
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

    private static ShieldMath.DomeLook look(Minecraft mc, int entity) {
        return LookConfig.shieldDome(mc.player != null && mc.player.getId() == entity);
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
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer vc = null;
        PoseStack.Pose pose = event.getPoseStack().last();
        var it = DOMES.int2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            Known k = it.next().getValue();
            ShieldNet.Dome d = k.dome();
            Vec3 c = middle(mc.level, d, partial);
            if (c == null && !d.planted() || d.planted() && now - k.heard() > PLANTED_STALE) {
                it.remove();
                continue;
            }
            if (c == null || c.distanceToSqr(cam) > (DRAW_RANGE + d.radius()) * (DRAW_RANGE + d.radius())) continue;
            int base = d.broken() ? BROKEN_ALPHA : d.modeEnum() == ShieldMath.Mode.ACTIVE ? ACTIVE_ALPHA : STANDBY_ALPHA;
            int alpha = look(mc, d.entity()).alpha(base);
            if (alpha <= 0) continue;
            int argb = alpha << 24 | (d.broken() ? BROKEN_RGB : LookGeo.C[ShieldMath.look(d.tier())]);
            if (vc == null) vc = source.getBuffer(RenderTypes.debugQuads());
            sphere(vc, pose, (float) (c.x - cam.x), (float) (c.y - cam.y), (float) (c.z - cam.z), d.radius(), argb);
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
            int alpha = look(mc, h.entity()).alpha(Math.round(RIPPLE_ALPHA * (1 - age / RIPPLE_TICKS)));
            if (alpha <= 0) continue;
            int argb = alpha << 24 | LookGeo.C[ShieldMath.look(k.dome().tier())];
            if (vc == null) vc = source.getBuffer(RenderTypes.debugQuads());
            float size = RIPPLE_FROM + (RIPPLE_TO - RIPPLE_FROM) * age / RIPPLE_TICKS;
            // a dome that goes with its wearer moves: keep the hit's direction from the middle (close enough for half a second)
            Vec3 n = new Vec3(h.x(), h.y(), h.z()).subtract(c).normalize();
            Vec3 at = c.add(n.scale(k.dome().radius()));
            ring(vc, pose, at.subtract(cam), n, size, argb);
        }
        if (vc != null) source.endBatch(RenderTypes.debugQuads());
    }

    private static void sphere(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float r, int c) {
        for (int i = 0; i < LAT; i++) {
            for (int j = 0; j < LON; j++) {
                v(vc, p, x, y, z, r, UNIT[i][j], c);
                v(vc, p, x, y, z, r, UNIT[i + 1][j], c);
                v(vc, p, x, y, z, r, UNIT[i + 1][j + 1], c);
                v(vc, p, x, y, z, r, UNIT[i][j + 1], c);
            }
        }
    }

    /** A flat ring of {@value #RING} quads at {@code at} (camera-relative), facing {@code n}, {@code size} across. */
    private static void ring(VertexConsumer vc, PoseStack.Pose p, Vec3 at, Vec3 n, float size, int c) {
        Vec3 a = Math.abs(n.y) < 0.9 ? new Vec3(0, 1, 0).cross(n).normalize() : new Vec3(1, 0, 0).cross(n).normalize();
        Vec3 b = n.cross(a);
        float outer = size / 2, inner = Math.max(0, outer - RIPPLE_WIDTH);
        for (int i = 0; i < RING; i++) {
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

    private static void v(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float r, float[] u, int c) {
        vc.addVertex(p, x + u[0] * r, y + u[1] * r, z + u[2] * r).setColor(c);
    }
}
