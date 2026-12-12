package dev.restjack.draconicascension;

import com.brandon3055.draconicevolution.inventory.ManagedItemHandler;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import org.jetbrains.annotations.Nullable;

import java.util.function.BiPredicate;
import java.util.function.IntSupplier;

/**
 * #436: what pipes see of a machine's slots on each side, by its {@link MachineSides}: an In side only puts in, an Out
 * side only takes out, Both does both, Off neither. On top of that the machine's own rules ({@code insert} and
 * {@code extract}: which slot, which item). The sides are read live, so a change needs no new handlers. A null side
 * (Jade, The One Probe, a wrench) gets the machine's rules alone, as before it had sides.
 * <p>
 * One handler per side, made once; all of them share the slot journals, so a transaction rolls back across sides.
 */
public final class SidedItems {
    private final ManagedItemHandler items;
    private final IntSupplier sides;
    private final BiPredicate<Integer, ItemStack> insert, extract;
    private final ResourceHandler<ItemResource> any;
    @SuppressWarnings("unchecked")
    private final ResourceHandler<ItemResource>[] bySide = new ResourceHandler[6];

    /**
     * @param sides   the machine's packed sides ({@link MachineSides})
     * @param insert  may this stack go into this slot (the machine's own rule)
     * @param extract may the stack in this slot be taken out (the machine's own rule)
     */
    public SidedItems(ManagedItemHandler items, IntSupplier sides, BiPredicate<Integer, ItemStack> insert, BiPredicate<Integer, ItemStack> extract) {
        this.items = items;
        this.sides = sides;
        this.insert = insert;
        this.extract = extract;
        this.any = items.view(insert, extract);
    }

    /** The handler for pipes on {@code side}; null side: the machine's rules alone. */
    public ResourceHandler<ItemResource> side(@Nullable Direction side) {
        if (side == null) return any;
        int d = side.get3DDataValue();
        if (bySide[d] == null)
            bySide[d] = items.view((slot, stack) -> MachineSides.mayIn(sides.getAsInt(), d) && insert.test(slot, stack),
                    (slot, stack) -> MachineSides.mayOut(sides.getAsInt(), d) && extract.test(slot, stack));
        return bySide[d];
    }
}
