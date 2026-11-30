package dev.restjack.draconicascension.pedestal.client;

import com.brandon3055.brandonscore.api.TimeKeeper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.gadget.client.LookGeo;
import dev.restjack.draconicascension.pedestal.PedestalTile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The pedestal's "C Spires" look (mockup): four small crystals on the top plate's corners beaming into a floating
 * Dislocator shard in the middle. Tier colour; brighter and faster while a portal loads or is open, dim with no power.
 */
public class PedestalRenderer implements BlockEntityRenderer<PedestalTile, PedestalRenderer.State> {
    private static final float TOP = 15F / 16F, CORNER = 0.4F, CRYSTAL_Y = TOP + 0.14F, CORE_Y = TOP + 0.38F;

    public PedestalRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        int tier;
        boolean active, powered;
        float time;
    }

    /** Where each piece goes: the game's collector, or the shape export's capture ({@link PedestalShapes}). */
    interface Sink {
        void submitCustomGeometry(PoseStack pose, RenderType type, SubmitNodeCollector.CustomGeometryRenderer geometry);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(PedestalTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        s.tier = Math.clamp(tile.tier, 0, 3);
        s.active = tile.anyOpen() || tile.anyLoading();
        s.powered = tile.opStorage.getOPStored() > 0;
        s.time = TimeKeeper.getClientTick() + partialTicks;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        parts(s, pose, collector::submitCustomGeometry);
    }

    /** Every piece in draw order, each with its pose and geometry. */
    static void parts(State s, PoseStack pose, Sink collector) {
        int c = LookGeo.C[s.tier], lite = LookGeo.LITE[s.tier];
        float t = s.time, speed = s.active ? 4F : 1.5F;
        float glow = !s.powered ? 0.25F : s.active ? 0.85F + 0.15F * (float) Math.sin(t * 0.4) : 0.55F + 0.2F * (float) Math.sin(t * 0.1);
        int crystal = LookGeo.argb(s.powered ? c : LookGeo.SILVER, glow);
        float bob = (float) Math.sin(t * 0.08) * 0.03F;
        float[][] corners = {{-CORNER, -CORNER}, {CORNER, -CORNER}, {-CORNER, CORNER}, {CORNER, CORNER}};
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        for (float[] k : corners) {
            pose.pushPose();
            pose.translate(k[0], CRYSTAL_Y, k[1]);
            pose.mulPose(Axis.YP.rotationDegrees(t * speed));
            collector.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.box(vc, p, -0.035F, -0.06F, -0.035F, 0.035F, 0.06F, 0.035F, crystal, LookGeo.FULL_BRIGHT));
            pose.popPose();
            if (!s.powered) continue;
            // beam from the crystal to the shard
            float dx = -k[0], dy = CORE_Y + bob - CRYSTAL_Y, dz = -k[1];
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            pose.pushPose();
            pose.translate(k[0], CRYSTAL_Y, k[1]);
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(-dz, dx)));
            pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
            int beam = LookGeo.argb(lite, s.active ? 0.8F : 0.45F);
            collector.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.box(vc, p, 0, -0.008F, -0.008F, len, 0.008F, 0.008F, beam, LookGeo.FULL_BRIGHT));
            pose.popPose();
        }
        // the floating shard (stands for the Dislocator)
        pose.pushPose();
        pose.translate(0, CORE_Y + bob, 0);
        pose.mulPose(Axis.YP.rotationDegrees(t * speed * 1.5F));
        int shard = LookGeo.argb(s.powered ? LookGeo.mix(0x9448FF, lite, s.active ? 0.4F : 0.1F) : LookGeo.SILVER, s.powered ? 0.9F : 0.4F);
        collector.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.box(vc, p, -0.08F, -0.1F, -0.02F, 0.08F, 0.1F, 0.02F, shard, LookGeo.FULL_BRIGHT));
        pose.popPose();
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(PedestalTile tile) {
        return new AABB(tile.getBlockPos()).expandTowards(0, 1, 0);
    }
}
