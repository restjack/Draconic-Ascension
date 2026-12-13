package dev.restjack.draconicascension.shield.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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

/**
 * The Shield Gauntlet's dome (#500): a see-through sphere in the gauntlet's tier colour around each player whose shield
 * is up, faint in standby and brighter while active. The server sends each wearer's mode, tier and radius only when
 * they change ({@link ShieldNet.Dome}); this keeps them by entity id and draws them after the translucent particles,
 * like DA's other world marks.
 * <p>
 * Cost: one sphere of {@value #LON} x {@value #LAT} quads a dome, one batch a frame; only domes within
 * {@value #DRAW_RANGE} blocks of the camera; nothing while no shield is up. A dome whose player is no longer in the
 * world is dropped (the server sends it again when the player is seen again).
 */
public final class ShieldDomes {
    private ShieldDomes() {}

    static final int LON = 24, LAT = 12;
    static final double DRAW_RANGE = 96;
    /** Alpha: standby faint, active brighter. */
    static final int STANDBY_ALPHA = 0x18, ACTIVE_ALPHA = 0x48;

    private static final Int2ObjectOpenHashMap<ShieldNet.Dome> DOMES = new Int2ObjectOpenHashMap<>();
    private static ClientLevel level;

    /** The sphere's unit points, made once: [lat][lon] of {x, y, z}. */
    private static final float[][][] UNIT = new float[LAT + 1][LON + 1][];

    static {
        for (int i = 0; i <= LAT; i++) {
            double phi = Math.PI * i / LAT;
            for (int j = 0; j <= LON; j++) {
                double theta = 2 * Math.PI * j / LON;
                UNIT[i][j] = new float[]{(float) (Math.sin(phi) * Math.cos(theta)), (float) Math.cos(phi), (float) (Math.sin(phi) * Math.sin(theta))};
            }
        }
    }

    static void receive(ShieldNet.Dome dome) {
        ClientLevel now = Minecraft.getInstance().level;
        if (now != level) { // a new world or dimension: the ids belong to the old one
            DOMES.clear();
            level = now;
        }
        if (dome.modeEnum() == ShieldMath.Mode.OFF || dome.radius() <= 0) DOMES.remove(dome.entity());
        else DOMES.put(dome.entity(), dome);
    }

    static void clear() {
        DOMES.clear();
        level = null;
    }

    /** True while any dome is known (tests and the bench). */
    public static int count() {
        return DOMES.size();
    }

    static void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
        if (DOMES.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (mc.level != level) { // a new world or dimension: the ids belong to the old one
            DOMES.clear();
            level = mc.level;
            return;
        }
        float partial = ScreenClock.partialTick(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer vc = null;
        PoseStack.Pose pose = event.getPoseStack().last();
        var it = DOMES.int2ObjectEntrySet().fastIterator();
        while (it.hasNext()) {
            ShieldNet.Dome d = it.next().getValue();
            Entity e = mc.level.getEntity(d.entity());
            if (e == null || e.isRemoved()) {
                it.remove();
                continue;
            }
            Vec3 c = e.getPosition(partial).add(0, e.getBbHeight() / 2, 0);
            if (c.distanceToSqr(cam) > (DRAW_RANGE + d.radius()) * (DRAW_RANGE + d.radius())) continue;
            int alpha = d.modeEnum() == ShieldMath.Mode.ACTIVE ? ACTIVE_ALPHA : STANDBY_ALPHA;
            int argb = alpha << 24 | LookGeo.C[ShieldMath.look(d.tier())];
            if (vc == null) vc = source.getBuffer(RenderTypes.debugQuads());
            sphere(vc, pose, (float) (c.x - cam.x), (float) (c.y - cam.y), (float) (c.z - cam.z), d.radius(), argb);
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

    private static void v(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float r, float[] u, int c) {
        vc.addVertex(p, x + u[0] * r, y + u[1] * r, z + u[2] * r).setColor(c);
    }
}
