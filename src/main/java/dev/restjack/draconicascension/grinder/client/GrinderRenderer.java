package dev.restjack.draconicascension.grinder.client;

import codechicken.lib.math.MathHelper;
import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.RenderUtils;
import codechicken.lib.render.buffer.TransformingVertexConsumer;
import codechicken.lib.render.model.OBJParser;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Scale;
import codechicken.lib.vec.Transformation;
import codechicken.lib.vec.TransformationList;
import codechicken.lib.vec.Translation;
import codechicken.lib.vec.Vector3;
import com.brandon3055.draconicevolution.DraconicEvolution;
import com.brandon3055.draconicevolution.client.render.DEModelEmission;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.grinder.MobGrinderBlock;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/**
 * The moving parts of Draconic Evolution's grinder on our tiers: DE's fan and two swords (same models and textures, by
 * resource path) that fly to each target, and the kill zone outline while "Show area" is on.
 */
public class GrinderRenderer implements BlockEntityRenderer<MobGrinderTile, GrinderRenderer.State> {
    static final RenderType SWORD = RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "textures/block/grinder.png"));
    static final RenderType FAN = RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "textures/block/parts/machine_fan.png"));
    private static final RenderType LINES = RenderTypes.linesTranslucent();
    private static final RenderType FILL = RenderTypes.debugQuads();

    public GrinderRenderer(BlockEntityRendererProvider.Context context) {}

    /** The OBJs, loaded once on first use (the renderer and the shape export share them). */
    private static final class Models {
        static final CCModel SWORD, FAN;

        static {
            Map<String, CCModel> map = new OBJParser(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "models/block/grinder/grinder_fan.obj")).quads().ignoreMtl().parse();
            FAN = CCModel.combine(map.values());
            map = new OBJParser(Identifier.fromNamespaceAndPath(DraconicEvolution.MODID, "models/block/grinder/grinder_sword.obj")).quads().ignoreMtl().parse();
            CCModel sword = CCModel.combine(map.values());
            sword.computeNormals();
            sword.apply(new Scale(-1 / 16F));
            sword.apply(new Rotation(Math.PI, 0, 0, 1));
            sword.apply(new Rotation(Math.PI / 2, 0, 1, 0));
            SWORD = sword;
        }
    }

    public static class State extends BlockEntityRenderState {
        boolean valid;
        Direction facing = Direction.NORTH;
        Vector3 centre;
        Vector3 targetA, targetB;
        double animA, animB, fanAngle;
        AABB area;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(MobGrinderTile tile, State state, float partialTicks, Vec3 camera, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, state, partialTicks, camera, breakProgress);
        var bs = tile.getBlockState();
        state.valid = !tile.isRemoved() && bs.hasProperty(MobGrinderBlock.FACING);
        if (!state.valid) return;
        state.facing = bs.getValue(MobGrinderBlock.FACING);
        state.centre = Vector3.fromTileCenter(tile);
        state.targetA = aim(tile.targetA, partialTicks);
        state.targetB = aim(tile.targetB, partialTicks);
        state.animA = Math.min(tile.animA + partialTicks * tile.animSpeed(), 1);
        state.animB = Math.min(tile.animB + partialTicks * tile.animSpeed(), 1);
        state.fanAngle = tile.fanAngle + tile.fanSpeed * partialTicks;
        state.area = null;
        if (tile.areaShown > 0.51F) {
            var p = tile.getBlockPos();
            state.area = tile.zone().move(-p.getX(), -p.getY(), -p.getZ()).deflate(0.01).deflate(Math.max(0, tile.size.get() - tile.areaShown));
        }
    }

    private static Vector3 aim(Entity e, float partialTicks) {
        return e == null ? null : new Vector3(e.getPosition(partialTicks)).add(0, e.getBbHeight() / 2D, 0);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.valid) return;
        int light = state.lightCoords;
        Direction facing = state.facing;
        Vector3 centre = state.centre.copy();
        Vector3 a = state.targetA == null ? null : state.targetA.copy(), b = state.targetB == null ? null : state.targetB.copy();
        double animA = state.animA, animB = state.animB, fanAngle = state.fanAngle;
        collector.submitCustomGeometry(poseStack, SWORD, (pose, vertices) -> swords(pose, vertices, light, facing, centre, a, animA, b, animB));
        collector.submitCustomGeometry(poseStack, FAN, (pose, vertices) -> fan(pose, vertices, light, facing, fanAngle));
        AABB box = state.area;
        if (box != null) {
            collector.submitCustomGeometry(poseStack, LINES, (pose, vertices) ->
                    net.minecraft.world.phys.shapes.Shapes.create(box).forAllEdges((x1, y1, z1, x2, y2, z2) -> {
                        org.joml.Vector3f n = new org.joml.Vector3f((float) (x2 - x1), (float) (y2 - y1), (float) (z2 - z1)).normalize();
                        vertices.addVertex(pose, (float) x1, (float) y1, (float) z1).setColor(0F, 0F, 0F, 1F).setNormal(pose, n.x, n.y, n.z).setLineWidth(4F);
                        vertices.addVertex(pose, (float) x2, (float) y2, (float) z2).setColor(0F, 0F, 0F, 1F).setNormal(pose, n.x, n.y, n.z).setLineWidth(4F);
                    }));
            collector.submitCustomGeometry(poseStack, FILL, (pose, vertices) ->
                    RenderUtils.bufferCuboidSolid(new TransformingVertexConsumer(vertices, new Matrix4(pose)), new Cuboid6(box), 1F, 0.3F, 0.1F, 0.18F));
        }
    }

    /** Both swords (also drawn by the shape export, {@link GrinderShapes}); a and b are their targets, null = resting. */
    static void swords(PoseStack.Pose pose, VertexConsumer vertices, int light, Direction facing, Vector3 centre, Vector3 a, double animA, Vector3 b, double animB) {
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.bind(new TransformingVertexConsumer(vertices, new Matrix4(pose)), SWORD);
        ccrs.brightness = light;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        sword(ccrs, facing, 0.34, centre, a, animA);
        sword(ccrs, facing, -0.34, centre, b, animB);
    }

    /** The fan (also drawn by the shape export). */
    static void fan(PoseStack.Pose pose, VertexConsumer vertices, int light, Direction facing, double fanAngle) {
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.bind(vertices, FAN);
        ccrs.brightness = light;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        Matrix4 mat = new Matrix4(pose);
        mat.translate(Vector3.CENTER);
        mat.apply(new Rotation(facing.toYRot() * -MathHelper.torad, 0, 1, 0));
        mat.apply(new Scale(-0.0625));
        mat.apply(new Rotation(fanAngle, 0, 0, 1));
        DEModelEmission.render(Models.FAN, ccrs, mat);
    }

    /** One sword: rests at the grinder's side, flies out to the target and back over one animation (0..1). */
    private static void sword(CCRenderState ccrs, Direction facing, double side, Vector3 centre, Vector3 target, double anim) {
        double t = anim * 2;
        double out = t > 1 ? 2 - t : t;
        side *= 1 - out;
        double yaw = switch (facing) {
            case SOUTH -> Math.PI;
            case WEST -> Math.PI / 2;
            case EAST -> -Math.PI / 2;
            default -> 0;
        };
        Transformation spin = new Rotation(out * Math.PI * -2.8, 1, 0, 0).at(new Vector3(0, -0.2, 0));
        Vector3 hand = new Vector3(0.4975 + side, 0.5, 0.125 + out * 0.375);
        hand.apply(new Rotation(yaw, 0, 1, 0).at(new Vector3(0.5, 0, 0.5)));
        TransformationList list = spin.with(new Translation(hand));
        if (target == null) {
            list = list.with(new Rotation(yaw, 0, 1, 0).at(hand));
        } else {
            Vector3 to = target.copy().subtract(centre);
            list = list.with(new Rotation(Math.atan2(to.x, to.z) + Math.PI, 0, 1, 0).at(hand));
            list = list.with(new Translation(to.multiply(out)));
        }
        DEModelEmission.render(Models.SWORD, ccrs, list);
    }

    @Override
    public AABB getRenderBoundingBox(MobGrinderTile tile) {
        return BlockEntityRenderer.super.getRenderBoundingBox(tile).inflate(2 * tile.maxSize() + 2);
    }
}
