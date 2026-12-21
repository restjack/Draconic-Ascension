package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.crafting.IFusionInjector;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import com.brandon3055.draconicevolution.api.crafting.IFusionRecipe;
import com.brandon3055.draconicevolution.init.ItemData;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.UUID;

/**
 * #607: AE2 autocrafting matches the exact stack, item data included. A DA item used as a fusion catalyst must come out
 * of its recipe with no data on it, and keep none after it is crafted and sits in a player's inventory for a while, so
 * a pattern encoded with one fresh item matches the next fresh one.
 * <p>
 * Covered: every DA item that is the catalyst of a fusion recipe (read from the recipe manager, so new tier upgrades are
 * covered too) plus all Drake gear. An item a fusion recipe makes is assembled the way the Fusion Crafting Core does
 * ({@link IFusionRecipe#assemble} with a fresh catalyst); any other item starts as {@code getDefaultInstance()} (a
 * crafting table result). Then {@code onCraftedBy}, five inventory ticks in a player's main inventory (off the hotbar) and an energy look-up.
 */
final class FreshCatalystGameTests {
    private FreshCatalystGameTests() {}

    static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("fresh_catalysts_carry_no_data", DAGameTests.AIR_5x4x5, 20, FreshCatalystGameTests::freshCatalysts),
                new DAGameTests.Test("used_catalysts_keep_their_data", DAGameTests.AIR_5x4x5, 20, FreshCatalystGameTests::usedKeepData));
    }

    /** The DA items the test covers: fusion catalysts and Drake gear, by id. */
    static TreeSet<String> covered(GameTestHelper h) {
        TreeSet<String> ids = new TreeSet<>();
        for (RecipeHolder<?> holder : h.getLevel().getServer().getRecipeManager().getRecipes()) {
            if (!(holder.value() instanceof IFusionRecipe r)) continue;
            for (Item item : BuiltInRegistries.ITEM) {
                var id = BuiltInRegistries.ITEM.getKey(item);
                if (id.getNamespace().equals(DraconicAscension.MODID) && r.getCatalyst().test(new ItemStack(item))) ids.add(id.getPath());
            }
        }
        for (String g : List.of("drake_pickaxe", "drake_sword", "drake_bow", "drake_chestpiece")) ids.add(g);
        return ids;
    }

    /** The fusion recipe that makes {@code item}, if any. */
    static IFusionRecipe maker(GameTestHelper h, Item item) {
        var reg = h.getLevel().registryAccess();
        for (RecipeHolder<?> holder : h.getLevel().getServer().getRecipeManager().getRecipes())
            if (holder.value() instanceof IFusionRecipe r && r.getResultItem(reg).is(item)) return r;
        return null;
    }

    /** The item as its recipe hands it out: fusion-assembled from a fresh catalyst, or a crafting table's plain stack. */
    static ItemStack crafted(GameTestHelper h, Item item) {
        IFusionRecipe r = maker(h, item);
        if (r == null) return item.getDefaultInstance();
        ItemStack cat = r.getCatalyst().items().findFirst().map(i -> i.value().getDefaultInstance()).orElse(ItemStack.EMPTY);
        return r.assemble(new FreshInventory(h.getLevel().registryAccess(), cat), h.getLevel().registryAccess());
    }

    /** A main inventory slot, off the hotbar: lying there is not "in use" (a hand or worn slot is). */
    static final int SLOT = 9;

    static void freshCatalysts(GameTestHelper h) {
        UUID uid = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(uid, "da-fresh-" + uid.toString().substring(0, 6)));
        BlockPos abs = h.absolutePos(new BlockPos(2, 1, 2));
        p.snapTo(abs.getX() + 0.5, abs.getY(), abs.getZ() + 0.5, 0F, 0F);
        TreeSet<String> ids = covered(h);
        Map<String, String> bad = new LinkedHashMap<>();
        for (String path : ids) {
            Item item = BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(DraconicAscension.MODID, path));
            ItemStack s = crafted(h, item);
            List<String> steps = new ArrayList<>();
            if (!s.getComponentsPatch().isEmpty()) steps.add("recipe " + s.getComponentsPatch());
            s.onCraftedBy(p, s.getCount());
            if (steps.isEmpty() && !s.getComponentsPatch().isEmpty()) steps.add("onCraftedBy " + s.getComponentsPatch());
            p.getInventory().clearContent();
            p.getInventory().setItem(SLOT, s);
            for (int i = 0; i < 5; i++) p.getInventory().tick();
            ItemStack held = p.getInventory().getItem(SLOT);
            if (steps.isEmpty() && !held.getComponentsPatch().isEmpty()) steps.add("inventoryTick " + held.getComponentsPatch());
            EnergyUtils.getStorage(held);
            if (steps.isEmpty() && !held.getComponentsPatch().isEmpty()) steps.add("energy look-up " + held.getComponentsPatch());
            if (!steps.isEmpty()) bad.put(path, String.join("; ", steps));
        }
        p.getInventory().clearContent();
        h.assertTrue(ids.size() >= 90, "only " + ids.size() + " catalysts found");
        h.assertTrue(bad.isEmpty(), bad.size() + " of " + ids.size() + " fresh catalysts carry data: " + bad);
        h.succeed();
    }

    /**
     * A used item still saves: a changed setting, a charge and an identity stay on a Drake Pickaxe (and the setting reads
     * back), a held tablet gets its id, and a fusion upgrade of a charged pickaxe keeps the charge.
     */
    static void usedKeepData(GameTestHelper h) {
        ItemStack pick = new ItemStack(dev.restjack.draconicascension.drakegear.DrakeGear.PICKAXE.get());
        try (ModuleHost host = DECapabilities.getHost(pick)) {
            h.assertTrue(host != null && host.hasDecimal("mining_speed"), "a fresh pickaxe shows its Mining Speed setting");
            var speed = host.getDecimal("mining_speed");
            speed.setValue(0.5);
            speed.onValueChanged(pick); // as Draconic's config menu applies a change
        }
        h.assertTrue(pick.has(ItemData.CONFIG_PROPERTIES.get()), "a changed setting is saved");
        try (ModuleHost host = DECapabilities.getHost(pick)) {
            h.assertTrue(Math.abs(host.getDecimal("mining_speed").getValue() - 0.5) < 1e-9, "and reads back");
            host.regenIdentity();
        }
        h.assertTrue(pick.has(ItemData.PROVIDER_IDENTITY.get()), "an identity, once given, is saved");
        var energy = EnergyUtils.getStorage(pick);
        h.assertTrue(energy != null && energy.receiveOP(1_000L, false) > 0, "the pickaxe takes a charge");
        long charged = EnergyUtils.getStorage(pick).getOPStored();
        h.assertTrue(charged > 0, "the charge is kept");

        IFusionRecipe drill = maker(h, BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "drake_laser_drill")));
        h.assertTrue(drill != null, "the Drake Laser Drill recipe");
        ItemStack out = drill.assemble(new FreshInventory(h.getLevel().registryAccess(), pick), h.getLevel().registryAccess());
        h.assertTrue(!out.getComponentsPatch().isEmpty(), "a used catalyst's upgrade carries data (" + out.getComponentsPatch() + ")");

        UUID uid = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(uid, "da-fresh-" + uid.toString().substring(0, 6)));
        ItemStack tablet = new ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "drake_rift_tablet")));
        p.getInventory().clearContent();
        p.getInventory().setItem(p.getInventory().getSelectedSlot(), tablet);
        p.getInventory().tick();
        h.assertTrue(dev.restjack.draconicascension.vault.RiftTabletItem.id(p.getInventory().getSelectedItem()) != null, "a held Rift Tablet gets its id");
        p.getInventory().clearContent();
        h.succeed();
    }

    /** A Fusion Crafting Core's inventory with only a catalyst in it, as {@link IFusionRecipe#assemble} reads it. */
    record FreshInventory(HolderLookup.Provider registryAccess, ItemStack catalyst) implements IFusionInventory {
        @Override public ItemStack getCatalystStack() { return catalyst; }
        @Override public ItemStack getOutputStack() { return ItemStack.EMPTY; }
        @Override public void setCatalystStack(ItemStack stack) {}
        @Override public void setOutputStack(ItemStack stack) {}
        @Override public List<IFusionInjector> getInjectors() { return List.of(); }
        @Override public TechLevel getMinimumTier() { return TechLevel.CHAOTIC; }
        @Override public ItemStack getItem(int index) { return index == 0 ? catalyst : ItemStack.EMPTY; }
        @Override public int size() { return 1; }
    }
}
