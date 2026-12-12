package dev.restjack.draconicascension.compat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * #460: item summaries for the CC: Tweaked peripherals, with no ComputerCraft types: the item id and count (and the
 * damage of a damageable item), never the item's full data. The shape matches the Rift Magnet's {@code getBuffer}.
 */
public final class ComputerItems {
    private ComputerItems() {}

    /** {name = "minecraft:diamond_pickaxe", count = 1, damage = 30, maxDamage = 1561}; nil (null) for an empty stack. */
    public static Map<String, Object> item(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        Map<String, Object> m = new HashMap<>();
        m.put("name", BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        m.put("count", s.getCount());
        if (s.isDamageableItem()) {
            m.put("damage", s.getDamageValue());
            m.put("maxDamage", s.getMaxDamage());
        }
        return m;
    }

    /** Every slot of {@code n} that holds something, as {@link #item} plus {@code slot} (1-based). */
    public static List<Map<String, Object>> slots(int n, IntFunction<ItemStack> at) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            Map<String, Object> m = item(at.apply(i));
            if (m == null) continue;
            m.put("slot", i + 1);
            out.add(m);
        }
        return out;
    }
}
