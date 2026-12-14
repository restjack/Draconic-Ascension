package dev.restjack.draconicascension.pedestal.client;

import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.draconicevolution.init.DEContent;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.client.RenderLod;
import dev.restjack.draconicascension.client.RoundTables;
import dev.restjack.draconicascension.client.StatusGlow;
import dev.restjack.draconicascension.client.StatusGlowRenderer;
import dev.restjack.draconicascension.gadget.client.LookGeo;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.pedestal.PedestalLook;
import dev.restjack.draconicascension.pedestal.PedestalTile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Job 14, "Riftglass" v3: the pedestal's moving parts over its stepped block model. The orb on top is the power
 * crystal (DE's relay beam lands on it at y 1.36): a lite core in a faceted tier-coloured shell, two gyro rings and a
 * halo. The four claw tips beam into it. A decorative Advanced Dislocator turns in the cradle under it. The gauge bar
 * fills the core's front window; a pink ring circles the orb while a Rift channel is set. On the floor: the radius-3
 * ring with rune dashes and one threshold strip per spot, turned with that spot's pane.
 * <p>
 * Power states ({@link PedestalLogic#powerState}): the orb keeps its tier colour in every state; a status glow in its
 * core shows the state (#97, #167, {@link StatusGlow#pedestal}): steady while filling, amber pulse when low, none when
 * not linked (no cable, crystal link, Rift channel or Battery feeds it; cables count since #124). Low also blinks the
 * gauge red and dims the floor ring; not linked turns the claw beams off and greys the floor ring.
 * <p>
 * #425: an idle pedestal (no portal open) draws the same look as a working one: about 3,100 vertices a frame (gyro rings
 * 1,024, floor ring and marks about 950, the Dislocator about 550, orb core 384), nearly all see-through, so they are
 * written and depth-sorted on the CPU each frame. The gyro rings drop to fewer segments once the difference is under
 * half a pixel ({@link RenderLod#roundSegments}); the rest is the approved look and stays.
 * <p>
 * #429 (owner's option 1): while no portal is open or loading, a simpler idle look ({@link PedestalLook}): no turning
 * Advanced Dislocator and, on the floor, only the ring's thin line (32 segments instead of 64) and the spot markers; the
 * ring's soft edges and the 36 rune dashes go. About 1,800 vertices idle instead of 3,100. The full look fades back in
 * over half a second when a portal starts loading (the extras fade, the Dislocator grows in) and out when the last closes.
 */
public class PedestalRenderer implements BlockEntityRenderer<PedestalTile, PedestalRenderer.State> {
    static final float PX = 1F / 16F;
    static final float ORB_Y = 1.36F, CLAW = 0.34F, CRYSTAL_Y = 18F / 16F, ITEM_Y = 1.05F, FLOOR_Y = 0.02F;
    static final int RED = 0xFF3030;
    /** The two gyro rings' outer radius. */
    static final float GYRO_R = 0.135F;
    /** The four claw tips (x, z round the centre), built once (#294: was a new array every frame). Never written. */
    private static final float[][] CLAWS = {{-CLAW, -CLAW}, {CLAW, -CLAW}, {-CLAW, CLAW}, {CLAW, CLAW}};
    private static final Identifier HALO = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/block/pedestal_halo.png");
    private static final RenderType HALO_TYPE = RenderTypes.eyes(HALO);
    private static ItemStack dislocator;
    /** Drawn from this far (the game's default, made explicit). */
    static final int VIEW_DISTANCE = 64;
    /** Past this many blocks only the orb and its beams are drawn (job 17): the floor ring alone is ~200 quads. */
    static final int DETAIL_DISTANCE = 24;

    private final ItemModelResolver items;

    public PedestalRenderer(BlockEntityRendererProvider.Context context) {
        this.items = context.itemModelResolver();
    }

    public static class State extends BlockEntityRenderState {
        int tier, power = PedestalLogic.FILLING, radius = 3;
        boolean active, rift, one;
        /** Past {@link #DETAIL_DISTANCE}: orb and beams only. The shape export never sets it. */
        boolean far;
        /** #425: squared distance from the camera (0: the shape export), for the rings' segment count. */
        double distSq;
        /** Stored OP as 0-1 of the buffer. */
        float stored, time, turn;
        /** #429: how much of the full look shows ({@link PedestalLook#amount}): 0 idle, 1 a portal open or loading. */
        float look = 1;
        /** The core's status glow ({@link StatusGlow#argb}; 0 = none). */
        int glow;
        List<PedestalLogic.Spot> spots = List.of();
        final ItemStackRenderState item = new ItemStackRenderState();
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
        s.tier = CreativeLook.look(tile.creative, Math.clamp(tile.tier, 0, 3)); // the look; Creative pink (#503)
        s.distSq = cameraPosition == null ? 0 : cameraPosition.distanceToSqr(Vec3.atCenterOf(tile.getBlockPos()));
        s.far = s.distSq > DETAIL_DISTANCE * DETAIL_DISTANCE;
        s.active = tile.anyOpen() || tile.anyLoading();
        s.look = tile.clientLook(partialTicks);
        s.power = tile.powerState();
        s.stored = tile.storedFraction();
        s.rift = tile.riftLinked();
        s.time = (tile.getLevel() == null ? 0 : ScreenClock.ticks(tile.getLevel().getGameTime()) % 24000) + partialTicks;
        s.turn = 180 - tile.facing().toYRot();
        s.glow = StatusGlow.argb(StatusGlow.pedestal(s.power), LookGeo.LITE[s.tier], s.time / 20F);
        s.spots = tile.clientSpots();
        s.radius = tile.clientRadius();
        s.one = tile.clientOne();
        if (dislocator == null) dislocator = new ItemStack(DEContent.DISLOCATOR_ADVANCED.get());
        items.updateForTopItem(s.item, dislocator, ItemDisplayContext.FIXED, tile.getLevel(), null, (int) tile.getBlockPos().asLong());
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        parts(s, pose, collector::submitCustomGeometry);
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(s.turn));
        // the decorative Advanced Dislocator, between the claws under the orb
        // #429: not drawn while idle; it grows in with the full look
        float size = 0.4F * PedestalLook.ease(s.look);
        if (!s.item.isEmpty() && !s.far && size > 0.004F) {
            pose.pushPose();
            pose.translate(0, ITEM_Y + (float) Math.sin(s.time * 0.08) * 0.012F, 0);
            pose.mulPose(Axis.YP.rotationDegrees(s.time * (s.active ? 5F : 2F)));
            pose.scale(size, size, size);
            s.item.submit(pose, collector, LookGeo.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            pose.popPose();
        }
        // the orb's halo (DA's soft glow, in the orb's tier colour), facing the camera
        pose.popPose();
        StatusGlowRenderer.halo(pose, collector, camera, HALO_TYPE, 0.5F, ORB_Y, 0.5F, 0.2F, 0, LookGeo.argb(LookGeo.C[s.tier], 0.55F));
        // the status glow in the orb's core (#167), in front of the shell
        StatusGlowRenderer.submit(pose, collector, camera, 0.5F, ORB_Y, 0.5F, 0.09F, 0.1F, s.glow);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    /** A steady random 0-1 per tick (for flicker), the same in every frame of that tick. */
    static float noise(float time, int salt) {
        double x = Math.sin(Math.floor(time) * 12.9898 + salt * 78.233) * 43758.5453;
        return (float) (x - Math.floor(x));
    }

    /** Every DA piece in draw order, each with its pose and geometry (the item and the halo are added by {@link #submit}). With {@code far}, only the claw beams and the orb. */
    static void parts(State s, PoseStack pose, Sink out) {
        int c = LookGeo.C[s.tier], lite = LookGeo.LITE[s.tier];
        float t = s.time, speed = s.active ? 4F : 1.5F;
        float pulse = 0.5F + 0.5F * (float) Math.sin(t * Math.PI * 2 * 1.2 / 20);
        boolean grey = s.power == PedestalLogic.NOT_LINKED, low = s.power == PedestalLogic.LOW;
        float flicker = low ? 0.15F + 0.85F * noise(t, 1) : 1F;
        // the orb (core, shell, gyro rings, claw tips) keeps its tier colour in every state: the core glow shows it (#167)
        float shellA = 0.55F * (0.8F + 0.2F * pulse);
        float tipA = 0.7F + 0.3F * pulse;

        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(s.turn));

        // claw tips, each beaming up into the orb
        int tip = LookGeo.argb(c, tipA);
        for (int i = 0; i < 4; i++) {
            float[] k = CLAWS[i];
            pose.pushPose();
            pose.translate(k[0], CRYSTAL_Y, k[1]);
            pose.mulPose(Axis.YP.rotationDegrees(t * speed));
            out.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.box(vc, p, -0.03F, -0.05F, -0.03F, 0.03F, 0.05F, 0.03F, tip, LookGeo.FULL_BRIGHT));
            pose.popPose();
            if (grey) continue; // nothing feeds it: no beams
            float dx = -k[0], dy = ORB_Y - CRYSTAL_Y, dz = -k[1];
            float len = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            pose.pushPose();
            pose.translate(k[0], CRYSTAL_Y, k[1]);
            pose.mulPose(Axis.YP.rotation((float) Math.atan2(-dz, dx)));
            pose.mulPose(Axis.ZP.rotation((float) Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
            int beam = LookGeo.argb(lite, s.active ? 0.8F : 0.5F);
            out.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.box(vc, p, 0, -0.006F, -0.006F, len, 0.006F, 0.006F, beam, LookGeo.FULL_BRIGHT));
            pose.popPose();
        }

        // the orb: core, faceted shell, two gyro rings
        pose.pushPose();
        pose.translate(0, ORB_Y, 0);
        int core = LookGeo.argb(lite, 0.95F);
        out.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.sphere(vc, p, 0.055F, core, LookGeo.FULL_BRIGHT));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(t * speed * 1.5F));
        pose.mulPose(Axis.XP.rotationDegrees(20));
        int shell = LookGeo.argb(c, shellA);
        out.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> icosahedron(vc, p, 0.095F, shell));
        pose.popPose();
        int ring = LookGeo.argb(lite, 0.9F);
        // #425: fewer segments once the difference is under half a pixel (the full 32 up close and in the shape export)
        int seg = RenderLod.roundSegments(GYRO_R, s.distSq, LookGeo.BAND_SEGMENTS);
        pose.pushPose();
        pose.mulPose(Axis.XP.rotationDegrees(t * speed * 2F));
        pose.mulPose(Axis.ZP.rotationDegrees(30));
        out.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.band(vc, p, GYRO_R, 0.012F, 0.003F, ring, LookGeo.FULL_BRIGHT, seg));
        pose.popPose();
        pose.pushPose();
        pose.mulPose(Axis.ZP.rotationDegrees(t * speed * 1.4F));
        pose.mulPose(Axis.XP.rotationDegrees(70));
        out.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.band(vc, p, GYRO_R, 0.012F, 0.003F, ring, LookGeo.FULL_BRIGHT, seg));
        pose.popPose();
        // Rift channel: a pink ring tilted round the orb and three motes
        if (s.rift) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(t * 3F));
            pose.mulPose(Axis.XP.rotationDegrees(25));
            int pink = LookGeo.argb(LookGeo.RIFT, 0.8F);
            int riftSeg = RenderLod.roundSegments(0.2F, s.distSq, LookGeo.BAND_SEGMENTS);
            out.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> {
                LookGeo.band(vc, p, 0.2F, 0.01F, 0.002F, pink, LookGeo.FULL_BRIGHT, riftSeg);
                for (int m = 0; m < 3; m++) {
                    double a = t * 0.12 + m * Math.PI * 2 / 3;
                    float mx = (float) Math.cos(a) * 0.195F, mz = (float) Math.sin(a) * 0.195F, ms = 0.012F;
                    LookGeo.box(vc, p, mx - ms, -ms, mz - ms, mx + ms, ms, mz + ms, pink, LookGeo.FULL_BRIGHT);
                }
            });
            pose.popPose();
        }
        pose.popPose();
        if (s.far) { // far away: the orb and its beams are enough; skip the gauge and the floor
            pose.popPose();
            return;
        }

        // the gauge bar in the core's front window (model north face at z 4 px)
        float fill = Math.clamp(s.stored, 0, 1);
        boolean blinkOff = low && ((int) (t / 10)) % 2 == 1;
        if (fill > 0.005F && !blinkOff) {
            int g = LookGeo.argb(grey ? LookGeo.SILVER : low ? RED : lite, grey ? 0.5F : 0.95F);
            float y0 = 6 * PX, y1 = y0 + 4 * PX * Math.max(fill, low ? 0.25F : 0), z = 4 * PX - 0.5F - 0.002F;
            out.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> LookGeo.box(vc, p, -PX, y0, z - 0.001F, PX, y1, z, g, LookGeo.FULL_BRIGHT));
        }

        // the floor: ring, rune dashes, a threshold strip and a rune diamond per spot
        float ringA = grey ? 0.22F : low ? 0.45F * (0.6F + 0.4F * flicker) : 0.85F + 0.15F * pulse;
        int ringC = grey ? LookGeo.SILVER : c;
        float rad = s.radius;
        // #429: idle (look 0) keeps the ring's thin line at 32 segments and the spot markers; the soft edges and the
        // rune dashes fade with the full look
        float extra = Math.clamp(s.look, 0, 1);
        out.submitCustomGeometry(pose, LookGeo.GLOW, (p, vc) -> {
            if (!s.one) {
                annulus(vc, p, extra > 0 ? FLOOR_RING : FLOOR_RING_IDLE, rad - line(), rad + line(), LookGeo.argb(ringC, ringA), LookGeo.argb(ringC, ringA));
            }
            if (!s.one && extra > 0) {
                float ea = ringA * extra;
                annulus(vc, p, FLOOR_RING, rad - 0.2F, rad - line(), LookGeo.argb(ringC, 0), LookGeo.argb(ringC, ea * 0.35F));
                annulus(vc, p, FLOOR_RING, rad + line(), rad + 0.2F, LookGeo.argb(ringC, ea * 0.35F), LookGeo.argb(ringC, 0));
                int dash = LookGeo.argb(grey ? LookGeo.SILVER : lite, ea * 0.7F);
                float dr = rad - 0.57F;
                for (int i = 0; i < 36; i++) {
                    double a = Math.toRadians(i * 10 + t * 0.2);
                    float cx = (float) Math.sin(a) * dr, cz = (float) Math.cos(a) * dr;
                    float tx = (float) Math.cos(a), tz = (float) -Math.sin(a), nx = (float) Math.sin(a), nz = (float) Math.cos(a);
                    flat(vc, p, cx, cz, tx * 0.06F, tz * 0.06F, nx * 0.012F, nz * 0.012F, dash);
                }
            }
            int strip = LookGeo.argb(grey ? LookGeo.SILVER : lite, ringA * 0.8F);
            int rune = LookGeo.argb(ringC, ringA);
            for (PedestalLogic.Spot sp : s.spots) {
                double a = Math.toRadians(sp.yaw());
                // (r, f) -> local (x, z) = (r, -f): the model's front is north (-z)
                float cx = (float) sp.centreR(), cz = (float) -sp.centreF();
                float tx = (float) Math.cos(a), tz = (float) Math.sin(a), ox = (float) Math.sin(a), oz = (float) -Math.cos(a);
                float hw = sp.paneWidthPx() / 32F;
                flat(vc, p, cx, cz, tx * hw, tz * hw, ox * 2.5F * PX, oz * 2.5F * PX, strip);
                float dx = cx - ox * 0.35F, dz = cz - oz * 0.35F, d = 0.07F;
                diamond(vc, p, dx, dz, d, rune);
            }
        });
        pose.popPose();
    }

    // ------------------------------------------------------------------ geometry

    private static void vertex(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, int argb, float u, float v) {
        vc.addVertex(p, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LookGeo.FULL_BRIGHT).setNormal(p, 0, 1, 0);
    }

    /** #261: the floor ring's sin / cos, built once ({@link RoundTables}) instead of three times a frame. */
    private static final float[] FLOOR_RING = RoundTables.indexed(64);
    /** #429: the idle ring line's table: 32 segments (the line is 2.4 px wide; the corners stay under a tenth of it). */
    private static final float[] FLOOR_RING_IDLE = RoundTables.indexed(32);

    /** Half the floor ring line's width. */
    private static float line() {
        return 1.2F * PX;
    }

    /** A flat ring on the floor with its colour running from inner to outer edge ({@code t}: its segment table). */
    private static void annulus(VertexConsumer vc, PoseStack.Pose p, float[] t, float r0, float r1, int in, int outC) {
        for (int o = 0; o < t.length; o += RoundTables.STRIDE) {
            float c0 = t[o], s0 = t[o + 1], c1 = t[o + 2], s1 = t[o + 3];
            vertex(vc, p, c0 * r0, FLOOR_Y, s0 * r0, in, 0.5F, 0.5F);
            vertex(vc, p, c0 * r1, FLOOR_Y, s0 * r1, outC, 0.5F, 0.5F);
            vertex(vc, p, c1 * r1, FLOOR_Y, s1 * r1, outC, 0.5F, 0.5F);
            vertex(vc, p, c1 * r0, FLOOR_Y, s1 * r0, in, 0.5F, 0.5F);
        }
    }

    /** A flat strip on the floor: centre (cx, cz), half-length vector (tx, tz), half-width vector (nx, nz). */
    private static void flat(VertexConsumer vc, PoseStack.Pose p, float cx, float cz, float tx, float tz, float nx, float nz, int argb) {
        vertex(vc, p, cx - tx - nx, FLOOR_Y + 0.001F, cz - tz - nz, argb, 0.5F, 0.5F);
        vertex(vc, p, cx - tx + nx, FLOOR_Y + 0.001F, cz - tz + nz, argb, 0.5F, 0.5F);
        vertex(vc, p, cx + tx + nx, FLOOR_Y + 0.001F, cz + tz + nz, argb, 0.5F, 0.5F);
        vertex(vc, p, cx + tx - nx, FLOOR_Y + 0.001F, cz + tz - nz, argb, 0.5F, 0.5F);
    }

    private static void diamond(VertexConsumer vc, PoseStack.Pose p, float cx, float cz, float d, int argb) {
        vertex(vc, p, cx - d, FLOOR_Y + 0.001F, cz, argb, 0.5F, 0.5F);
        vertex(vc, p, cx, FLOOR_Y + 0.001F, cz + d, argb, 0.5F, 0.5F);
        vertex(vc, p, cx + d, FLOOR_Y + 0.001F, cz, argb, 0.5F, 0.5F);
        vertex(vc, p, cx, FLOOR_Y + 0.001F, cz - d, argb, 0.5F, 0.5F);
    }

    private static final float[][] ICO_V;
    private static final int[][] ICO_F = {
            {0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4}, {11, 10, 2}, {10, 7, 6}, {7, 1, 8},
            {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9}, {4, 9, 5}, {2, 4, 11}, {6, 2, 10}, {8, 6, 7}, {9, 8, 1}};

    static {
        float g = (float) ((1 + Math.sqrt(5)) / 2);
        float[][] v = {{-1, g, 0}, {1, g, 0}, {-1, -g, 0}, {1, -g, 0}, {0, -1, g}, {0, 1, g}, {0, -1, -g}, {0, 1, -g},
                {g, 0, -1}, {g, 0, 1}, {-g, 0, -1}, {-g, 0, 1}};
        for (float[] q : v) {
            float l = (float) Math.sqrt(q[0] * q[0] + q[1] * q[1] + q[2] * q[2]);
            q[0] /= l;
            q[1] /= l;
            q[2] /= l;
        }
        ICO_V = v;
    }

    /** The orb's 20-triangle shell (each triangle as a quad with its last corner doubled). */
    private static void icosahedron(VertexConsumer vc, PoseStack.Pose p, float r, int argb) {
        for (int[] f : ICO_F) {
            float[] a = ICO_V[f[0]], b = ICO_V[f[1]], c = ICO_V[f[2]];
            vertex(vc, p, a[0] * r, a[1] * r, a[2] * r, argb, 0.5F, 0.5F);
            vertex(vc, p, b[0] * r, b[1] * r, b[2] * r, argb, 0.5F, 0.5F);
            vertex(vc, p, c[0] * r, c[1] * r, c[2] * r, argb, 0.5F, 0.5F);
            vertex(vc, p, c[0] * r, c[1] * r, c[2] * r, argb, 0.5F, 0.5F);
        }
    }

    @Override
    public AABB getRenderBoundingBox(PedestalTile tile) {
        double r = Math.max(3.5, tile.clientRadius() + 0.6);
        return new AABB(tile.getBlockPos()).inflate(r, 0, r).expandTowards(0, 1, 0);
    }
}
