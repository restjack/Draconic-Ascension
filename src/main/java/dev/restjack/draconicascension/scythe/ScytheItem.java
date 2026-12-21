package dev.restjack.draconicascension.scythe;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.config.ConfigProperty;
import com.brandon3055.draconicevolution.api.config.DecimalProperty;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import com.brandon3055.draconicevolution.api.modules.ModuleTypes;
import com.brandon3055.draconicevolution.api.modules.lib.ModularOPStorage;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleHostImpl;
import com.brandon3055.draconicevolution.init.EquipCfg;
import com.brandon3055.draconicevolution.init.ModuleCfg;
import com.brandon3055.draconicevolution.init.TechProperties;
import com.brandon3055.draconicevolution.items.equipment.DETier;
import com.brandon3055.draconicevolution.items.equipment.ModularSword;
import dev.restjack.draconicascension.team.TeamAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The Scythe (Drake to Chaotic): Draconic's modular sword (grid, OP, damage / speed / collection modules, Reaper, fusion data
 * transfer) with its own swing. A full-strength hit also hits every other living thing in a flat arc in front of the
 * player, out to the tier's radius ({@link ScytheMath}), nearest first, paying Draconic's OP per hit and stopping when
 * the OP runs out. Draconic's AOE module doesn't fit (the arc is the scythe's own AOE); a "Sweep Radius" slider in the
 * grid's config screen lowers the radius instead. Looting comes from {@link Scythes#LOOTING} modules.
 */
public class ScytheItem extends ModularSword {
    /** #508: a charge does not reset mining (Draconic's reequip rule already keeps it still in the hand). */
    @Override
    public boolean shouldCauseBlockBreakReset(ItemStack oldStack, ItemStack newStack) {
        return dev.restjack.draconicascension.SteadyHandRule.reequip(oldStack.getItem(), newStack.getItem(), false);
    }

    /** Property id in the module grid's config screen (lang: item_prop.draconicevolution.scythe_radius). */
    public static final String RADIUS_PROP = "scythe_radius";

    private final int tier;

    public ScytheItem(TechLevel level, TechProperties props) {
        super(new DETier(level), props);
        this.tier = level.index;
    }

    public int tier() {
        return tier;
    }

    // ------------------------------------------------------------------ stats

    @Override
    public double getSwingSpeedMultiplier() {
        return ScytheConfig.get(ScytheConfig.SWING_MULT);
    }

    @Override
    public double getDamageMultiplier() {
        return ScytheConfig.get(ScytheConfig.DAMAGE_MULT);
    }

    @Override
    public @NotNull ModuleHostImpl instantiateHost(ItemStack stack) {
        TechLevel level = getTechLevel();
        int w = tier == 0 ? ScytheMath.DRAKE_GRID : ModuleCfg.toolWidth(level);
        int h = tier == 0 ? ScytheMath.DRAKE_GRID : ModuleCfg.toolHeight(level);
        ModuleHostImpl host = new dev.restjack.draconicascension.LazyModuleHost(level, w, h, "da_scythe", ModuleCfg.removeInvalidModules); // #607: nothing saved on a fresh scythe
        host.addCategories(Scythes.SCYTHE_CATEGORY);
        host.blackListType(ModuleTypes.AOE);
        host.addPropertyBuilder(props -> {
            double max = ScytheConfig.radius(tier);
            props.add(new DecimalProperty(RADIUS_PROP, max).range(0, max).setFormatter(ConfigProperty.DecimalFormatter.RAW_1));
        });
        return host;
    }

    @Override
    public @NotNull ModularOPStorage instantiateOPStorage(ItemStack stack, Supplier<ModuleHost> host) {
        if (tier == 0) return new ModularOPStorage(host, ScytheConfig.get(ScytheConfig.DRAKE_CAPACITY), ScytheConfig.get(ScytheConfig.DRAKE_RECEIVE));
        return super.instantiateOPStorage(stack, host);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> out, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        tips.add(Component.translatable("tooltip.draconicascension.scythe", fmt(ScytheConfig.arc(tier)), fmt(ScytheConfig.radius(tier)))
                .withStyle(ChatFormatting.DARK_AQUA));
        int looting = Scythes.moduleLooting(stack);
        if (looting > 0) tips.add(Component.translatable("tooltip.draconicascension.scythe.looting",
                Component.translatable("enchantment.level." + looting)).withStyle(ChatFormatting.GREEN));
        tips.detail(Component.translatable("tooltip.draconicascension.scythe.spares").withStyle(ChatFormatting.DARK_GRAY));
        tips.into(out);
        super.appendHoverText(stack, ctx, display, out, flag);
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v);
    }

    /**
     * Draconic's fusion data transfer, then drops enchantments a scythe can't hold (a Netherite Hoe's Fortune or
     * Efficiency would do nothing on it).
     */
    @Override
    public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
        super.transferIngredientData(result, inv, provider);
        if (result.isEnchanted()) EnchantmentHelper.updateEnchantments(result, m -> m.removeIf(e -> !e.value().canEnchant(result)));
    }

    // ------------------------------------------------------------------ the swing

    /** Replaces Draconic's swing (its AOE needs a module the scythe doesn't take). Vanilla then hits the clicked target. */
    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        float damage;
        long energyPerHit;
        double radius = ScytheConfig.radius(tier);
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            damage = (float) getAttackDamage(host, stack) + 1F; // + the player's own 1 point: the number the tooltip shows
            energyPerHit = (long) (EquipCfg.energyAttack * damage);
            extractEnergy(player, stack, energyPerHit);
            if (host != null && host.hasDecimal(RADIUS_PROP)) radius = ScytheMath.effectiveRadius(radius, host.getDecimal(RADIUS_PROP).getValue());
        }
        float charge = player.getAttackStrengthScale(0.5F);
        if (radius > 0 && charge > 0.9F && player.level() instanceof ServerLevel level) {
            sweep(level, player, target, stack, radius, energyPerHit,
                    (float) ScytheMath.sweepDamage(damage, ScytheConfig.get(ScytheConfig.SWEEP_SHARE), charge));
        }
        return false;
    }

    private void sweep(ServerLevel level, Player player, Entity clicked, ItemStack stack, double radius, long energyPerHit, float damage) {
        double arc = ScytheConfig.arc(tier);
        int max = ScytheConfig.get(ScytheConfig.TARGETS);
        ScytheMath.Rules rules = ScytheConfig.rules();
        AABB box = player.getBoundingBox().inflate(radius + 1, ScytheMath.VERTICAL_REACH, radius + 1);
        List<LivingEntity> hits = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box)) {
            double dx = e.getX() - player.getX(), dz = e.getZ() - player.getZ();
            if (!ScytheMath.inSweep(dx, dz, e.getBbWidth() / 2, player.getYRot(), arc, radius)) continue;
            if (!ScytheMath.inHeight(e.getBoundingBox().minY, e.getBoundingBox().maxY, player.getBoundingBox().minY,
                    player.getBoundingBox().maxY, ScytheMath.VERTICAL_REACH)) continue;
            if (!ScytheMath.mayHit(describe(player, clicked, e), rules)) continue;
            hits.add(e);
        }
        hits.sort(Comparator.comparingDouble(player::distanceToSqr));
        if (hits.size() > max) hits = hits.subList(0, max);

        effects(level, player, arc, radius);
        int fireAspect = level.registryAccess().holder(Enchantments.FIRE_ASPECT)
                .map(e -> EnchantmentHelper.getEnchantmentLevel(e, player)).orElse(0);
        float yaw = player.getYRot() * Mth.DEG_TO_RAD;
        for (LivingEntity e : hits) {
            if (getEnergyStored(stack) < energyPerHit && !player.getAbilities().instabuild) break;
            boolean lit = false;
            if (fireAspect > 0 && !e.isOnFire()) {
                lit = true;
                e.setRemainingFireTicks(20);
            }
            if (e.hurtServer(level, level.damageSources().playerAttack(player), damage)) {
                e.knockback(0.4F, Mth.sin(yaw), -Mth.cos(yaw));
                if (fireAspect > 0) e.setRemainingFireTicks(fireAspect * 4 * 20);
            } else if (lit) {
                e.clearFire();
            }
            extractEnergy(player, stack, energyPerHit);
        }
    }

    /**
     * #161: is {@code e} on the swinging player's team? Vanilla's check (scoreboard teams) or, for a player, the shared
     * team check ({@link TeamAccess#who}: FTB Teams, scoreboard team, /rift party).
     * #162: a tamed pet counts when its owner is the swinger or on the swinger's team, so a team mate's dog is spared
     * even with "spare pets" off.
     */
    public static boolean ally(Player player, LivingEntity e) {
        if (player.isAlliedTo(e)) return true;
        java.util.UUID other = e instanceof Player p ? p.getUUID()
                : e instanceof OwnableEntity o && o.getOwnerReference() != null ? o.getOwnerReference().getUUID() : null;
        return other != null && player.level() instanceof ServerLevel level
                && TeamAccess.who(level.getServer(), player.getUUID(), other).member();
    }

    /** Facts about one nearby living thing, for {@link ScytheMath#mayHit}. */
    private static ScytheMath.Target describe(Player player, Entity clicked, LivingEntity e) {
        boolean isPlayer = e instanceof Player;
        boolean pet = (e instanceof OwnableEntity o && o.getOwnerReference() != null)
                || (e instanceof IronGolem g && g.isPlayerCreated()) || e instanceof SnowGolem;
        return new ScytheMath.Target(
                e == player,
                e == clicked,
                ally(player, e),
                player.isPassengerOfSameVehicle(e) || e.hasPassenger(player) || player.hasPassenger(e),
                !e.isAlive() || e.isInvulnerable() || e.isSpectator(),
                e instanceof ArmorStand,
                isPlayer,
                isPlayer && player.canHarmPlayer((Player) e),
                pet,
                e instanceof Npc,
                e.hasCustomName());
    }

    /** The swoosh: vanilla's sweep sound and a fan of sweep particles across the arc. */
    private static void effects(ServerLevel level, Player player, double arc, double radius) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.8F);
        int n = Math.max(1, (int) Math.round(arc / 45));
        double r = Math.min(radius, 4) * 0.7;
        for (int i = 0; i < n; i++) {
            double a = player.getYRot() - arc / 2 + arc * (i + 0.5) / n;
            Vec3 dir = Vec3.directionFromRotation(0, (float) a);
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, player.getX() + dir.x * r, player.getY(0.5), player.getZ() + dir.z * r,
                    1, 0, 0, 0, 0);
        }
    }
}
