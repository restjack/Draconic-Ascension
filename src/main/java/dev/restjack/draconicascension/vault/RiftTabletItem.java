package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import com.brandon3055.draconicevolution.integration.equipment.IDEEquipment;
import dev.restjack.draconicascension.tablet.TabletEnergy;
import dev.restjack.draconicascension.tablet.Tablets;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * The Vault Tablet (job 19, part 2): a handheld list of paired vault channels that opens them from afar. Not the
 * Portal Tablet ({@code tablet/}): a separate item with its own id component ({@code rift_tablet_id}); it shares only
 * the charge component and {@link TabletEnergy} (receive only, Brandon's Core / FE chargers). Shift + right-click a
 * vault pairs it; right-click (or the hotkey, held or worn in a Curios charm slot) opens the list.
 */
public class RiftTabletItem extends Item implements IFusionDataTransfer, IDEEquipment, dev.restjack.draconicascension.SteadyInHand {
    public final int tier;

    public RiftTabletItem(Properties properties, int tier) {
        super(properties);
        this.tier = VaultLogic.tier(tier);
    }

    public static @Nullable UUID id(ItemStack stack) {
        return stack.getItem() instanceof RiftTabletItem ? stack.get(RiftVaults.TABLET_ID.get()) : null;
    }

    public static UUID ensureId(ItemStack stack) {
        UUID id = id(stack);
        if (id == null) {
            id = UUID.randomUUID();
            stack.set(RiftVaults.TABLET_ID.get(), id);
        }
        return id;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            RiftRemote.rightClick(sp, stack, tier, sp.isShiftKeyDown());
            return InteractionResult.CONSUME;
        }
        return InteractionResult.SUCCESS;
    }

    /** Shift + right-click a vault (or a Rift Tank, #11): pair its channel. */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof dev.restjack.draconicascension.tank.TankTile tank) {
            if (ctx.getPlayer() instanceof ServerPlayer sp) RiftRemote.pairTank(sp, ctx.getItemInHand(), tier, tank);
            return InteractionResult.SUCCESS;
        }
        if (!(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof VaultTile tile)) return InteractionResult.PASS;
        if (ctx.getPlayer() instanceof ServerPlayer sp) RiftRemote.pair(sp, ctx.getItemInHand(), tier, tile);
        return InteractionResult.SUCCESS;
    }

    /** #607: only held (a hand slot) gets an id; one lying in the inventory stays plain, so AE2 can still match it as a catalyst. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (id(stack) == null && slot != null && owner instanceof ServerPlayer) ensureId(stack);
    }

    @Override
    public void equipmentTick(ItemStack stack, LivingEntity entity) {
        if (id(stack) == null && entity instanceof ServerPlayer) ensureId(stack);
    }

    // ------------------------------------------------------------------ charge bar

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        long cap = TabletEnergy.capacity(stack);
        return cap <= 0 ? 0 : (int) Math.round(13.0 * TabletEnergy.stored(stack) / cap);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        long cap = TabletEnergy.capacity(stack);
        float f = cap <= 0 ? 0 : (float) TabletEnergy.stored(stack) / cap;
        return Mth.hsvToRgb(0.55F + 0.1F * f, 0.8F, 1.0F);
    }

    // ------------------------------------------------------------------ tooltip

    /** Set by the client: the hotkey as bound. */
    public static java.util.function.Supplier<Component> clientKey = () -> null;

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.rift_tablet.";
        RiftTabletLogic.Tuning t = VaultConfig.remote();
        tips.add(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable(k + "charge", NumberFormat.full(TabletEnergy.stored(stack)), NumberFormat.full(TabletEnergy.capacity(stack)))
                .withStyle(ChatFormatting.AQUA));
        int r = t.reach(tier);
        Component reach = r == RiftTabletLogic.ANY_DIMENSION ? Component.translatable(k + "reach.any") : r == RiftTabletLogic.WHOLE_DIMENSION
                ? Component.translatable(k + "reach.dimension") : Component.translatable(k + "reach.blocks", NumberFormat.full(r));
        tips.detail(Component.translatable(k + "tier", t.pairs(tier), reach).withStyle(ChatFormatting.LIGHT_PURPLE));
        tips.detail(Component.translatable(k + "cost", NumberFormat.full(RiftTabletLogic.cost(t, true)), NumberFormat.full(RiftTabletLogic.cost(t, false)))
                .withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable(k + "pair").withStyle(ChatFormatting.DARK_GRAY));
        Component key = clientKey.get();
        if (key != null) tips.detail(Component.translatable(k + "key", key).withStyle(ChatFormatting.DARK_GRAY));
        if (tier < VaultLogic.CHAOTIC) tips.detail(Component.translatable(k + "upgrade").withStyle(ChatFormatting.DARK_GRAY));
        KeyHints.of().rightClick(k + "use").sneakRightClick(k + "use.sneak")
                .lines((lk, a) -> Component.translatable(lk, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
        tips.into(tip);
    }

    // ------------------------------------------------------------------ fusion upgrade, Curios

    /** The next tier keeps the id (its pairs) and the charge. */
    @Override
    public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
        ItemStack from = inv.getCatalystStack();
        UUID id = from.get(RiftVaults.TABLET_ID.get());
        if (id != null) result.set(RiftVaults.TABLET_ID.get(), id);
        Long op = from.get(Tablets.OP.get());
        if (op != null) result.set(Tablets.OP.get(), op);
    }

    @Override
    public boolean canEquip(ItemStack stack, LivingEntity livingEntity, String slotID) {
        return true;
    }

    /** Right-click opens the list, so it is not a right-click-to-wear item. */
    @Override
    public boolean canRightClickEquip(ItemStack stack, LivingEntity livingEntity, String slotID) {
        return false;
    }
}
