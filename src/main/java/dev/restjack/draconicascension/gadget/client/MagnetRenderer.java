package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.draconicevolution.api.energy.ICrystalBinder;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.Dismantle;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Rift Magnet "Pulse Antenna" (mockup M3). The block, mast and crossbars are the baked model; this draws the tip glow
 * (bright and pulsing when on, a slow blink when off) and, while on, pulses that grow from the tip out to the edge of
 * the pull box. The exact box outline (purple lines, as before) shows only when "show area" is on AND the local player
 * holds a Crystal Binder or a wrench. Lines through the vanilla line render types (Sodium / Iris safe).
 */
public class MagnetRenderer implements BlockEntityRenderer<MagnetTile, MagnetRenderer.State> {
    private static final float TIP_Y = 25.25F / 16F;
    /** Ticks per pulse (mockup: 1.6 s). */
    private static final float PULSE = 32F;

    public MagnetRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        AABB box;
        boolean outline, on;
        int tier;
        float time;
        boolean pulses;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MagnetTile tile, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, cameraPosition, breakProgress);
        int[] b = tile.box();
        state.box = new AABB(b[0], b[1], b[2], b[3] + 1, b[4] + 1, b[5] + 1).deflate(0.01);
        state.outline = tile.showArea() && holdingTool();
        state.on = tile.enabled();
        state.pulses = tile.enabled() && tile.showArea(); // the "Show area" toggle hides the pulses too (owner 2026-11-28)
        state.tier = tile.tier();
        state.time = TimeKeeper.getClientTick() + partialTicks;
    }

    /** Crystal Binder (anything implementing DE's ICrystalBinder) or a #c:tools/wrench, either hand. */
    static boolean holdingTool() {
        var player = Minecraft.getInstance().player;
        if (player == null) return false;
        for (ItemStack s : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()})
            if (s.getItem() instanceof ICrystalBinder || s.is(Dismantle.WRENCH)) return true;
        return false;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int look = s.tier + 1;
        float t = s.time;
        // tip glow over the model's tier-coloured tip
        float glow = s.on ? 0.55F + 0.3F * (float) Math.sin(t * 0.5) : (Math.sin(t * 0.1) > 0.7 ? 0.6F : 0.12F);
        float g = (s.on ? 1.9F : 1.6F) / 16F;
        collector.submitCustomGeometry(poseStack, LookGeo.GLOW, (p, vc) -> LookGeo.box(vc, p, 0.5F - g, TIP_Y - g, 0.5F - g, 0.5F + g, TIP_Y + g, 0.5F + g,
                LookGeo.argb(LookGeo.LITE[look], glow), LookGeo.FULL_BRIGHT));
        if (s.pulses) {
            float q = (t / PULSE) % 1F, e = 1 - (1 - q) * (1 - q);
            AABB b = s.box;
            AABB pulse = new AABB(lerp(0.5, b.minX, e), lerp(TIP_Y, b.minY, e), lerp(0.5, b.minZ, e),
                    lerp(0.5, b.maxX, e), lerp(TIP_Y, b.maxY, e), lerp(0.5, b.maxZ, e));
            int col = LookGeo.argb(LookGeo.LITE[look], (1 - q) * 0.8F);
            collector.submitCustomGeometry(poseStack, RenderTypes.linesTranslucent(), (p, vc) -> LookGeo.lineBox(vc, p, pulse, col, 2F));
        }
        if (s.outline) {
            AABB box = s.box;
            collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (p, vc) -> LookGeo.lineBox(vc, p, box, 0xFFB060FF, 2.5F));
        }
    }

    private static double lerp(double a, double b, float t) {
        return a + (b - a) * t;
    }

    @Override
    public AABB getRenderBoundingBox(MagnetTile tile) {
        // the pulses reach the whole pull box
        int[] b = tile.box();
        var pos = tile.getBlockPos();
        return new AABB(pos.getX() + b[0], pos.getY() + b[1], pos.getZ() + b[2], pos.getX() + b[3] + 1, pos.getY() + b[4] + 1, pos.getZ() + b[5] + 1)
                .minmax(new AABB(pos).expandTowards(0, 1, 0));
    }

    @Override
    public int getViewDistance() {
        return 96;
    }
}
