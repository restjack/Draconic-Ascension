package dev.restjack.draconicascension.reset;

import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import dev.restjack.draconicascension.chrono.ChronoBurstData;
import dev.restjack.draconicascension.chrono.Chronos;
import dev.restjack.draconicascension.lance.ChaosLanceItem;
import dev.restjack.draconicascension.laserdrill.LaserDrillBuiltIn;
import dev.restjack.draconicascension.laserdrill.LaserDrills;
import dev.restjack.draconicascension.shield.ShieldGauntletItem;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * #612: a modular item alone in a crafting grid makes a clean copy of itself ({@link ModularResetRecipe}). This works
 * out what the clean copy is and what goes back to the player:
 * <ul>
 *   <li>Every installed module, taken out the way Draconic's module grid takes one out (one at a time, with its own
 *       data, an Energy module keeping the charge Draconic gives it), so none is lost or doubled.</li>
 *   <li>A Laser Drill's Restore store (dirt and stone it holds) as items.</li>
 *   <li>A Shield Gauntlet's Chrono Burst Module; not while a burst runs or cools down.</li>
 * </ul>
 * The item's own energy, settings and identity are lost. Damage, enchantments and the other data in {@link ResetRules}
 * stay. The Creative Laser Drill is left out: its modules are built in.
 */
public final class ModularReset {
    private ModularReset() {}

    /** The clean copy and what goes back to the player. */
    public record Plan(ItemStack result, List<ItemStack> handBack) {}

    /** Most modules any host could hold; stops a host that would not let go of one from looping. */
    private static final int MAX_MODULES = 4096;

    /** Is {@code stack} one the recipe takes: a Draconic module host, a Chaos Lance or a Shield Gauntlet. */
    public static boolean resettable(ItemStack stack) {
        if (stack.isEmpty() || LaserDrillBuiltIn.is(stack)) return false;
        Item item = stack.getItem();
        if (item instanceof ChaosLanceItem || item instanceof ShieldGauntletItem) return true;
        return stack.copyWithCount(1).getCapability(DECapabilities.Host.ITEM) != null;
    }

    /**
     * What a reset of one of {@code in} gives, or null when the recipe does not take it: not a modular item, nothing to
     * reset (already clean), a module that may not come out, or a Chrono Burst still running or cooling down
     * ({@code level} is the crafting level, null to skip that check). {@code in} is not changed.
     */
    public static @Nullable Plan plan(ItemStack in, @Nullable Level level, @Nullable LivingEntity who) {
        if (!resettable(in)) return null;
        ItemStack result = new ItemStack(in.getItem());
        result.applyComponents(in.getComponentsPatch().forget(t -> !kept(t)));
        if (result.getComponentsPatch().equals(in.getComponentsPatch())) return null; // nothing to reset

        ItemStack copy = in.copyWithCount(1);
        List<ItemStack> back = new ArrayList<>();
        ChronoBurstData burst = copy.get(Chronos.BURST.get());
        if (burst != null) {
            if (level != null) {
                long now = level.getGameTime();
                if (!ResetRules.burstFree(burst.burstLeft(now), burst.waitLeft(now))) return null;
            }
            back.add(new ItemStack(Chronos.MODULE.get()));
        }
        var store = copy.get(LaserDrills.RESTORE_STORE.get());
        if (store != null) {
            for (Map.Entry<String, Integer> e : store.counts().entrySet()) {
                Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(e.getKey()));
                if (item != Items.AIR) back.add(new ItemStack(item, e.getValue()));
            }
        }
        List<ItemStack> modules = modules(copy, who);
        if (modules == null) return null;
        back.addAll(modules);
        return new Plan(result, merge(back));
    }

    /** Does data of this type stay on the clean copy ({@link ResetRules#kept}). */
    static boolean kept(DataComponentType<?> type) {
        Identifier id = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
        return id == null || ResetRules.kept(id.getNamespace(), id.getPath());
    }

    /**
     * Takes every module out of {@code stack} (changed), one at a time as Draconic's module grid does, each as its
     * module item with its own data. Null when a module may not come out.
     */
    static @Nullable List<ItemStack> modules(ItemStack stack, @Nullable LivingEntity who) {
        List<ItemStack> out = new ArrayList<>();
        for (int n = 0; n < MAX_MODULES; n++) {
            try (ModuleHost host = DECapabilities.getHost(stack)) {
                if (host == null || host.getModuleEntities().isEmpty()) return out;
                ModuleEntity<?> entity = host.getModuleEntities().get(0);
                StackModuleContext context = new StackModuleContext(stack, who, EquipmentSlot.MAINHAND);
                if (!host.checkRemoveModule(entity, new ArrayList<>())) return null;
                ItemStack module = new ItemStack(entity.getModule().getItem());
                entity.saveEntityToStack(module, context);
                host.removeModule(entity, context);
                out.add(module);
            }
        }
        return null;
    }

    /** Joins equal stacks, up to each item's stack size. */
    static List<ItemStack> merge(List<ItemStack> stacks) {
        List<ItemStack> out = new ArrayList<>();
        for (ItemStack s : stacks) {
            ItemStack left = s.copy();
            for (ItemStack o : out) {
                if (left.isEmpty()) break;
                if (!ItemStack.isSameItemSameComponents(o, left)) continue;
                int move = Math.min(left.getCount(), o.getMaxStackSize() - o.getCount());
                if (move > 0) {
                    o.grow(move);
                    left.shrink(move);
                }
            }
            while (!left.isEmpty()) out.add(left.split(left.getMaxStackSize()));
        }
        return out;
    }

    /** Puts {@code stacks} in {@code p}'s inventory; what does not fit drops at the player's feet. */
    public static void give(Player p, List<ItemStack> stacks) {
        for (ItemStack s : stacks) {
            ItemStack left = s.copy();
            p.getInventory().add(left);
            if (left.isEmpty()) continue;
            ItemEntity drop = new ItemEntity(p.level(), p.getX(), p.getY(), p.getZ(), left);
            drop.setNoPickUpDelay();
            p.level().addFreshEntity(drop);
        }
    }
}
