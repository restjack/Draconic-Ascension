package dev.restjack.draconicascension.grinder.client;

import codechicken.lib.render.RenderUtils;
import codechicken.lib.render.buffer.TransformingVertexConsumer;
import codechicken.lib.vec.Cuboid6;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Transformation;
import codechicken.lib.vec.TransformationList;
import codechicken.lib.vec.Translation;
import codechicken.lib.vec.Vector3;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.grinder.GrinderLogic;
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

/**
 * The moving parts of the Mob Grinder: two swords (DA's own, built from boxes and drawn with
 * {@code textures/block/grinder/sword_<tier>.png}) that fly out to each target, and the kill zone outline while
 * "Show area" is on.
 */
public class GrinderRenderer implements BlockEntityRenderer<MobGrinderTile, GrinderRenderer.State> {
    private static final RenderType[] SWORD = new RenderType[GrinderLogic.TIERS];
    private static final RenderType LINES = RenderTypes.linesTranslucent();
    private static final RenderType FILL = RenderTypes.debugQuads();

    static {
        for (int t = 0; t < SWORD.length; t++)
            SWORD[t] = RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/block/grinder/sword_" + GrinderLogic.TIER_NAMES[t] + ".png"));
    }

    static RenderType sword(int tier) {
        return SWORD[Math.clamp(tier, 0, SWORD.length - 1)];
    }

    public GrinderRenderer(BlockEntityRendererProvider.Context context) {}

    /**
     * The sword's boxes in its own frame (block units: blade along +y with the tip up, flat across z, the pommel at
     * y -0.51), each {x0, y0, z0, x1, y1, z1, u0, v0, u1, v1}: every side face shows the part's texture region (pixels),
     * its top edge up the sword. Regions are drawn by tools/make_machine_art.py.
     */
    private static final double[][] PARTS = {
            {-0.02, -0.51, -0.03, 0.02, -0.46, 0.03, 8, 0, 12, 4},       // pommel
            {-0.015, -0.46, -0.02, 0.015, -0.30, 0.02, 4, 4, 8, 10},     // grip
            {-0.025, -0.30, -0.13, 0.025, -0.24, 0.13, 4, 0, 8, 4},      // guard
            {-0.012, -0.24, -0.045, 0.012, 0.28, 0.045, 0, 2, 4, 12},    // blade
            {-0.008, 0.28, -0.022, 0.008, 0.33, 0.022, 0, 0, 4, 2},      // tip
    };

    public static class State extends BlockEntityRenderState {
        boolean valid;
        Direction facing = Direction.NORTH;
        Vector3 centre;
        Vector3 targetA, targetB;
        double animA, animB;
        int tier;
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
        state.tier = bs.getBlock() instanceof MobGrinderBlock g ? g.tier : 0;
        state.centre = Vector3.fromTileCenter(tile);
        state.targetA = aim(tile.targetA, partialTicks);
        state.targetB = aim(tile.targetB, partialTicks);
        state.animA = Math.min(tile.animA + partialTicks * tile.animSpeed(), 1);
        state.animB = Math.min(tile.animB + partialTicks * tile.animSpeed(), 1);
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
        double animA = state.animA, animB = state.animB;
        collector.submitCustomGeometry(poseStack, sword(state.tier), (pose, vertices) -> swords(pose, vertices, light, facing, centre, a, animA, b, animB));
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
        sword(pose, vertices, light, facing, 0.34, centre, a, animA);
        sword(pose, vertices, light, facing, -0.34, centre, b, animB);
    }

    /** One sword: rests at the grinder's side, flies out to the target and back over one animation (0..1). */
    private static void sword(PoseStack.Pose pose, VertexConsumer vertices, int light, Direction facing, double side, Vector3 centre, Vector3 target, double anim) {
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
        for (double[] p : PARTS) box(pose, vertices, light, list, p);
    }

    /** One box of the sword, both windings (thin parts are seen from either side). */
    private static void box(PoseStack.Pose pose, VertexConsumer vc, int light, Transformation t, double[] p) {
        double x0 = p[0], y0 = p[1], z0 = p[2], x1 = p[3], y1 = p[4], z1 = p[5];
        float u0 = (float) p[6] / 16F, v0 = (float) p[7] / 16F, u1 = (float) p[8] / 16F, v1 = (float) p[9] / 16F;
        // each face: top-left, top-right, bottom-right, bottom-left as seen from outside, then its normal
        double[][][] faces = {
                {{x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}, {x0, y0, z0}, {0, 0, -1}},
                {{x1, y1, z1}, {x0, y1, z1}, {x0, y0, z1}, {x1, y0, z1}, {0, 0, 1}},
                {{x0, y1, z1}, {x0, y1, z0}, {x0, y0, z0}, {x0, y0, z1}, {-1, 0, 0}},
                {{x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}, {x1, y0, z0}, {1, 0, 0}},
                {{x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}, {x0, y1, z0}, {0, 1, 0}},
                {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}, {0, -1, 0}},
        };
        float[][] uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
        for (double[][] f : faces) {
            Vector3 n = new Vector3(f[4][0], f[4][1], f[4][2]);
            t.applyN(n);
            for (int side = 0; side < 2; side++) {
                float s = side == 0 ? 1F : -1F;
                for (int k = 0; k < 4; k++) {
                    int c = side == 0 ? k : 3 - k;
                    Vector3 v = new Vector3(f[c][0], f[c][1], f[c][2]);
                    t.apply(v);
                    vc.addVertex(pose, (float) v.x, (float) v.y, (float) v.z).setColor(-1).setUv(uv[c][0], uv[c][1])
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, s * (float) n.x, s * (float) n.y, s * (float) n.z);
                }
            }
        }
    }

    @Override
    public AABB getRenderBoundingBox(MobGrinderTile tile) {
        return BlockEntityRenderer.super.getRenderBoundingBox(tile).inflate(2 * tile.maxSize() + 2);
    }
}
