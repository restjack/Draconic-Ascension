package dev.restjack.draconicascension.laserdrill.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.client.LineGeo;
import dev.restjack.draconicascension.laserdrill.LaserDrillNet;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Ore Ping's outlines (#375 part 3b): a box around each ore the server found, drawn through walls in the ore's map
 * colour, fading out over its last second. The same line drawing as {@code LocateMarks}. A new ping replaces the last
 * one; changing dimension or logging out drops them. Client only.
 */
public final class OrePingMarks {
    private OrePingMarks() {}

    private static final RenderPipeline LINE_PIPELINE = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/ore_ping_lines"))
            .withDepthStencilState(Optional.empty()).build();
    private static final RenderType LINES = RenderType.create("draconicascension_ore_ping_lines", RenderSetup.builder(LINE_PIPELINE).createRenderSetup());

    private static final List<BlockPos> ORES = new ArrayList<>();
    private static String dim = "";
    private static long until;

    private static long now() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : ScreenClock.ticks(level.getGameTime());
    }

    /** A ping arrived: show its ores for its time. */
    static void receive(LaserDrillNet.Ping ping) {
        var level = Minecraft.getInstance().level;
        ORES.clear();
        if (level == null) return;
        for (long l : ping.ores()) ORES.add(BlockPos.of(l));
        dim = level.dimension().identifier().toString();
        until = now() + Math.max(1, ping.ticks());
    }

    static void clear() {
        ORES.clear();
    }

    static void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
        if (ORES.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null || !mc.level.dimension().identifier().toString().equals(dim) || now() >= until) {
            ORES.clear();
            return;
        }
        float fade = Math.min(1F, (until - now()) / 20F);
        PoseStack pose = event.getPoseStack();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer vc = source.getBuffer(LINES);
        float pulse = 0.75F + 0.25F * (float) Math.sin(ScreenClock.millis() / 250.0);
        for (BlockPos q : ORES) {
            BlockState state = mc.level.getBlockState(q);
            if (state.isAir()) continue; // mined since
            int rgb = state.getMapColor(mc.level, q).col;
            if (rgb == 0) rgb = 0xFFFFFF;
            int argb = ((int) (0xFF * fade * pulse) << 24) | (rgb & 0xFFFFFF);
            pose.pushPose();
            pose.translate(q.getX() - cam.x, q.getY() - cam.y, q.getZ() - cam.z);
            edges(vc, pose.last(), 0.02F, 0.98F, argb);
            pose.popPose();
        }
        source.endBatch(LINES);
    }

    private static void edges(VertexConsumer vc, PoseStack.Pose p, float a, float b, int c) {
        float[] s = {a, b};
        for (float y : s) for (float z : s) LineGeo.line(vc, p, a, y, z, b, y, z, c, 2F);
        for (float x : s) for (float z : s) LineGeo.line(vc, p, x, a, z, x, b, z, c, 2F);
        for (float x : s) for (float y : s) LineGeo.line(vc, p, x, y, a, x, y, b, c, 2F);
    }
}
