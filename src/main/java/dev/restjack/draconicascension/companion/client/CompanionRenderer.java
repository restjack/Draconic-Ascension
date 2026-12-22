package dev.restjack.draconicascension.companion.client;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.companion.CompanionRules;
import dev.restjack.draconicascension.companion.CrystalCompanion;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;

/**
 * Draws the Crystal Companion (#613): {@link CompanionModel} with its stone-and-crystal texture, and a glow layer (the
 * eyes, the chest heart and the shards, full bright) that pulses and is brighter at night. Part 5: one texture pair per
 * tier (and the Chaos glow lights its cracks); the size per tier is the scale attribute. The textures come from
 * {@code tools/make_crystal_companion.py}.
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

    public CompanionRenderer(EntityRendererProvider.Context context) {
        super(context, new CompanionModel(context.bakeLayer(LAYER)), 0.5F);
        addLayer(new LivingEntityEmissiveLayer<>(this, s -> GLOWS[CompanionRules.clampTier(s.tier)], (s, ticks) -> CompanionRules.heartGlow(ticks, s.night),
                model, RenderTypes::entityTranslucentEmissive, false));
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
