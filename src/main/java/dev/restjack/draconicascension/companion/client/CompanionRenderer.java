package dev.restjack.draconicascension.companion.client;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.companion.CompanionRules;
import dev.restjack.draconicascension.companion.CrystalCompanion;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * Draws the Crystal Companion (#613): {@link CompanionModel} with its stone-and-crystal texture, and a glow layer (the
 * eyes, the chest heart and the shards, full bright) that pulses and is brighter at night. Part 5: one texture pair per
 * tier (and the Chaos glow lights its cracks); the size per tier is the scale attribute. Part 6: a dyed companion
 * gets a grey crystal mask over its texture and a grey glow in place of the tier's, both tinted with the dye colour
 * (a dyed Chaos companion's cracks then no longer glow). The textures come from {@code tools/make_crystal_companion.py}.
 */
public class CompanionRenderer extends MobRenderer<CrystalCompanion, CompanionRenderState, CompanionModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "crystal_companion"), "main");
    /** The texture and glow texture per tier (part 5): Draconium, Wyvern, Draconic, Chaos. */
    private static final Identifier[] TEXTURES = new Identifier[CompanionRules.TIER_NAMES.length], GLOWS = new Identifier[CompanionRules.TIER_NAMES.length];

    static {
        for (int t = 0; t < TEXTURES.length; t++) {
            TEXTURES[t] = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/entity/crystal_companion/" + CompanionRules.TIER_NAMES[t] + ".png");
            GLOWS[t] = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/entity/crystal_companion/" + CompanionRules.TIER_NAMES[t] + "_glow.png");
        }
    }

    /** Part 6: the dye masks, the same for every tier (one layout). */
    private static final Identifier DYE = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/entity/crystal_companion/dye.png"),
            DYE_GLOW = Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "textures/entity/crystal_companion/dye_glow.png");

    public CompanionRenderer(EntityRendererProvider.Context context) {
        super(context, new CompanionModel(context.bakeLayer(LAYER)), 0.5F);
        addLayer(new DyeLayer(this));
        addLayer(new GlowLayer(this));
    }

    /** The dye colour as an opaque ARGB colour, or -1 (white) for none. */
    static int dyeColour(int dye) {
        return dye < 0 ? -1 : ARGB.opaque(DyeColor.byId(dye).getTextureDiffuseColor());
    }

    /** Part 6: the grey crystals, tinted with the dye, over the tier's texture. */
    private static final class DyeLayer extends RenderLayer<CompanionRenderState, CompanionModel> {
        DyeLayer(RenderLayerParent<CompanionRenderState, CompanionModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector out, int light, CompanionRenderState s, float yRot, float xRot) {
            if (s.dye < 0) return;
            int c = dyeColour(s.dye);
            if (s.wetShade != 1F) c = ARGB.multiply(c, ARGB.colorFromFloat(1F, s.wetShade, s.wetShade, s.wetShade));
            coloredCutoutModelCopyLayerRender(getParentModel(), DYE, pose, out, light, s, c, 1);
        }
    }

    /**
     * The glow layer (eyes, heart, shards, Chaos cracks): full bright, pulsing, brighter at night. Dyed (part 6): the
     * grey glow tinted with the dye.
     */
    private static final class GlowLayer extends RenderLayer<CompanionRenderState, CompanionModel> {
        GlowLayer(RenderLayerParent<CompanionRenderState, CompanionModel> parent) {
            super(parent);
        }

        @Override
        public void submit(PoseStack pose, SubmitNodeCollector out, int light, CompanionRenderState s, float yRot, float xRot) {
            if (s.isInvisible) return;
            float alpha = CompanionRules.heartGlow(s.ageInTicks, s.night);
            if (alpha <= 1.0E-5F) return;
            Identifier tex = s.dye < 0 ? GLOWS[CompanionRules.clampTier(s.tier)] : DYE_GLOW;
            int colour = ARGB.color(ARGB.as8BitChannel(alpha), s.dye < 0 ? 0xFFFFFF : dyeColour(s.dye));
            out.order(2).submitModel(getParentModel(), s, pose, RenderTypes.entityTranslucentEmissive(tex), light,
                    LivingEntityRenderer.getOverlayCoords(s, 0.0F), colour, null, s.outlineColor, null);
        }
    }

    @Override
    public Identifier getTextureLocation(CompanionRenderState state) {
        return TEXTURES[CompanionRules.clampTier(state.tier)];
    }

    @Override
    public CompanionRenderState createRenderState() {
        return new CompanionRenderState();
    }

    @Override
    protected int getModelTint(CompanionRenderState state) {
        return state.wetShade == 1F ? -1 : ARGB.colorFromFloat(1F, state.wetShade, state.wetShade, state.wetShade);
    }

    @Override
    public void extractRenderState(CrystalCompanion entity, CompanionRenderState state, float partial) {
        super.extractRenderState(entity, state, partial);
        state.sitting = entity.isInSittingPose();
        state.tier = entity.tier();
        state.dye = entity.dye();
        state.lying = state.sitting && entity.sitTicks() > CompanionRules.LIE_DOWN_AFTER;
        state.tailAngle = entity.tailAngle(partial);
        state.pounce = entity.pounce(partial);
        state.farm = entity.farm(partial);
        state.shakeAnim = entity.shakeAnim(partial);
        state.wetShade = entity.wetShade(partial);
        state.night = entity.level().isDarkOutside() ? 1F : 0F;
        boolean still = state.walkAnimationSpeed < 0.05F && !state.sitting && !entity.isInWater();
        state.idle = still ? CompanionRules.idle(entity.getId(), state.ageInTicks) : CompanionRules.Idle.NONE;
        state.idleWeight = still ? CompanionRules.idleWeight(state.ageInTicks) : 0F;
    }
}
