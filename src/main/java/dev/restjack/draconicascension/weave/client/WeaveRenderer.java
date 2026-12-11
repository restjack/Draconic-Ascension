package dev.restjack.draconicascension.weave.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.client.LineGeo;
import dev.restjack.draconicascension.client.StatusGlow;
import dev.restjack.draconicascension.client.StatusGlowRenderer;
import dev.restjack.draconicascension.gadget.client.LookGeo;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.weave.WeaveConfig;
import dev.restjack.draconicascension.weave.WeaveLinkChannels;
import dev.restjack.draconicascension.weave.WeaveLogic;
import dev.restjack.draconicascension.weave.WeaveTapBlock;
import dev.restjack.draconicascension.weave.WeaveTile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Weave crystal look 1 (#80, mockup docs/mockups/redstone-crystal/hd-look1.html): the slab and steel emitter are the
 * baked model; this draws the red round-brilliant diamond (slow turn and bob, glowing with a faint beam down to the
 * emitter while any colour is on, lit by the world when idle; shaded facets with light edges), the I/O's 16 jewels (lit for a
 * colour on the network that this I/O uses, dim when idle, an empty socket past the tier's colours), a colour plate
 * on each slab side that is In or Out, and the beams to linked crystals (in the
 * brightest colour that is on, dim when nothing is). Plain coloured geometry through vanilla render types.
 * <p>
 * #97: the gem stays ruby in every state, like the item (it used to turn dark red when idle); a steady core glow
 * ({@link StatusGlow}) shows a colour is on.
 */
public class WeaveRenderer implements BlockEntityRenderer<WeaveTile, WeaveRenderer.State> {
    private static final float EMITTER_TOP = 6.5F / 16F, GIRDLE_Y = WeaveGemPoint.GIRDLE_Y, R = WeaveGemGeo.R, PAVILION = WeaveGemGeo.PAVILION;
    private static final int RUBY = 0xFF2030, RUBY_DARK = 0x4A0810, SOCKET = 0x2A2A30;
    /** Gem centre half size for the core glow. */
    private static final float GLOW_R = 0.11F;

    public WeaveRenderer(BlockEntityRendererProvider.Context context) {}

    private static final float[] NO_BEAMS = new float[0];

    public static class State extends BlockEntityRenderState {
        boolean io, on;
        /** #185: a Weave Tap's facing side (its small gem and beams are drawn here), or -1. */
        int tap = -1;
        int lit, cards, colours, beamColour, glow;
        final int[] sideCol = new int[6];
        float time;
        /**
         * #217: each beam's far end, on the linked crystal's gem ({@link WeaveGemPoint}), from this block's corner: x, y, z
         * per beam, {@link #beamCount} of them. #262: plain floats, made only while beams show (a render state is new each
         * frame, so it used to make three lists and a vector per beam every frame).
         */
        float[] beams = NO_BEAMS;
        int beamCount;
        /** #188: each beam's strands (type, colour, flags triples, "ab" from this crystal), or null for the plain beam. */
        int[][] strands;
        /**
         * #189: the threads while the player holds the Binder, as the client has them: {x, y, z, face, broken, strands...}
         * in world space; draw them from {@link #origin}. #262: the client's own (never changed) list, not a copy.
         */
        List<int[]> threads = List.of();
        BlockPos origin = BlockPos.ZERO;
        /** #191: the thread picked with sneak-scroll while the player looks at this crystal, or -1. */
        int pick = -1;
        boolean moving;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WeaveTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        s.io = tile.io();
        s.tap = tile.tapSide();
        s.lit = tile.litMask();
        s.on = s.lit != 0;
        s.cards = tile.cardMask();
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) s.sideCol[d.ordinal()] = tile.sideColour(d);
        s.colours = WeaveConfig.tuning().colours()[tile.tier()];
        s.time = ScreenClock.ticks(TimeKeeper.getClientTick()) + partialTicks;
        s.glow = StatusGlow.argb(StatusGlow.weave(s.on), RUBY, s.time / 20F);
        s.beamColour = -1;
        for (int dye : WeaveLogic.ORDER)
            if ((s.lit >> dye & 1) != 0) {
                s.beamColour = DyeColor.byId(dye).getTextureDiffuseColor() & 0xFFFFFF;
                break;
            }
        s.moving = LookConfig.movingDashes();
        BlockPos me = tile.getBlockPos();
        var player = net.minecraft.client.Minecraft.getInstance().player;
        boolean binder = player != null && dev.restjack.draconicascension.weave.WeaveStrands.holdsBinder(player); // link lines only with the Binder in hand
        if (binder) for (BlockPos p : tile.links())
            if (p.asLong() > me.asLong()) { // each beam drawn once, from the lower block, so "ab" is from here
                float[] e = WeaveGemPoint.beamEnd(p.getX() - me.getX(), p.getY() - me.getY(), p.getZ() - me.getZ(), tapSideAt(tile, p));
                if (s.beams == NO_BEAMS) {
                    int n = tile.links().size();
                    s.beams = new float[n * 3];
                    s.strands = new int[n][];
                }
                s.beams[s.beamCount * 3] = e[0];
                s.beams[s.beamCount * 3 + 1] = e[1];
                s.beams[s.beamCount * 3 + 2] = e[2];
                s.strands[s.beamCount++] = WeaveStrandsClient.on(me, p);
            }
        s.threads = WeaveStrandsClient.threads(me); // #189
        s.origin = me;
        s.pick = WeaveStrandsClient.picked(me);
    }

    /** #217: the facing of the Weave Tap at {@code p}, or -1 for a Relay, an I/O or a block not loaded. */
    private static int tapSideAt(WeaveTile tile, BlockPos p) {
        if (tile.getLevel() == null) return -1;
        var st = tile.getLevel().getBlockState(p);
        return st.getBlock() instanceof WeaveTapBlock && st.hasProperty(WeaveTapBlock.FACING) ? st.getValue(WeaveTapBlock.FACING).ordinal() : -1;
    }

    @Override
    public void submit(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float t = s.time;
        float[] g = WeaveGemPoint.of(s.tap); // #217: beams and threads start on the gem, for every crystal
        if (s.tap >= 0) {
            tapGem(s, poseStack, collector, t, g);
            beams(s, poseStack, collector, camera, t, g[0], g[1], g[2]);
            threads(s, poseStack, collector, t, g[0], g[1], g[2]);
            return;
        }
        float bob = ioBob(t);
        float glow = s.on ? 0.85F + 0.15F * (float) Math.sin(t * 0.2) : 1F;
        int gemRgb = RUBY;
        float gemA = s.on ? glow : 1F;
        int light = s.on ? LookGeo.FULL_BRIGHT : 0x00A000A0;

        submitIoGem(poseStack, collector, t, gemRgb, gemA, light, s.on);
        StatusGlowRenderer.submit(poseStack, collector, camera, 0.5F, GIRDLE_Y + bob, 0.5F, GLOW_R, R + 0.02F, s.glow);

        if (s.on) { // faint beam from the gem's point down to the emitter
            float w = 0.4F / 16F, top = GIRDLE_Y + bob - PAVILION;
            collector.submitCustomGeometry(poseStack, LookGeo.GLOW, (p, vc) -> LookGeo.box(vc, p, 0.5F - w, EMITTER_TOP, 0.5F - w, 0.5F + w, top, 0.5F + w,
                    LookGeo.argb(RUBY, 0.35F), LookGeo.FULL_BRIGHT));
        }

        if (s.io) {
            collector.submitCustomGeometry(poseStack, LookGeo.GLOW, (p, vc) -> jewels(vc, p, s));
            collector.submitCustomGeometry(poseStack, LookGeo.GLOW, (p, vc) -> sideMarks(vc, p, s));
        }

        beams(s, poseStack, collector, camera, t, g[0], g[1], g[2]);
        threads(s, poseStack, collector, t, g[0], g[1], g[2]);
    }

    /**
     * #189: while the player holds the Binder, a line from the gem to the middle of each threaded face: one thin strand
     * per channel in its colour, dashes running from the In end to the Out end (as a link's strands); a thread with
     * nothing on is a thin grey line, one that can't work (block gone or replaced) a red one. #191: the thread picked on
     * the crystal gets a white glow under its line.
     */
    private static void threads(State s, PoseStack poseStack, SubmitNodeCollector collector, float t, float x, float y, float z) {
        if (s.threads.isEmpty()) return;
        collector.submitCustomGeometry(poseStack, RenderTypes.linesTranslucent(), (p, vc) -> {
            for (int i = 0; i < s.threads.size(); i++) {
                int[] r = s.threads.get(i);
                int rx = r[0] - s.origin.getX(), ry = r[1] - s.origin.getY(), rz = r[2] - s.origin.getZ();
                net.minecraft.core.Direction f = net.minecraft.core.Direction.values()[Math.clamp(r[3], 0, 5)];
                float ex = rx + 0.5F + f.getStepX() * 0.52F, ey = ry + 0.5F + f.getStepY() * 0.52F, ez = rz + 0.5F + f.getStepZ() * 0.52F;
                if (i == s.pick) LineGeo.line(vc, p, x, y, z, ex, ey, ez, LookGeo.argb(0xFFFFFF, 0.35F + 0.15F * (float) Math.sin(t * 0.25)), 7F);
                int strandInts = r.length - 5; // the strands start at r[5]
                if (r[4] != 0) LineGeo.line(vc, p, x, y, z, ex, ey, ez, LookGeo.argb(0xE03030, 0.9F), 1.5F); // broken, or protected (2, #192)
                else if (strandInts < 3) LineGeo.line(vc, p, x, y, z, ex, ey, ez, LookGeo.argb(0x9A9A9A, 0.7F), 1.2F);
                else WeaveStrandGeo.strands(vc, p, x, y, z, ex, ey, ez, r, 5, s.moving ? t : 0);
            }
        });
    }

    /**
     * The beams to the linked crystals from (x, y, z): one line each, in the brightest colour that is on; or, while the
     * player holds a Crystal Binder (#188), one strand per channel crossing the link.
     */
    private static void beams(State s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera, float t, float x, float y, float z) {
        if (s.beamCount == 0) return;
        collector.submitCustomGeometry(poseStack, RenderTypes.linesTranslucent(), (p, vc) -> {
            for (int i = 0; i < s.beamCount; i++) {
                float ex = s.beams[i * 3], ey = s.beams[i * 3 + 1], ez = s.beams[i * 3 + 2]; // already on the far gem (#217)
                int[] st = s.strands[i];
                if (st == null) continue; // the link's channels haven't come from the server yet: no placeholder line (it flashed red first)
                WeaveStrandGeo.spiral(vc, p, x, y, z, ex, ey, ez, st, s.moving ? t : 0, RUBY_DARK); // option C: the candy-stripe tube
            }
        });
    }

    /**
     * The Tap's gem (its baked model has none): the I/O's red round brilliant at half size, over the Tap's small
     * emitter, its point toward the block the Tap sits on, turning, glowing when on. Its girdle is at {@code g}
     * ({@link WeaveGemPoint}), where the Tap's beams and threads start (#185, #217).
     */
    private static void tapGem(State s, PoseStack poseStack, SubmitNodeCollector collector, float t, float[] g) {
        net.minecraft.core.Direction d = net.minecraft.core.Direction.values()[s.tap];
        float glow = s.on ? 0.85F + 0.15F * (float) Math.sin(t * 0.2) : 1F;
        int light = s.on ? LookGeo.FULL_BRIGHT : 0x00A000A0;
        poseStack.pushPose();
        poseStack.translate(g[0], g[1], g[2]);
        poseStack.mulPose(d.getOpposite().getRotation()); // local up = away from the block it sits on
        poseStack.mulPose(Axis.YP.rotationDegrees(t * 0.8F));
        poseStack.scale(WeaveGemPoint.TAP_GEM_SCALE, WeaveGemPoint.TAP_GEM_SCALE, WeaveGemPoint.TAP_GEM_SCALE);
        submitGem(poseStack, collector, RUBY, s.on ? glow : 1F, light, s.on);
        poseStack.popPose();
    }

    /** The I/O and Relay gem's bob at {@code t} ticks: half a pixel up and down. */
    public static float ioBob(float t) {
        return (float) Math.sin(t * 0.06) * 0.5F / 16F;
    }

    /**
     * #361: the I/O and Relay gem at {@code t} ticks: over the slab at its girdle height, bobbing and turning, as the
     * block draws it (also the Decorative Crystal's Weave style). {@code on}: glowing (else the dark metal look).
     */
    public static void submitIoGem(PoseStack poseStack, SubmitNodeCollector collector, float t, int rgb, float alpha, int light, boolean on) {
        poseStack.pushPose();
        poseStack.translate(0.5F, GIRDLE_Y + ioBob(t), 0.5F);
        poseStack.mulPose(Axis.YP.rotationDegrees(t * 0.8F));
        submitGem(poseStack, collector, rgb, alpha, light, on);
        poseStack.popPose();
    }

    /** #361: the round brilliant and its edge lines at the pose, in {@code rgb} (shared by the I/O, the Tap and {@link #submitIoGem}). */
    public static void submitGem(PoseStack poseStack, SubmitNodeCollector collector, int rgb, float alpha, int light, boolean on) {
        collector.submitCustomGeometry(poseStack, on ? LookGeo.GLOW : LookGeo.METAL, (p, vc) -> diamond(vc, p, rgb, alpha, light));
        int edge = LookGeo.argb(LookGeo.mix(rgb, 0xFFFFFF, on ? 0.55F : 0.3F), 0.9F);
        collector.submitCustomGeometry(poseStack, RenderTypes.linesTranslucent(), (p, vc) -> edges(vc, p, edge));
    }

    /**
     * Round brilliant: octagonal table, crown down to the girdle, pavilion to a point. Each facet gets its own shade
     * (lit from one side of the gem, so the shades turn with it) so the facets read apart even when it glows. The
     * corners and shades are built once ({@link WeaveGemGeo}, #261); only the colour is worked out here.
     */
    private static void diamond(VertexConsumer vc, PoseStack.Pose p, int rgb, float alpha, int light) {
        int top = LookGeo.argb(LookGeo.mix(rgb, 0xFFFFFF, 0.2F), alpha);
        float[] q = WeaveGemGeo.QUADS, n = WeaveGemGeo.NORMALS;
        for (int i = 0; i < WeaveGemGeo.SEG; i++) {
            int crown = shade(rgb, alpha, WeaveGemGeo.CROWN_SHADE[i]);
            int pav = shade(rgb, alpha, WeaveGemGeo.PAVILION_SHADE[i]);
            quad(vc, p, top, light, n, i * 9, q, i * 36);           // table
            quad(vc, p, crown, light, n, i * 9 + 3, q, i * 36 + 12); // crown facet
            quad(vc, p, pav, light, n, i * 9 + 6, q, i * 36 + 24);   // pavilion facet
        }
    }

    /** Brightness f (1 = the colour, above 1 toward white, below toward black). */
    private static int shade(int rgb, float alpha, float f) {
        int c = f >= 1 ? LookGeo.mix(rgb, 0xFFFFFF, Math.min(1F, f - 1)) : LookGeo.mix(rgb, 0x000000, 1 - Math.max(0F, f));
        return LookGeo.argb(c, alpha);
    }

    /** Thin light lines on the girdle, the table and every facet edge ({@link WeaveGemGeo#EDGES}). */
    private static void edges(VertexConsumer vc, PoseStack.Pose p, int argb) {
        float[] e = WeaveGemGeo.EDGES;
        for (int k = 0; k < e.length; k += 6) LineGeo.line(vc, p, e[k], e[k + 1], e[k + 2], e[k + 3], e[k + 4], e[k + 5], argb, 1.2F);
    }

    /** A small plate in the side's colour on each slab side that is In or Out (bright while that colour is on). */
    private static void sideMarks(VertexConsumer vc, PoseStack.Pose p, State s) {
        float a = 2F / 16F, y0 = 1.75F / 16F, y1 = 3.25F / 16F, out = 0.3F / 16F;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            int dye = s.sideCol[d.ordinal()];
            if (dye < 0) continue;
            int rgb = DyeColor.byId(dye).getTextureDiffuseColor() & 0xFFFFFF;
            boolean on = (s.lit >> dye & 1) != 0;
            int argb = LookGeo.argb(on ? rgb : LookGeo.mix(rgb, 0x101010, 0.55F), 1F);
            int light = on ? LookGeo.FULL_BRIGHT : 0x00A000A0;
            float x = 0.5F + d.getStepX() * 0.5F, z = 0.5F + d.getStepZ() * 0.5F;
            if (d.getStepX() != 0) LookGeo.box(vc, p, Math.min(x, x + d.getStepX() * out), y0, 0.5F - a, Math.max(x, x + d.getStepX() * out), y1, 0.5F + a, argb, light);
            else LookGeo.box(vc, p, 0.5F - a, y0, Math.min(z, z + d.getStepZ() * out), 0.5F + a, y1, Math.max(z, z + d.getStepZ() * out), argb, light);
        }
    }

    /** 16 sockets, four on each side of the slab top, in channel order. */
    private static void jewels(VertexConsumer vc, PoseStack.Pose p, State s) {
        float[] along = {3.5F, 6.5F, 9.5F, 12.5F};
        for (int slot = 0; slot < WeaveLogic.COLOURS; slot++) {
            int dye = WeaveLogic.ORDER[slot];
            int side = slot / 4;
            float u = along[slot % 4] / 16F, e = 1.5F / 16F, h = 0.5F / 16F;
            float x = switch (side) { case 0 -> u; case 1 -> 1 - e; case 2 -> 1 - u; default -> e; };
            float z = switch (side) { case 0 -> e; case 1 -> u; case 2 -> 1 - e; default -> 1 - u; };
            int rgb = DyeColor.byId(dye).getTextureDiffuseColor() & 0xFFFFFF;
            int argb;
            int light = LookGeo.FULL_BRIGHT;
            if (slot >= s.colours) {
                argb = LookGeo.argb(SOCKET, 1F);
                light = 0x00500050;
            } else if ((s.lit >> dye & 1) != 0 && (s.cards >> dye & 1) != 0) argb = LookGeo.argb(rgb, 1F);
            else argb = LookGeo.argb(LookGeo.mix(rgb, 0x101010, 0.7F), 1F);
            float r = 0.6F / 16F;
            LookGeo.box(vc, p, x - r, 5F / 16F, z - r, x + r, 5F / 16F + h, z + r, argb, light);
        }
    }

    /** One quad: normal at n[no..no+2], corners at q[qo..qo+11]. */
    private static void quad(VertexConsumer vc, PoseStack.Pose p, int argb, int light, float[] n, int no, float[] q, int qo) {
        for (int i = 0; i < 4; i++)
            vc.addVertex(p, q[qo + i * 3], q[qo + i * 3 + 1], q[qo + i * 3 + 2]).setColor(argb).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light).setNormal(p, n[no], n[no + 1], n[no + 2]);
    }

    @Override
    public AABB getRenderBoundingBox(WeaveTile tile) {
        BlockPos me = tile.getBlockPos();
        AABB box = new AABB(me);
        // #223: link beams and threads show only with the Binder in hand; without it the crystal's own block is the
        // box, so a crystal off screen is culled (a big Weave's boxes spanned every link, so none ever was)
        var player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null || !dev.restjack.draconicascension.weave.WeaveStrands.holdsBinder(player)) return box;
        for (BlockPos p : tile.links()) box = box.minmax(new AABB(p));
        for (int[] r : WeaveStrandsClient.threads(me)) box = box.minmax(new AABB(new BlockPos(r[0], r[1], r[2]))); // #189
        return box;
    }

    /** #263: 128 blocks with the Binder in hand (same check as the box above), 64 otherwise. */
    @Override
    public int getViewDistance() {
        var player = net.minecraft.client.Minecraft.getInstance().player;
        return WeaveViewRange.blocks(player != null && dev.restjack.draconicascension.weave.WeaveStrands.holdsBinder(player));
    }
}
