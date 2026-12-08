package dev.restjack.draconicascension.ui;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * One "Draconic Ascension" group in Options, Controls, Key Binds for every DA hotkey (#130): Alt+V Vault Tablet, K Rift
 * charging page, the Portal Tablet keys. Each feature makes its own {@link KeyMapping} with {@link #CATEGORY}; the
 * group is registered once here. A key's saved binding goes by its own name, so moving it into this group keeps it.
 * <p>
 * Keys that only work inside one screen (1-0 on the Portal Pedestal, Esc) stay fixed and are listed in that screen's
 * Info or Controls text. Client only.
 */
public final class DAKeys {
    private DAKeys() {}

    /** {@code key.category.draconicascension.main}: "Draconic Ascension". */
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Identifier.fromNamespaceAndPath(MODID, "main"));

    /** Registers the group; call once from the client set-up, before the features add their keys. */
    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.registerCategory(CATEGORY));
    }
}
