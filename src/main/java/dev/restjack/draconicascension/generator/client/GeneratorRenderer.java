package dev.restjack.draconicascension.generator.client;

import codechicken.lib.render.model.OBJParser;
import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.lighting.LightModel;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Scale;
import codechicken.lib.vec.Vector3;
import codechicken.lib.vec.uv.IconTransformation;
import codechicken.lib.math.MathHelper;
import com.brandon3055.draconicevolution.DraconicEvolution;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.generator.CompactGeneratorBlock;
import dev.restjack.draconicascension.generator.CompactGeneratorTile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.sprite.SpriteGetter;
import net.minecraft.client.resources.model.sprite.SpriteId;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/** The spinning fan of Draconic Evolution's generator model (same model, texture and pivot as DE's own renderer). */
public class GeneratorRenderer implements BlockEntityRenderer<CompactGeneratorTile, GeneratorRenderer.State> {
    static final RenderType MODEL_TYPE = RenderTypes.entitySolid(TextureAtlas.LOCATION_BLOCKS);
    static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "block/generator/generator_2");
    private final SpriteGetter sprites;

    public GeneratorRenderer(BlockEntityRendererProvider.Context context) {
        sprites = context.sprites();
    }

    /** The OBJ, loaded once on first use (the renderer and the shape export share it). */
    private static final class Models {
        static final CCModel FAN;

        static {
            Map<String, CCModel> map = new OBJParser(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "models/block/generator/generator_fan.obj"))
                    .quads().ignoreMtl().parse();
            FAN = CCModel.combine(map.values()).backfacedCopy();
        }
    }

    public static class State extends BlockEntityRenderState {
        float facing;
        double rotation;
    }

    static IconTransformation icon(SpriteGetter sprites) {
        return new IconTransformation(sprites.get(new SpriteId(TextureAtlas.LOCATION_BLOCKS, TEXTURE)));
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CompactGeneratorTile tile, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, camera, breakProgress);
        var bs = tile.getBlockState();
        state.facing = bs.hasProperty(CompactGeneratorBlock.FACING) ? bs.getValue(CompactGeneratorBlock.FACING).getOpposite().toYRot() : 0;
        state.rotation = tile.fanAngle + tile.fanSpeed * partialTicks;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        IconTransformation icon = icon(sprites);
        int light = state.lightCoords;
        float facing = state.facing;
        double rotation = state.rotation;
        collector.submitCustomGeometry(poseStack, MODEL_TYPE, (pose, vertices) -> fan(pose, vertices, light, facing, rotation, icon));
    }

    /** The fan (also drawn by the shape export, {@link GeneratorShapes}). */
    static void fan(PoseStack.Pose pose, VertexConsumer vertices, int light, float facing, double rotation, IconTransformation icon) {
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.bind(vertices, MODEL_TYPE);
        ccrs.brightness = light;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        Matrix4 mat = new Matrix4(pose);
        mat.translate(Vector3.CENTER);
        mat.apply(new Rotation(facing * -MathHelper.torad, 0, 1, 0));
        mat.apply(new Scale(0.0625));
        mat.apply(new Rotation(rotation, 1, 0, 0).at(new Vector3(0, -1.5, -4.5)));
        com.brandon3055.draconicevolution.client.render.DEModelEmission.render(Models.FAN, ccrs, LightModel.standardLightModel, icon, mat);
    }
}
