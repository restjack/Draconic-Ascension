package dev.restjack.draconicascension.client;

import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.brandonscore.client.shader.ShaderDraw;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4fc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Static geometry captured once, in its own local space, and drawn each frame through the pose stack (job 21 R1): a
 * renderer keeps one per tier / state, and animates it with a matrix instead of building every vertex again each frame.
 * <p>
 * Shader batches (DE's crystal and core shaders) keep their vertices too, but take a fresh snapshot of the shader's
 * parameters in {@link #frame()} (time, colour, mipmap, set just before, as the old per-frame code did), so they animate
 * exactly as before. Their model matrix comes from the pose ({@link ExtractedModel#submit}), so the cached local vertices
 * land where the old block-space ones did.
 */
public final class CachedGeo {
    private final RenderType[] asked;
    private final boolean[] shaded;
    private final List<ExtractedModel.Batch> batches;
    private final ExtractedModel still;
    private final boolean anyShader;

    private CachedGeo(List<RenderType> asked, ExtractedModel model) {
        this.asked = asked.toArray(new RenderType[0]);
        this.batches = model.batches();
        this.shaded = new boolean[batches.size()];
        boolean any = false;
        for (int i = 0; i < shaded.length; i++) any |= shaded[i] = ShaderDraw.hasParameters(batches.get(i).type());
        this.anyShader = any;
        this.still = model;
    }

    /** Runs {@code draw} once into a capture (its vertices in local space) and keeps the result. */
    public static CachedGeo capture(Consumer<MultiBufferSource> draw) {
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        List<RenderType> asked = new ArrayList<>();
        draw.accept(new MultiBufferSource() {
            @Override
            public VertexConsumer getBuffer(RenderType type) {
                asked.add(type);
                return capture.getBuffer(type);
            }
        });
        return new CachedGeo(asked, capture.finish());
    }

    /**
     * This frame's model: the same vertex lists, with shader batches given a new parameter snapshot. Call it where the
     * shader's parameters are set (extraction). Without a shader batch it is the cached model itself, no allocation.
     */
    public ExtractedModel frame() {
        if (!anyShader) return still;
        List<ExtractedModel.Batch> out = new ArrayList<>(batches.size());
        for (int i = 0; i < batches.size(); i++) {
            ExtractedModel.Batch b = batches.get(i);
            out.add(shaded[i] ? new ExtractedModel.Batch(ShaderDraw.capture(asked[i]), b.vertices()) : b);
        }
        return new ExtractedModel(out);
    }

    /** Vertices held (for the report / debugging). */
    public int vertices() {
        int n = 0;
        for (ExtractedModel.Batch b : batches) n += b.vertices().size();
        return n;
    }

    /**
     * Draws the plain (non-shader) batches with every vertex's colour and light replaced, for geometry whose only
     * per-frame change is a tint (the Compact Core's inner sphere). Same vertex path as {@link ExtractedModel#submit}.
     */
    public void submitTinted(PoseStack pose, SubmitNodeCollector collector, int argb, int light) {
        for (int i = 0; i < batches.size(); i++) {
            if (shaded[i]) continue;
            List<ExtractedModel.Vertex> verts = batches.get(i).vertices();
            collector.submitCustomGeometry(pose, batches.get(i).type(), (p, vc) -> {
                for (ExtractedModel.Vertex v : verts) {
                    vc.addVertex(p, v.x(), v.y(), v.z()).setColor(argb).setUv(v.u(), v.v()).setOverlay(v.overlay()).setLight(light)
                            .setNormal(p, v.nx(), v.ny(), v.nz());
                }
            });
        }
    }

    /** Submits {@code model} through {@code mat} (local to block space; null = none). */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, ExtractedModel model, Matrix4fc mat) {
        if (model == null) return;
        if (mat == null) {
            model.submit(pose, collector);
            return;
        }
        pose.pushPose();
        pose.mulPose(mat);
        model.submit(pose, collector);
        pose.popPose();
    }
}
