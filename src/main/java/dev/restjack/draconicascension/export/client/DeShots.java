package dev.restjack.draconicascension.export.client;

import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.inventory.PlayerSlot;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.brandonscore.utils.TargetPos;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import com.brandon3055.draconicevolution.client.gui.DislocatorGui;
import com.brandon3055.draconicevolution.client.gui.modular.ModularItemGui;
import com.brandon3055.draconicevolution.client.gui.modular.itemconfig.ConfigurableItemGui;
import com.brandon3055.draconicevolution.init.DEContent;
import com.brandon3055.draconicevolution.init.DEModules;
import com.brandon3055.draconicevolution.inventory.ConfigurableItemMenu;
import com.brandon3055.draconicevolution.inventory.ModularItemMenu;
import com.brandon3055.draconicevolution.items.tools.DislocatorAdvanced;
import com.brandon3055.draconicevolution.items.tools.DislocatorAdvanced.DislocatorTarget;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * #409: screen export shots (dev only, see {@link ScreenExport}) of Draconic Evolution's item screens, prefix
 * {@code de_}, so {@code --only de_} takes them alone. They are for the review of Draconic's screens (light theme,
 * both fonts, GUI scale 2 and 3); nothing in Draconic changes. The block screens need a real world and are taken by
 * {@code tools/capture_de_screens.py} instead (docs/EXPORTS.md).
 * <p>
 * Each shot builds its own stand-in player ({@link StandInPlayer}) holding a sample item in the first hotbar slot, and
 * the screen on it, as the game does when the key is pressed. The shots name that player ({@link Shot#player}), so
 * the export lets it stand in for {@code mc.player} and {@code mc.level} while the screen is set up, ticked and drawn:
 * Draconic's item config screen reads both while it builds. Edits would go to the server, but the export never clicks.
 */
public final class DeShots {
    private DeShots() {}

    /** No page to pick: each screen shows as it opens. */
    private static final Consumer<Screen> NONE = s -> {};

    /** The player the last screen was built on (the export builds a shot's screen before it asks for the player). */
    private static LocalPlayer current;

    public static List<Shot> shots() {
        return List.of(
                // C: Draconic's item config screen for a Draconic pickaxe with a few modules (its settings listed)
                new Shot("de_tool_config", DeShots::toolConfig, NONE, DeShots::player),
                // Shift + C: Draconic's module screen for the same pickaxe, more modules in the inventory
                new Shot("de_tool_modules", DeShots::toolModules, NONE, DeShots::player),
                // The Advanced Dislocator's screen: five named targets, one locked, the second picked, some fuel
                new Shot("de_dislocator", DeShots::dislocator, NONE, DeShots::player));
    }

    private static LocalPlayer player() {
        return current;
    }

    // ### the screens

    /** #409: Draconic's item config screen (C) with {@link #pickaxe()} in the first hotbar slot. */
    static Screen toolConfig() {
        Inventory inv = inventory(pickaxe());
        ConfigurableItemMenu menu = new ConfigurableItemMenu(0, inv, new PlayerSlot(0, PlayerSlot.EnumInvCategory.MAIN));
        StandInPlayer.open(inv.player, menu);
        return new ConfigurableItemGui.Screen(menu, inv, Component.translatable("gui.draconicevolution.item_config.name"));
    }

    /** #409: Draconic's module screen (Shift + C) for {@link #pickaxe()}, as LaserShots.moduleScreen (#405, #410). */
    static Screen toolModules() {
        ItemStack tool = pickaxe();
        Inventory inv = inventory(tool);
        inv.setItem(9, new ItemStack(DEModules.DRACONIC_SPEED.get().getItem(), 2));
        inv.setItem(10, new ItemStack(DEModules.DRACONIC_DAMAGE.get().getItem()));
        inv.setItem(11, new ItemStack(DEModules.WYVERN_JUNK_FILTER.get().getItem()));
        ModularItemMenu menu = new ModularItemMenu(0, inv, new PlayerSlot(0, PlayerSlot.EnumInvCategory.MAIN));
        StandInPlayer.open(inv.player, menu);
        Component title = tool.getHoverName().plainCopy().append(" ").append(Component.translatable("gui.draconicevolution.modular_item.modules"));
        return new ModularItemGui.Screen(menu, inv, title);
    }

    /** #409: the Advanced Dislocator's screen, {@link #dislocatorItem()} in the main hand (it closes without one). */
    static Screen dislocator() {
        ItemStack stack = dislocatorItem();
        Inventory inv = inventory(stack);
        return new DislocatorGui.Screen(stack.getHoverName(), inv.player);
    }

    /** A new stand-in player (the shot's {@link #current}) with {@code held} in the first hotbar slot, selected. */
    private static Inventory inventory(ItemStack held) {
        LocalPlayer player = StandInPlayer.make();
        Inventory inv = player.getInventory();
        inv.setItem(0, held);
        inv.setItem(1, new ItemStack(Items.DIAMOND_SWORD));
        inv.setItem(2, new ItemStack(Items.TORCH, 48));
        inv.setItem(8, new ItemStack(Items.COOKED_BEEF, 23));
        current = player;
        return inv;
    }

    // ### the items

    /** A Draconic pickaxe at 70% energy with Draconic AOE, two Draconic Speed and a Draconic Energy module. */
    static ItemStack pickaxe() {
        ItemStack s = new ItemStack(DEContent.PICKAXE_DRACONIC.get());
        install(s, DEModules.DRACONIC_AOE.get(), 0, 0);
        install(s, DEModules.DRACONIC_SPEED.get(), 2, 0);
        install(s, DEModules.DRACONIC_SPEED.get(), 3, 0);
        install(s, DEModules.DRACONIC_ENERGY.get(), 0, 2);
        IOPStorage op = EnergyUtils.getStorage(s);
        if (op != null) op.modifyEnergyStored(op.getMaxOPStored() * 7 / 10 - op.getOPStored());
        return s;
    }

    /**
     * An Advanced Dislocator with 40 fuel and five sample targets (made-up spots, not a real world): "Home", "Mine"
     * (locked), "Nether hub", "End city" and "Farm"; "Mine" picked.
     */
    static ItemStack dislocatorItem() {
        ItemStack s = new ItemStack(DEContent.DISLOCATOR_ADVANCED.get());
        DislocatorAdvanced item = DEContent.DISLOCATOR_ADVANCED.get();
        List<DislocatorTarget> targets = new ArrayList<>();
        targets.add(new DislocatorTarget(new TargetPos(0.5, 64, 0.5, Level.OVERWORLD), "Home", false));
        targets.add(new DislocatorTarget(new TargetPos(100.5, 12, 0.5, Level.OVERWORLD), "Mine", true));
        targets.add(new DislocatorTarget(new TargetPos(0.5, 70, 0.5, Level.NETHER), "Nether hub", false));
        targets.add(new DislocatorTarget(new TargetPos(1000.5, 60, 0.5, Level.END), "End city", false));
        targets.add(new DislocatorTarget(new TargetPos(-50.5, 64, 20.5, Level.OVERWORLD), "Farm", false));
        item.setTargetList(s, targets);
        item.setSelectedIndex(s, 1);
        item.setFuel(s, 40);
        return s;
    }

    /** As LaserShots.install, at grid cell (x, y). */
    private static void install(ItemStack stack, Module<?> module, int x, int y) {
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host == null) return;
            ModuleEntity<?> e = module.createEntity();
            e.setPos(x, y);
            host.addModule(e, new StackModuleContext(stack, null, EquipmentSlot.MAINHAND));
        }
    }
}
