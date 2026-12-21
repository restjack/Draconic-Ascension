package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.draconicevolution.api.DataComponentAccessor;
import com.brandon3055.draconicevolution.api.modules.ModuleCategory;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleHostImpl;
import com.brandon3055.draconicevolution.init.ItemData;

/**
 * #607: a module host that writes nothing onto a fresh item. Draconic's host starts "dirty" and saves its (empty) module
 * list and default settings onto the stack the first time anything closes it: an energy look-up, a fusion craft, a
 * tooltip. Two fresh items then differ from a third that was never looked at, and AE2 (which matches the exact stack)
 * won't take one as a fusion catalyst.
 * <p>
 * This host skips that first save while the item is untouched: no modules, no saved data on the stack, no identity, and
 * no change made through {@link #markDirty} (a setting changed, a module moved, an identity given). The settings it
 * would have written are the defaults its property builder makes again on the next look. Once the item carries data,
 * or anything changes, every save goes through as before, so items already in use keep their modules and settings.
 */
public class LazyModuleHost extends ModuleHostImpl {
    private DataComponentAccessor access;
    private boolean changed;

    public LazyModuleHost(TechLevel techLevel, int gridWidth, int gridHeight, String providerName, boolean deleteInvalidModules, ModuleCategory... categories) {
        super(techLevel, gridWidth, gridHeight, providerName, deleteInvalidModules, categories);
    }

    @Override
    public void updateDataAccess(DataComponentAccessor newAccess) {
        access = newAccess;
        super.updateDataAccess(newAccess);
    }

    @Override
    public void markDirty() {
        changed = true;
        super.markDirty();
    }

    @Override
    public void saveData() {
        if (untouched()) return;
        super.saveData();
    }

    /** Nothing to save yet: a fresh item nobody changed. */
    boolean untouched() {
        if (changed || access == null || !getModuleEntities().isEmpty()) return false;
        var get = access.getter();
        return get.get(ItemData.MODULE_ENTITIES) == null && get.get(ItemData.CONFIG_PROPERTIES) == null && get.get(ItemData.PROVIDER_IDENTITY) == null;
    }
}
