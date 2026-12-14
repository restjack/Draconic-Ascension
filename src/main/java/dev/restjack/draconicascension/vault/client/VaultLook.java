package dev.restjack.draconicascension.vault.client;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.ColorTargetState;
import com.mojang.blaze3d.pipeline.DepthStencilState;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.CompareOp;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.restjack.draconicascension.vault.VaultEffects;
import dev.restjack.draconicascension.vault.VaultKey;
import dev.restjack.draconicascension.vault.VaultLogic;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.ChestRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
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
 * The Rift Vault's look (job 19, run 2b), shared by the block renderer and the item renderer. Built to the owner's approved
 * design (docs/jobs/19-vault-design.md, mockup docs/jobs/19-assets/rift-vault.html): vanilla's chest shape and UV
 * layout on a 64x64 texture per tier, a latch with the scope gem (none for Public, emerald for Team, sapphire for
 * Personal), three tinted full-bright inlays in the lid's front strip, and a tier-tinted rift swirl under the lid and
 * on the floor while it is open.
 * <p>
 * 8 cubes (48 quads; 42 drawn, as only one gem shows) plus 4 swirl quads while open. Past {@link #DETAIL_DISTANCE}
 * blocks: the body and the inlays only (no gem, no swirl). The inlays and gem use {@link #GLOW_PIPELINE} (no lightmap,
 * no normal shading), the swirl {@link #SWIRL_PIPELINE} (additive).
 * <p>
 * #480: a placed vault's base, and its lid while shut and still, are in the chunk mesh ({@link VaultStaticModel}, made
 * from these same parts), so a vault shows at any distance; the block renderer adds only the moving lid, the inlays, the
 * gem and the swirl, within its 64 blocks.
 */
public final class VaultLook {
    private VaultLook() {}

    static final int DETAIL_DISTANCE = 24;
    static final int FULL_BRIGHT = 0xF000F0;
    static final Identifier[] TEXTURES = new Identifier[VaultLogic.TIERS];
    /** Run 2g: a double vault's halves, 128x64 per tier from tools/make_vault_gui.py (our own single textures, widened). */
    static final Identifier[] DOUBLE = new Identifier[VaultLogic.TIERS];
    static final Identifier SWIRL = Identifier.fromNamespaceAndPath(MODID, "textures/misc/rift_vault_swirl.png");

    /**
     * The inlays and the gem: truly full bright. Vanilla's {@code entityCutout} with {@link #FULL_BRIGHT} light still
     * shades every face by its normal (the entity shader's two light directions: about 0.6 for a face that looks
     * sideways), which made blue read navy in daylight. This is the same entity shader with EMISSIVE (no lightmap) and
     * NO_CARDINAL_LIGHTING (no normal shading), cut out and depth-writing like the body.
     */
    static final RenderPipeline GLOW_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/rift_vault_glow"))
            .withVertexShader("core/entity").withFragmentShader("core/entity")
            .withShaderDefine("EMISSIVE").withShaderDefine("NO_OVERLAY").withShaderDefine("NO_CARDINAL_LIGHTING")
            .withShaderDefine("ALPHA_CUTOUT", 0.1F)
            .withSampler("Sampler0")
            .withVertexFormat(DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS)
            .withDepthStencilState(DepthStencilState.DEFAULT)
            .withCull(false)
            .build();
    /**
     * The swirl: additive (black adds nothing), no depth write, no culling. Vanilla's {@code eyes} blends with alpha
     * (TRANSLUCENT) at full alpha, so each opaque-black swirl quad replaced what was under it: of the two crossfaded
     * frames only the one drawn last showed, at a brightness that ramped 0 to 1 every 2 ticks and then jumped back
     * (the flicker), and which one was "last" swapped with the view because the two sat 0.01 px apart.
     */
    static final RenderPipeline SWIRL_PIPELINE = RenderPipeline.builder(RenderPipelines.MATRICES_FOG_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(MODID, "pipeline/rift_vault_swirl"))
            .withVertexShader("core/entity").withFragmentShader("core/entity")
            .withShaderDefine("EMISSIVE").withShaderDefine("NO_OVERLAY").withShaderDefine("NO_CARDINAL_LIGHTING")
            .withSampler("Sampler0")
            .withColorTargetState(new ColorTargetState(BlendFunction.ADDITIVE))
            .withVertexFormat(DefaultVertexFormat.ENTITY, VertexFormat.Mode.QUADS)
            .withDepthStencilState(new DepthStencilState(CompareOp.LESS_THAN_OR_EQUAL, false))
            .withCull(false)
            .build();
    static final RenderType SWIRL_TYPE = RenderType.create("draconicascension_rift_vault_swirl",
            RenderSetup.builder(SWIRL_PIPELINE).withTexture("Sampler0", SWIRL).createRenderSetup());
    static final RenderType[] GLOW = new RenderType[VaultLogic.TIERS];

    static {
        for (int t = 0; t < VaultLogic.TIERS; t++) {
            TEXTURES[t] = Identifier.fromNamespaceAndPath(MODID, "textures/block/rift_vault/" + VaultLogic.TIER_NAMES[t] + ".png");
            DOUBLE[t] = Identifier.fromNamespaceAndPath(MODID, "textures/block/rift_vault/" + VaultLogic.TIER_NAMES[t] + "_double.png");
            GLOW[t] = RenderType.create("draconicascension_rift_vault_glow_" + VaultLogic.TIER_NAMES[t],
                    RenderSetup.builder(GLOW_PIPELINE).withTexture("Sampler0", TEXTURES[t]).createRenderSetup());
        }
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

    /**
     * The lid grows 0.1 px on every side (the owner, 2026-12-05: a flickering stripe under the lid trim). Vanilla's chest shape
     * has the lid (y 9-14 px) overlap the base (y 0-10) by 1 px with their side, front and back faces in the same planes,
     * so the lid's dark-gold bottom row and the base's dark top row fought. Now the lid always wins, as if it closes over
     * the base. 0.1 px (not 0.01) so the depth buffer still tells them apart at the far end of the render distance; the
     * UVs are the ungrown box's, so the texture doesn't move.
     */
    static final float LID_GROW_PX = 0.1F;
    static final net.minecraft.client.model.geom.builders.CubeDeformation LID_GROW = new net.minecraft.client.model.geom.builders.CubeDeformation(LID_GROW_PX);

    /** One part group; parts as in the design's table (texOffs, box, pivot 0, 9, 1 for all but the base). */
    private static Parts parts(RenderTypeFn type, String... names) {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        PartPose lidPivot = PartPose.offset(0, 9, 1);
        for (String n : names) {
            switch (n) {
                case "bottom" -> root.addOrReplaceChild(n, CubeListBuilder.create().texOffs(0, 19).addBox(1, 0, 1, 14, 10, 14), PartPose.ZERO);
                case "lid" -> root.addOrReplaceChild(n, CubeListBuilder.create().texOffs(0, 0).addBox(1, 0, 0, 14, 5, 14, LID_GROW), lidPivot);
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
    /** Double halves: [0] partner at +x (vanilla's RIGHT type), [1] partner at -x (LEFT). */
    private static final Parts[] HALVES = new Parts[2];

    /**
     * One half of a double vault: base and lid 15 px wide toward the partner, the base's face against it left out (as
     * vanilla's double chest), the latch as on a single vault (each half keeps its own latch and inlays, owner 2026-12-05). UVs from
     * the 128x64 double texture: the +x half in u 0-63, the -x half in u 64-127.
     */
    private static Parts half(boolean partnerPlusX) {
        return half(partnerPlusX, true, true);
    }

    /** #480: a double half with its base and/or its lid and latch (the chunk mesh has the base, the renderer the moving lid). */
    private static Parts half(boolean partnerPlusX, boolean base, boolean lid) {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        int u = partnerPlusX ? 0 : 64;
        float x = partnerPlusX ? 1 : 0;
        java.util.Set<Direction> faces = java.util.EnumSet.allOf(Direction.class);
        faces.remove(partnerPlusX ? Direction.EAST : Direction.WEST);
        PartPose lidPivot = PartPose.offset(0, 9, 1);
        if (base) root.addOrReplaceChild("bottom", CubeListBuilder.create().texOffs(u, 19).addBox(x, 0, 1, 15, 10, 14, faces), PartPose.ZERO);
        // the grown lid moves 0.1 px away from the partner, so it ends at the seam (the two lids never overlap there); it
        // keeps its seam face (no overload takes both a face set and a deformation), which then faces the partner's, unseen
        float lidX = x + (partnerPlusX ? -LID_GROW_PX : LID_GROW_PX);
        if (lid) {
            root.addOrReplaceChild("lid", CubeListBuilder.create().texOffs(u, 0).addBox(lidX, 0, 0, 15, 5, 14, LID_GROW), lidPivot);
            root.addOrReplaceChild("latch", CubeListBuilder.create().texOffs(u, 0).addBox(6, -4, 14, 4, 4, 1), lidPivot);
        }
        ModelPart baked = LayerDefinition.create(mesh, 128, 64).bakeRoot();
        return new Parts(baked, RenderTypes::entityCutoutCull, lid ? List.of(baked.getChild("lid"), baked.getChild("latch")) : List.of());
    }

    /** #480: the lid and latch alone, for a placed vault (its base is in the chunk mesh): [0] single, [1] [2] double halves. */
    private static final Parts[] LIDS = new Parts[3];

    /**
     * #480: the closed body as the chunk mesh has it, new parts each call (model baking runs off the render thread, and the
     * renderer's parts are turned while drawn): the base, then the lid and latch, of a single vault ({@code half} 0) or a
     * double half (1 partner at +x, 2 at -x). In model space; {@link #bodyTexture} gives the texture.
     */
    static ModelPart[] staticParts(int half) {
        if (half == 0)
            return new ModelPart[]{parts(RenderTypes::entityCutoutCull, "bottom").root(), parts(RenderTypes::entityCutoutCull, "lid", "latch").root()};
        return new ModelPart[]{half(half == 1, true, false).root(), half(half == 1, false, true).root()};
    }

    /** #480: the texture a placed vault's body uses ({@code textures/block/...}, so it is on the block atlas too). */
    static Identifier bodyTexture(int tier, int half) {
        return half == 0 ? TEXTURES[VaultLogic.tier(tier)] : DOUBLE[VaultLogic.tier(tier)];
    }

    /** #480: the turn a vault facing {@code facing} gets, the same for the renderer and the chunk mesh. */
    static void turn(PoseStack pose, Direction facing) {
        pose.mulPose(ChestRenderer.modelTransformation(facing));
    }

    private static void bake() {
        if (body != null) return;
        HALVES[0] = half(true);
        HALVES[1] = half(false);
        LIDS[0] = parts(RenderTypes::entityCutoutCull, "lid", "latch");
        LIDS[1] = half(true, false, true);
        LIDS[2] = half(false, false, true);
        body = parts(RenderTypes::entityCutoutCull, "bottom", "lid", "latch");
        gemTeam = parts(VaultLook::glow, "gem_team");
        gemOwner = parts(VaultLook::glow, "gem_owner");
        for (int i = 0; i < 3; i++) INLAYS[i] = parts(VaultLook::glow, "inlay_" + i);
    }

    /** What one vault looks like this frame. */
    static final class Look {
        int tier;
        /** #503: the Creative Vault: its swirl takes the shared Creative pink. */
        boolean creative;
        Direction facing = Direction.SOUTH;
        /** The lid's eased openness, 0-1. */
        float open;
        final int[] colours = new int[3];
        /** Null: no gem (Public, or a fresh vault item). */
        @Nullable VaultKey.Scope scope;
        boolean others, far;
        /**
         * #480: a placed vault: its base (and, while shut and still, its lid) is in the chunk mesh, so only the lid is
         * drawn here, and only when {@link #lid}. False for the item, which draws the whole body.
         */
        boolean placed;
        /** #480: a placed vault's lid is drawn here (it moves or stands open, or is just back in the chunk mesh). */
        boolean lid = true;
        /** 0 single, 1 a double half whose partner is at +x (model space), 2 one whose partner is at -x. */
        int half;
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

    static RenderType glow(Identifier texture) {
        for (int t = 0; t < VaultLogic.TIERS; t++) if (TEXTURES[t].equals(texture)) return GLOW[t];
        return GLOW[0];
    }

    static int dyeRgb(int colour) {
        return DyeColor.byId(Math.max(0, Math.min(15, colour))).getTextureDiffuseColor() & 0xFFFFFF;
    }

    /** Draws the vault in block space (0-1), turned to its facing. */
    static void draw(Look s, PoseStack pose, SubmitNodeCollector out, int light, ModelFeatureRenderer.@Nullable CrumblingOverlay crumbling) {
        bake();
        Identifier tex = bodyTexture(s.tier, s.half);
        pose.pushPose();
        turn(pose, s.facing);
        Float open = boxed(s.open);
        if (!s.placed)
            out.submitModel(s.half == 0 ? body : HALVES[s.half - 1], open, pose, RenderTypes.entityCutoutCull(tex), light, OverlayTexture.NO_OVERLAY, -1,
                    null, 0, crumbling);
        else if (s.lid) // #480: the base is in the chunk mesh
            out.submitModel(LIDS[s.half], open, pose, RenderTypes.entityCutoutCull(tex), light, OverlayTexture.NO_OVERLAY, -1, null, 0, crumbling);
        if (!s.far && s.scope != null && s.scope != VaultKey.Scope.PUBLIC)
            out.submitModel(s.scope == VaultKey.Scope.TEAM ? gemTeam : gemOwner, open, pose, GLOW[VaultLogic.tier(s.tier)], FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, -1, null, 0, null);
        double seconds = s.time / 20.0;
        for (int i = 0; i < 3; i++) {
            int argb = VaultLogic.inlayColour(dyeRgb(s.colours[i]), VaultLogic.pulse(s.others, seconds, i));
            out.submitModel(INLAYS[i], open, pose, GLOW[VaultLogic.tier(s.tier)], FULL_BRIGHT, OverlayTexture.NO_OVERLAY, argb, null, 0, null);
        }
        float alpha = VaultLogic.swirlAlpha(s.open);
        if (!s.far && alpha > 0.001F) swirl(s, pose, out, alpha);
        pose.popPose();
    }

    private static final float PX = 1F / 16F;

    /** #262: the models take the lid's openness boxed; shut and fully open (nearly every frame) reuse one box each. */
    private static final Float SHUT = 0F, OPEN = 1F;

    static Float boxed(float open) {
        if (Float.floatToRawIntBits(open) == Float.floatToRawIntBits(0F)) return SHUT;
        if (open == 1F) return OPEN;
        return open;
    }

    /**
     * The rift swirl: under the lid (in its pose) and on the floor at 55 %, each two crossfaded frames. Additive, so the
     * two frames of a layer sum to a crossfade in any draw order. Each quad sits 1/4 px off the face it covers (the lid's
     * inside, the base's floor) so it never z-fights it at a distance, and the two frames of a layer 0.05 px apart.
     */
    private static void swirl(Look s, PoseStack pose, SubmitNodeCollector out, float alpha) {
        int tint = VaultEffects.TRIM[VaultEffects.look(s.tier, s.creative)];
        float[] f = VaultLogic.swirlFrame(s.time);
        float[] g = VaultLogic.swirlFrame(s.time + 16); // frames offset by 8 (2 ticks each) so the layers never match
        // lid: pivot (0, 9, 1) px, turned with the lid; the quads just under the lid's inside, x 2-14, z 1-13
        pose.pushPose();
        pose.translate(0, 9 * PX, PX);
        pose.mulPose(com.mojang.math.Axis.XP.rotation(-s.open * (float) (Math.PI / 2)));
        out.submitCustomGeometry(pose, SWIRL_TYPE, (p, vc) -> {
            layer(vc, p, 2, 14, 1, 13, -SWIRL_GAP, (int) f[0], tint, alpha * (1 - f[2]), false);
            layer(vc, p, 2, 14, 1, 13, -SWIRL_GAP - 0.05F, (int) f[1], tint, alpha * f[2], false);
        });
        pose.popPose();
        // floor: just over the base's floor at y 10 px, x 2-14, z 2-14, u mirrored
        out.submitCustomGeometry(pose, SWIRL_TYPE, (p, vc) -> {
            layer(vc, p, 2, 14, 2, 14, 10 + SWIRL_GAP, (int) g[0], tint, 0.55F * alpha * (1 - g[2]), true);
            layer(vc, p, 2, 14, 2, 14, 10 + SWIRL_GAP + 0.05F, (int) g[1], tint, 0.55F * alpha * g[2], true);
        });
    }

    /** How far (px) a swirl quad sits off the body face it covers. */
    static final float SWIRL_GAP = 0.25F;

    /** One flat swirl quad at height {@code y} px (one winding: the swirl pipeline doesn't cull). Additive: alpha scales the colour. */
    private static void layer(VertexConsumer vc, PoseStack.Pose p, float x0, float x1, float z0, float z1, float y, int frame, int rgb, float a, boolean mirror) {
        if (a <= 0.003F) return;
        int c = 0xFF000000 | scale(rgb, a);
        float v0 = frame / 16F, v1 = (frame + 1) / 16F;
        float u0 = mirror ? 1 : 0, u1 = mirror ? 0 : 1;
        float X0 = x0 * PX, X1 = x1 * PX, Z0 = z0 * PX, Z1 = z1 * PX, Y = y * PX;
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
