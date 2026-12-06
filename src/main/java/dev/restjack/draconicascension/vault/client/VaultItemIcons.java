package dev.restjack.draconicascension.vault.client;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Filter entries are item ids (run 2f): the stack to draw for one, a barrier when its mod is gone. */
final class VaultItemIcons {
    private VaultItemIcons() {}

    static ItemStack stack(String id) {
        Identifier parsed = Identifier.tryParse(id);
        var item = parsed == null ? java.util.Optional.<net.minecraft.core.Holder.Reference<net.minecraft.world.item.Item>>empty() : BuiltInRegistries.ITEM.get(parsed);
        return item.map(h -> new ItemStack(h.value())).orElseGet(() -> new ItemStack(Items.BARRIER));
    }
}
