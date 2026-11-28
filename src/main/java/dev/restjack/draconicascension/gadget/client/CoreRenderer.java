package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.api.TimeKeeper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Compact Energy Core "Orbit Core" (mockup C2): above the slab (baked model) a floating orb whose size follows the fill,
 * circled by one ring (Wyvern), two (Draconic) or three (Chaotic). The fill comes from the synced tile energy.
 */
public class CoreRenderer implements BlockEntityRenderer<CompactCoreTile, CoreRenderer.State> {
    public CoreRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        int tier;
        float fill, time;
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
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int look = s.tier + 1, c = LookGeo.C[look], lite = LookGeo.LITE[look];
        float r = 0.07F + s.fill * 0.15F, t = s.time;
        pose.pushPose();
        pose.translate(0.5F, 0.66F + (float) Math.sin(t * 0.075) * 0.02F, 0.5F);
        // orb: core (dark when empty, bright at full) inside a soft halo
        int core = LookGeo.mix(LookGeo.mix(LookGeo.DARK[look], c, 0.35F + 0.65F * s.fill), lite, 0.15F + 0.1F * (float) Math.sin(t * 0.15));
        collector.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> {
            LookGeo.sphere(vc, p, r, LookGeo.argb(core, 0.95F), LookGeo.FULL_BRIGHT);
            LookGeo.sphere(vc, p, r + 0.035F, LookGeo.argb(c, 0.22F), LookGeo.FULL_BRIGHT);
        });
        // rings: flat, then leaning either way, alternate spin; silver / tier light
        float[] leanX = {0, 0.35F, -0.2F}, leanZ = {0, 0.1F, 0.35F};
        for (int k = 0; k <= s.tier; k++) {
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
