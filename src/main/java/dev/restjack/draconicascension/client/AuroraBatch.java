package dev.restjack.draconicascension.client;

import com.brandon3055.brandonscore.client.shader.ShaderDraw;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4fc;

import java.nio.ByteBuffer;

/**
 * #260: the crystal-shader crystals of one frame in shared draws. Before, each crystal took a render type and a parameter buffer
 * of its own (Brandon's Core's {@code capture} and {@code withPose}), so each was its own draw. Now the first crystal of
 * a frame opens a draw (one render type, its clock taken once), and the next ones, up to {@link AuroraBatchLayout#SLOTS},
 * join it: their matrix, colour and distance go in the draw's entries ({@code ShaderDraw.capture(type, entries)}),
 * their vertices, untouched, carry the entry's index. The draw writes its crystals farthest first. Render thread only.
 */
public final class AuroraBatch {
    private AuroraBatch() {}

    /** The collector copies the pose it is given; the batched shader reads each crystal's own, so one never-pushed stack serves. */
    private static final PoseStack IDENTITY = new PoseStack();
    private static final float[] MODEL = new float[16];
    private static long frame;
    private static Draw open;

    private static Boolean available;

    /**
     * Whether the loaded Brandon's Core has {@code ShaderDraw.capture(type, extra)} (port.7). An older one keeps the
     * per-crystal draw instead of failing.
     */
    public static boolean available() {
        if (available == null) {
            try {
                ShaderDraw.class.getMethod("capture", RenderType.class, ByteBuffer.class);
                available = true;
            } catch (NoSuchMethodException e) {
                available = false;
                dev.restjack.draconicascension.DraconicAscension.LOG.warn("Brandon's Core has no batched shader draw (needs port.7 or newer); crystals are drawn one by one");
            }
        }
        return available;
    }

    /** Counts frames, so a draw never takes crystals from the next one. */
    public static void register() {
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Pre e) -> frame++);
    }

    /** Adds one crystal: {@code model} as the old draw's model matrix, {@code xyzuv} its cached vertices. */
    static void add(Matrix4fc model, SubmitNodeCollector collector, float[] xyzuv, float r, float g, float b, float far, boolean upsideDown) {
        Draw d = open;
        if (d == null || AuroraBatchLayout.needsNewDraw(d.used, d.drawn, d.frame, d.owner, frame, collector)) {
            open = d = new Draw(frame, collector);
            collector.submitCustomGeometry(IDENTITY, d.type, d::write);
        }
        int slot = d.used++;
        AuroraBatchLayout.put(d.entries, slot, model.get(MODEL), r, g, b, far, upsideDown);
        d.geo[slot] = xyzuv;
        d.xyz[slot * 3] = model.m30();
        d.xyz[slot * 3 + 1] = model.m31();
        d.xyz[slot * 3 + 2] = model.m32();
    }

    private static final class Draw {
        final ByteBuffer entries = AuroraBatchLayout.newEntries();
        /** One render type per draw: Brandon's Core uploads its block (clock) and these entries with it. */
        final RenderType type = ShaderDraw.capture(AuroraShader.batchedType(), entries);
        final float[][] geo = new float[AuroraBatchLayout.SLOTS][];
        final float[] xyz = new float[AuroraBatchLayout.SLOTS * 3];
        final int[] order = new int[AuroraBatchLayout.SLOTS];
        final long frame;
        final Object owner;
        int used;
        boolean drawn;

        Draw(long frame, Object owner) {
            this.frame = frame;
            this.owner = owner;
        }

        void write(PoseStack.Pose pose, VertexConsumer vc) {
            drawn = true;
            AuroraBatchLayout.VertexSink sink = (x, y, z, u, v) -> vc.addVertex(x, y, z).setUv(u, v);
            AuroraBatchLayout.backToFront(xyz, used, order);
            for (int i = 0; i < used; i++) AuroraBatchLayout.vertices(geo[order[i]], order[i], sink);
        }
    }
}
