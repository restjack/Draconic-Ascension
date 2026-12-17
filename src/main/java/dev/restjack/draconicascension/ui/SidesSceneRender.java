package dev.restjack.draconicascension.ui;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;

import java.util.List;

/**
 * 3D sides view (#182): draws real blocks (their models, and their block entity renderers, so chests show) into a
 * picture on a screen, the way Minecraft draws an entity in the inventory. One picture per layer: the see-through
 * neighbours behind the block, the block itself, the see-through neighbours in front; the layers are blitted with
 * their own alpha, so the block in the middle is never hidden. Everything else (face colours, beams, the floor) is
 * drawn flat on top by {@link SidesScene}, with the same camera ({@link SceneView}).
 * <p>
 * Client only. Registered by {@link #register}.
 */
public final class SidesSceneRender {
    private SidesSceneRender() {}

    private static final BlockDisplayContext CONTEXT = BlockDisplayContext.create();

    /** One block to draw: its state, its block entity (may be null) and where it sits (block lengths from the middle). */
    public record Part(BlockState state, @Nullable BlockEntity tile, double x, double y, double z) {}

    /**
     * #531: a see-through box over a block, drawn in the same 3D pass after every block: {@code quads} (x, y, z of four
     * corners per quad, block lengths as {@link Part}), filled in {@code fill} (ARGB) and edged in {@code line} (ARGB, 0:
     * no edge). Drawn far first, depth tested but not written, no culling, so a nearer block hides it and it never
     * flickers against the block's own faces (the caller puts the quads a little outside the block).
     */
    public record Overlay(float[] quads, int fill, int line) {}

    /**
     * A picture: the screen area, the parts, the camera ({@code model}: block lengths to GUI pixels from the area's
     * centre, y down, depth toward the viewer), the blit's alpha (1 = solid), and #531 the see-through boxes drawn over
     * the parts, far first.
     */
    public record State(int x0, int y0, int x1, int y1, List<Part> parts, Matrix4f model, float alpha,
                        Matrix3x2f pose, @Nullable ScreenRectangle scissorArea, List<Overlay> overlays) implements PictureInPictureRenderState {
        public State(int x0, int y0, int x1, int y1, List<Part> parts, Matrix4f model, float alpha, Matrix3x2f pose, @Nullable ScreenRectangle scissorArea) {
            this(x0, y0, x1, y1, parts, model, alpha, pose, scissorArea, List.of());
        }

        @Override
        public float scale() {
            return 1;
        }

        @Override
        public ScreenRectangle bounds() {
            ScreenRectangle b = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose);
            return scissorArea == null ? b : scissorArea.intersection(b);
        }
    }

    public static void register(RegisterPictureInPictureRenderersEvent event) {
        event.register(State.class, Renderer::new);
    }

    static final class Renderer extends PictureInPictureRenderer<State> {
        /** The picture's texture view: private in the base class, which blits with full alpha only. */
        private static final java.lang.reflect.Field VIEW;

        static {
            java.lang.reflect.Field f;
            try {
                f = PictureInPictureRenderer.class.getDeclaredField("textureView");
                f.setAccessible(true);
            } catch (ReflectiveOperationException | RuntimeException e) {
                f = null;
            }
            VIEW = f;
        }

        private final BlockModelRenderState model = new BlockModelRenderState();

        Renderer(MultiBufferSource.BufferSource buffers) {
            super(buffers);
        }

        @Override
        public Class<State> getRenderStateClass() {
            return State.class;
        }

        @Override
        protected String getTextureLabel() {
            return "Draconic Ascension sides view";
        }

        @Override
        protected float getTranslateY(int height, int guiScale) {
            return height / 2.0F;
        }

        @Override
        protected void renderToTexture(State state, PoseStack pose) {
            Minecraft mc = Minecraft.getInstance();
            mc.gameRenderer.getLighting().setupFor(Lighting.Entry.ITEMS_3D);
            // the base pose flips depth; undo that, then the camera (GUI pixels from the centre, y down, depth to the viewer)
            pose.mulPose(new Matrix4f().scale(1, 1, -1).mul(state.model()));
            FeatureRenderDispatcher features = mc.gameRenderer.getFeatureRenderDispatcher();
            var collector = features.getSubmitNodeStorage();
            CameraRenderState camera = new CameraRenderState();
            for (Part p : state.parts()) {
                pose.pushPose();
                pose.translate(p.x() - 0.5, p.y() - 0.5, p.z() - 0.5);
                try {
                    if (p.state().getRenderShape() == RenderShape.MODEL) {
                        mc.getBlockModelResolver().update(model, p.state(), CONTEXT);
                        model.submit(pose, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
                    }
                    if (p.tile() != null) {
                        BlockEntityRenderState be = mc.getBlockEntityRenderDispatcher().tryExtractRenderState(p.tile(), 1.0F, null);
                        if (be != null) {
                            be.lightCoords = LightCoordsUtil.FULL_BRIGHT;
                            mc.getBlockEntityRenderDispatcher().submit(be, pose, collector, camera);
                        }
                    }
                } catch (RuntimeException e) {
                    // a block that can't be drawn here is left out; the flat overlays still show its side
                }
                pose.popPose();
            }
            features.renderAllFeatures();
            overlays(state, pose);
        }

        /** #531: the see-through boxes after the blocks: fills one batch each (far first), then their edges. */
        private void overlays(State state, PoseStack pose) {
            if (state.overlays().isEmpty()) return;
            PoseStack.Pose last = pose.last();
            for (Overlay o : state.overlays()) {
                com.mojang.blaze3d.vertex.VertexConsumer vc = bufferSource.getBuffer(RenderTypes.debugQuads());
                float[] q = o.quads();
                for (int i = 0; i + 2 < q.length; i += 3) vc.addVertex(last, q[i], q[i + 1], q[i + 2]).setColor(o.fill());
                bufferSource.endBatch(RenderTypes.debugQuads());
            }
            float width = (float) Math.max(1, Minecraft.getInstance().getWindow().getGuiScale());
            com.mojang.blaze3d.vertex.VertexConsumer lines = bufferSource.getBuffer(RenderTypes.lines());
            for (Overlay o : state.overlays()) {
                if (o.line() == 0) continue;
                float[] q = o.quads();
                for (int i = 0; i + 11 < q.length; i += 12)
                    for (int k = 0; k < 4; k++) {
                        int a = i + 3 * k, b = i + 3 * ((k + 1) % 4);
                        dev.restjack.draconicascension.client.LineGeo.line(lines, last, q[a], q[a + 1], q[a + 2], q[b], q[b + 1], q[b + 2], o.line(), width);
                    }
            }
            bufferSource.endBatch(RenderTypes.lines());
        }

        @Override
        protected void blitTexture(State state, GuiRenderState gui) {
            com.mojang.blaze3d.textures.GpuTextureView view;
            try {
                view = VIEW == null ? null : (com.mojang.blaze3d.textures.GpuTextureView) VIEW.get(this);
            } catch (ReflectiveOperationException | RuntimeException e) {
                view = null;
            }
            if (view == null || state.alpha() >= 1) {
                super.blitTexture(state, gui);
                return;
            }
            int a = Math.round(Math.max(0, Math.min(1, state.alpha())) * 255);
            // the picture is premultiplied: scale every channel by the alpha
            int d = Math.round(a * 0.82F); // a little dimmer than the block in the middle
            int colour = a << 24 | d << 16 | d << 8 | d;
            gui.addBlitToCurrentLayer(new BlitRenderState(RenderPipelines.GUI_TEXTURED_PREMULTIPLIED_ALPHA,
                    TextureSetup.singleTexture(view, RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST)),
                    state.pose(), state.x0(), state.y0(), state.x1(), state.y1(), 0.0F, 1.0F, 1.0F, 0.0F, colour,
                    state.scissorArea(), null));
        }
    }
}
