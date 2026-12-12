package dev.restjack.draconicascension.export.client;

import com.google.common.collect.ImmutableList;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.export.StandInFields;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerEquipment;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * #409: a player for the screen export (dev only, {@link ScreenExport}) with no world behind it, for Draconic
 * Evolution's item screens. As the Laser Drill shots' stand-in ({@code LaserShots.standInInventory}, #405): a
 * LocalPlayer and a ClientLevel made without constructors, with an inventory, the registries and a menu. On top of
 * that it counts as alive (Draconic's Dislocator screen closes for a dead player) and its main hand is the selected
 * hotbar slot (Minecraft's own player equipment). {@link #open} makes a container menu the open one, as in game: #410,
 * Draconic's module grid reads {@code player.containerMenu.getCarried()} while the screen ticks. #418: every stand-in
 * player is made by {@link #allocate}, which fills the fields a real player always has (an empty last death spot and
 * so on).
 */
public final class StandInPlayer {
    private StandInPlayer() {}

    /** A new stand-in; its inventory is empty, slot 0 selected, and its open menu its own inventory menu. */
    public static LocalPlayer make() {
        LocalPlayer player = allocate(Alive.class);
        ScreenExport.setField(player, Entity.class, "level", allocateRaw(Shell.class));
        PlayerEquipment equipment = new PlayerEquipment(player);
        ScreenExport.setField(player, LivingEntity.class, "equipment", equipment);
        Inventory inv = new Inventory(player, equipment);
        ScreenExport.setField(player, Player.class, "inventory", inv);
        ScreenExport.setField(player, Player.class, "cooldowns", new ItemCooldowns());
        InventoryMenu menu = new InventoryMenu(inv, false, player);
        ScreenExport.setField(player, Player.class, "inventoryMenu", menu);
        open(player, menu);
        return player;
    }

    /**
     * #418: the one way to make a stand-in player without a constructor. Every export stand-in (this class,
     * {@code ScreenExport.standInPlayer}, {@code LaserShots.standInInventory}) comes from here, so each gets
     * {@link #fill}: a player made with Unsafe has null where a real one never does (the Laser Drill wheel's Undo
     * icon, a recovery compass, read {@code getLastDeathLocation()} and threw). {@code StandInPlayerTest} checks
     * that no other class allocates a player.
     */
    public static <T extends Player> T allocate(Class<T> type) {
        T player = type.cast(allocateRaw(type));
        fill(player);
        return player;
    }

    /** An object of {@code type} made without its constructor (for the stand-in levels; players go through {@link #allocate}). */
    public static Object allocateRaw(Class<?> type) {
        try {
            Class<?> u = Class.forName("sun.misc.Unsafe");
            java.lang.reflect.Field f = u.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            return u.getMethod("allocateInstance", Class.class).invoke(f.get(null), type);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not make a stand-in " + type.getName(), e);
        }
    }

    /**
     * #418: gives a constructor-less player the values a real one always has: the ones its constructor sets (position,
     * id, abilities, food) and, through {@link StandInFields}, every null Optional (last death spot, climbable spot,
     * supporting block), list, set, map, item stack and vector field. The inventory, equipment, menus and level stay
     * with the caller.
     */
    public static void fill(Player player) {
        setIfNull(player, Entity.class, "position", Vec3.ZERO);
        setIfNull(player, Entity.class, "blockPosition", BlockPos.ZERO);
        setIfNull(player, Entity.class, "chunkPosition", ChunkPos.ZERO);
        setIfNull(player, Entity.class, "random", RandomSource.create());
        setIfNull(player, Entity.class, "uuid", java.util.UUID.nameUUIDFromBytes("draconicascension:stand_in".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        setIfNull(player, Entity.class, "stringUUID", String.valueOf(ScreenExport.getField(player, Entity.class, "uuid")));
        setIfNull(player, LivingEntity.class, "lastEquipmentItems", Util.makeEnumMap(EquipmentSlot.class, slot -> ItemStack.EMPTY));
        setIfNull(player, LivingEntity.class, "activeLocationDependentEnchantments", new EnumMap<>(EquipmentSlot.class));
        setIfNull(player, Player.class, "abilities", new Abilities());
        setIfNull(player, Player.class, "foodData", new FoodData());
        StandInFields.fill(player, Entity.class, EXTRA);
    }

    /** Minecraft types a real player never leaves null, for {@link StandInFields#fill}. */
    private static final Map<Class<?>, Supplier<?>> EXTRA = Map.of(
            ItemStack.class, () -> ItemStack.EMPTY,
            Vec3.class, () -> Vec3.ZERO,
            CustomData.class, () -> CustomData.EMPTY,
            ImmutableList.class, ImmutableList::of,
            LongSet.class, LongOpenHashSet::new,
            java.util.Stack.class, java.util.Stack::new);

    /** Sets a field when it is null; a field Minecraft renamed or dropped is only logged (the export goes on). */
    private static void setIfNull(Object target, Class<?> owner, String name, Object value) {
        try {
            java.lang.reflect.Field f = owner.getDeclaredField(name);
            f.setAccessible(true);
            if (f.get(target) == null) f.set(target, value);
        } catch (ReflectiveOperationException | RuntimeException e) {
            DraconicAscension.LOG.warn("Screen export: stand-in player field {}.{} not set ({})", owner.getSimpleName(), name, e.toString());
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
