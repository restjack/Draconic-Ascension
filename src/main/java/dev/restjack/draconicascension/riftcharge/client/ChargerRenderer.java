package dev.restjack.draconicascension.riftcharge.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.client.RenderLod;
import dev.restjack.draconicascension.gadget.client.LookGeo;
import dev.restjack.draconicascension.riftcharge.ChargerTile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import dev.restjack.draconicascension.ui.BoxOutline;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Rift Charger "Charge Pad" (mockup H2). The pad is the baked model; this draws its glowing ring inlay (idle: a slow
 * glow) and, while a player stands on it (feet inside the pad's block column, checked client-side), rings that rise
 * up around them with sparkles.
 */
public class ChargerRenderer implements BlockEntityRenderer<ChargerTile, ChargerRenderer.State> {
    private static final float PAD = 5F / 16F;

    public ChargerRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        int look;
        /** #426: the inlay's segments at this distance ({@link RenderLod#roundSegments}). */
        int segments = LookGeo.BAND_SEGMENTS;
        boolean on;
        float time;
        AABB area;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ChargerTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        s.look = look(tile.getBlockState().getBlock());
        s.on = playerOnPad(tile);
        s.time = ScreenClock.ticks(TimeKeeper.getClientTick()) + partialTicks;
        s.segments = inlaySegments(cameraPosition, tile.getBlockPos());
        areaOutline(tile, s);
    }

    /**
     * By id prefix (drake_/wyvern_/draconic_/chaotic_/creative_rift_charger), so a tier added or renumbered elsewhere still
     * gets its colour.
     */
    static int look(net.minecraft.world.level.block.Block block) {
        int look = LOOK_BY_BLOCK.getInt(block);
        if (look < 0) LOOK_BY_BLOCK.put(block, look = lookOf(block));
        return look;
    }

    /** #262: each charger block's look, worked out once (it was a registry lookup and string building every frame). */
    private static final it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<net.minecraft.world.level.block.Block> LOOK_BY_BLOCK =
            new it.unimi.dsi.fastutil.objects.Reference2IntOpenHashMap<>();

    static {
        LOOK_BY_BLOCK.defaultReturnValue(-1);
    }

    private static int lookOf(net.minecraft.world.level.block.Block block) {
        int look = ChargeLogic.look(BuiltInRegistries.BLOCK.getKey(block).getPath());
        return look < 0 ? 1 : look; // an id this list does not know: Wyvern, as before
    }

    static boolean playerOnPad(ChargerTile tile) {
        if (tile.getLevel() == null) return false;
        BlockPos pos = tile.getBlockPos();
        for (Player p : tile.getLevel().players()) {
            if (p.isSpectator()) continue;
            double y = p.getY() - pos.getY();
            if (Math.floor(p.getX()) == pos.getX() && Math.floor(p.getZ()) == pos.getZ() && y >= 0 && y < 1.25) return true;
        }
        return false;
    }

    /** Outer radius of the ring inlay, blocks. */
    static final float INLAY_R = 0.38F;

    /**
     * #426: the inlay ring (a 32-segment band, 512 see-through vertices: all a charger draws while idle) in as few
     * segments as still look the same from the camera: the #425 rule, under half a pixel of a 4K screen. Full up close
     * and with no camera (a screen preview).
     */
    static int inlaySegments(Vec3 camera, BlockPos pos) {
        if (camera == null) return LookGeo.BAND_SEGMENTS;
        double d = camera.distanceToSqr(pos.getX() + 0.5, pos.getY() + PAD, pos.getZ() + 0.5);
        return RenderLod.roundSegments(INLAY_R, d, LookGeo.BAND_SEGMENTS);
    }

    /** The Wyvern+ charge area (box relative to the charger, inclusive): the shared outline (#109) rule and look. */
    private static void areaOutline(ChargerTile tile, State s) {
        // #426: the box only when it shows (it was a new array every frame for every charger)
        if (tile.tier < ChargeLogic.WYVERN || !BoxOutline.shown(tile.showArea())) {
            s.area = null;
            return;
        }
        int[] b = tile.box();
        s.area = b != null ? BoxOutline.local(b) : null;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int c = LookGeo.C[s.look], lite = LookGeo.LITE[s.look];
        float t = s.time;
        // ring inlay on the pad top
        float inlay = s.on ? 0.75F + 0.25F * (float) Math.sin(t * 0.3) : 0.35F + 0.15F * (float) Math.sin(t * 0.08);
        pose.pushPose();
        pose.translate(0.5F, PAD + 0.004F, 0.5F);
        collector.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.band(vc, p, INLAY_R, 0.07F, 0.002F, LookGeo.argb(LookGeo.mix(c, lite, s.on ? 0.5F : 0F), inlay), LookGeo.FULL_BRIGHT,
                s.segments));
        if (s.on) {
            // three rings rising up the player, fading as they climb
            for (int k = 0; k < 3; k++) {
                float q = (t * 0.0275F + k / 3F) % 1F;
                pose.pushPose();
                pose.translate(0, q * 1.7F, 0);
                collector.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.band(vc, p, 0.55F, 0.05F, 0.01F, LookGeo.argb(lite, 1 - q), LookGeo.FULL_BRIGHT));
                pose.popPose();
            }
            collector.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> {
                // sparkles: tier light and Rift pink
                for (int k = 0; k < Math.max(2, 2 * Math.min(s.look, ChargeLogic.CHAOTIC)); k++) { // Creative: as many as Chaotic (#503)
                    float q = (t * 0.02F + k * 0.21F) % 1F;
                    double a = k * 2.39996;
                    float x = (float) Math.cos(a) * 0.45F, z = (float) Math.sin(a) * 0.45F, y = q * 2F, d = 0.02F;
                    LookGeo.box(vc, p, x - d, y, z - d, x + d, y + 0.05F, z + d, LookGeo.argb(k % 2 == 0 ? lite : LookGeo.RIFT, 1 - q), LookGeo.FULL_BRIGHT);
                }
            });
        }
        pose.popPose();
        if (s.area != null) BoxOutline.submit(pose, collector, s.area, s.look);
    }

    @Override
    public AABB getRenderBoundingBox(ChargerTile tile) {
        AABB pad = new AABB(tile.getBlockPos()).inflate(0.1, 0, 0.1).expandTowards(0, 2, 0);
        int[] b = tile.box();
        return BoxOutline.shown(tile.showArea()) && b != null ? pad.minmax(BoxOutline.world(tile.getBlockPos(), b)) : pad;
    }
}
