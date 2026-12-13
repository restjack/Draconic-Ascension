package dev.restjack.draconicascension.tank.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiFluidTank;
import dev.restjack.draconicascension.client.LineGeo;
import dev.restjack.draconicascension.tank.TankTile;
import dev.restjack.draconicascension.vault.RiftTabletItem;
import net.minecraft.client.Minecraft;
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
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Rift Tank in the world (#11): every fluid on the channel as a band behind the glass, heaviest at the bottom and each
 * as tall as its share (or one slot, picked with the Show button), and the three key colours as jewels on the top
 * plate (nothing while unset, #485). Reads the tile's {@code look} JSON.
 * <ul>
 *     <li>#24: the surface ripples for a few seconds after fluid went in or out.</li>
 *     <li>#25: a Chaotic tank's fluid shimmers and its surface turns slowly.</li>
 *     <li>#28: while you look at the tank holding a Vault Tablet, a thin beam runs to the other tanks on the channel
 *     nearby (up to 48 blocks; the tank's Beams setting turns it off).</li>
 * </ul>
 */
public class TankRenderer implements BlockEntityRenderer<TankTile, TankRenderer.State> {
    private static final float IN = 2.5F / 16, OUT = 13.5F / 16, BOTTOM = 2.5F / 16, TOP = 13.5F / 16;
    private static final int CHAOTIC = 3;

    public TankRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        String raw = "";
        /** Bands from the bottom up. */
        Fluid[] fluids = new Fluid[0];
        float[] heights = new float[0];
        int[] key = {-1, -1, -1};
        int[][] peers = new int[0][];
        boolean beamOn, ripple;
        int tier;
        /** Per frame: game time with the partial tick, and whether the beams show. */
        float time;
        boolean showBeam;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(TankTile tile, State s, float partialTicks, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, camera, breakProgress);
        s.time = tile.getLevel() == null ? 0 : (ScreenClock.ticks(tile.getLevel().getGameTime()) % 72_000L) + partialTicks;
        String raw = tile.lookJson();
        // #223: the render state is new every frame, so the parsed look is kept per tank and only read again when it changes
        State look = LOOKS.computeIfAbsent(tile, t -> new State());
        if (!raw.equals(look.raw)) {
            read(raw, look);
            // #30: the breaking particles use the top band's colour
            int top = -1;
            for (int i = look.fluids.length - 1; i >= 0 && top < 0; i--) if (look.fluids[i] != Fluids.EMPTY) top = i;
            if (top >= 0) TankClient.COLOUR.put(tile.getBlockPos().immutable(), GuiFluidTank.getColour(look.fluids[top]));
            else TankClient.COLOUR.remove(tile.getBlockPos());
        }
        s.raw = look.raw;
        s.fluids = look.fluids;
        s.heights = look.heights;
        s.key = look.key;
        s.peers = look.peers;
        s.beamOn = look.beamOn;
        s.ripple = look.ripple;
        s.tier = look.tier;
        s.showBeam = s.beamOn && s.peers.length > 0 && lookingWithTablet(tile);
    }

    /** #223: each tank's parsed look (read only by the renderer); weak, so a gone tank drops out. Render thread only. */
    private static final java.util.Map<TankTile, State> LOOKS = new java.util.WeakHashMap<>();

    private static void read(String raw, State s) {
        s.raw = raw;
        s.fluids = new Fluid[0];
        s.heights = new float[0];
        s.key = new int[]{-1, -1, -1};
        s.peers = new int[0][];
        s.beamOn = s.ripple = false;
        s.tier = 0;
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
            JsonArray peers = o.getAsJsonArray("peers");
            if (peers != null) {
                s.peers = new int[peers.size()][];
                for (int i = 0; i < peers.size(); i++) {
                    JsonArray a = peers.get(i).getAsJsonArray();
                    s.peers[i] = new int[]{a.get(0).getAsInt(), a.get(1).getAsInt(), a.get(2).getAsInt()};
                }
            }
            s.beamOn = o.has("beam") && o.get("beam").getAsBoolean();
            s.ripple = o.has("rip") && o.get("rip").getAsBoolean();
            s.tier = o.has("t") ? o.get("t").getAsInt() : 0;
        } catch (RuntimeException ignored) {
        }
    }

    /** The local player holds a Vault Tablet and the crosshair is on this tank. */
    private static boolean lookingWithTablet(TankTile tile) {
        Minecraft mc = Minecraft.getInstance();
        return holdsTablet() && mc.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && b.getBlockPos().equals(tile.getBlockPos());
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = s.lightCoords;
        boolean chaotic = s.tier >= CHAOTIC;
        float t = s.time;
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
            if (chaotic) col = shimmer(col, t + i * 13);
            int lit = f.getFluidType().getLightLevel() > 0 ? 0xF000F0 : light;
            boolean lid = i == s.fluids.length - 1 || top >= TOP;
            float[] wave = lid && s.ripple ? ripple(t) : null;
            float turn = lid && chaotic ? t * 0.01F : 0;
            int c = col;
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(sprite.atlasLocation()),
                    (pose, v) -> band(pose, v, sprite, c, bottom, top, lid, wave, turn, lit));
        }
        int[] key = s.key.clone();
        boolean anyKey = TankJewels.set(key[0]) || TankJewels.set(key[1]) || TankJewels.set(key[2]);
        if (anyKey) collector.submitCustomGeometry(poseStack, RenderTypes.entitySolid(Identifier.withDefaultNamespace("textures/block/white_concrete.png")),
                (pose, v) -> jewels(pose, v, key, light));
        if (s.showBeam) {
            int[][] peers = s.peers;
            int beamCol = 0xC0000000 | (key[0] < 0 || key[0] > 15 ? 0x66CCFF : DyeColor.byId(key[0]).getTextureDiffuseColor() & 0xFFFFFF);
            float width = 1.5F + 0.5F * Mth.sin(t * 0.2F);
            collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, v) -> {
                for (int[] p : peers) LineGeo.line(v, pose, 0.5F, 0.5F, 0.5F, p[0] + 0.5F, p[1] + 0.5F, p[2] + 0.5F, beamCol, width);
            });
        }
    }

    /** #25: brightness and a red-violet tint swing slowly. */
    private static int shimmer(int argb, float t) {
        float k = 0.5F + 0.5F * Mth.sin(t * 0.08F);
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        r = Math.min(255, (int) (r + (200 - r) * 0.35F * k));
        g = (int) (g * (1 - 0.25F * k));
        b = Math.min(255, (int) (b + (255 - b) * 0.3F * k));
        return (argb & 0xFF000000) | r << 16 | g << 8 | b;
    }

    /** #24: the four lid corners bob out of step, up to half a pixel. */
    private static float[] ripple(float t) {
        float a = 0.5F / 16;
        return new float[]{a * Mth.sin(t * 0.25F), a * Mth.sin(t * 0.25F + 1.6F), a * Mth.sin(t * 0.25F + 3.1F), a * Mth.sin(t * 0.25F + 4.7F)};
    }

    /**
     * One band: four sides from {@code bottom} to {@code top}, inset behind the glass, and a lid on the top band
     * ({@code wave}: per-corner lift, or null; {@code turn}: the lid texture's turn in radians).
     */
    private static void band(PoseStack.Pose pose, VertexConsumer v, TextureAtlasSprite sp, int col, float bottom, float top, boolean lid,
                             float[] wave, float turn, int light) {
        float u0 = sp.getU(2.5F / 16), u1 = sp.getU(13.5F / 16), v0 = sp.getV(1 - top), v1 = sp.getV(1 - bottom);
        // corner lift: (IN,IN) w0, (IN,OUT) w1, (OUT,OUT) w2, (OUT,IN) w3
        float w0 = wave == null ? 0 : wave[0], w1 = wave == null ? 0 : wave[1], w2 = wave == null ? 0 : wave[2], w3 = wave == null ? 0 : wave[3];
        quad(pose, v, col, light, 0, 0, -1, IN, bottom, IN, u0, v1, IN, top + w0, IN, u0, v0, OUT, top + w3, IN, u1, v0, OUT, bottom, IN, u1, v1);
        quad(pose, v, col, light, 0, 0, 1, OUT, bottom, OUT, u0, v1, OUT, top + w2, OUT, u0, v0, IN, top + w1, OUT, u1, v0, IN, bottom, OUT, u1, v1);
        quad(pose, v, col, light, -1, 0, 0, IN, bottom, OUT, u0, v1, IN, top + w1, OUT, u0, v0, IN, top + w0, IN, u1, v0, IN, bottom, IN, u1, v1);
        quad(pose, v, col, light, 1, 0, 0, OUT, bottom, IN, u0, v1, OUT, top + w3, IN, u0, v0, OUT, top + w2, OUT, u1, v0, OUT, bottom, OUT, u1, v1);
        if (!lid) return;
        // the lid's texture: a square inside the sprite turned about its middle (stays inside the sprite at any angle)
        float[] uv = new float[8];
        for (int c = 0; c < 4; c++) {
            double a = turn + Math.PI * 1.25 + c * Math.PI / 2;
            uv[c * 2] = sp.getU((float) (0.5 + 0.35 * Math.cos(a)));
            uv[c * 2 + 1] = sp.getV((float) (0.5 + 0.35 * Math.sin(a)));
        }
        quad(pose, v, col, light, 0, 1, 0, IN, top + w0, IN, uv[0], uv[1], IN, top + w1, OUT, uv[2], uv[3],
                OUT, top + w2, OUT, uv[4], uv[5], OUT, top + w3, IN, uv[6], uv[7]);
    }

    /** The three key jewels, centred on the top plate, half a pixel proud; unset colours draw nothing (#485, {@link TankJewels}). */
    private static void jewels(PoseStack.Pose pose, VertexConsumer v, int[] key, int light) {
        float y = 1 + 0.5F / 16;
        for (TankJewels.Cell c : TankJewels.cells(key, id -> DyeColor.byId(id).getTextureDiffuseColor())) {
            float x0 = c.x0() / 16, x1 = c.x1() / 16, z0 = c.z0() / 16, z1 = c.z1() / 16;
            quad(pose, v, c.argb(), light, 0, 1, 0, x0, y, z0, 0, 0, x0, y, z1, 0, 1, x1, y, z1, 1, 1, x1, y, z0, 1, 0);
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

    @Override
    public AABB getRenderBoundingBox(TankTile tile) {
        // the Tablet beams reach the channel's tanks up to 48 blocks away; they show only while a Rift Tablet is held,
        // so otherwise the tank's own block is the box and a tank off screen is culled (#223)
        return holdsTablet() ? new AABB(tile.getBlockPos()).inflate(48) : new AABB(tile.getBlockPos());
    }

    private static boolean holdsTablet() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && (mc.player.getMainHandItem().getItem() instanceof RiftTabletItem
                || mc.player.getOffhandItem().getItem() instanceof RiftTabletItem);
    }
}
