package dev.restjack.draconicascension.reset;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import com.brandon3055.draconicevolution.init.DEModules;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.chrono.ChronoBurstData;
import dev.restjack.draconicascension.chrono.Chronos;
import dev.restjack.draconicascension.drakegear.DrakeGear;
import dev.restjack.draconicascension.lance.ChaosLances;
import dev.restjack.draconicascension.laserdrill.LaserDrills;
import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.shield.ShieldGauntlets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * #612: the reset recipe. A modular item alone in a crafting grid gives a clean copy (an empty component patch, as a
 * freshly crafted one); the modules come back to the player on the take only (shift-click too, once per item), or drop
 * at their feet; a machine with no player gets no result while modules are installed.
 */
public final class ModularResetGameTests {
    private ModularResetGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("reset_take_returns_modules", DAGameTests.AIR_5x4x5, 20, ModularResetGameTests::take),
                new DAGameTests.Test("reset_full_inventory_drops_modules", DAGameTests.AIR_5x4x5, 20, ModularResetGameTests::fullInventory),
                new DAGameTests.Test("reset_shift_click_each_once", DAGameTests.AIR_5x4x5, 20, ModularResetGameTests::shiftClick),
                new DAGameTests.Test("reset_inventory_grid_and_wyvern", DAGameTests.AIR_5x4x5, 20, ModularResetGameTests::wyvernInInventoryGrid),
                new DAGameTests.Test("reset_keeps_damage_and_enchantments", DAGameTests.AIR_5x4x5, 20, ModularResetGameTests::keeps),
                new DAGameTests.Test("reset_no_player_no_modules_lost", DAGameTests.AIR_5x4x5, 20, ModularResetGameTests::noPlayer),
                new DAGameTests.Test("reset_drill_store_and_burst_module", DAGameTests.AIR_5x4x5, 20, ModularResetGameTests::extras));
    }

    // ------------------------------------------------------------------ helpers

    static FakePlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-reset-" + id.toString().substring(0, 6)));
        p.setGameMode(GameType.SURVIVAL);
        BlockPos abs = h.absolutePos(new BlockPos(2, 1, 2));
        p.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0F, 0F);
        p.getInventory().clearContent();
        return p;
    }

    static CraftingMenu table(GameTestHelper h, FakePlayer p) {
        CraftingMenu menu = new CraftingMenu(1, p.getInventory(), ContainerLevelAccess.create(h.getLevel(), h.absolutePos(new BlockPos(2, 1, 2))));
        p.containerMenu = menu;
        return menu;
    }

    static void install(ItemStack stack, Module<?> module, int x, int y) {
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            ModuleEntity<?> e = module.createEntity();
            e.setPos(x, y);
            host.addModule(e, new StackModuleContext(stack, null, EquipmentSlot.MAINHAND));
        }
    }

    static void charge(ItemStack stack, long op) {
        var s = EnergyUtils.getStorage(stack);
        s.modifyEnergyStored(op - s.getOPStored());
    }

    /** A Drake Pickaxe with a Speed and an Energy module, some charge and an identity. */
    static ItemStack usedPickaxe() {
        ItemStack s = new ItemStack(DrakeGear.PICKAXE.get());
        install(s, DEModules.DRACONIUM_SPEED.get(), 0, 0);
        install(s, DEModules.DRACONIUM_ENERGY.get(), 1, 0);
        charge(s, 5_000);
        try (ModuleHost host = DECapabilities.getHost(s)) {
            host.regenIdentity();
        }
        return s;
    }

    static int count(FakePlayer p, Item item) {
        int n = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) n += s.getCount();
        }
        return n;
    }

    static int modules(ItemStack stack) {
        try (ModuleHost host = DECapabilities.getHost(stack.copy())) {
            return host == null ? 0 : host.getModuleEntities().size();
        }
    }

    static Item speed() { return DEModules.ITEM_DRACONIUM_SPEED.get(); }

    static Item energy() { return DEModules.ITEM_DRACONIUM_ENERGY.get(); }

    static Optional<RecipeHolder<net.minecraft.world.item.crafting.CraftingRecipe>> lookUp(GameTestHelper h, ItemStack s) {
        return h.getLevel().getServer().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, CraftingInput.of(1, 1, List.of(s)), h.getLevel());
    }

    // ------------------------------------------------------------------ tests

    /** A 3x3 table, item in the bottom-right slot: the preview hands nothing back, the take hands back every module. */
    static void take(GameTestHelper h) {
        FakePlayer p = player(h);
        CraftingMenu menu = table(h, p);
        ItemStack used = usedPickaxe();
        h.assertTrue(modules(used) == 2 && EnergyUtils.getStorage(used).getOPStored() > 0, "the pickaxe has 2 modules and a charge");
        menu.getSlot(9).set(used.copy());
        for (int i = 0; i < 3; i++) menu.slotsChanged(null); // the preview, worked out again and again
        ItemStack shown = menu.getSlot(0).getItem();
        h.assertTrue(shown.is(DrakeGear.PICKAXE.get()), "the result is a Drake Pickaxe (" + shown + ")");
        h.assertTrue(shown.getComponentsPatch().isEmpty(), "the result carries no data: " + shown.getComponentsPatch());
        h.assertTrue(count(p, speed()) == 0 && count(p, energy()) == 0, "the preview hands nothing back");

        menu.clicked(0, 0, ContainerInput.PICKUP, p);
        ItemStack got = menu.getCarried();
        h.assertTrue(got.is(DrakeGear.PICKAXE.get()) && got.getComponentsPatch().isEmpty(), "the taken pickaxe is clean: " + got.getComponentsPatch());
        h.assertTrue(EnergyUtils.getStorage(got).getOPStored() == 0, "its energy is lost");
        h.assertTrue(got.getComponentsPatch().isEmpty(), "and a look at its energy writes nothing");
        h.assertTrue(menu.getSlot(9).getItem().isEmpty(), "the used pickaxe is gone from the grid");
        h.assertTrue(count(p, speed()) == 1, "the Speed module is in the inventory (" + count(p, speed()) + ")");
        h.assertTrue(count(p, energy()) == 1, "the Energy module is in the inventory (" + count(p, energy()) + ")");
        h.assertTrue(menu.getSlot(0).getItem().isEmpty(), "no second result");
        menu.setCarried(ItemStack.EMPTY);
        p.getInventory().clearContent();
        h.succeed();
    }

    /** A full inventory: the modules drop at the player's feet. */
    static void fullInventory(GameTestHelper h) {
        FakePlayer p = player(h);
        CraftingMenu menu = table(h, p);
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) p.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        menu.getSlot(1).set(usedPickaxe());
        menu.clicked(0, 0, ContainerInput.PICKUP, p);
        h.assertTrue(menu.getCarried().is(DrakeGear.PICKAXE.get()), "the clean pickaxe is taken");
        AABB around = p.getBoundingBox().inflate(1.5);
        List<ItemEntity> drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, around);
        int sp = 0, en = 0;
        for (ItemEntity e : drops) {
            if (e.getItem().is(speed())) sp += e.getItem().getCount();
            if (e.getItem().is(energy())) en += e.getItem().getCount();
        }
        h.assertTrue(sp == 1 && en == 1, "both modules dropped at the player's feet (speed " + sp + ", energy " + en + ", " + drops.size() + " drops)");
        drops.forEach(e -> e.discard());
        menu.setCarried(ItemStack.EMPTY);
        p.getInventory().clearContent();
        h.succeed();
    }

    /** Shift-click on the result crafts a stack of 3 in one go: 3 clean pickaxes, each one's modules back exactly once. */
    static void shiftClick(GameTestHelper h) {
        FakePlayer p = player(h);
        CraftingMenu menu = table(h, p);
        menu.getSlot(5).set(usedPickaxe().copyWithCount(3));
        menu.clicked(0, 0, ContainerInput.QUICK_MOVE, p);
        int clean = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(DrakeGear.PICKAXE.get())) {
                h.assertTrue(s.getComponentsPatch().isEmpty(), "every crafted pickaxe is clean: " + s.getComponentsPatch());
                clean += s.getCount();
            }
        }
        h.assertTrue(clean == 3, "3 clean pickaxes in the inventory (" + clean + ")");
        h.assertTrue(menu.getSlot(5).getItem().isEmpty(), "the grid is used up");
        h.assertTrue(count(p, speed()) == 3 && count(p, energy()) == 3,
                "each pickaxe's modules came back once: speed " + count(p, speed()) + ", energy " + count(p, energy()));
        p.getInventory().clearContent();
        h.succeed();
    }

    /** The inventory's 2x2 grid, with Draconic's own Wyvern Pickaxe. */
    static void wyvernInInventoryGrid(GameTestHelper h) {
        FakePlayer p = player(h);
        Item wyvern = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("draconicevolution", "wyvern_pickaxe"));
        h.assertTrue(wyvern != Items.AIR, "Draconic's Wyvern Pickaxe");
        ItemStack used = new ItemStack(wyvern);
        install(used, DEModules.WYVERN_SPEED.get(), 0, 0);
        charge(used, 10_000);
        h.assertTrue(modules(used) == 1, "the Wyvern Pickaxe has its module");
        var menu = p.inventoryMenu;
        p.containerMenu = menu;
        menu.getSlot(4).set(used);
        ItemStack shown = menu.getSlot(0).getItem();
        h.assertTrue(shown.is(wyvern) && shown.getComponentsPatch().isEmpty(), "a clean Wyvern Pickaxe shows: " + shown.getComponentsPatch());
        h.assertTrue(count(p, DEModules.ITEM_WYVERN_SPEED.get()) == 0, "nothing yet");
        menu.clicked(0, 0, ContainerInput.PICKUP, p);
        ItemStack got = menu.getCarried();
        h.assertTrue(got.is(wyvern) && got.getComponentsPatch().isEmpty(), "the taken Wyvern Pickaxe is clean: " + got.getComponentsPatch());
        h.assertTrue(count(p, DEModules.ITEM_WYVERN_SPEED.get()) == 1, "its Speed module is in the inventory");
        menu.setCarried(ItemStack.EMPTY);
        p.getInventory().clearContent();
        h.succeed();
    }

    /** Damage, enchantments and a name stay; an already clean (only enchanted) item gets no reset recipe. */
    static void keeps(GameTestHelper h) {
        ItemStack used = usedPickaxe();
        var efficiency = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY);
        used.enchant(efficiency, 3);
        used.set(DataComponents.CUSTOM_NAME, Component.literal("Digger"));
        used.set(DataComponents.DAMAGE, 7);
        used.set(DataComponents.REPAIR_COST, 3);
        var plan = ModularReset.plan(used, h.getLevel(), null);
        h.assertTrue(plan != null, "a used, enchanted pickaxe resets");
        ItemStack out = plan.result();
        h.assertTrue(out.getEnchantments().getLevel(efficiency) == 3, "the enchantment stays");
        h.assertTrue(out.has(DataComponents.CUSTOM_NAME) && out.getOrDefault(DataComponents.DAMAGE, 0) == 7 && out.getOrDefault(DataComponents.REPAIR_COST, 0) == 3,
                "the name, damage and work penalty stay");
        h.assertTrue(modules(out) == 0 && EnergyUtils.getStorage(out).getOPStored() == 0, "no modules and no energy on the copy");
        h.assertTrue(out.getComponentsPatch().size() == 4, "only those four are left: " + out.getComponentsPatch());
        h.assertTrue(ModularReset.plan(out, h.getLevel(), null) == null, "the clean copy has nothing left to reset");
        h.assertTrue(lookUp(h, out).map(r -> !(r.value() instanceof ModularResetRecipe)).orElse(true), "and no reset recipe for it");
        h.assertTrue(lookUp(h, new ItemStack(DrakeGear.PICKAXE.get())).map(r -> !(r.value() instanceof ModularResetRecipe)).orElse(true),
                "nor for a fresh pickaxe");
        h.succeed();
    }

    /**
     * No player (a machine asking the recipe manager): an item with modules gets no result, so its modules can't be
     * lost; a charged item with no modules still resets, and nothing is handed back.
     */
    static void noPlayer(GameTestHelper h) {
        ItemStack used = usedPickaxe();
        h.assertTrue(lookUp(h, used).map(r -> !(r.value() instanceof ModularResetRecipe)).orElse(true), "no reset for a machine while modules are in");
        ItemStack lance = new ItemStack(ChaosLances.ITEM_LIST.get(0).get());
        charge(lance, 1_000);
        h.assertTrue(!lance.getComponentsPatch().isEmpty(), "a charged lance carries data");
        var found = lookUp(h, lance);
        h.assertTrue(found.isPresent() && found.get().value() instanceof ModularResetRecipe, "a charged Chaos Lance resets anywhere");
        CraftingInput in = CraftingInput.of(1, 1, List.of(lance));
        ItemStack out = found.get().value().assemble(in);
        h.assertTrue(out.is(lance.getItem()) && out.getComponentsPatch().isEmpty(), "to a clean lance: " + out.getComponentsPatch());
        h.assertTrue(found.get().value().getRemainingItems(in).stream().allMatch(ItemStack::isEmpty), "with nothing left in the grid");
        h.succeed();
    }

    /** A Laser Drill's Restore store comes back as items; a Shield Gauntlet's Chrono Burst Module too, but not while it cools down. */
    static void extras(GameTestHelper h) {
        ItemStack drill = new ItemStack(LaserDrills.ITEM_LIST.get(0).get());
        drill.set(LaserDrills.RESTORE_STORE.get(), new LaserRestore.Store(Map.of("minecraft:dirt", 100, "minecraft:stone", 5)));
        var plan = ModularReset.plan(drill, h.getLevel(), null);
        h.assertTrue(plan != null, "a drill with a Restore store resets");
        int dirt = 0, stone = 0;
        for (ItemStack s : plan.handBack()) {
            if (s.is(Items.DIRT)) dirt += s.getCount();
            if (s.is(Items.STONE)) stone += s.getCount();
            h.assertTrue(s.getCount() <= s.getMaxStackSize(), "stacks no bigger than a stack");
        }
        h.assertTrue(dirt == 100 && stone == 5, "the store comes back: dirt " + dirt + ", stone " + stone);
        h.assertTrue(plan.result().getComponentsPatch().isEmpty(), "a clean drill");

        ItemStack gauntlet = new ItemStack(ShieldGauntlets.ITEM_LIST.get(0).get());
        gauntlet.set(Chronos.BURST.get(), ChronoBurstData.INSTALLED);
        var g = ModularReset.plan(gauntlet, h.getLevel(), null);
        h.assertTrue(g != null && g.handBack().size() == 1 && g.handBack().get(0).is(Chronos.MODULE.get()), "the Chrono Burst Module comes back");
        long now = h.getLevel().getGameTime();
        gauntlet.set(Chronos.BURST.get(), new ChronoBurstData(now, now + 2_000));
        h.assertTrue(ModularReset.plan(gauntlet, h.getLevel(), null) == null, "not while it cools down");

        h.assertTrue(!ModularReset.resettable(new ItemStack(LaserDrills.CREATIVE.get())), "the Creative Laser Drill is left out (built-in modules)");
        h.succeed();
    }
}
