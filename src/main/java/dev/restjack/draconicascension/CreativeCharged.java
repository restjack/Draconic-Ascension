package dev.restjack.draconicascension;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Fully charged copies in the creative tabs (#505). An energy item that implements {@link Full} shows a full copy next
 * to the empty one in every creative tab it is in (DA's own tabs through {@code DATab}, and any vanilla tab its listener
 * fills through {@link #stacks}), as Draconic Evolution does for its gear, so testing needs no charger.
 */
public final class CreativeCharged {
    private CreativeCharged() {}

    /** An item with a charge that the creative tabs also show full. */
    public interface Full {
        /** A copy of {@code empty} with its charge at the capacity. */
        ItemStack fullCopy(ItemStack empty);
    }

    /** What a creative tab adds for {@code stack}: the stack, then its full copy when the item is {@link Full}. */
    public static List<ItemStack> stacks(ItemStack stack) {
        return stack.getItem() instanceof Full f ? List.of(stack, f.fullCopy(stack)) : List.of(stack);
    }
}
