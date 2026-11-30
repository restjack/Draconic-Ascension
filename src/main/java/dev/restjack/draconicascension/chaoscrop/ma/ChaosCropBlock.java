package dev.restjack.draconicascension.chaoscrop.ma;

import com.blakebr0.mysticalagriculture.api.crop.Crop;
import com.blakebr0.mysticalagriculture.block.MysticalCropBlock;
import dev.restjack.draconicascension.chaoscrop.ChaosCrop;
import dev.restjack.draconicascension.chaoscrop.CropConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;

import java.util.ArrayList;
import java.util.List;

/**
 * The Chaos crop block (MA registers it as {@code mysticalagriculture:chaos_crop}). It never grows by itself: random
 * ticks, bone meal, fertilizer and growth accelerators do nothing; only the Chaos Crux two blocks below moves its age.
 * Fully grown it drops exactly {@code essencePerHarvest} Chaos Essence and the one seed back, never a second seed.
 */
public class ChaosCropBlock extends MysticalCropBlock {
    public ChaosCropBlock(Identifier id, Crop crop) {
        super(id, crop);
        ChaosCrop.bindCropBlock(this);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {}

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return false;
    }

    @Override
    public void growCrops(Level level, BlockPos pos, BlockState state) {}

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        return false;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return false;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {}

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder builder) {
        List<ItemStack> drops = new ArrayList<>();
        if (getAge(state) >= getMaxAge()) drops.add(new ItemStack(getCrop().getEssenceItem(), CropConfig.tuning().essencePerHarvest()));
        drops.add(new ItemStack(getCrop().getSeedsItem()));
        return drops;
    }
}
