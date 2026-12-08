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
 * DA's own animated crystal shader, the "aurora" look (#174, owner's pick 2026-12-08): two wavy light ribbons in the
 * tier colour wrap the crystal and drift upward. It replaces Draconic Evolution's energy-crystal shader on every DA
 * crystal (Ward, Field, Solar, Rift, Crystal Network Monitor, Fusion Conductor). Built on Brandon's Core's public
 * {@link BCShader} (the same base Draconic Evolution's crystal shader uses); the GLSL is DA's own
 * ({@code shaders/core/aurora_crystal.*}). Parameters: tier colour, time, distance and the crystal's own space
 * ({@link AuroraLayout}). Client only.
 */
public final class AuroraShader extends BCShader<AuroraShader> {
    /** The one instance; its clock is set from the client's render time each time a draw takes its parameters. */
    public static final AuroraShader AURORA = new AuroraShader()
            .onShaderApplied(s -> s.getTimeUniform().glUniform1f(AuroraLayout.seconds(ClientUtils.getRenderTime())));
    private static final Matrix4fc IDENTITY = new Matrix4f();
    private static final Matrix4fc FLIP_Y = new Matrix4f().scale(1, -1, 1);
    private static RenderType type;

    private final Map<VertexFormat.Mode, RenderPipeline> pipelines = new EnumMap<>(VertexFormat.Mode.class);

    private AuroraShader() {
        super(Identifier.fromNamespaceAndPath(MODID, "aurora_crystal"), DefaultVertexFormat.POSITION_TEX);
    }

    /** Registers the shader's pipelines so they build with the other shaders on resource load. */
    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterRenderPipelinesEvent e) -> {
            e.registerPipeline(AURORA.pipeline(VertexFormat.Mode.QUADS));
            e.registerPipeline(AURORA.pipeline(VertexFormat.Mode.TRIANGLES));
        });
    }

    /** The render type crystals bind for the aurora look (quads, no texture). */
    public static RenderType type() {
        if (type == null) type = AURORA.renderType("da_aurora_crystal", null, VertexFormat.Mode.QUADS);
        return type;
    }

    @Override
    public RenderPipeline pipeline(VertexFormat.Mode mode) {
        return pipelines.computeIfAbsent(mode, m -> RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/aurora_crystal_" + m.name().toLowerCase(Locale.ROOT)))
                .withVertexShader(Identifier.fromNamespaceAndPath(MODID, AuroraLayout.SHADER))
                .withFragmentShader(Identifier.fromNamespaceAndPath(MODID, AuroraLayout.SHADER))
                .withVertexFormat(DefaultVertexFormat.POSITION_TEX, m)
                .withUniform(AuroraLayout.BLOCK, UniformType.UNIFORM_BUFFER)
                .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                .withDepthStencilState(DepthStencilState.DEFAULT)
                .withCull(false)
                .build());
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
