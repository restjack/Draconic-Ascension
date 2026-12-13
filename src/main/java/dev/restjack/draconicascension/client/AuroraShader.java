package dev.restjack.draconicascension.client;

import codechicken.lib.util.ClientUtils;
import com.brandon3055.brandonscore.client.shader.BCShader;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * DA's own animated crystal shader (#174, still named "aurora"). Since #441 it draws the owner's pick "Caustic veins":
 * a soft web of light veins over a two-tone body, drifting slowly up the crystal (it was two wavy light ribbons from
 * #174, then briefly the "Heartbeat" look). It replaces Draconic Evolution's energy-crystal shader on every DA
 * crystal (Ward, Field, Solar, Rift, Crystal Network Monitor, Fusion Conductor). Built on Brandon's Core's public
 * {@link BCShader} (the same base Draconic Evolution's crystal shader uses); the GLSL is DA's own
 * ({@code shaders/core/aurora_crystal.*}). Parameters: tier colour, time, distance and the crystal's own space
 * ({@link AuroraLayout}). Client only.
 */
public final class AuroraShader extends BCShader<AuroraShader> {
    /** The one instance; its clock is set from the client's render time each time a draw takes its parameters. */
    public static final AuroraShader AURORA = new AuroraShader(false)
            .onShaderApplied(s -> s.getTimeUniform().glUniform1f(AuroraLayout.seconds(ClientUtils.getRenderTime())));
    /**
     * #260: the same look for many crystals in one draw ({@link AuroraBatch}): the same GLSL with {@code DA_BATCHED}, each
     * crystal's matrix, colour and distance in an entry after the shared block ({@link AuroraBatchLayout}). Only its
     * clock is set here; the same clock as {@link #AURORA}.
     */
    public static final AuroraShader BATCHED = new AuroraShader(true)
            .onShaderApplied(s -> s.getTimeUniform().glUniform1f(AuroraLayout.seconds(ClientUtils.getRenderTime())));
    private static final Matrix4fc IDENTITY = new Matrix4f();
    private static final Matrix4fc FLIP_Y = new Matrix4f().scale(1, -1, 1);
    private static RenderType type, batchedType;

    private final Map<VertexFormat.Mode, RenderPipeline> pipelines = new EnumMap<>(VertexFormat.Mode.class);
    private final boolean batched;

    private AuroraShader(boolean batched) {
        super(Identifier.fromNamespaceAndPath(MODID, "aurora_crystal"), DefaultVertexFormat.POSITION_TEX);
        this.batched = batched;
    }

    /** Registers the shader's pipelines so they build with the other shaders on resource load. */
    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterRenderPipelinesEvent e) -> {
            e.registerPipeline(AURORA.pipeline(VertexFormat.Mode.QUADS));
            e.registerPipeline(AURORA.pipeline(VertexFormat.Mode.TRIANGLES));
            e.registerPipeline(BATCHED.pipeline(VertexFormat.Mode.QUADS));
        });
    }

    /** The render type crystals bind for the crystal shader look (quads, no texture). */
    public static RenderType type() {
        if (type == null) type = AURORA.renderType("da_aurora_crystal", null, VertexFormat.Mode.QUADS);
        return type;
    }

    /** #260: the render type of the batched draw (quads, no texture); {@link AuroraBatch} gives each draw its entries. */
    public static RenderType batchedType() {
        if (batchedType == null) batchedType = BATCHED.renderType("da_aurora_crystal_batched", null, VertexFormat.Mode.QUADS);
        return batchedType;
    }

    @Override
    public RenderPipeline pipeline(VertexFormat.Mode mode) {
        return pipelines.computeIfAbsent(mode, m -> {
            var builder = RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/aurora_crystal_" + (batched ? "batched_" : "") + m.name().toLowerCase(Locale.ROOT)))
                    .withVertexShader(Identifier.fromNamespaceAndPath(MODID, AuroraLayout.SHADER))
                    .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, AuroraLayout.SHADER))
                    .withVertexFormat(DefaultVertexFormat.POSITION_TEX, m)
                    .withUniform(AuroraLayout.BLOCK, UniformType.UNIFORM_BUFFER)
                    .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                    .withDepthStencilState(DepthStencilState.DEFAULT)
                    .withCull(false);
            if (batched) builder.withShaderDefine(AuroraBatchLayout.DEFINE).withShaderDefine(AuroraBatchLayout.SLOTS_DEFINE, AuroraBatchLayout.SLOTS);
            return builder.build();
        });
    }

    /**
     * Sets the next draw's parameters (taken when the render type is bound or a cached crystal is framed).
     *
     * @param far   0 = close .. 1 = far away
     * @param local vertex position to the crystal's own space ({@link #cached} or {@link #placed})
     */
    public AuroraShader set(float r, float g, float b, float far, Matrix4fc local) {
        uniform(AuroraLayout.TIER_COLOUR).glUniform4f(r, g, b, 1F);
        uniform(AuroraLayout.FAR).glUniform1f(far);
        uniform(AuroraLayout.LOCAL_MAT).glUniformMatrix4f(new Matrix4f(local));
        return this;
    }

    /** Local space for a crystal cached in its own space: none, or a y flip when it is drawn upside down. */
    public static Matrix4fc cached(boolean upsideDown) {
        return upsideDown ? FLIP_Y : IDENTITY;
    }

    /**
     * Local space for a crystal whose vertices were already moved by {@code placement} (the item paths): the inverse,
     * plus a y flip when the placement turns the crystal upside down, so the ribbons always drift up.
     */
    public static Matrix4fc placed(Matrix4fc placement) {
        Matrix4f inv = new Matrix4f(placement).invert();
        return placement.m11() < 0 ? new Matrix4f(FLIP_Y).mul(inv) : inv;
    }
}
