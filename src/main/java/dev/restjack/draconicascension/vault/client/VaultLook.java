package dev.restjack.draconicascension.vault.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.vault.VaultEffects;
import dev.restjack.draconicascension.vault.VaultKey;
import dev.restjack.draconicascension.vault.VaultLogic;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Rift Vault's look (job 19, run 2b), shared by the block renderer and the item renderer. Built to Eli's approved
 * design (docs/jobs/19-vault-design.md, mockup docs/jobs/19-assets/rift-vault.html): vanilla's chest shape and UV
 * layout on a 64x64 texture per tier, a latch with the scope gem (none for Public, emerald for Team, sapphire for
 * Personal), three tinted full-bright inlays in the lid's front strip, and a tier-tinted rift swirl under the lid and
 * on the floor while it is open.
 * <p>
 * 8 cubes (48 quads; 42 drawn, as only one gem shows) plus 8 swirl quads while open. Past {@link #DETAIL_DISTANCE}
 * blocks: the body and the inlays only (no gem, no swirl).
 */
public final class VaultLook {
    private VaultLook() {}

    static final int DETAIL_DISTANCE = 24;
    static final int FULL_BRIGHT = 0xF000F0;
    static final Identifier[] TEXTURES = new Identifier[VaultLogic.TIERS];
    static final Identifier SWIRL = Identifier.fromNamespaceAndPath(MODID, "textures/misc/rift_vault_swirl.png");
    static final RenderType SWIRL_TYPE = RenderTypes.eyes(SWIRL);

    static {
        for (int t = 0; t < VaultLogic.TIERS; t++)
            TEXTURES[t] = Identifier.fromNamespaceAndPath(MODID, "textures/block/rift_vault/" + VaultLogic.TIER_NAMES[t] + ".png");
    }

    /** A group of parts; every part but the base swings with the lid. */
    static final class Parts extends Model<Float> {
        private final List<ModelPart> swinging;

        Parts(ModelPart root, RenderTypeFn type, List<ModelPart> swinging) {
            super(root, type::get);
            this.swinging = swinging;
        }

        @Override
        public void setupAnim(Float open) {
            super.setupAnim(open);
            float x = -(open * (float) (Math.PI / 2));
            for (ModelPart p : swinging) p.xRot = x;
        }
    }

    interface RenderTypeFn {
        RenderType get(Identifier texture);
    }

    /** One part group; parts as in the design's table (texOffs, box, pivot 0, 9, 1 for all but the base). */
    private static Parts parts(RenderTypeFn type, String... names) {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        PartPose lidPivot = PartPose.offset(0, 9, 1);
        for (String n : names) {
            switch (n) {
                case "bottom" -> root.addOrReplaceChild(n, CubeListBuilder.create().texOffs(0, 19).addBox(1, 0, 1, 14, 10, 14), PartPose.ZERO);
                case "lid" -> root.addOrReplaceChild(n, CubeListBuilder.create().texOffs(0, 0).addBox(1, 0, 0, 14, 5, 14), lidPivot);
                case "latch" -> root.addOrReplaceChild(n, CubeListBuilder.create().texOffs(0, 0).addBox(6, -4, 14, 4, 4, 1), lidPivot);
                case "gem_team" -> root.addOrReplaceChild(n, CubeListBuilder.create().texOffs(0, 43).addBox(7, -3, 14.5F, 2, 2, 1), lidPivot);
                case "gem_owner" -> root.addOrReplaceChild(n, CubeListBuilder.create().texOffs(8, 43).addBox(7, -3, 14.5F, 2, 2, 1), lidPivot);
                case "inlay_0" -> root.addOrReplaceChild(n, CubeListBuilder.create().texOffs(16, 43).addBox(3, 1, 13.5F, 2, 2, 1), lidPivot);
                case "inlay_1" -> root.addOrReplaceChild(n, CubeListBuilder.create().texOffs(16, 43).addBox(7, 1, 13.5F, 2, 2, 1), lidPivot);
                case "inlay_2" -> root.addOrReplaceChild(n, CubeListBuilder.create().texOffs(16, 43).addBox(11, 1, 13.5F, 2, 2, 1), lidPivot);
                default -> throw new IllegalArgumentException(n);
            }
        }
        ModelPart baked = LayerDefinition.create(mesh, 64, 64).bakeRoot();
        List<ModelPart> swinging = java.util.Arrays.stream(names).filter(n -> !n.equals("bottom")).map(baked::getChild).toList();
        return new Parts(baked, type, swinging);
    }

    private static Parts body, gemTeam, gemOwner;
    private static final Parts[] INLAYS = new Parts[3];

    private static void bake() {
        if (body != null) return;
        body = parts(RenderTypes::entityCutoutCull, "bottom", "lid", "latch");
        gemTeam = parts(RenderTypes::entityCutout, "gem_team");
        gemOwner = parts(RenderTypes::entityCutout, "gem_owner");
        for (int i = 0; i < 3; i++) INLAYS[i] = parts(RenderTypes::entityCutout, "inlay_" + i);
    }

    /** What one vault looks like this frame. */
    static final class Look {
        int tier;
        Direction facing = Direction.SOUTH;
        /** The lid's eased openness, 0-1. */
        float open;
        final int[] colours = new int[3];
        /** Null: no gem (Public, or a fresh vault item). */
        @Nullable VaultKey.Scope scope;
        boolean others, far;
        /** Game time in ticks (with the partial tick). */
        float time;

        void key(@Nullable VaultKey key) {
            if (key == null) {
                colours[0] = colours[1] = colours[2] = 0;
                scope = null;
                return;
            }
            colours[0] = key.c1();
            colours[1] = key.c2();
            colours[2] = key.c3();
            scope = key.scope();
        }
    }

    static int dyeRgb(int colour) {
        return DyeColor.byId(Math.max(0, Math.min(15, colour))).getTextureDiffuseColor() & 0xFFFFFF;
    }

    /** Draws the vault in block space (0-1), turned to its facing. */
    static void draw(Look s, PoseStack pose, SubmitNodeCollector out, int light, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
        bake();
        Identifier tex = TEXTURES[VaultLogic.tier(s.tier)];
        pose.pushPose();
        pose.mulPose(ChestRenderer.modelTransformation(s.facing));
        Float open = s.open;
        out.submitModel(body, open, pose, RenderTypes.entityCutoutCull(tex), light, OverlayTexture.NO_OVERLAY, -1, null, 0, crumbling);
        if (!s.far && s.scope != null && s.scope != VaultKey.Scope.PUBLIC)
            out.submitModel(s.scope == VaultKey.Scope.TEAM ? gemTeam : gemOwner, open, pose, RenderTypes.entityCutout(tex), FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, -1, null, 0, null);
        double seconds = s.time / 20.0;
        for (int i = 0; i < 3; i++) {
            int argb = VaultLogic.inlayColour(dyeRgb(s.colours[i]), VaultLogic.pulse(s.others, seconds, i));
            out.submitModel(INLAYS[i], open, pose, RenderTypes.entityCutout(tex), FULL_BRIGHT, OverlayTexture.NO_OVERLAY, argb, null, 0, null);
        }
        float alpha = VaultLogic.swirlAlpha(s.open);
        if (!s.far && alpha > 0.001F) swirl(s, pose, out, alpha);
        pose.popPose();
    }

    private static final float PX = 1F / 16F;

    /** The rift swirl: under the lid (in its pose) and on the floor at 55 %, each two crossfaded frames. */
    private static void swirl(Look s, PoseStack pose, SubmitNodeCollector out, float alpha) {
        int tint = VaultEffects.TRIM[VaultLogic.tier(s.tier)];
        float[] f = VaultLogic.swirlFrame(s.time);
        float[] g = VaultLogic.swirlFrame(s.time + 16); // frames offset by 8 (2 ticks each) so the layers never match
        // lid: pivot (0, 9, 1) px, turned with the lid; the quad at lid-local y -0.02 px, x 2-14, z 1-13
        pose.pushPose();
        pose.translate(0, 9 * PX, PX);
        pose.mulPose(com.mojang.math.Axis.XP.rotation(-s.open * (float) (Math.PI / 2)));
        out.submitCustomGeometry(pose, SWIRL_TYPE, (p, vc) -> {
            layer(vc, p, 2, 14, 1, 13, -0.02F, (int) f[0], tint, alpha * (1 - f[2]), false);
            layer(vc, p, 2, 14, 1, 13, -0.03F, (int) f[1], tint, alpha * f[2], false);
        });
        pose.popPose();
        // floor: y 10.02 px, x 2-14, z 2-14, u mirrored
        out.submitCustomGeometry(pose, SWIRL_TYPE, (p, vc) -> {
            layer(vc, p, 2, 14, 2, 14, 10.02F, (int) g[0], tint, 0.55F * alpha * (1 - g[2]), true);
            layer(vc, p, 2, 14, 2, 14, 10.03F, (int) g[1], tint, 0.55F * alpha * g[2], true);
        });
    }

    /** One flat swirl quad at height {@code y} px, both windings (the eyes pipeline culls back faces). Additive: alpha scales the colour. */
    private static void layer(VertexConsumer vc, PoseStack.Pose p, float x0, float x1, float z0, float z1, float y, int frame, int rgb, float a, boolean mirror) {
        if (a <= 0.003F) return;
        int c = 0xFF000000 | scale(rgb, a);
        float v0 = frame / 16F, v1 = (frame + 1) / 16F;
        float u0 = mirror ? 1 : 0, u1 = mirror ? 0 : 1;
        float X0 = x0 * PX, X1 = x1 * PX, Z0 = z0 * PX, Z1 = z1 * PX, Y = y * PX;
        v(vc, p, X0, Y, Z0, c, u0, v0);
        v(vc, p, X1, Y, Z0, c, u1, v0);
        v(vc, p, X1, Y, Z1, c, u1, v1);
        v(vc, p, X0, Y, Z1, c, u0, v1);
        v(vc, p, X0, Y, Z0, c, u0, v0);
        v(vc, p, X0, Y, Z1, c, u0, v1);
        v(vc, p, X1, Y, Z1, c, u1, v1);
        v(vc, p, X1, Y, Z0, c, u1, v0);
    }

    private static int scale(int rgb, float a) {
        int r = Math.round((rgb >> 16 & 0xFF) * a), g = Math.round((rgb >> 8 & 0xFF) * a), b = Math.round((rgb & 0xFF) * a);
        return Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
    }

    private static void v(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, int argb, float u, float v) {
        vc.addVertex(p, x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(FULL_BRIGHT).setNormal(p, 0, 1, 0);
    }

    /** The closed vault's corners, for the item's GUI framing. */
    static void extents(Consumer<Vector3fc> output) {
        bake();
        body.setupAnim(0F);
        body.root().getExtentsForGui(new PoseStack(), output);
    }
}
