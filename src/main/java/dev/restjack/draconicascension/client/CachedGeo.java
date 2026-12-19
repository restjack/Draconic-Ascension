package dev.restjack.draconicascension.client;

import codechicken.lib.vec.Matrix4;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.brandonscore.client.shader.ShaderDraw;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.joml.Matrix4f;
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

    /**
     * #260: the shader batches' vertices as x, y, z, u, v each, in the order they were captured (what the old draw sent
     * the shader), for {@link AuroraBatch}.
     */
    public float[] shaderXyzuv() {
        int n = 0;
        for (int i = 0; i < shaded.length; i++) if (shaded[i]) n += batches.get(i).vertices().size();
        float[] out = new float[n * 5];
        int o = 0;
        for (int i = 0; i < shaded.length; i++) {
            if (!shaded[i]) continue;
            for (ExtractedModel.Vertex v : batches.get(i).vertices()) {
                out[o++] = v.x();
                out[o++] = v.y();
                out[o++] = v.z();
                out[o++] = v.u();
                out[o++] = v.v();
            }
        }
        return out;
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
     * <p>
     * #425: in the level a solid model goes to the GPU steel draw instead ({@link SteelDraw#takeTinted}), with the tint and
     * light in its uniform block: the same colour, light and place, but no vertex written on the CPU each frame. A
     * see-through one only with "GPU glass" on, as for {@link #submit}.
     */
    public void submitTinted(PoseStack pose, SubmitNodeCollector collector, int argb, int light) {
        if (!anyShader && SteelDraw.takeTinted(pose, collector, still, null, argb, light)) return;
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

    /**
     * #596 follow-up: as {@link #submitTinted(PoseStack, SubmitNodeCollector, int, int)}, for a see-through model whose
     * renderer chose the GPU glass draw ({@code glassOnCard}: the Compact Energy Core's shell with "GPU shell" on). Where
     * the card cannot take it, or with {@code glassOnCard} false, exactly the same as that method.
     */
    public void submitTinted(PoseStack pose, SubmitNodeCollector collector, int argb, int light, boolean glassOnCard) {
        if (glassOnCard && !anyShader && SteelDraw.takeGlassTinted(pose, collector, still, null, argb, light)) return;
        submitTinted(pose, collector, argb, light);
    }

    /**
     * Submits {@code model} through {@code mat} (local to block space; null = none). #359: a still part in the level
     * (a steel ring, the Rift rim, the Solar posts) goes to the frame's GPU draw instead ({@link SteelDraw}), with the
     * same pose; anything else, or with "GPU steel" off, is written vertex by vertex as before.
     */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, ExtractedModel model, Matrix4fc mat) {
        if (model == null) return;
        if (SteelDraw.take(pose, collector, model, mat)) return;
        if (mat == null) {
            model.submit(pose, collector);
            return;
        }
        pose.pushPose();
        pose.mulPose(mat);
        model.submit(pose, collector);
        pose.popPose();
    }

    /**
     * #431: as {@link #submit(PoseStack, SubmitNodeCollector, ExtractedModel, Matrix4fc)}, for a see-through part whose
     * renderer chose the GPU glass draw ({@code glassOnCard}: the Solar Crystal's shell and gems, from
     * {@link dev.restjack.draconicascension.LookConfig#solarGpuGlass}). Where the card cannot take it (icons, screen
     * previews, outside the level, a shader-pack mod) or with {@code glassOnCard} false, the same as {@link #submit}.
     */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, ExtractedModel model, Matrix4fc mat, boolean glassOnCard) {
        if (model == null) return;
        if (glassOnCard && SteelDraw.takeGlass(pose, collector, model, mat)) return;
        submit(pose, collector, model, mat);
    }

    /** #260: submits this frame's crystal ({@link CrystalCache#crystal}) through {@code mat}, like a model. */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, CrystalLook crystal, Matrix4fc mat) {
        if (crystal != null) crystal.submit(pose, collector, mat);
    }

    /**
     * CCL's {@code Matrix4.toMatrix4f()} written into {@code dest} instead of a new matrix: the same values set in the
     * same order on a fresh identity, so the result is the one the old call gave (#261).
     */
    public static Matrix4f toMatrix4f(Matrix4 m, Matrix4f dest) {
        dest.identity();
        dest.m00((float) m.m00);
        dest.m01((float) m.m01);
        dest.m02((float) m.m02);
        dest.m03((float) m.m03);
        dest.m10((float) m.m10);
        dest.m11((float) m.m11);
        dest.m12((float) m.m12);
        dest.m13((float) m.m13);
        dest.m20((float) m.m20);
        dest.m21((float) m.m21);
        dest.m22((float) m.m22);
        dest.m23((float) m.m23);
        dest.m30((float) m.m30);
        dest.m31((float) m.m31);
        dest.m32((float) m.m32);
        dest.m33((float) m.m33);
        dest.transpose();
        return dest;
    }
}
