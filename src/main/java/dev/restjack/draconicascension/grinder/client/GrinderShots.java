package dev.restjack.draconicascension.grinder.client;

import dev.restjack.draconicascension.ui.SidePanel;
import codechicken.lib.data.MCDataOutput;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.lib.entityfilter.EntityFilter;
import com.brandon3055.brandonscore.lib.entityfilter.FilterBase;
import com.brandon3055.brandonscore.lib.entityfilter.FilterEntity;
import com.brandon3055.brandonscore.lib.entityfilter.FilterGroup;
import com.brandon3055.brandonscore.lib.entityfilter.FilterHostile;
import com.brandon3055.brandonscore.lib.entityfilter.FilterTamed;
import com.brandon3055.brandonscore.lib.entityfilter.FilterType;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.grinder.GrinderLogic;
import dev.restjack.draconicascension.grinder.GrinderMenu;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
import dev.restjack.draconicascension.grinder.MobGrinders;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Dev screen export (see {@link ScreenExport}): the Mob Grinder screen on each tier, running with a sample entity filter
 * (hostile mobs, not creepers, not tamed), a sword and a capacitor; then the Draconic one with the filter in its large
 * view, and (#296) with a known and an unknown mob id typed in. Filter nodes are normally added by the server, so the
 * sample builds them in place.
 */
public final class GrinderShots {
    private GrinderShots() {}

    private static final BlockPos POS = new BlockPos(120, 64, -332);
    private static final double[] FULL = {0.55, 0.72, 0.38};
    private static final int[] XP = {12_400, 96_800, 640_000};
    private static final long[] KILLS = {1_284, 9_731, 48_206};

    public static List<Shot> shots() {
        return List.of(
                new Shot("mob_grinder_wyvern", () -> screen(GrinderLogic.WYVERN, false), s -> {}),
                new Shot("mob_grinder_draconic", () -> screen(GrinderLogic.DRACONIC, false), s -> {}),
                new Shot("mob_grinder_chaotic", () -> screen(GrinderLogic.CHAOTIC, false), s -> {}),
                new Shot("mob_grinder_filter", () -> screen(GrinderLogic.DRACONIC, true), s -> {}),
                // #296: a known and an unknown mob id typed in, for the green / red id colour on both themes (#209)
                new Shot("mob_grinder_filter_ids", () -> screen(GrinderLogic.DRACONIC, true, false, GrinderShots::idFilter), s -> {}),
                new Shot("mob_grinder_settings", SidePanel.exportOpen("settings", () -> screen(GrinderLogic.DRACONIC, false)), s -> {}),
                new Shot("mob_grinder_info", SidePanel.exportOpen("info", () -> screen(GrinderLogic.DRACONIC, false)), s -> {}),
                new Shot("mob_grinder_zone", () -> screen(GrinderLogic.DRACONIC, false, true), s -> {})); // #213: the zone page
    }

    private static Screen screen(int t, boolean largeFilter) {
        return screen(t, largeFilter, false);
    }

    private static Screen screen(int t, boolean largeFilter, boolean zonePage) {
        return screen(t, largeFilter, zonePage, GrinderShots::sampleFilter);
    }

    private static Screen screen(int t, boolean largeFilter, boolean zonePage, Consumer<EntityFilter> filter) {
        var block = MobGrinders.BLOCK_LIST.get(t).get();
        MobGrinderTile tile = new MobGrinderTile(POS, block.defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        tile.active.set(true);
        tile.status.set((byte) GrinderLogic.ST_RUNNING);
        int r = Math.max(0, tile.maxSize() - 3);
        tile.setBox(new int[]{r, Math.max(0, r - 2), r}, new int[]{0, 1, 0});
        tile.showArea.set(true);
        tile.collectItems.set(true);
        tile.collectXp.set(t != GrinderLogic.WYVERN);
        tile.kills.set(KILLS[t]);
        ScreenExport.setField(tile, MobGrinderTile.class, "xp", Math.min(XP[t], tile.tankSize()));
        tile.opStorage.modifyEnergyStored(Math.round(tile.opStorage.getMaxOPStored() * FULL[t]));
        tile.items.setStackInSlot(MobGrinderTile.WEAPON_SLOT, new ItemStack(t == GrinderLogic.CHAOTIC ? Items.NETHERITE_SWORD : Items.DIAMOND_SWORD));
        tile.items.setStackInSlot(MobGrinderTile.CHARGE_SLOT, new ItemStack(t == GrinderLogic.WYVERN ? DEContent.CAPACITOR_WYVERN.get() : DEContent.CAPACITOR_DRACONIC.get()));
        filter.accept(tile.entityFilter);
        Inventory inv = ScreenExport.noPlayerInventory();
        GrinderScreen.Screen s = new GrinderScreen.Screen(new GrinderMenu(0, inv, tile), inv, block.getName());
        if (largeFilter) {
            Object provider = ScreenExport.getField(s.getModularGui(), ModularGui.class, "provider");
            ScreenExport.setField(provider, GrinderScreen.class, "largeView", true);
        }
        if (zonePage) {
            Object provider = ScreenExport.getField(s.getModularGui(), ModularGui.class, "provider");
            ScreenExport.setField(provider, GrinderScreen.class, "zonePage", true);
        }
        return s;
    }

    /** Hostile mobs only, except creepers, and never tamed ones. Fields are set directly: the setters ask the server. */
    private static void sampleFilter(EntityFilter f) {
        FilterHostile hostile = (FilterHostile) add(f, FilterType.HOSTILE);
        ScreenExport.setField(hostile, FilterHostile.class, "whitelistHostile", true);
        FilterEntity creeper = (FilterEntity) add(f, FilterType.ENTITY_TYPE);
        ScreenExport.setField(creeper, FilterEntity.class, "entityName", "minecraft:creeper");
        ScreenExport.setField(creeper, FilterEntity.class, "whitelistEntity", false);
        FilterTamed tamed = (FilterTamed) add(f, FilterType.TAMED);
        ScreenExport.setField(tamed, FilterTamed.class, "whitelistTamed", false);
    }

    /** #296: a mob id the game knows (shown green) and a mistyped one it doesn't (shown red). */
    static final String KNOWN_ID = "minecraft:creeper", UNKNOWN_ID = "minecraft:creper";

    /** #296: two mob id nodes, one known and one unknown, as if typed into the filter. */
    private static void idFilter(EntityFilter f) {
        FilterEntity known = (FilterEntity) add(f, FilterType.ENTITY_TYPE);
        ScreenExport.setField(known, FilterEntity.class, "entityName", KNOWN_ID);
        FilterEntity unknown = (FilterEntity) add(f, FilterType.ENTITY_TYPE);
        ScreenExport.setField(unknown, FilterEntity.class, "entityName", UNKNOWN_ID);
    }

    /** What FilterGroup.addNode does on the server, without its server-side check. */
    @SuppressWarnings("unchecked")
    private static FilterBase add(EntityFilter f, FilterType type) {
        FilterBase node = type.createNode(f);
        try {
            Method init = FilterBase.class.getDeclaredMethod("initNode", FilterGroup.class);
            init.setAccessible(true);
            init.invoke(node, f);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("FilterBase.initNode", e);
        }
        ((Map<Integer, FilterBase>) ScreenExport.getField(f, FilterGroup.class, "subNodeMap")).put(node.getNodeId(), node);
        return node;
    }
}
