package dev.restjack.draconicascension.drakegear.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.drakegear.client.DrakeChestpieceLayout.Bone;
import dev.restjack.draconicascension.drakegear.client.DrakeChestpieceLayout.Box;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.ClientHooks;

import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * DA's own worn Drake chestpiece (#180): plain boxes on the body and arms ({@link DrakeChestpieceLayout}), with DA's
 * texture {@code textures/entity/drake_chestpiece.png}. Two humanoid models share the pose of the wearer: one for the
 * metal, one for the gems, which are drawn full bright so they glow in the dark (no shader).
 */
public final class DrakeChestpieceModel {
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/drake_chestpiece.png");
    /** Light value for "lit from inside": full block and sky light. */
    private static final int FULL_BRIGHT = 15728880;

    private final HumanoidModel<HumanoidRenderState> metal, gems;

    /** @param overArmor worn as a curio over other armour: every box a little larger, so it sits on top. */
    public DrakeChestpieceModel(boolean overArmor) {
        float extra = overArmor ? DrakeChestpieceLayout.OVER_ARMOR : 0F;
        metal = new HumanoidModel<>(mesh(false, extra));
        gems = new HumanoidModel<>(mesh(true, extra));
    }

    private static ModelPart mesh(boolean glow, float extra) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.ZERO)
                .addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", boxes(Bone.BODY, glow, extra), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", boxes(Bone.RIGHT_ARM, glow, extra), PartPose.offset(-5F, 2F, 0F));
        root.addOrReplaceChild("left_arm", boxes(Bone.LEFT_ARM, glow, extra), PartPose.offset(5F, 2F, 0F));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create(), PartPose.offset(-1.9F, 12F, 0F));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(1.9F, 12F, 0F));
        return root.bake(DrakeChestpieceLayout.TEXTURE_SIZE, DrakeChestpieceLayout.TEXTURE_SIZE);
    }

    private static CubeListBuilder boxes(Bone bone, boolean glow, float extra) {
        CubeListBuilder cubes = CubeListBuilder.create();
        for (Box b : DrakeChestpieceLayout.BOXES) {
            if (b.bone() != bone || b.glow() != glow) continue;
            cubes.texOffs(b.u(), b.v()).addBox(b.x(), b.y(), b.z(), b.w(), b.h(), b.d(), new CubeDeformation(b.grow() + extra));
        }
        return cubes;
    }

    /**
     * Draws the chestpiece in the wearer's pose. {@code parent} is the wearer's model, already posed for this frame.
     * A baby is drawn at half size, the way Draconic Evolution draws its chestpiece.
     */
    public void render(HumanoidModel<?> parent, boolean baby, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        RenderType type = RenderTypes.armorCutoutNoCull(TEXTURE);
        pose.pushPose();
        if (baby) {
            pose.scale(0.5F, 0.5F, 0.5F);
            pose.translate(0F, 1.5F, 0F);
        }
        draw(metal, parent, pose, buffers, type, light, overlay);
        draw(gems, parent, pose, buffers, type, FULL_BRIGHT, overlay);
        pose.popPose();
    }

    private static void draw(HumanoidModel<HumanoidRenderState> model, HumanoidModel<?> parent, PoseStack pose,
                             MultiBufferSource buffers, RenderType type, int light, int overlay) {
        ClientHooks.copyModelProperties(parent, model);
        VertexConsumer buffer = buffers.getBuffer(type);
        for (ModelPart part : List.of(model.body, model.rightArm, model.leftArm))
            part.render(pose, buffer, light, overlay);
    }
}
