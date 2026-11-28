package dev.restjack.draconicascension.riftcharge.client;

import com.brandon3055.brandonscore.api.TimeKeeper;
import com.mojang.blaze3d.vertex.PoseStack;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Rift Charger "Charge Pad" (mockup H2). The pad is the baked model; this draws its glowing ring inlay (idle: a slow
 * glow) and, while a player stands on it (feet inside the pad's block column, checked client-side), rings that rise
 * up around them with sparkles.
 */
public class ChargerRenderer implements BlockEntityRenderer<ChargerTile, ChargerRenderer.State> {
    private static final float PAD = 4F / 16F;
    private static final String[] LOOKS = {"basic", "wyvern", "draconic", "chaotic"};

    public ChargerRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        int look;
        boolean on;
        float time;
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
        s.time = TimeKeeper.getClientTick() + partialTicks;
        // areaOutline(tile, s);
    }

    /** By id prefix (basic_/wyvern_/draconic_/chaotic_rift_charger), so a tier added or renumbered elsewhere still gets its colour. */
    static int look(net.minecraft.world.level.block.Block block) {
        String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
        for (int i = 0; i < LOOKS.length; i++) if (path.startsWith(LOOKS[i] + "_")) return i;
        return 1;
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

    // TODO(charge area): once ChargerTile exposes int[] box() (relative inclusive {minX,minY,minZ,maxX,maxY,maxZ}) and
    //  boolean showArea() (the Wyvern+ charge area, other branch), add `AABB area;` to State, uncomment the call in
    //  extractRenderState and the submit part below, and widen getRenderBoundingBox to the box (see MagnetRenderer).
    // private static void areaOutline(ChargerTile tile, State s) {
    //     int[] b = tile.box();
    //     s.area = tile.showArea() ? new AABB(b[0], b[1], b[2], b[3] + 1, b[4] + 1, b[5] + 1).deflate(0.01) : null;
    // }
    // in submit():  if (s.area != null) collector.submitCustomGeometry(pose, RenderTypes.lines(), (p, vc) -> LookGeo.lineBox(vc, p, s.area, 0xFF000000 | LookGeo.C[s.look], 2.5F));

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        int c = LookGeo.C[s.look], lite = LookGeo.LITE[s.look];
        float t = s.time;
        // ring inlay on the pad top
        float inlay = s.on ? 0.75F + 0.25F * (float) Math.sin(t * 0.3) : 0.35F + 0.15F * (float) Math.sin(t * 0.08);
        pose.pushPose();
        pose.translate(0.5F, PAD + 0.004F, 0.5F);
        collector.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.band(vc, p, 0.38F, 0.07F, 0.002F, LookGeo.argb(LookGeo.mix(c, lite, s.on ? 0.5F : 0F), inlay), LookGeo.FULL_BRIGHT));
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
                for (int k = 0; k < Math.max(2, 2 * s.look); k++) {
                    float q = (t * 0.02F + k * 0.21F) % 1F;
                    double a = k * 2.39996;
                    float x = (float) Math.cos(a) * 0.45F, z = (float) Math.sin(a) * 0.45F, y = q * 2F, d = 0.02F;
                    LookGeo.box(vc, p, x - d, y, z - d, x + d, y + 0.05F, z + d, LookGeo.argb(k % 2 == 0 ? lite : LookGeo.RIFT, 1 - q), LookGeo.FULL_BRIGHT);
                }
            });
        }
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(ChargerTile tile) {
        return new AABB(tile.getBlockPos()).inflate(0.1, 0, 0.1).expandTowards(0, 2, 0);
    }
}
