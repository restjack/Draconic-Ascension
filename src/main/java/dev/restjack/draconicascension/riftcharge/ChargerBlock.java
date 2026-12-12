package dev.restjack.draconicascension.riftcharge;

import dev.restjack.draconicascension.ui.SavedSettings;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.api.hud.IHudBlock;
import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/** Rift Charger block, four tiers (Drake, Wyvern, Draconic, Chaotic). "Charge Pad" model (a 4 px pad); all behaviour is in {@link ChargerTile}. */
public class ChargerBlock extends EntityBlockBCore implements IHudBlock {
    public final int tier;
    /** Creative Rift Charger (#181): Chaotic numbers, charges for free (no power, no fee, no card upkeep). */
    public final boolean creative;

    public ChargerBlock(Properties properties, int tier) {
        this(properties, tier, false);
    }

    public ChargerBlock(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
        setBlockEntity(() -> RiftCharge.TILE.get(), true);
    }

    /** The Charge Pad (ChargerRenderer draws its rings). */
    private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE = net.minecraft.world.level.block.Block.box(0, 0, 0, 16, 5, 16);

    @Override
    public net.minecraft.world.phys.shapes.VoxelShape getShape(net.minecraft.world.level.block.state.BlockState state, net.minecraft.world.level.BlockGetter level,
                                                             BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.rift_charger.";
        tip.add(Component.translatable(k + "pad").withStyle(ChatFormatting.GRAY));
        if (creative) dev.restjack.draconicascension.ui.CreativeTier.tooltip(tip.details(), "rift_charger");
        if (tier >= ChargeLogic.WYVERN) tip.detail(Component.translatable(k + "area", ChargeConfig.areaReach(tier)).withStyle(ChatFormatting.GRAY));
        if (tier >= ChargeLogic.DRACONIC) tip.detail(Component.translatable(k + "cards." + ChargeLogic.TIER_NAMES[tier], ChargeConfig.cardCap(tier),
                NumberFormat.shortNum(ChargeConfig.cardUpkeep(tier))).withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable(k + "rate", NumberFormat.shortNum(ChargeConfig.get(ChargeConfig.PLAYER_RATE[tier]))).withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.detail(Component.translatable(k + "how").withStyle(ChatFormatting.DARK_GRAY));
        if (stack.get(RiftCharge.SETTINGS.get()) != null) tip.add(SavedSettings.line(Component::translatable).withStyle(ChatFormatting.AQUA));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, net.minecraft.world.level.block.state.BlockState state,
                            @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof Player p && level.getBlockEntity(pos) instanceof ChargerTile t)
            t.setOwner(p, stack.get(RiftCharge.SETTINGS.get()) != null);
    }

    @Override
    public void generateHudText(Level level, BlockPos pos, Player player, List<Component> displayList) {
        if (!(level.getBlockEntity(pos) instanceof ChargerTile t)) return;
        displayList.add(t.getDisplayName().copy().withStyle(ChatFormatting.ITALIC, ChatFormatting.LIGHT_PURPLE));
        if (ChargeLogic.canPair(t.tier))
            displayList.add(Component.translatable("hud.draconicascension.rift_charger.cards", t.cards.size(), t.cardCap()).withStyle(ChatFormatting.GRAY));
    }
}
