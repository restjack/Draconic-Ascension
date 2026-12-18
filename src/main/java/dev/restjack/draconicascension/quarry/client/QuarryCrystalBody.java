package dev.restjack.draconicascension.quarry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.quarry.QuarrySwarm;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.IdentityHashMap;
import java.util.Map;

/**
 * #555: the Swarm crystal's faint body ({@link QuarrySwarm#crystalBody}). The crystal itself is Rift beams, which add
 * their light and write no depth, so the clouds, drawn later in the frame, painted over it wherever they were behind
 * it. This body is the crystal's own eight-sided shape, drawn after the beams with a faint glow of its colour (added
 * light, so the beams inside are not dimmed) and with its depth written: clouds behind the crystal now stay behind it,
 * and clouds in front still pass in front. The same trick as vanilla's dragon rays (a depth pass after the glow).
 * <p>
 * {@link QuarryFrameFx} hands over each crystal once a client tick, where it aims the crystal's beams (Full and Light,
 * near enough); a crystal not handed over for {@value #STALE} ticks is not drawn. One batch a frame for every quarry.
 */
final class QuarryCrystalBody {
    private QuarryCrystalBody() {}

    /** Ticks a crystal is still drawn after it was last handed over. */
    static final int STALE = 2;

    /** Vanilla's lightning look (added light, depth written), drawn into the main picture with the beams. */
    private static final RenderType BODY = RenderType.create("draconicascension_quarry_crystal_body",
            RenderSetup.builder(RenderPipelines.LIGHTNING).sortOnUpload().createRenderSetup());

    private record Body(double x, double y, double z, double size, double spin, int rgb, long seen) {}

    private static final Map<Object, Body> ALL = new IdentityHashMap<>();

    /** The crystal of quarry {@code key} this tick: its middle, half height, turn and colour. */
    static void show(Object key, double x, double y, double z, double size, double spin, int rgb, long now) {
        ALL.put(key, new Body(x, y, z, size, spin, rgb, now));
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
        ALL.values().removeIf(b -> now - b.seen() > STALE || now < b.seen());
        if (ALL.isEmpty()) return;
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        PoseStack.Pose pose = event.getPoseStack().last();
        VertexConsumer vc = source.getBuffer(BODY);
        int a = Math.round(QuarrySwarm.BODY_ALPHA * 255);
        for (Body b : ALL.values()) {
            int argb = a << 24 | (b.rgb() & 0xFFFFFF);
            for (double[][] t : QuarrySwarm.crystalBody(b.x() - cam.x, b.y() - cam.y, b.z() - cam.z, b.size(), b.spin())) {
                // a triangle as a quad with its last corner twice (the pipeline draws quads)
                for (int k = 0; k < 4; k++) {
                    double[] p = t[Math.min(k, 2)];
                    vc.addVertex(pose, (float) p[0], (float) p[1], (float) p[2]).setColor(argb);
                }
            }
        }
        source.endBatch(BODY);
    }
}
