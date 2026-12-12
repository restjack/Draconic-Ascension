package dev.restjack.draconicascension.laserdrill.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.laserdrill.LaserDrillHold;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

/**
 * The first-person held drill (#402): the forward push while firing (part 2), and what the beam needs to start at the
 * crystal (part 1): the hand's equip height as last drawn, and the hand's own field of view.
 * <p>
 * The push is a small move forward along the view, on top of vanilla's arm place; it eases in when firing starts and
 * back after ({@link LaserDrillHold#push}). While there is no push this hands the arm back to vanilla, so bobbing, the
 * swing and the drill's spinning head are untouched; with a push it does vanilla's steps itself (the arm place, and the
 * swing when the hand is not in use) plus the push.
 */
public final class DrillHand implements IClientItemExtensions {
    static final DrillHand INSTANCE = new DrillHand();

    /** The equip height (0 held, 1 away) each hand was last drawn at; and the hand's field of view (degrees). */
    private static float equipRight, equipLeft;
    private static float hudFov = LaserDrillHold.HUD_FOV;

    private DrillHand() {}

    @Override
    public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partialTick, float equip,
                                           float swing) {
        boolean right = arm == HumanoidArm.RIGHT;
        if (right) equipRight = equip;
        else equipLeft = equip;
        float push = DrillBeams.push(player, partialTick);
        if (push <= 0F || player.isAutoSpinAttack()) return false;
        int invert = right ? 1 : -1;
        pose.translate(invert * LaserDrillHold.ARM_X, LaserDrillHold.ARM_Y + equip * LaserDrillHold.ARM_EQUIP,
                LaserDrillHold.ARM_Z - LaserDrillHold.pushOffset(push));
        InteractionHand hand = arm == player.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        boolean using = player.isUsingItem() && player.getUseItemRemainingTicks() > 0 && player.getUsedItemHand() == hand;
        if (!using) swing(pose, invert, swing); // vanilla's swing (the item's default whack)
        return true;
    }

    /** Vanilla's {@code swingArm} and {@code applyItemArmAttackTransform}, step for step. */
    private static void swing(PoseStack pose, int invert, float attack) {
        float sq = Mth.sqrt(attack);
        pose.translate(invert * -0.4F * Mth.sin(sq * (float) Math.PI), 0.2F * Mth.sin(sq * (float) (Math.PI * 2)), -0.2F * Mth.sin(attack * (float) Math.PI));
        float y = Mth.sin(attack * attack * (float) Math.PI);
        pose.mulPose(Axis.YP.rotationDegrees(invert * (45.0F + y * -20.0F)));
        float xz = Mth.sin(sq * (float) Math.PI);
        pose.mulPose(Axis.ZP.rotationDegrees(invert * xz * -20.0F));
        pose.mulPose(Axis.XP.rotationDegrees(xz * -80.0F));
        pose.mulPose(Axis.YP.rotationDegrees(invert * -45.0F));
    }

    static float equip(boolean right) {
        return right ? equipRight : equipLeft;
    }

    static float hudFov() {
        return hudFov;
    }

    /** The hand's field of view, as the camera worked it out this frame (70, less under water or while dying). */
    static void fov(ViewportEvent.ComputeFov e) {
        if (!e.usedConfiguredFov()) hudFov = e.getFOV();
    }
}
