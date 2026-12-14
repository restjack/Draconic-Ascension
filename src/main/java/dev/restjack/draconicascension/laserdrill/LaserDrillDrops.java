package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.draconicevolution.api.modules.ModuleTypes;
import com.brandon3055.draconicevolution.api.modules.entities.EnderCollectionEntity;
import com.brandon3055.draconicevolution.api.modules.entities.FilteredModuleEntity;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Where the Laser Drill's drops go (#375 part 3), in this order:
 * <ol>
 *   <li>Part 4, Filter module (with the strip's Filter on): each drop as mined is checked against the drill's boxes
 *       ({@link LaserFilters}): Void ones are gone, Keep ones skip the linked container, Chest ones (and everything
 *       else by default) go on as usual.</li>
 *   <li>Smelt module: each drop that has a furnace recipe comes out smelted (the furnace's XP too).</li>
 *   <li>Draconic's Junk Filter voids what it lists.</li>
 *   <li>Rift Link module with Chest on: into the linked container ({@link LaserDrillLink}), all but the Filter's Keep drops.</li>
 *   <li>Draconic's Ender Collection: into the ender chest.</li>
 *   <li>Magnet module with Magnet on, or whatever the linked container did not take: into the inventory.</li>
 *   <li>The rest at the player's feet, ready to pick up.</li>
 * </ol>
 * XP: with the XP module, the blocks' XP and the smelting XP go straight to the player; without it the blocks' XP drops
 * as orbs at each block (vanilla) and the smelting XP as orbs at the player. Part 3b: with the XP module, a Tank Link
 * module and the Tank tile on "fluids and XP", the XP goes into the linked Rift Tank channel first (what it has no room
 * for still goes to the player).
 */
public final class LaserDrillDrops {
    private LaserDrillDrops() {}

    /**
     * What happened to one tick's drops: the link's status (null = no link used), items left on the floor, part 3b
     * the Tank Link's status for the XP (null = not used) and the XP that went into the tank, and part 4 the items the
     * Filter voided.
     */
    public record Routed(@Nullable LaserDrillLink.Status link, int onFloor, @Nullable LaserDrillTank.Status tank, int xpToTank, int filtered) {}

    /**
     * Routes one tick's drops. {@code xp}: the XP the XP module took from the broken blocks this tick. #400: {@code f} is
     * what is switched on, and {@code junkOn} / {@code enderOn} say whether Draconic's Junk Filter and Ender Collection are.
     */
    public static Routed route(ServerPlayer p, ItemStack drill, int tier, ModuleHost host, @Nullable IOPStorage op, LaserModules.Fitted f,
                               LaserDrillMath.Settings set, List<ItemStack> stacks, int xp, boolean creative, boolean junkOn, boolean enderOn) {
        ServerLevel level = p.level();
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack s : stacks) if (!s.isEmpty()) items.add(s);
        // part 4: the Filter sees the drops as mined (so its boxes and the preset name what the block drops, Smelt or not)
        List<ItemStack> keep = new ArrayList<>();
        int filtered = 0;
        if (f.filter()) {
            List<ItemStack> chest = new ArrayList<>();
            filtered = LaserFilters.split(LaserFilters.filter(drill), tier, items, keep, chest);
            items = chest;
        }
        int smeltXp = 0;
        if (f.smelt() && !f.silk()) {
            smeltXp = smelt(level, items, p.getRandom()::nextDouble);
            if (!keep.isEmpty()) smeltXp += smelt(level, keep, p.getRandom()::nextDouble);
        }

        Predicate<ItemStack> junk = null;
        for (ModuleEntity<?> e : junkOn ? host.getEntitiesByType(ModuleTypes.JUNK_FILTER).toList() : List.<ModuleEntity<?>>of()) {
            Predicate<ItemStack> t = ((FilteredModuleEntity<?>) e).createFilterTest();
            junk = junk == null ? t : junk.or(t);
        }
        if (junk != null) {
            items.removeIf(junk);
            keep.removeIf(junk);
        }

        LaserDrillLink.Status linkStatus = null;
        LaserDrillLink.Link link = LaserDrillLink.link(drill);
        if (f.riftLink() && set.chest() && link != null && !items.isEmpty()) {
            LaserDrillLink.Result r = LaserDrillLink.deliver(p, drill, tier, link, items, creative);
            items = new ArrayList<>(r.left());
            linkStatus = r.status();
        }
        items.addAll(keep); // Keep drops never went to the container; on with the rest

        if (!items.isEmpty() && enderOn && host.getEntitiesByType(ModuleTypes.ENDER_COLLECTION).findAny().orElse(null) instanceof EnderCollectionEntity ender)
            items = new ArrayList<>(ender.insertStacks(p, items, op));

        if (!items.isEmpty() && (f.magnet() && set.magnet() || linkStatus != null && linkStatus != LaserDrillLink.Status.SENT)) {
            List<ItemStack> rest = new ArrayList<>();
            for (ItemStack s : items) {
                p.getInventory().add(s); // takes what fits, the stack keeps the rest
                if (!s.isEmpty()) rest.add(s);
            }
            items = rest;
        }

        int floor = 0;
        for (ItemStack s : items) {
            ItemEntity item = new ItemEntity(level, p.getX(), p.getY(), p.getZ(), s);
            item.setPickUpDelay(0);
            level.addFreshEntity(item);
            floor += s.getCount();
        }

        LaserDrillTank.Status tankStatus = null;
        int toTank = 0;
        if (f.xp()) {
            int total = xp + smeltXp;
            LaserDrillTank.TankLink tank = LaserDrillTank.link(drill);
            if (total > 0 && f.tankLink() && set.tank() == LaserDrillMath.TANK_XP && tank != null) {
                LaserDrillTank.Access a = LaserDrillTank.access(p, tier, tank);
                tankStatus = a.status();
                toTank = LaserDrillTank.putXp(a, total);
                if (a.ok() && toTank < total) tankStatus = LaserDrillTank.Status.FULL;
                total -= toTank;
            }
            if (total > 0) p.giveExperiencePoints(total);
        } else if (smeltXp > 0) {
            ExperienceOrb.award(level, p.position(), smeltXp);
        }
        return new Routed(linkStatus, floor, tankStatus, toTank, filtered);
    }

    /** Smelts every stack that has a furnace recipe, in place (split into full stacks). Returns the furnace XP for them. */
    public static int smelt(ServerLevel level, List<ItemStack> items, java.util.function.DoubleSupplier roll) {
        int xp = 0;
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : items) {
            SingleRecipeInput in = new SingleRecipeInput(s);
            Optional<RecipeHolder<net.minecraft.world.item.crafting.SmeltingRecipe>> r = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, in, level);
            ItemStack result = r.isEmpty() ? ItemStack.EMPTY : r.get().value().assemble(in);
            if (result.isEmpty()) {
                out.add(s);
                continue;
            }
            AbstractCookingRecipe recipe = r.get().value();
            int total = result.getCount() * s.getCount(), max = Math.max(1, result.getMaxStackSize());
            for (int left = total; left > 0; left -= max) out.add(result.copyWithCount(Math.min(max, left)));
            xp += LaserDrillMath.smeltXp(recipe.experience(), s.getCount(), roll.getAsDouble());
        }
        items.clear();
        items.addAll(out);
        return xp;
    }
}
