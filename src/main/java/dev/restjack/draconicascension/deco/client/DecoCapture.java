package dev.restjack.draconicascension.deco.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.client.gui.Font;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.OrderedSubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.MovingBlockRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * #365: a {@link SubmitNodeCollector} that draws nothing: it keeps what the look code submits, in the space of the pose
 * it was given, so the Decorative Crystal's Still look can be captured once from the very code the block renderer runs
 * ({@link DecoLooks#submit}) and baked into the chunk mesh ({@link DecoStaticMeshes}). It runs each custom geometry
 * callback at once into a recording buffer ({@link Batch}) and keeps block model quads moved by the pose
 * ({@link BlockQuad}). Nothing else is used by the looks; any other submit fails loudly.
 */
final class DecoCapture implements SubmitNodeCollector {
    /** One custom geometry submit: its render type and vertices, as the buffer got them (pose applied). */
    record Batch(RenderType type, float[] xyz, float[] uv, float[] normal, int[] argb, int[] light, int count) {}

    /** One block model quad (the Chaos prism): corners moved by the pose, its face turned with it. */
    record BlockQuad(BakedQuad quad, float[] xyz, Direction face, int light) {}

    final List<Batch> batches = new ArrayList<>();
    final List<BlockQuad> blockQuads = new ArrayList<>();

    @Override
    public void submitCustomGeometry(PoseStack poseStack, RenderType renderType, SubmitNodeCollector.CustomGeometryRenderer renderer) {
        Recorder r = new Recorder();
        renderer.render(poseStack.last(), r);
        batches.add(r.finish(renderType));
    }

    @Override
    public void submitBlockModel(PoseStack poseStack, RenderType renderType, List<BlockStateModelPart> parts, int[] tintLayers, int lightCoords,
                                 int overlayCoords, int outlineColor) {
        Matrix4f m = poseStack.last().pose();
        Vector3f v = new Vector3f();
        for (BlockStateModelPart part : parts)
            for (int d = -1; d < 6; d++)
                for (BakedQuad q : part.getQuads(d < 0 ? null : Direction.values()[d])) {
                    float[] xyz = new float[12];
                    for (int k = 0; k < 4; k++) {
                        m.transformPosition(q.position(k), v);
                        xyz[k * 3] = v.x;
                        xyz[k * 3 + 1] = v.y;
                        xyz[k * 3 + 2] = v.z;
                    }
                    Vector3f n = poseStack.last().transformNormal(q.direction().getUnitVec3f(), new Vector3f());
                    blockQuads.add(new BlockQuad(q, xyz, Direction.getApproximateNearest(n.x, n.y, n.z), lightCoords));
                }
    }

    /** Records vertices the way Brandon's Core's ExtractedModel builder does: a vertex is kept when the next one starts. */
    private static final class Recorder implements VertexConsumer {
        private final FloatArrayList xyz = new FloatArrayList(), uv = new FloatArrayList(), normal = new FloatArrayList();
        private final IntArrayList argb = new IntArrayList(), light = new IntArrayList();
        private boolean pending;
        private float x, y, z, u, v, nx, ny, nz;
        private int color = -1, lightCoords;

        private void flush() {
            if (!pending) return;
            xyz.add(x);
            xyz.add(y);
            xyz.add(z);
            uv.add(u);
            uv.add(v);
            normal.add(nx);
            normal.add(ny);
            normal.add(nz);
            argb.add(color);
            light.add(lightCoords);
            pending = false;
        }

        Batch finish(RenderType type) {
            flush();
            return new Batch(type, xyz.toFloatArray(), uv.toFloatArray(), normal.toFloatArray(), argb.toIntArray(), light.toIntArray(), argb.size());
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            flush();
            this.x = x;
            this.y = y;
            this.z = z;
            pending = true;
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            return setColor(a << 24 | r << 16 | g << 8 | b);
        }

        @Override
        public VertexConsumer setColor(int color) {
            this.color = color;
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.u = u;
            this.v = v;
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            return this; // overlay: always none for these looks
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            lightCoords = u | v << 16;
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            nx = x;
            ny = y;
            nz = z;
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            return this; // lines become tubes of one width (DecoStaticGeo.LINE_HALF)
        }
    }

    // ---------------------------------------------------------------- not used by the looks

    private static UnsupportedOperationException unused(String what) {
        return new UnsupportedOperationException("#365 capture: the Decorative Crystal looks do not use " + what);
    }

    @Override
    public OrderedSubmitNodeCollector order(int order) {
        return this;
    }

    @Override
    public void submitShadow(PoseStack poseStack, float radius, List<EntityRenderState.ShadowPiece> pieces) {
        throw unused("shadows");
    }

    @Override
    public void submitNameTag(PoseStack poseStack, @Nullable Vec3 nameTagAttachment, int offset, Component name, boolean seeThrough, int lightCoords,
                              double distanceToCameraSq, CameraRenderState camera) {
        throw unused("name tags");
    }

    @Override
    public void submitText(PoseStack poseStack, float x, float y, FormattedCharSequence string, boolean dropShadow, Font.DisplayMode displayMode,
                           int lightCoords, int color, int backgroundColor, int outlineColor) {
        throw unused("text");
    }

    @Override
    public void submitFlame(PoseStack poseStack, EntityRenderState renderState, Quaternionf rotation) {
        throw unused("flames");
    }

    @Override
    public void submitLeash(PoseStack poseStack, EntityRenderState.LeashState leashState) {
        throw unused("leashes");
    }

    @Override
    public <S> void submitModel(Model<? super S> model, S state, PoseStack poseStack, RenderType renderType, int lightCoords, int overlayCoords,
                                int tintedColor, @Nullable TextureAtlasSprite sprite, int outlineColor,
                                ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
        throw unused("entity models");
    }

    @Override
    public void submitModelPart(ModelPart modelPart, PoseStack poseStack, RenderType renderType, int lightCoords, int overlayCoords,
                                @Nullable TextureAtlasSprite sprite, boolean sheeted, boolean hasFoil, int tintedColor,
                                ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay, int outlineColor) {
        throw unused("model parts");
    }

    @Override
    public void submitMovingBlock(PoseStack poseStack, MovingBlockRenderState movingBlockRenderState) {
        throw unused("moving blocks");
    }

    @Override
    public void submitBreakingBlockModel(PoseStack poseStack, BlockStateModel model, long seed, int progress) {
        throw unused("breaking overlays");
    }

    @Override
    public void submitItem(PoseStack poseStack, ItemDisplayContext displayContext, int lightCoords, int overlayCoords, int outlineColor, int[] tintLayers,
                           List<BakedQuad> quads, ItemStackRenderState.FoilType foilType) {
        throw unused("items");
    }

    @Override
    public void submitParticleGroup(SubmitNodeCollector.ParticleGroupRenderer particleGroupRenderer) {
        throw unused("particles");
    }
}
