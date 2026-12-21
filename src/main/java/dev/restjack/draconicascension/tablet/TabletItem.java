package dev.restjack.draconicascension.tablet;

import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import com.brandon3055.draconicevolution.integration.equipment.IDEEquipment;
import dev.restjack.draconicascension.pedestal.PedestalConfig;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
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
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Consumer;

/**
 * The Portal Tablet (job 07): a handheld Portal Pedestal in four tiers. Right-click opens its screen; worn in a
 * Curios charm slot (or held) its hotkeys work without opening it. The item carries only its UUID (the points live in
 * {@link TabletData}) and its charge ({@code tablet_op}). Fusion-upgrading it to the next tier keeps both.
 */
public class TabletItem extends Item implements IFusionDataTransfer, IDEEquipment, dev.restjack.draconicascension.SteadyInHand {
    public final int tier;

    public TabletItem(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
    }

    @Nullable
    public static UUID id(ItemStack stack) {
        return stack.getItem() instanceof TabletItem ? stack.get(Tablets.ID.get()) : null;
    }

    /** The stack's UUID, given one when it has none yet (server). */
    public static UUID ensureId(ItemStack stack) {
        UUID id = id(stack);
        if (id == null) {
            id = UUID.randomUUID();
            stack.set(Tablets.ID.get(), id);
        }
        return id;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            UUID id = ensureId(stack);
            TabletData.Entry e = TabletData.get(sp.level().getServer()).getOrCreate(id);
            e.tier = tier;
            return InteractionResult.CONSUME;
        }
        Tablets.openScreen.accept(stack);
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
        return Mth.hsvToRgb(0.75F - 0.1F * f, 0.8F, 1.0F);
    }

    // ------------------------------------------------------------------ tooltip

    /** Set by the client: how many points this tablet had when its screen last showed it (-1 unknown). */
    public static java.util.function.ToIntFunction<UUID> clientPointCount = id -> -1;
    /** Set by the client: the four hotkeys, as the player bound them. */
    public static java.util.function.Supplier<Component[]> clientKeys = () -> new Component[0];

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.dislocator_tablet.";
        TabletLogic.Tuning t = PedestalConfig.tablet();
        int max = TabletLogic.activeMax(t, tier);
        tips.add(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable(k + "charge", NumberFormat.full(TabletEnergy.stored(stack)), NumberFormat.full(TabletEnergy.capacity(stack)))
                .withStyle(ChatFormatting.AQUA));
        tips.detail(Component.translatable(k + "tier", max == 0 ? Component.translatable(k + "unlimited") : Component.literal(String.valueOf(max)),
                TabletLogic.portalsAtOnce(t, tier)).withStyle(ChatFormatting.LIGHT_PURPLE));
        UUID id = id(stack);
        int n = id == null ? -1 : clientPointCount.applyAsInt(id);
        if (n >= 0) tips.add(Component.translatable(dev.restjack.draconicascension.ui.Plural.key(k + "points", n), n).withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable(TabletLogic.crossDim(t, tier) ? k + "dim_yes" : k + "dim_no").withStyle(ChatFormatting.GRAY));
        if (TabletLogic.recall(t, tier) || TabletLogic.party(t, tier))
            tips.detail(Component.translatable(TabletLogic.party(t, tier) ? k + "extras_party" : k + "extras_recall").withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable(k + "charm").withStyle(ChatFormatting.DARK_PURPLE));
        Component[] keys = clientKeys.get();
        if (keys.length == 4) tips.detail(Component.translatable(k + "keys", keys[0], keys[1], keys[2], keys[3]).withStyle(ChatFormatting.DARK_GRAY));
        if (tier < TabletLogic.CHAOTIC) tips.detail(Component.translatable(k + "upgrade").withStyle(ChatFormatting.DARK_GRAY));
        KeyHints.of().rightClick(k + "use").lines((key, a) -> Component.translatable(key, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
        tips.into(tip);
    }

    // ------------------------------------------------------------------ fusion upgrade, Curios

    /** The next tier keeps the UUID (points, check marks, home, link, settings) and the charge. */
    @Override
    public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
        ItemStack from = inv.getCatalystStack();
        UUID id = from.get(Tablets.ID.get());
        if (id != null) result.set(Tablets.ID.get(), id);
        Long op = from.get(Tablets.OP.get());
        if (op != null) result.set(Tablets.OP.get(), op);
    }

    @Override
    public boolean canEquip(ItemStack stack, LivingEntity livingEntity, String slotID) {
        return true;
    }

    /** Right-click opens the screen, so it is not a right-click-to-wear item. */
    @Override
    public boolean canRightClickEquip(ItemStack stack, LivingEntity livingEntity, String slotID) {
        return false;
    }
}
