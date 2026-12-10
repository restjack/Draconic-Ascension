package dev.restjack.draconicascension.monitor;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.registries.BuiltInRegistries;

/**
 * Screen export (#226): the export draws at the title screen, before a world has loaded, so most registry entries have
 * no data components bound yet and anything that reads them throws "Components not bound yet". The Rift Tank shots hit
 * this in {@code new FluidStack(fluid, n)} (inside BrandonsCore's fluid colour and sprite helpers). When a world loads,
 * the game gives every entry with no component initializer an empty map; this does the same for every built-in
 * registry entry that is still unbound. Run it after the item components are bound. Common code (no client classes),
 * so a GameTest can check it.
 */
public final class ExportComponents {
    private ExportComponents() {}

    /** Binds an empty component map to every built-in registry entry that has none yet. Returns how many it bound. */
    public static int bindMissing() {
        int n = 0;
        for (Registry<?> registry : BuiltInRegistries.REGISTRY) n += bindMissing(registry);
        return n;
    }

    private static <T> int bindMissing(Registry<T> registry) {
        int[] n = {0};
        registry.listElements().filter(h -> !h.areComponentsBound()).forEach((Holder.Reference<T> h) -> {
            h.bindComponents(DataComponentMap.EMPTY);
            n[0]++;
        });
        return n[0];
    }
}
