package dev.restjack.draconicascension.tank.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiFluidTank;
import dev.restjack.draconicascension.tank.TankTile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;

/**
 * Rift Tank in the world (#11): every fluid on the channel as a band behind the glass, heaviest at the bottom and each
 * as tall as its share (or one slot, picked with the Show button), and the three key colours as jewels on the top
 * plate (grey while unset). Reads the tile's {@code look} JSON.
 */
public class TankRenderer implements BlockEntityRenderer<TankTile, TankRenderer.State> {
    private static final float IN = 2.5F / 16, OUT = 13.5F / 16, BOTTOM = 2.5F / 16, TOP = 13.5F / 16;

    public TankRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        String raw = "";
        /** Bands from the bottom up. */
        Fluid[] fluids = new Fluid[0];
        float[] heights = new float[0];
        int[] key = {-1, -1, -1};
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TankTile tile, State s, float partialTicks, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, camera, breakProgress);
        String raw = tile.look.get();
        if (raw.equals(s.raw)) return;
        s.raw = raw;
        s.fluids = new Fluid[0];
        s.heights = new float[0];
        s.key = new int[]{-1, -1, -1};
        if (raw.isEmpty()) return;
        try {
            JsonObject o = JsonParser.parseString(raw).getAsJsonObject();
            JsonArray ly = o.getAsJsonArray("ly");
            if (ly != null) {
                s.fluids = new Fluid[ly.size()];
                s.heights = new float[ly.size()];
                for (int i = 0; i < ly.size(); i++) {
                    JsonObject b = ly.get(i).getAsJsonObject();
                    Identifier id = Identifier.tryParse(b.get("f").getAsString());
                    s.fluids[i] = id == null ? Fluids.EMPTY : BuiltInRegistries.FLUID.getOptional(id).orElse(Fluids.EMPTY);
                    s.heights[i] = Math.clamp(b.get("h").getAsInt() / 1000F, 0F, 1F);
                }
            }
            JsonArray k = o.getAsJsonArray("k");
            for (int i = 0; i < 3 && k != null && i < k.size(); i++) s.key[i] = k.get(i).getAsInt();
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = s.lightCoords;
        float y = BOTTOM;
        for (int i = 0; i < s.fluids.length && y < TOP; i++) {
            Fluid f = s.fluids[i];
            if (f == Fluids.EMPTY || s.heights[i] <= 0) continue;
            // at least a thin band so a small amount still shows
            float bottom = y, top = Math.min(TOP, y + Math.max(0.5F / 16, (TOP - BOTTOM) * s.heights[i]));
            y = top;
            TextureAtlasSprite sprite = GuiFluidTank.getStillTexture(f);
            if (sprite == null) continue;
            int col = 0xE0000000 | (GuiFluidTank.getColour(f) & 0xFFFFFF);
            int lit = f.getFluidType().getLightLevel() > 0 ? 0xF000F0 : light;
            boolean last = i == s.fluids.length - 1;
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(sprite.atlasLocation()),
                    (pose, v) -> column(pose, v, sprite, col, bottom, top, last, lit));
        }
        int[] key = s.key.clone();
        collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(Identifier.withDefaultNamespace("textures/block/white_concrete.png")),
                (pose, v) -> jewels(pose, v, key, light));
    }

    /** One band: four sides from {@code bottom} to {@code top}, inset behind the glass, and a lid on the top band. */
    private static void column(PoseStack.Pose pose, VertexConsumer v, TextureAtlasSprite sp, int col, float bottom, float top, boolean lid, int light) {
        final float BOTTOM = bottom;
        float u0 = sp.getU(2.5F / 16), u1 = sp.getU(13.5F / 16), v0 = sp.getV(1 - top), v1 = sp.getV(1 - bottom);
        float tv0 = sp.getV(2.5F / 16), tv1 = sp.getV(13.5F / 16);
        quad(pose, v, col, light, 0, 0, -1, IN, BOTTOM, IN, u0, v1, IN, top, IN, u0, v0, OUT, top, IN, u1, v0, OUT, BOTTOM, IN, u1, v1);
        quad(pose, v, col, light, 0, 0, 1, OUT, BOTTOM, OUT, u0, v1, OUT, top, OUT, u0, v0, IN, top, OUT, u1, v0, IN, BOTTOM, OUT, u1, v1);
        quad(pose, v, col, light, -1, 0, 0, IN, BOTTOM, OUT, u0, v1, IN, top, OUT, u0, v0, IN, top, IN, u1, v0, IN, BOTTOM, IN, u1, v1);
        quad(pose, v, col, light, 1, 0, 0, OUT, BOTTOM, IN, u0, v1, OUT, top, IN, u0, v0, OUT, top, OUT, u1, v0, OUT, BOTTOM, OUT, u1, v1);
        if (lid) quad(pose, v, col, light, 0, 1, 0, IN, top, IN, u0, tv0, IN, top, OUT, u0, tv1, OUT, top, OUT, u1, tv1, OUT, top, IN, u1, tv0);
    }

    /** Three key jewels in a row across the top plate (2 x 2 pixels, half a pixel proud). */
    private static void jewels(PoseStack.Pose pose, VertexConsumer v, int[] key, int light) {
        float y = 1 + 0.5F / 16;
        for (int i = 0; i < 3; i++) {
            int c = key[i] < 0 || key[i] > 15 ? 0xFF505050 : 0xFF000000 | DyeColor.byId(key[i]).getTextureDiffuseColor();
            float x0 = (4.5F + i * 3) / 16, x1 = x0 + 2F / 16, z0 = 7F / 16, z1 = 9F / 16;
            quad(pose, v, c, light, 0, 1, 0, x0, y, z0, 0, 0, x0, y, z1, 0, 1, x1, y, z1, 1, 1, x1, y, z0, 1, 0);
        }
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer v, int col, int light, float nx, float ny, float nz,
                             float x0, float y0, float z0, float u0, float v0, float x1, float y1, float z1, float u1, float v1,
                             float x2, float y2, float z2, float u2, float v2, float x3, float y3, float z3, float u3, float v3) {
        vert(pose, v, col, light, nx, ny, nz, x0, y0, z0, u0, v0);
        vert(pose, v, col, light, nx, ny, nz, x1, y1, z1, u1, v1);
        vert(pose, v, col, light, nx, ny, nz, x2, y2, z2, u2, v2);
        vert(pose, v, col, light, nx, ny, nz, x3, y3, z3, u3, v3);
    }

    private static void vert(PoseStack.Pose pose, VertexConsumer v, int col, int light, float nx, float ny, float nz, float x, float y, float z, float u, float vv) {
        v.addVertex(pose, x, y, z).setColor(col).setUv(u, vv).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
