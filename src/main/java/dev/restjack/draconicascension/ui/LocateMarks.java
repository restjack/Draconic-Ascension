package dev.restjack.draconicascension.ui;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The in-world side of Locate (#91): a pulsing box around a block, drawn through walls, plus a line from the block
 * whose screen asked (the "from" block) to it, for {@link LocateWaypoint#TICKS} or until stopped. Was the Field
 * Crystal's FieldHighlight; every screen now goes through {@link LocateButton}, which calls this. Same approach as
 * Draconic's Core Monitor highlight, copied rather than called so we do not depend on a class only our DE fork has.
 * Client only; forgotten on logout (audit L29).
 */
public final class LocateMarks {
    private static final RenderPipeline FILL_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/locate_fill"))
            .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
            .withCull(false).withDepthStencilState(Optional.empty()).build();
    private static final RenderPipeline LINE_PIPELINE = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/locate_lines"))
            .withDepthStencilState(Optional.empty()).build();
    private static final RenderType FILL = RenderType.create("draconicascension_locate_fill", RenderSetup.builder(FILL_PIPELINE).createRenderSetup());
    private static final RenderType LINES = RenderType.create("draconicascension_locate_lines", RenderSetup.builder(LINE_PIPELINE).createRenderSetup());

    private record Mark(String dim, BlockPos from, BlockPos pos, long until, int rgb) {}

    private static final List<Mark> MARKS = new ArrayList<>();

    /** #182: the block whose Sides window was last open, its six sides' colours (ARGB, 0 = none), shown until {@code until}. */
    private record SideMark(String dim, BlockPos pos, int[] argb, long until) {}

    private static SideMark sides;
    /** How long the side colours stay on the block after its Sides window was last drawn: 5 s. */
    public static final int SIDES_TICKS = 100;

    private LocateMarks() {}

    /** Audit L29: forgotten on logout. */
    public static void clear() {
        MARKS.clear();
        sides = null;
    }

    private static long now() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : ScreenClock.ticks(level.getGameTime());
    }

    /** The dimension the player is in now ("minecraft:overworld"), or "" with no world. */
    public static String dim() {
        var level = Minecraft.getInstance().level;
        return level == null ? "" : level.dimension().identifier().toString();
    }

    /** Is {@code pos} (in the player's dimension) shown now? */
    public static boolean isOn(BlockPos pos) {
        return isOn(dim(), pos);
    }

    public static boolean isOn(String dim, BlockPos pos) {
        long t = now();
        return MARKS.stream().anyMatch(m -> m.pos.equals(pos) && m.dim.equals(dim) && m.until > t);
    }

    /** Shows {@code pos} for {@code ticks} with a line from {@code from}, or hides it. Showing twice restarts the time. */
    public static void set(String dim, BlockPos from, BlockPos pos, boolean on, int ticks, int rgb) {
        MARKS.removeIf(m -> m.pos.equals(pos) && m.dim.equals(dim));
        if (on) MARKS.add(new Mark(dim, from.immutable(), pos.immutable(), now() + ticks, rgb & 0xFFFFFF));
    }

    /**
     * #182: colours the real block's faces with its sides' settings (world sides 0 down .. 5 east, Direction order),
     * kept for {@link #SIDES_TICKS} after the last call, so closing the window shows what was set.
     */
    public static void sides(BlockPos pos, int[] argb) {
        sides = new SideMark(dim(), pos.immutable(), argb.clone(), now() + SIDES_TICKS);
    }

    public static void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        renderSides(event, mc);
        if (MARKS.isEmpty()) return;
        long t = now();
        MARKS.removeIf(m -> m.until <= t);
        String d = dim();
        PoseStack pose = event.getPoseStack();
        float partialTicks = ScreenClock.partialTick(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        float pulse = 0.6F + 0.4F * (float) Math.sin((t + partialTicks) * Math.PI / 15); // 1.5 s
        for (Mark m : MARKS) {
            if (!m.dim.equals(d)) continue;
            int line = ((int) (0xFF * pulse) << 24) | m.rgb;
            pose.pushPose();
            pose.translate(m.pos.getX() - cam.x, m.pos.getY() - cam.y, m.pos.getZ() - cam.z);
            float a = -0.03F, b = 1.03F;
            box(source.getBuffer(FILL), pose.last(), a, b, ((int) (0x40 * pulse) << 24) | m.rgb);
            source.endBatch(FILL);
            VertexConsumer vc = source.getBuffer(LINES);
            edges(vc, pose.last(), a, b, line);
            // the asking block (a crystal's gem sits at y + 0.62) to the target's centre; none when it shows itself
            if (!m.from.equals(m.pos)) line(vc, pose.last(), m.from.getX() - m.pos.getX() + 0.5F, m.from.getY() - m.pos.getY() + 0.62F,
                    m.from.getZ() - m.pos.getZ() + 0.5F, 0.5F, 0.5F, 0.5F, (0x90 << 24) | m.rgb);
            source.endBatch(LINES);
            pose.popPose();
        }
    }

    private static void renderSides(RenderLevelStageEvent.AfterTranslucentParticles event, Minecraft mc) {
        SideMark m = sides;
        if (m == null) return;
        long left = m.until - now();
        if (left <= 0 || !m.dim.equals(dim())) {
            if (left <= 0) sides = null;
            return;
        }
        float fade = Math.min(1F, left / 20F); // the last second fades out
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(m.pos.getX() - cam.x, m.pos.getY() - cam.y, m.pos.getZ() - cam.z);
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer vc = source.getBuffer(FILL);
        float[][][] faces = faces(-0.01F, 1.01F);
        for (int side = 0; side < 6; side++) {
            int c = m.argb[side];
            if (c == 0) continue;
            int argb = ((int) (0x70 * fade) << 24) | (c & 0xFFFFFF);
            for (float[] v : faces[side]) vc.addVertex(pose.last(), v[0], v[1], v[2]).setColor(argb);
        }
        source.endBatch(FILL);
        pose.popPose();
    }

    /** The six faces of the box a..b, in Direction order (down, up, north, south, west, east). */
    private static float[][][] faces(float a, float b) {
        return new float[][][]{
                {{a, a, a}, {b, a, a}, {b, a, b}, {a, a, b}}, {{a, b, a}, {a, b, b}, {b, b, b}, {b, b, a}},
                {{a, a, a}, {a, b, a}, {b, b, a}, {b, a, a}}, {{a, a, b}, {b, a, b}, {b, b, b}, {a, b, b}},
                {{a, a, a}, {a, a, b}, {a, b, b}, {a, b, a}}, {{b, a, a}, {b, b, a}, {b, b, b}, {b, a, b}}};
    }

    private static void box(VertexConsumer vc, PoseStack.Pose p, float a, float b, int c) {
        for (float[][] f : faces(a, b)) for (float[] v : f) vc.addVertex(p, v[0], v[1], v[2]).setColor(c);
    }

    private static void edges(VertexConsumer vc, PoseStack.Pose p, float a, float b, int c) {
        float[] s = {a, b};
        for (float y : s) for (float z : s) line(vc, p, a, y, z, b, y, z, c);
        for (float x : s) for (float z : s) line(vc, p, x, a, z, x, b, z, c);
        for (float x : s) for (float y : s) line(vc, p, x, y, a, x, y, b, c);
    }

    private static void line(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, int c) {
        dev.restjack.draconicascension.client.LineGeo.line(vc, p, x0, y0, z0, x1, y1, z1, c, 3F);
    }
}
