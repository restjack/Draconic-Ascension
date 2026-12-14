package dev.restjack.draconicascension.grinder.client;

import codechicken.lib.vec.Rotation;
import codechicken.lib.vec.Transformation;
import codechicken.lib.vec.TransformationList;
import codechicken.lib.vec.Translation;
import codechicken.lib.vec.Vector3;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.ui.BoxOutline;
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
 * {@code textures/block/grinder/sword_<tier>.png}) that fly out to each target, and the kill zone outline: the shared
 * box outline (#109, #126) while "Show area" is on (#166).
 */
public class GrinderRenderer implements BlockEntityRenderer<MobGrinderTile, GrinderRenderer.State> {
    private static final RenderType[] SWORD = new RenderType[GrinderLogic.TIERS];

    static {
        for (int t = 0; t < SWORD.length; t++)
            SWORD[t] = RenderTypes.entitySolid(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/block/grinder/sword_" + GrinderLogic.TIER_NAMES[t] + ".png"));
    }

    static RenderType sword(int tier) {
        return SWORD[Math.clamp(tier, 0, SWORD.length - 1)];
    }

    public GrinderRenderer(BlockEntityRendererProvider.Context context) {}

    public static class State extends BlockEntityRenderState {
        boolean valid;
        Direction facing = Direction.NORTH;
        Vector3 centre;
        Vector3 targetA, targetB;
        double animA, animB;
        int tier;
        /** #503: the outline look: tier + 1 (1 Wyvern .. 3 Chaotic), or {@link CreativeLook#LOOK}. */
        int look;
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
        state.look = CreativeLook.look(bs.getBlock() instanceof MobGrinderBlock m && m.creative, state.tier + 1); // #503: Creative pink
        state.centre = Vector3.fromTileCenter(tile);
        state.targetA = aim(tile.targetA, partialTicks);
        state.targetB = aim(tile.targetB, partialTicks);
        state.animA = Math.min(tile.animA + partialTicks * tile.animSpeed(), 1);
        state.animB = Math.min(tile.animB + partialTicks * tile.animSpeed(), 1);
        state.area = null;
        if (BoxOutline.shown(tile.showArea.get())) state.area = BoxOutline.local(tile.box());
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
        if (state.area != null) BoxOutline.submit(poseStack, collector, state.area, state.look); // 1 Wyvern .. 3 Chaotic, 4 Creative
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
        mesh(pose, vertices, light, list);
    }

    // Scratch for mesh(): used at once, on the render thread only (the game's draw or the shape export).
    private static final Vector3 CORNER = new Vector3(), NORMAL = new Vector3();

    /**
     * The sword's boxes ({@link SwordMesh}, built once, #261), both windings (thin parts are seen from either side), each
     * corner moved by {@code t} as before.
     */
    private static void mesh(PoseStack.Pose pose, VertexConsumer vc, int light, Transformation t) {
        double[] pos = SwordMesh.POS, nrm = SwordMesh.NORMAL;
        float[] uv = SwordMesh.UV;
        for (int f = 0; f < SwordMesh.FACES; f++) {
            Vector3 n = NORMAL.set(nrm[f * 3], nrm[f * 3 + 1], nrm[f * 3 + 2]);
            t.applyN(n);
            for (int j = 0; j < 8; j++) {
                int c = f * 8 + j;
                float s = j < 4 ? 1F : -1F;
                Vector3 v = CORNER.set(pos[c * 3], pos[c * 3 + 1], pos[c * 3 + 2]);
                t.apply(v);
                vc.addVertex(pose, (float) v.x, (float) v.y, (float) v.z).setColor(-1).setUv(uv[c * 2], uv[c * 2 + 1])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, s * (float) n.x, s * (float) n.y, s * (float) n.z);
            }
        }
    }

    @Override
    public AABB getRenderBoundingBox(MobGrinderTile tile) {
        AABB own = BlockEntityRenderer.super.getRenderBoundingBox(tile);
        return BoxOutline.shown(tile.showArea.get()) ? own.minmax(BoxOutline.world(tile.getBlockPos(), tile.box())) : own;
    }
}
