package dev.restjack.draconicascension.spawner;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SavedSettings;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Soul Spawner tier block (#16): Wyvern, Draconic or Chaotic. Made in place by a Soul Spawner Kit on Draconic
 * Evolution's Stabilized Spawner (then one kit per step). {@code active} is on while it spawns.
 * <p>
 * The Creative Soul Spawner (#16 part 2, the #181 pattern) is this block with {@code creative} set: Chaotic numbers,
 * no OP needed, the caps still apply.
 */
public class SoulSpawnerBlock extends EntityBlockBCore {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    public final int tier;
    public final boolean creative;

    public SoulSpawnerBlock(Properties properties, int tier) {
        this(properties, tier, false);
    }

    public SoulSpawnerBlock(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
        setMobResistant();
        setExplosionResistant();
        setBlockEntity(() -> SoulSpawners.TILE.get(), true);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE);
    }

    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter world, BlockPos pos, @Nullable Direction side) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        SpawnerLogic.Tuning u = SpawnerConfig.tuning();
        var saved = stack.get(SoulSpawners.SPAWNER_DATA.get());
        // #314 follow-up: the spawner's own mob cap (set on its screen), else the tier's from the config
        int cap = SpawnerLogic.capFor(saved == null ? 0 : saved.copyTag().getIntOr("cap", 0), u.localCap()[tier]);
        tip.add(Component.translatable("tooltip.draconicascension.soul_spawner.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.soul_spawner.stats", u.perSpawn()[tier],
                NumberFormat.seconds(u.minDelay()[tier]), NumberFormat.seconds(Math.max(u.minDelay()[tier], u.maxDelay()[tier])),
                NumberFormat.decimal(SpawnerLogic.mobsPerSecond(u.minDelay()[tier], u.maxDelay()[tier], u.perSpawn()[tier]))).withStyle(ChatFormatting.GOLD));
        if (creative) {
            tip.detail(Component.translatable("tooltip.draconicascension.soul_spawner.power_free", cap).withStyle(ChatFormatting.DARK_GRAY));
            dev.restjack.draconicascension.ui.CreativeTier.tooltip(tip.details(), "soul_spawner");
        } else {
            tip.detail(Component.translatable("tooltip.draconicascension.soul_spawner.power", NumberFormat.full(u.opPerHealth()[tier]),
                    cap).withStyle(ChatFormatting.DARK_GRAY));
            // #602: Draconic Evolution's own Stabilized Mob Spawner stays the Drake step (the Wyvern kit takes it)
            if (tier == SpawnerLogic.WYVERN) tip.detail(Component.translatable("tooltip.draconicascension.soul_spawner.drake_step").withStyle(ChatFormatting.AQUA));
        }
        if (saved != null) {
            var t = saved.copyTag();
            long e = t.getLongOr("e", 0L);
            String mob = t.getStringOr("mob", "");
            if (!mob.isEmpty()) tip.add(Component.translatable("tooltip.draconicascension.soul_spawner.soul",
                    SoulSpawnerTile.mobName(mob)).withStyle(ChatFormatting.AQUA));
            if (e > 0) tip.add(Component.translatable("tooltip.draconicascension.soul_spawner.stored", NumberFormat.fullOp(e)).withStyle(ChatFormatting.AQUA));
            var cards = SoulSpawnerTile.cardsOnItem(t); // #313
            if (!cards.isEmpty()) tip.add(Component.translatable("tooltip.draconicascension.soul_spawner.upgrades",
                    SoulSpawnerTile.cardList(cards)).withStyle(ChatFormatting.AQUA));
            tip.add(SavedSettings.line(Component::translatable).withStyle(ChatFormatting.AQUA));
        }
        KeyHints.of().rightClick("tooltip.draconicascension.soul_spawner.use_soul").sneakRightClick("tooltip.draconicascension.soul_spawner.take_soul")
                .lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tip::detail);
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
