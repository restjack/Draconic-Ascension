package dev.restjack.draconicascension.companion.client;

import dev.restjack.draconicascension.companion.CompanionRules;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * The Crystal Companion's model (#613): cuboids from the model sheet (16 px = 1 block, model space: y down, ground at
 * 24, the front towards -z). Body 6x6x10, head 6x6x6 (a little higher and further forward than the sheet, so the chest
 * heart shows below it), snout 4x3x3, ears 2x2x1, legs 2x6x2, tail 2x2x6, nine crystal shards (2x4x2 and 2x3x2) and a
 * 1x2x1 shard on each leg. Poses: walk, sit, lie down, idle sniff and stretch, the shake, the pounce (part 2) and the
 * farm pose (part 4). Part 5: the shard set grows with the tier: the nine shards above for Draconium, a shard on each
 * flank for Wyvern (11), a second pair along the back for Draconic (13, the dense "double crystal" look) and a big
 * spine shard for Chaos (14); {@link #TIER_SHARDS} lists them, and {@link #setupAnim} shows the ones of the tier. The
 * size per tier is the scale attribute, applied by the renderer.
 * The texture layout (64x64) is drawn by {@code tools/make_crystal_companion.py}: keep both in step.
 */
public class CompanionModel extends EntityModel<CompanionRenderState> {
    private final ModelPart body, head, tail, rightHindLeg, leftHindLeg, rightFrontLeg, leftFrontLeg;
    /** The extra shards on the body by the tier they appear at (the first tier's nine are always shown). */
    static final String[][] TIER_SHARDS = {{}, {"flank_left", "flank_right"}, {"back_5", "back_6"}, {"spine"}};
    private final ModelPart[][] tierShards = new ModelPart[TIER_SHARDS.length][];

    public CompanionModel(ModelPart root) {
        super(root);
        body = root.getChild("body");
        head = root.getChild("head");
        tail = root.getChild("tail");
        rightHindLeg = root.getChild("right_hind_leg");
        leftHindLeg = root.getChild("left_hind_leg");
        rightFrontLeg = root.getChild("right_front_leg");
        leftFrontLeg = root.getChild("left_front_leg");
        for (int t = 0; t < TIER_SHARDS.length; t++) {
            tierShards[t] = new ModelPart[TIER_SHARDS[t].length];
            for (int i = 0; i < TIER_SHARDS[t].length; i++) tierShards[t][i] = body.getChild(TIER_SHARDS[t][i]);
        }
    }

    private static CubeListBuilder bigShard() {
        return CubeListBuilder.create().texOffs(44, 0).addBox(-1, -4, -1, 2, 4, 2);
    }

    private static CubeListBuilder smallShard() {
        return CubeListBuilder.create().texOffs(52, 0).addBox(-1, -3, -1, 2, 3, 2);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-3, -3, -5, 6, 6, 10),
                PartPose.offset(0, 15, 0));
        // back shards: one big one at the shoulders, a pair beside it, two smaller ones along the spine, all leaning back
        body.addOrReplaceChild("back_0", bigShard(), PartPose.offsetAndRotation(0, -3, -3, -0.2F, 0, 0));
        body.addOrReplaceChild("back_1", smallShard(), PartPose.offsetAndRotation(-2, -3, -1, -0.15F, 0, -0.35F));
        body.addOrReplaceChild("back_2", smallShard(), PartPose.offsetAndRotation(2, -3, -1, -0.15F, 0, 0.35F));
        body.addOrReplaceChild("back_3", smallShard(), PartPose.offsetAndRotation(0, -3, 1.5F, -0.3F, 0, 0));
        body.addOrReplaceChild("back_4", smallShard(), PartPose.offsetAndRotation(0, -3, 4, -0.45F, 0, 0));
        // shoulder shards point outwards and up
        body.addOrReplaceChild("shoulder_left", smallShard(), PartPose.offsetAndRotation(-3, -1, -3, 0, 0, -1.0F));
        body.addOrReplaceChild("shoulder_right", smallShard(), PartPose.offsetAndRotation(3, -1, -3, 0, 0, 1.0F));
        // part 5, the higher tiers' extra shards (shown by tier): Wyvern's flank pair, Draconic's second back pair,
        // Chaos's big spine shard
        body.addOrReplaceChild("flank_left", smallShard(), PartPose.offsetAndRotation(-3, -1, 1.5F, -0.2F, 0, -1.15F));
        body.addOrReplaceChild("flank_right", smallShard(), PartPose.offsetAndRotation(3, -1, 1.5F, -0.2F, 0, 1.15F));
        body.addOrReplaceChild("back_5", bigShard(), PartPose.offsetAndRotation(-1.6F, -3, 2.8F, -0.35F, 0, -0.3F));
        body.addOrReplaceChild("back_6", bigShard(), PartPose.offsetAndRotation(1.6F, -3, 2.8F, -0.35F, 0, 0.3F));
        body.addOrReplaceChild("spine", bigShard(), PartPose.offsetAndRotation(0, -3, -0.8F, -0.25F, 0, 0));

        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-3, -3, -5, 6, 6, 6)
                .texOffs(24, 16).addBox(-2, 0, -8, 4, 3, 3)
                .texOffs(38, 16).addBox(-3, -5, -2, 2, 2, 1)
                .texOffs(38, 16).addBox(1, -5, -2, 2, 2, 1), PartPose.offset(0, 12, -5));
        head.addOrReplaceChild("crest", bigShard(), PartPose.offsetAndRotation(0, -3, -2, -0.25F, 0, 0));

        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(8, 28).addBox(-1, -1, 0, 2, 2, 6),
                PartPose.offset(0, 13, 5));
        tail.addOrReplaceChild("tail_shard", smallShard(), PartPose.offsetAndRotation(0, -1, 4, -0.6F, 0, 0));

        CubeListBuilder leg = CubeListBuilder.create().texOffs(0, 28).addBox(-1, 0, -1, 2, 6, 2);
        CubeListBuilder legShard = CubeListBuilder.create().texOffs(44, 8).addBox(-0.5F, -2, -0.5F, 1, 2, 1);
        String[] legs = {"right_hind_leg", "left_hind_leg", "right_front_leg", "left_front_leg"};
        float[][] at = {{2, 18, 3.5F}, {-2, 18, 3.5F}, {2, 18, -3.5F}, {-2, 18, -3.5F}};
        for (int i = 0; i < 4; i++) {
            PartDefinition l = root.addOrReplaceChild(legs[i], leg, PartPose.offset(at[i][0], at[i][1], at[i][2]));
            float side = Math.signum(at[i][0]);
            l.addOrReplaceChild("shard", legShard, PartPose.offsetAndRotation(side * 1.2F, 4, 0, 0, 0, side * 0.5F));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    @Override
    public void setupAnim(CompanionRenderState s) {
        super.setupAnim(s);
        for (int t = 1; t < tierShards.length; t++)
            for (ModelPart p : tierShards[t]) p.visible = s.tier >= t;
        float pos = s.walkAnimationPos, speed = s.walkAnimationSpeed;

        head.yRot = s.yRot * Mth.DEG_TO_RAD;
        head.xRot = s.xRot * Mth.DEG_TO_RAD;
        tail.xRot = s.tailAngle;
        // a wag while walking, a slow sway standing
        tail.yRot = Mth.cos(pos * 0.6662F) * 0.6F * speed + Mth.sin(s.ageInTicks * 0.08F) * 0.08F;

        if (s.lying) {
            lieDown();
        } else if (s.sitting) {
            sit();
        } else {
            // walk and trot: the wolf's swing
            rightHindLeg.xRot = Mth.cos(pos * 0.6662F) * 1.4F * speed;
            leftHindLeg.xRot = Mth.cos(pos * 0.6662F + Mth.PI) * 1.4F * speed;
            rightFrontLeg.xRot = Mth.cos(pos * 0.6662F + Mth.PI) * 1.4F * speed;
            leftFrontLeg.xRot = Mth.cos(pos * 0.6662F) * 1.4F * speed;
            idle(s);
        }

        if (s.pounce > 0 && !s.sitting) pounce(s.pounce);
        if (s.farm > 0 && !s.sitting) farm(s.farm);

        // the wolf's shake after swimming
        body.zRot = s.bodyRoll(-0.16F);
        head.zRot = s.bodyRoll(0F);
        tail.zRot = s.bodyRoll(-0.2F);
    }

    /** Standing still: now and then sniffs the ground or stretches its front legs (picked by time, no syncing). */
    private void idle(CompanionRenderState s) {
        float w = s.idleWeight;
        if (w <= 0) return;
        if (s.idle == CompanionRules.Idle.SNIFF) {
            head.xRot += w * (0.6F + Mth.sin(s.ageInTicks * 0.9F) * 0.08F);
        } else if (s.idle == CompanionRules.Idle.STRETCH) {
            body.xRot += w * 0.18F;
            body.y += w * 0.8F;
            rightFrontLeg.xRot -= w * 0.7F;
            leftFrontLeg.xRot -= w * 0.7F;
            rightFrontLeg.z -= w * 1.0F;
            leftFrontLeg.z -= w * 1.0F;
            head.y += w * 1.5F;
            head.xRot -= w * 0.3F;
        }
    }

    /**
     * The pounce (part 2): front down and reaching, front legs thrown forward, hind legs pushing back, head low and
     * forward, tail up. {@code w} 1 at the start of a leap or bite, eased out by the renderer.
     */
    private void pounce(float w) {
        float e = Mth.sin(w * Mth.HALF_PI); // fast in, slow out
        body.xRot += e * 0.3F;
        body.y += e * 0.5F;
        head.xRot += e * 0.35F;
        head.y += e * 1.2F;
        head.z -= e * 1.5F;
        rightFrontLeg.xRot = leftFrontLeg.xRot = -1.1F * e;
        rightFrontLeg.z -= e * 1.0F;
        leftFrontLeg.z -= e * 1.0F;
        rightHindLeg.xRot = leftHindLeg.xRot = 0.9F * e;
        tail.xRot += e * 0.5F;
    }

    /**
     * The farm pose (part 4): the head dips to the crop and gives a little shake, as it drops seeds from its snout (the
     * seeds are particles from the server); front a little down. {@code w} 0 to 1 and back over the pose.
     */
    private void farm(float w) {
        head.xRot += w * (0.9F + Mth.sin(w * Mth.PI * 6F) * 0.08F);
        head.y += w * 1.0F;
        head.z -= w * 0.5F;
        body.xRot += w * 0.12F;
        tail.xRot += w * 0.3F;
    }

    /** Rear down, front legs straight, hind legs folded forward under it. */
    private void sit() {
        body.xRot = -0.45F;
        body.y += 2.5F;
        head.y += 0.5F;
        tail.y = 18;
        tail.z = 5.4F;
        rightHindLeg.y = leftHindLeg.y = 22;
        rightHindLeg.xRot = leftHindLeg.xRot = -Mth.HALF_PI;
        rightFrontLeg.xRot = leftFrontLeg.xRot = -0.15F;
    }

    /** Flat on the ground, all legs forward, the head resting low. */
    private void lieDown() {
        body.y += 4.5F;
        head.y += 5F;
        tail.y += 4.5F;
        tail.xRot = -0.1F;
        for (ModelPart leg : new ModelPart[]{rightHindLeg, leftHindLeg, rightFrontLeg, leftFrontLeg}) {
            leg.y = 22;
            leg.xRot = -Mth.HALF_PI;
        }
    }
}
