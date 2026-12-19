package dev.restjack.draconicascension.shield;

import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * The Shield Gauntlet (#500): an area shield, Drake (#602) to Chaotic. Worn in a Curios hands slot (through Brandon's Core's
 * equipment manager, no Curios dependency) or held in the off hand, it keeps hostile mobs out of a sphere around the
 * wearer and stops projectiles and thrown items at its edge, for energy from the gauntlet: a small standby drain, and a
 * much bigger one for a few seconds after something lands ({@link ShieldService}). The charge is {@link ShieldEnergy}:
 * receive only, so Rift Chargers and any charger fill it. Fusion to the next tier keeps the charge.
 */
public class ShieldGauntletItem extends Item implements IFusionDataTransfer, dev.restjack.draconicascension.CreativeCharged.Full, dev.restjack.draconicascension.SteadyInHand {
    public final int tier;

    /** The Shield pulse and Shield options keys as the player set them (the client fills these in; null on a server). */
    public static java.util.function.Supplier<Component> pulseKey = () -> null, optionsKey = () -> null, plantKey = () -> null;
    /** #506: opens the settings screen for the gauntlet in the main hand (the client sets it; nothing on a server). */
    public static Runnable openHeld = () -> {};

    public ShieldGauntletItem(Properties properties, int tier) {
        super(properties);
        this.tier = tier;
    }

    /** #505: the creative tabs' full copy. */
    @Override
    public ItemStack fullCopy(ItemStack empty) {
        ItemStack full = empty.copy();
        ShieldEnergy.set(full, ShieldEnergy.capacity(full));
        return full;
    }

    /**
     * #506: right-click with the gauntlet in the main hand opens its settings screen. Not from the off hand: a gauntlet
     * worn there would open the screen on every right-click with an empty or plain main hand (eating, placing,
     * opening doors); worn gauntlets open it with the Shield settings key instead.
     */
    @Override
    public net.minecraft.world.InteractionResult use(net.minecraft.world.level.Level level, Player player, net.minecraft.world.InteractionHand hand) {
        if (hand != net.minecraft.world.InteractionHand.MAIN_HAND) return net.minecraft.world.InteractionResult.PASS;
        if (level.isClientSide()) openHeld.run();
        return net.minecraft.world.InteractionResult.SUCCESS;
    }

    // ------------------------------------------------------------------ charge bar

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        long cap = ShieldEnergy.capacity(stack);
        return cap <= 0 ? 0 : (int) Math.round(13.0 * ShieldEnergy.stored(stack) / cap);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        long cap = ShieldEnergy.capacity(stack);
        float f = cap <= 0 ? 0 : (float) ShieldEnergy.stored(stack) / cap;
        return Mth.hsvToRgb(0.5F + 0.1F * f, 0.8F, 1.0F);
    }

    // ------------------------------------------------------------------ tooltip

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.shield_gauntlet.";
        ShieldMath.Tuning u = ShieldConfig.tuning();
        tips.add(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable(k + "charge", NumberFormat.full(ShieldEnergy.stored(stack)), NumberFormat.full(ShieldEnergy.capacity(stack)))
                .withStyle(ChatFormatting.AQUA));
        Integer mode = stack.get(ShieldGauntlets.MODE.get());
        // #500 step 3: a broken shield reads "broken", not "off (no charge)"; a planted dome says so
        String state = mode == null ? "unused" : (mode & ShieldService.LOOK_SWITCHED_OFF) != 0 ? "switched_off"
                : (mode & ShieldService.LOOK_BROKEN) != 0 ? "broken"
                : ShieldMath.Mode.of(mode & ShieldService.LOOK_MODE).name().toLowerCase(java.util.Locale.ROOT);
        Component shown = Component.translatable(k + "state." + state);
        if (mode != null && (mode & ShieldService.LOOK_PLANTED) != 0) shown = Component.translatable(k + "state_planted", shown);
        tips.add(Component.translatable(k + "state", shown).withStyle(ChatFormatting.LIGHT_PURPLE));
        // #506: the size picked in the settings, when smaller than the tier's
        ShieldOptions o = ShieldOptions.of(stack);
        int size = ShieldMath.radius(u, tier, o.radius()), full = ShieldMath.radius(u, tier);
        tips.add((size < full ? Component.translatable(k + "radius_set", size, full) : Component.translatable(k + "radius", full))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        // #500 step 2: the per-gauntlet settings
        ShieldMath.Combat c = ShieldConfig.combat();
        String reflect = !ShieldMath.canReflect(c, tier) ? (c.reflect() ? "tier" : "server_off")
                : Boolean.TRUE.equals(stack.get(ShieldGauntlets.REFLECT.get())) ? "on" : "off";
        tips.add(Component.translatable(k + "reflect", Component.translatable(k + "reflect." + reflect)).withStyle(ChatFormatting.LIGHT_PURPLE));
        tips.add(Component.translatable(k + "friends", Component.translatable(k + "friends." + ShieldRules.Friends.id(ShieldService.friends(stack, c))))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        // #509: My shots pass (only while the server stops shots going out)
        ShieldMath.Deflect v = ShieldConfig.deflect();
        if (v.outgoing())
            tips.add(Component.translatable(k + "my_shots", Component.translatable(k + (!v.myShots() ? "reflect.server_off" : o.myShots() ? "reflect.on" : "reflect.off")))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        tips.detail(Component.translatable(k + "drain", NumberFormat.full(ShieldMath.radiusDrain(ShieldMath.drain(u, tier, ShieldMath.Mode.STANDBY), size, full)),
                NumberFormat.full(ShieldMath.radiusDrain(ShieldMath.drain(u, tier, ShieldMath.Mode.ACTIVE), size, full)), NumberFormat.seconds(u.activeTicks()))
                .withStyle(ChatFormatting.GOLD));
        Component pulse = key(pulseKey), options = key(optionsKey);
        tips.detail(Component.translatable(k + "pulse", pulse, NumberFormat.full(c.pulseCost()[ShieldMath.t(tier)]), NumberFormat.seconds(c.pulseCooldown()))
                .withStyle(ChatFormatting.GOLD));
        if (c.pulseOnHit() && o.pulseOnHit()) tips.detail(Component.translatable(k + "pulse_on_hit").withStyle(ChatFormatting.GRAY));
        // #506: edge damage
        ShieldMath.Edge edge = ShieldConfig.edge();
        if (edge.on() && o.edgeDamage() && ShieldMath.edgeDamage(edge, tier) > 0)
            tips.detail(Component.translatable(k + "edge", NumberFormat.decimal(ShieldMath.edgeDamage(edge, tier)),
                    NumberFormat.full(ShieldMath.edgeCost(edge, tier))).withStyle(ChatFormatting.GOLD));
        if (ShieldMath.canReflect(c, tier))
            tips.detail(Component.translatable(k + "reflect_how", options, NumberFormat.full(c.reflectCost()[ShieldMath.t(tier)])).withStyle(ChatFormatting.GOLD));
        tips.detail(Component.translatable(k + "settings", options).withStyle(ChatFormatting.GRAY));
        float heavy = c.heavyHit()[ShieldMath.t(tier)];
        tips.detail(Component.translatable(k + (heavy > 0 ? "overload" : "overload_hits"), c.maxHits()[ShieldMath.t(tier)], NumberFormat.seconds(c.hitWindow()),
                NumberFormat.seconds(c.breakTicks()[ShieldMath.t(tier)]), NumberFormat.full(Math.round(heavy))).withStyle(ChatFormatting.RED));
        // #500 step 3: the planted dome, fall and fire cover, power from worn armor
        ShieldMath.Utility x = ShieldConfig.utility();
        tips.detail(Component.translatable(k + "plant", key(plantKey), x.plantRange()).withStyle(ChatFormatting.GOLD));
        // #509: the two-way deflector and the planted dome's time
        int plant = v.plantTicks()[ShieldMath.t(tier)];
        if (plant > 0) tips.detail(Component.translatable(k + "plant_time", NumberFormat.seconds(plant), NumberFormat.seconds(v.plantCooldown())).withStyle(ChatFormatting.GOLD));
        if (v.trapMobs()) tips.detail(Component.translatable(k + "plant_trap").withStyle(ChatFormatting.GOLD));
        if (v.explosions()) {
            float max = v.maxBlast()[ShieldMath.t(tier)];
            tips.detail(Component.translatable(k + (max > 0 ? "blast" : "blast_any"), NumberFormat.full(v.blastCost()[ShieldMath.t(tier)]), NumberFormat.decimal(max))
                    .withStyle(ChatFormatting.GOLD));
        }
        if (v.outgoing()) tips.detail(Component.translatable(k + (v.myShots() ? "outgoing" : "outgoing_all")).withStyle(ChatFormatting.GOLD));
        if (x.fallCover()) tips.detail(Component.translatable(k + "fall", NumberFormat.full(x.fallCost())).withStyle(ChatFormatting.GOLD));
        if (x.fireCover()) tips.detail(Component.translatable(k + "fire", NumberFormat.seconds(x.fireTicks()), NumberFormat.full(x.fireCost())).withStyle(ChatFormatting.GOLD));
        tips.detail(Component.translatable(k + "wear").withStyle(ChatFormatting.GRAY));
        tips.detail(Component.translatable(k + "charging").withStyle(ChatFormatting.DARK_GRAY));
        if (x.armorTopUp()) tips.detail(Component.translatable(k + "armor", x.armorReserve()).withStyle(ChatFormatting.DARK_GRAY));
        // #513: the Chrono Burst Module
        if (stack.has(dev.restjack.draconicascension.chrono.Chronos.BURST.get()))
            tips.add(Component.translatable(k + "chrono", dev.restjack.draconicascension.chrono.ChronoBurstModuleItem.key()).withStyle(ChatFormatting.AQUA));
        if (tier < ShieldMath.CHAOTIC) tips.detail(Component.translatable(k + "upgrade").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(tip);
    }

    /** A key's name, or "(unbound)" on a server or when it has no key. */
    static Component key(java.util.function.Supplier<Component> key) {
        Component c = key.get();
        return c != null ? c : Component.translatable("tooltip.draconicascension.shield_gauntlet.no_key");
    }

    // ------------------------------------------------------------------ stale look (#501)

    /**
     * A gauntlet in the inventory (not the off hand or a Curios slot, which the shield scan looks after) drops a mode it
     * still carries, so a stale "active" or "planted" never shows (#501).
     */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        if (owner instanceof Player p && ShieldService.staleLook(p, stack)) stack.remove(ShieldGauntlets.MODE.get());
    }

    // ------------------------------------------------------------------ fusion upgrade

    /** The next tier keeps the charge (capped to the new tier's capacity when read) and a Chrono Burst Module (#513). */
    @Override
    public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
        Long op = inv.getCatalystStack().get(ShieldGauntlets.OP.get());
        if (op != null) result.set(ShieldGauntlets.OP.get(), op);
        var burst = inv.getCatalystStack().get(dev.restjack.draconicascension.chrono.Chronos.BURST.get());
        if (burst != null) result.set(dev.restjack.draconicascension.chrono.Chronos.BURST.get(), burst);
    }
}
