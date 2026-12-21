package dev.restjack.draconicascension.reset;

import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * #612: the player whose crafting grid is being looked up right now, set while a crafting table or the inventory grid
 * works out its result ({@code reset.mixin.CraftingMenuMixin}). The reset recipe hands modules back to a player only,
 * so with modules installed it shows a result only in a player's grid, never in a machine (AE2, Create, autocrafters),
 * where the modules would have nowhere to go. Server thread only; cleared at the end of the look-up and every tick.
 */
public final class CraftingPreview {
    private static final ThreadLocal<@Nullable Player> PLAYER = new ThreadLocal<>();

    private CraftingPreview() {}

    public static void set(@Nullable Player player) {
        if (player == null) PLAYER.remove();
        else PLAYER.set(player);
    }

    public static @Nullable Player player() {
        return PLAYER.get();
    }
}
