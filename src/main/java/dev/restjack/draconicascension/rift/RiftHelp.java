package dev.restjack.draconicascension.rift;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;

import java.util.Set;

/**
 * The "?" button on every Rift screen (#22): opens our page in Draconic's guide book (Patchouli, book
 * draconicevolution:guide, category Energy Transport). Patchouli is optional, so it is reached by reflection; without it
 * the screen says the guide is not installed (the same pages also ship for GuideMe under guides/).
 */
public final class RiftHelp {
    private RiftHelp() {}

    private static final Set<String> PAGES = Set.of("rift_crystal", "rift_channels", "rift_network", "rift_devices");

    public static boolean open(ServerPlayer p, String page) {
        if (!ModList.get().isLoaded("patchouli")) return false;
        String entry = PAGES.contains(page) ? page : "rift_crystal";
        try {
            Class<?> api = Class.forName("vazkii.patchouli.api.PatchouliAPI");
            var get = api.getMethod("get");
            Object inst = get.invoke(null);
            get.getReturnType().getMethod("openBookEntry", ServerPlayer.class, Identifier.class, Identifier.class, int.class)
                    .invoke(inst, p, Identifier.fromNamespaceAndPath("draconicevolution", "guide"),
                            Identifier.fromNamespaceAndPath("draconicevolution", "energy_network/" + entry), 0);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }
}
