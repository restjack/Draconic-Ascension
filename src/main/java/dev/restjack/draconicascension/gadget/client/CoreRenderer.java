package dev.restjack.draconicascension.gadget.client;

import codechicken.lib.colour.Colour;
import codechicken.lib.math.MathHelper;
import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.model.OBJParser;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Vector3;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.draconicevolution.DraconicEvolution;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import com.brandon3055.draconicevolution.client.DEShaders;
import com.brandon3055.draconicevolution.client.render.DEModelEmission;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.RenderLod;
import dev.restjack.draconicascension.compactcore.CompactCoreLogic;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Compact Energy Core "mini core" (owner 2026-11-28, on top of mockup C2): above the slab (baked model) a small Draconic
 * Energy Core, drawn with Draconic's own core model and swirl shader, sized by the fill (dim and small when empty),
 * circled by no ring (Drake, #116), one (Wyvern), two (Draconic) or three (Chaotic) like stabilizer rings. Chaotic uses Draconic's tier 8
 * colours (orange), the others the default cyan / purple. The fill comes from the synced tile energy.
 * <p>
 * The two emissions (inner sphere, then the swirl shell around it) are intended: that is Draconic's core look. Since job
 * 21 (R1) both are built once and placed through the pose; the sphere takes its fill colour and pulse as a tint, the
 * shell its shader colours as before. The shell is left out past {@link RenderLod#CORE_SHELL} blocks.
 */
public class CoreRenderer implements BlockEntityRenderer<CompactCoreTile, CoreRenderer.State> {
    private static final float ORB_Y = 0.66F;
    private static final RenderType INNER = RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "textures/block/energy_core/energy_core_base.png"));
    // the shader's colour uniforms are shared with Draconic's own cores; we set the same default / tier 8 colours they use
    private static final RenderType OUTER = DEShaders.energyCoreShader.renderType("da_compact_core",
            Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "textures/block/energy_core/energy_core_overlay.png"), VertexFormat.Mode.QUADS);
    private static CCModel model;
    private CachedGeo innerGeo, shellGeo;

    public CoreRenderer(BlockEntityRendererProvider.Context context) {}

    private static CCModel model() {
        if (model == null) {
            model = CCModel.combine(new OBJParser(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "models/block/energy_core/energy_core_model.obj"))
                    .quads().ignoreMtl().parse().values());
            model.computeNormals();
        }
        return model;
    }

    public static class State extends BlockEntityRenderState {
        int tier;
        float fill, time, radius;
        Matrix4f innerMat, shellMat;
        int innerColour, innerLight;
        /** null past the shell's LOD distance */
        ExtractedModel shell;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CompactCoreTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        long max = tile.energy.getMaxOPStored();
        s.fill = max <= 0 ? 0 : (float) Math.min(1, (double) tile.energy.getOPStored() / max);
        s.tier = tile.tier();
        s.time = TimeKeeper.getClientTick() + partialTicks;
        s.radius = 0.10F + 0.14F * s.fill;
        var player = Minecraft.getInstance().player;
        double d = player == null ? 0 : player.distanceToSqr(tile.getBlockPos().getCenter());
        extractCore(s, RenderLod.within(d, RenderLod.CORE_SHELL));
    }

    /**
     * Draconic's energy core (inner sphere + swirl shell) at the orb's place, like RenderTileEnergyCore at a tiny scale.
     * The geometry is the cached sphere; this works out where it goes and how it is lit this frame.
     */
    private void extractCore(State s, boolean shell) {
        float rotation = s.time / 2F;
        double y = ORB_Y + Math.sin(s.time * 0.075) * 0.02;
        boolean chaotic = s.tier >= CompactCoreLogic.CHAOTIC;
        // inner sphere: dim when empty, Draconic's pulsing brightness when it holds power
        int pulse = (int) Math.abs(Math.sin(s.time / 100F) * 100F);
        float lit = 0.25F + 0.75F * s.fill;
        float[] inner = unpack(chaotic ? 0xFF8020 : 0x30C8FF);
        int rgba = Colour.packRGBA(inner[0] * lit, inner[1] * lit, inner[2] * lit, 1F);
        s.innerColour = (rgba & 0xFF) << 24 | rgba >>> 8; // CCL's RRGGBBAA as the ARGB DEModelEmission wrote
        s.innerLight = 140 + pulse;
        Matrix4 core = new Matrix4(new PoseStack());
        core.translate(0.5, y, 0.5);
        core.scale(-s.radius, -s.radius, -s.radius);
        core.rotate(rotation * MathHelper.torad, new Vector3(0F, 1F, 0.5F).normalize());
        s.innerMat = core.toMatrix4f();
        if (innerGeo == null) innerGeo = capture(INNER, 0xFFFFFFFF);
        s.shell = null;
        if (!shell) return;
        // swirl shell (Draconic's core shader)
        DEShaders.energyCoreActivation.glUniform1f(1);
        float[] frame = unpack(chaotic ? TileEnergyCore.DEFAULT_FRAME_COLOUR_T8 : TileEnergyCore.DEFAULT_FRAME_COLOUR);
        float[] tri = unpack(chaotic ? TileEnergyCore.DEFAULT_TRIANGLE_COLOUR_T8 : TileEnergyCore.DEFAULT_TRIANGLE_COLOUR);
        float[] fx = unpack(chaotic ? TileEnergyCore.DEFAULT_EFFECT_COLOUR_T8 : TileEnergyCore.DEFAULT_EFFECT_COLOUR);
        DEShaders.energyCoreFrameColour.glUniform3f(frame[0], frame[1], frame[2]);
        DEShaders.energyCoreRotTriColour.glUniform3f(tri[0], tri[1], tri[2]);
        DEShaders.energyCoreEffectColour.glUniform3f(fx[0], fx[1], fx[2]);
        Matrix4 mat = new Matrix4(new PoseStack());
        mat.translate(0.5, y, 0.5);
        double r = s.radius * 1.08;
        mat.scale(-r, -r, -r);
        mat.rotate(rotation * 0.5F * MathHelper.torad, new Vector3(0F, -1F, -0.5F).normalize());
        s.shellMat = mat.toMatrix4f();
        if (shellGeo == null) shellGeo = capture(OUTER, -1);
        s.shell = shellGeo.frame(); // snapshots the colours and time set above
    }

    /** The core model once, in its own space, as the old per-frame code emitted it (colour and light replaced for INNER). */
    private static CachedGeo capture(RenderType type, int baseColour) {
        return CachedGeo.capture(buffers -> {
            CCRenderState ccrs = CCRenderState.instance();
            ccrs.reset();
            ccrs.overlay = OverlayTexture.NO_OVERLAY;
            if (baseColour != -1) ccrs.baseColour = baseColour;
            ccrs.bind(type, buffers);
            DEModelEmission.render(model(), ccrs, new Matrix4());
            ccrs.reset();
        });
    }

    private static float[] unpack(int colour) {
        return new float[]{((colour >> 16) & 0xFF) / 255F, ((colour >> 8) & 0xFF) / 255F, (colour & 0xFF) / 255F};
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (innerGeo != null && s.innerMat != null) {
            pose.pushPose();
            pose.mulPose(s.innerMat);
            innerGeo.submitTinted(pose, collector, s.innerColour, s.innerLight);
            pose.popPose();
        }
        CachedGeo.submit(pose, collector, s.shell, s.shellMat);
        int look = s.tier, lite = LookGeo.LITE[look]; // the core's tier is the look index (0 Drake .. 3 Chaotic)
        float r = s.radius, t = s.time;
        pose.pushPose();
        pose.translate(0.5F, ORB_Y + (float) Math.sin(t * 0.075) * 0.02F, 0.5F);
        // stabilizer-style rings: flat, then leaning either way, alternate spin; silver / tier light
        float[] leanX = {0, 0.35F, -0.2F}, leanZ = {0, 0.1F, 0.35F};
        for (int k = 0; k < CompactCoreLogic.rings(s.tier); k++) {
            float rr = r + 0.08F + k * 0.05F, spin = t * (0.05F + k * 0.025F) * (k % 2 == 0 ? 1 : -1);
            int col = k % 2 == 0 ? LookGeo.SILVER : lite;
            pose.pushPose();
            pose.mulPose(Axis.XP.rotation(leanX[k]));
            pose.mulPose(Axis.ZP.rotation(leanZ[k]));
            pose.mulPose(Axis.YP.rotation(spin));
            collector.submitCustomGeometry(pose, LookGeo.METAL, (p, vc) -> LookGeo.band(vc, p, rr, 0.018F, 0.006F, 0xFF000000 | col, LookGeo.FULL_BRIGHT));
            pose.popPose();
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(CompactCoreTile tile) {
        return new AABB(tile.getBlockPos());
    }
}
