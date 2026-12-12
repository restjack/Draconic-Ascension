package dev.restjack.draconicascension.export.client;

import dev.restjack.draconicascension.monitor.client.ScreenExport;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerEquipment;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.level.Level;

/**
 * #409: a player for the screen export (dev only, {@link ScreenExport}) with no world behind it, for Draconic
 * Evolution's item screens. As the Laser Drill shots' stand-in ({@code LaserShots.standInInventory}, #405): a
 * LocalPlayer and a ClientLevel made without constructors, with an inventory, the registries and a menu. On top of
 * that it counts as alive (Draconic's Dislocator screen closes for a dead player) and its main hand is the selected
 * hotbar slot (Minecraft's own player equipment). {@link #open} makes a container menu the open one, as in game: #410,
 * Draconic's module grid reads {@code player.containerMenu.getCarried()} while the screen ticks.
 */
public final class StandInPlayer {
    private StandInPlayer() {}

    /** A new stand-in; its inventory is empty, slot 0 selected, and its open menu its own inventory menu. */
    public static LocalPlayer make() {
        try {
            Class<?> u = Class.forName("sun.misc.Unsafe");
            java.lang.reflect.Field f = u.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            Object unsafe = f.get(null);
            var alloc = u.getMethod("allocateInstance", Class.class);
            LocalPlayer player = (LocalPlayer) alloc.invoke(unsafe, Alive.class);
            ScreenExport.setField(player, Entity.class, "level", alloc.invoke(unsafe, Shell.class));
            PlayerEquipment equipment = new PlayerEquipment(player);
            ScreenExport.setField(player, LivingEntity.class, "equipment", equipment);
            Inventory inv = new Inventory(player, equipment);
            ScreenExport.setField(player, Player.class, "inventory", inv);
            ScreenExport.setField(player, Player.class, "cooldowns", new ItemCooldowns());
            InventoryMenu menu = new InventoryMenu(inv, false, player);
            ScreenExport.setField(player, Player.class, "inventoryMenu", menu);
            open(player, menu);
            return player;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not make a stand-in player", e);
        }
    }

    /** Makes {@code menu} the player's open menu ({@code player.containerMenu}), as when its screen opens in game. */
    public static void open(Player player, AbstractContainerMenu menu) {
        ScreenExport.setField(player, Player.class, "containerMenu", menu);
    }

    /** Never constructed (allocated without a constructor): alive, at full health. */
    private static final class Alive extends LocalPlayer {
        @SuppressWarnings("DataFlowIssue")
        private Alive() {
            super(null, null, null, null, null, null, false, null); // never called
        }

        @Override
        public boolean isAlive() {
            return true;
        }

        @Override
        public float getHealth() {
            return 20F;
        }
    }

    /** A ClientLevel shell: no constructor run, so only the lookups below are safe to call. */
    private static final class Shell extends ClientLevel {
        private static final RegistryAccess REGISTRIES = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

        @SuppressWarnings("DataFlowIssue")
        private Shell() {
            super(null, null, null, null, 0, 0, null, false, 0L, 0); // never called
        }

        @Override
        public RegistryAccess registryAccess() {
            return REGISTRIES;
        }

        @Override
        public ResourceKey<Level> dimension() {
            return Level.OVERWORLD;
        }

        @Override
        public boolean isClientSide() {
            return true;
        }
    }
}
