package dev.restjack.draconicascension.chaoscrop.ma;

import com.blakebr0.mysticalagriculture.api.IMysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.MysticalAgricultureAPI;
import com.blakebr0.mysticalagriculture.api.MysticalAgriculturePlugin;
import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalagriculture.api.crop.CropModels;
import com.blakebr0.mysticalagriculture.api.crop.CropTier;
import com.blakebr0.mysticalagriculture.api.crop.CropType;
import com.blakebr0.mysticalagriculture.api.lib.LazyIngredient;
import com.blakebr0.mysticalagriculture.api.lib.PluginConfig;
import com.blakebr0.mysticalagriculture.api.registry.ICropRegistry;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.chaoscrop.ChaosCrop;

import java.util.function.Supplier;

/**
 * Mystical Agriculture plugin: MA finds it by the annotation and calls it while blocks and items register, so it only
 * ever runs with MA installed. Registers the Chaos crop with our own crop block ({@link ChaosCropBlock}) and the Chaos
 * Crux, and turns off MA's generated seed recipes for it (DA ships its own infusion recipe). Colours come from MA's
 * blank models tinted, so no textures are needed.
 */
@MysticalAgriculturePlugin
public final class DAMysticalPlugin implements IMysticalAgriculturePlugin {
    /** Chaos red. */
    private static final int COLOR = 0xB0102A;

    @Override
    public void configure(PluginConfig config) {
        config.setModId(DraconicAscension.MODID);
        config.disableDynamicSeedCraftingRecipes();
        config.disableDynamicSeedInfusionRecipes();
        config.disableDynamicSeedReprocessingRecipes();
    }

    @Override
    public void onRegisterCrops(ICropRegistry registry) {
        Crop crop = new Crop(ChaosCrop.CROP_ID, CropTier.FIVE, CropType.RESOURCE,
                new CropModels(CropModels.FLOWER_ROCK_BLANK, CropModels.ESSENCE_GEM_BLANK, CropModels.SEED_BLANK), COLOR,
                LazyIngredient.item("draconicevolution:chaos_shard"));
        crop.getRecipeConfig().setSeedCraftingRecipeEnabled(false).setSeedInfusionRecipeEnabled(false).setSeedReprocessorRecipeEnabled(false);
        crop.setCropBlock(new Supplier<ChaosCropBlock>() {
            private ChaosCropBlock block;

            @Override
            public ChaosCropBlock get() {
                if (block == null) block = new ChaosCropBlock(MysticalAgricultureAPI.resource(crop.getNameWithSuffix("crop")), crop);
                return block;
            }
        }, true);
        crop.setCruxBlock(() -> ChaosCrop.CRUX.get());
        crop.setHasEffect(true);
        registry.register(crop);
        ChaosCrop.bind(crop::getEssenceItem, crop::getSeedsItem, crop::setEnabled);
    }

    /** Insanium (tier 6) comes from Mystical Agradditions; use it when it is there, else the crop stays tier 5. */
    @Override
    public void onPostRegisterCrops(ICropRegistry registry) {
        Crop crop = registry.getCropById(ChaosCrop.CROP_ID);
        if (crop == null) return;
        for (CropTier tier : registry.getTiers()) {
            if (tier.getValue() == 6) {
                crop.setTier(tier);
                break;
            }
        }
    }
}
