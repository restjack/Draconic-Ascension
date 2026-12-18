package dev.restjack.draconicascension.quarry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.quarry.QuarryFrame;
import dev.restjack.draconicascension.quarry.QuarryJobCard;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryRing;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * #585: the progress ring round the Quarry Crystal ({@link QuarryRing}): a flat ring on top of the casings that fills
 * clockwise from north with the job's progress, in the state colours. Full: a faint track under it; Light: the lit part
 * only; Off: none. Handed over once a client tick from {@link QuarryFrameFx} (the progress is read again only when the
 * synced map changes); drawn within {@value QuarryRing#RANGE} blocks, at most {@value QuarryRing#SEGMENTS_FULL} small
 * quads a quarry, all quarries in one batch.
 */
final class QuarryRingFx {
    private QuarryRingFx() {}

    private static final int TRACK_ALPHA = 0x30, LIT_ALPHA = 0xC8;

    private static final class Ring {
        long seen;
        int rgb = QuarryRing.NONE;
        double progress;
        Object mapFrom;
        int stepFrom = -1;
    }

    private static final Map<BlockPos, Ring> ALL = new HashMap<>();

    /** Once a client tick for each quarry the client has. */
    static void show(QuarryTile t, long now) {
        Ring r = ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Ring());
        r.seen = now;
        QuarryMath.State st = t.stateNow();
        r.rgb = t.isFormed() ? QuarryRing.rgb(st, t.jobOn.get()) : QuarryRing.NONE;
        if (r.rgb == QuarryRing.NONE) return;
        if (st == QuarryMath.State.FINISHED) {
            r.progress = 1;
            return;
        }
        Object m = t.map.get();
        int step = t.fill.get();
        if (m != r.mapFrom || step != r.stepFrom) { // the map is read again only when it changes
            r.mapFrom = m;
            r.stepFrom = step;
            r.progress = QuarryJobCard.progress(QuarryTile.mapOf(t.map.get()), t.total.get(), step, QuarryFrame.FILL_STEPS, false, 0, 0);
        }
    }

    static void clear() {
        ALL.clear();
    }

    static void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
        if (ALL.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ALL.clear();
            return;
        }
        long now = ScreenClock.ticks(mc.level.getGameTime());
        ALL.values().removeIf(r -> now - r.seen > 5 || now < r.seen);
        int segs = QuarryRing.segments(LookConfig.quarryFrame());
        if (ALL.isEmpty() || segs <= 0) return;
        boolean track = LookConfig.quarryFrame().extras();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        PoseStack.Pose pose = event.getPoseStack().last();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer vc = null;
        double far = QuarryRing.RANGE * (double) QuarryRing.RANGE;
        for (Map.Entry<BlockPos, Ring> e : ALL.entrySet()) {
            Ring r = e.getValue();
            if (r.rgb == QuarryRing.NONE) continue;
            BlockPos c = e.getKey();
            double cx = c.getX() + 0.5, cy = c.getY() + 1.03, cz = c.getZ() + 0.5;
            if (cam.distanceToSqr(cx, cy, cz) > far) continue;
            if (vc == null) vc = source.getBuffer(RenderTypes.debugQuads());
            int lit = QuarryRing.lit(r.progress, segs);
            for (int k = 0; k < segs; k++) {
                boolean on = k < lit;
                if (!on && !track) continue;
                int argb = (on ? LIT_ALPHA : TRACK_ALPHA) << 24 | (r.rgb & 0xFFFFFF);
                piece(vc, pose, cx - cam.x, cy - cam.y, cz - cam.z, k, segs, argb);
            }
        }
        if (vc != null) source.endBatch(RenderTypes.debugQuads());
    }

    /** Piece {@code k} of {@code n} of the ring, clockwise from north seen from above, both sides. */
    private static void piece(VertexConsumer vc, PoseStack.Pose p, double x, double y, double z, int k, int n, int c) {
        double gap = 0.12 / n; // a hair between pieces
        double a0 = Math.PI * 2 * k / n + gap, a1 = Math.PI * 2 * (k + 1) / n - gap;
        double ri = QuarryRing.RADIUS - QuarryRing.WIDTH / 2, ro = QuarryRing.RADIUS + QuarryRing.WIDTH / 2;
        float yy = (float) y;
        float ax = (float) (x + Math.sin(a0) * ri), az = (float) (z - Math.cos(a0) * ri);
        float bx = (float) (x + Math.sin(a0) * ro), bz = (float) (z - Math.cos(a0) * ro);
        float cx = (float) (x + Math.sin(a1) * ro), cz = (float) (z - Math.cos(a1) * ro);
        float dx = (float) (x + Math.sin(a1) * ri), dz = (float) (z - Math.cos(a1) * ri);
        vc.addVertex(p, ax, yy, az).setColor(c);
        vc.addVertex(p, bx, yy, bz).setColor(c);
        vc.addVertex(p, cx, yy, cz).setColor(c);
        vc.addVertex(p, dx, yy, dz).setColor(c);
        vc.addVertex(p, dx, yy, dz).setColor(c);
        vc.addVertex(p, cx, yy, cz).setColor(c);
        vc.addVertex(p, bx, yy, bz).setColor(c);
        vc.addVertex(p, ax, yy, az).setColor(c);
    }
}
