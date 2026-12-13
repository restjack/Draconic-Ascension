package dev.restjack.draconicascension.client;

import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.joml.Matrix4fc;

/**
 * This frame's crystal for a block renderer (#260), from {@link CrystalCache#crystal}: either a model drawn as before
 * (the far look, or the crystal shader with "Batched draws" off), or a seat in this frame's shared crystal shader draw
 * ({@link AuroraBatch}) with the crystal's colour and distance. Placed with {@link CachedGeo#submit}.
 */
public final class CrystalLook {
    private final ExtractedModel model;
    private final float[] xyzuv;
    private final float r, g, b, far;
    private final boolean upsideDown;

    private CrystalLook(ExtractedModel model, float[] xyzuv, float r, float g, float b, float far, boolean upsideDown) {
        this.model = model;
        this.xyzuv = xyzuv;
        this.r = r;
        this.g = g;
        this.b = b;
        this.far = far;
        this.upsideDown = upsideDown;
    }

    /** A model drawn on its own, as before. */
    public static CrystalLook of(ExtractedModel model) {
        return new CrystalLook(model, null, 0, 0, 0, 0, false);
    }

    /** The crystal shader in the shared draw: the crystal's cached vertices ({@link CachedGeo#shaderXyzuv}), colour and distance. */
    public static CrystalLook batched(float[] xyzuv, float r, float g, float b, float far, boolean upsideDown) {
        return new CrystalLook(null, xyzuv, r, g, b, far, upsideDown);
    }

    /** The model of a crystal drawn on its own; null for a batched one. */
    public ExtractedModel model() {
        return model;
    }

    /** Submits it through {@code mat} (local to block space; null = none), like {@link CachedGeo#submit}. */
    void submit(PoseStack pose, SubmitNodeCollector collector, Matrix4fc mat) {
        if (model != null) {
            CachedGeo.submit(pose, collector, model, mat);
            return;
        }
        pose.pushPose();
        if (mat != null) pose.mulPose(mat);
        AuroraBatch.add(pose.last().pose(), collector, xyzuv, r, g, b, far, upsideDown);
        pose.popPose();
    }
}
