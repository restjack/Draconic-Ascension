package dev.restjack.draconicascension.chaoscrop;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.misterd.agritechevolved.block.ATEBlocks;
import com.misterd.agritechevolved.blockentity.custom.AdvancedPlanterBlockEntity;
import com.misterd.agritechevolved.blockentity.custom.PlanterBlockEntity;
import com.misterd.agritechevolved.datamap.ATEDataMaps;
import com.misterd.agritechevolved.gui.custom.AdvancedPlanterMenu;
import com.misterd.agritechevolved.gui.custom.BasicPlanterMenu;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.List;
import java.util.UUID;

/**
 * #385: an AgriTech planter growing Chaos Seeds refuses fertilizer (item handler from every side that takes items, the
 * planter's own insert handler the Fertilizer Spreader uses, the inventory check, the screen slot, shift-click and
 * right-click) and uses none up over a full harvest. Fertilizer put in before the seed stays. Basic and advanced planter.
 */
public final class ChaosFertilizerGameTests {
    private ChaosFertilizerGameTests() {}

    public static List<DAGameTests.Test> tests() {
        if (!ModList.get().isLoaded(ChaosCrop.AGRITECH) || !ModList.get().isLoaded("mysticalagriculture")) return List.of();
        return List.of(
                new DAGameTests.Test("chaos_planter_refuses_fertilizer", DAGameTests.AIR_5x4x5, 400, h -> run(h, false)),
                new DAGameTests.Test("chaos_advanced_planter_refuses_fertilizer", DAGameTests.AIR_5x4x5, 400, h -> run(h, true)));
    }

    private static final int BEFORE = 4; // fertilizer put in before the seed

    static void run(GameTestHelper h, boolean advanced) {
        int fertSlot = advanced ? 4 : 2, outFirst = advanced ? 5 : 3, outLast = advanced ? 16 : 14, menuFert = 36 + fertSlot;
        BlockPos planterPos = new BlockPos(2, 1, 2), feederPos = new BlockPos(1, 1, 2);
        Block planterBlock = advanced ? ATEBlocks.ADVANCED_PLANTER.get() : ATEBlocks.OAK_PLANTER.get();
        h.setBlock(planterPos, planterBlock);
        h.setBlock(feederPos, ChaosCrop.FEEDER.get());
        BlockEntity be = h.getBlockEntity(planterPos, BlockEntity.class);
        ItemStacksResourceHandler inv = advanced ? ((AdvancedPlanterBlockEntity) be).inventory : ((PlanterBlockEntity) be).inventory;
        Item fert = BuiltInRegistries.ITEM.stream().filter(i -> i.builtInRegistryHolder().getData(ATEDataMaps.FERTILIZERS) != null)
                .findFirst().orElse(null);
        h.assertTrue(fert != null, "some item is an AgriTech fertilizer");
        ItemResource fertRes = ItemResource.of(fert);
        ResourceHandler<ItemResource> north = h.getLevel().getCapability(Capabilities.Item.BLOCK, h.absolutePos(planterPos), Direction.NORTH);
        h.assertTrue(north != null, "planter has an item handler on its sides");

        // Without Chaos Seeds the slot takes fertilizer as usual.
        h.assertValueEqual(insert(north, fertSlot, fertRes, BEFORE), BEFORE, "fertilizer in before the seed");
        inv.set(1, ItemResource.of(ChaosCrop.CRUX_ITEM.get()), 1);
        inv.set(0, ItemResource.of(ChaosCrop.seeds()), 1);
        h.assertTrue(ChaosCrop.isSeeds(inv.getResource(0).toStack()), "Chaos Seeds planted");

        // Item handler (hoppers, pipes), every horizontal side.
        for (Direction d : Direction.Plane.HORIZONTAL) {
            ResourceHandler<ItemResource> side = h.getLevel().getCapability(Capabilities.Item.BLOCK, h.absolutePos(planterPos), d);
            if (side == null) continue;
            h.assertValueEqual(insert(side, fertSlot, fertRes, 3), 0, "item handler " + d + " takes no fertilizer");
            for (int i = 0; i < side.size(); i++) h.assertValueEqual(insert(side, i, fertRes, 3), 0, "item handler " + d + " slot " + i);
        }
        // The planter's own insert handler (the Fertilizer Spreader uses it directly) and the inventory check.
        ResourceHandler<ItemResource> spreaderPath = advanced ? ((AdvancedPlanterBlockEntity) be).getInsertHandler() : ((PlanterBlockEntity) be).getInsertHandler();
        h.assertValueEqual(insert(spreaderPath, fertSlot, fertRes, 3), 0, "insert handler takes no fertilizer");
        h.assertFalse(inv.isValid(fertSlot, fertRes), "inventory refuses fertilizer");
        h.assertValueEqual(insert(inv, fertSlot, fertRes, 3), 0, "inventory insert takes none");

        // Screen: slot check, shift-click, click with fertilizer on the cursor.
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "da-test-fert"));
        p.getInventory().setItem(9, new ItemStack(fert, 3)); // menu slot 0
        AbstractContainerMenu menu = advanced ? new AdvancedPlanterMenu(1, p.getInventory(), be) : new BasicPlanterMenu(1, p.getInventory(), be);
        h.assertFalse(menu.getSlot(menuFert).mayPlace(new ItemStack(fert)), "screen slot refuses fertilizer");
        menu.quickMoveStack(p, 0);
        h.assertValueEqual(p.getInventory().getItem(9).getCount(), 3, "shift-click moves no fertilizer");
        menu.setCarried(new ItemStack(fert, 2));
        menu.clicked(menuFert, 0, ContainerInput.PICKUP, p);
        int inSlot = inv.getAmountAsInt(fertSlot), held = menu.getCarried().is(fert) ? menu.getCarried().getCount() : 0;
        h.assertTrue(inSlot <= BEFORE, "click adds no fertilizer (" + inSlot + ")");
        h.assertValueEqual(inSlot + held, BEFORE + 2, "click loses no fertilizer");
        // put back what the click took out (taking out is allowed), straight into the inventory
        if (inSlot < BEFORE) inv.set(fertSlot, fertRes, BEFORE);
        menu.setCarried(ItemStack.EMPTY);
        h.assertValueEqual(inv.getAmountAsInt(fertSlot), BEFORE, "fertilizer back to " + BEFORE);

        // Right-click with fertilizer: refused, nothing used.
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(fert, 3));
        Vec3 hit = Vec3.atCenterOf(h.absolutePos(planterPos));
        InteractionResult r = p.gameMode.useItemOn(p, h.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND,
                new BlockHitResult(hit, Direction.UP, h.absolutePos(planterPos), false));
        h.assertFalse(r.consumesAction(), "right-click with fertilizer refused: " + r);
        h.assertValueEqual(p.getMainHandItem().getCount(), 3, "right-click uses no fertilizer");

        // A full harvest: power the feeder (and the advanced planter), skip to near the end, then check nothing was used.
        OPStorage store = h.getBlockEntity(feederPos, ChaosFeederTile.class).opStorage;
        long op = CropConfig.tuning().opPerTick();
        boolean[] skipped = {false};
        h.onEachTick(() -> {
            ChaosCrop.setOp(store, op * 1000);
            if (advanced) ((AdvancedPlanterBlockEntity) be).receiveEnergy(100_000, false);
            PlanterState s = be.getData(ChaosCrop.PLANTER.get());
            if (!skipped[0] && s.cycleTicks > 0 && s.grown > 0) {
                s.grown = s.cycleTicks - 3;
                skipped[0] = true;
            }
        });
        h.succeedWhen(() -> {
            int essence = 0;
            for (int i = outFirst; i <= outLast; i++) if (inv.getResource(i).is(ChaosCrop.essence())) essence += inv.getAmountAsInt(i);
            h.assertTrue(essence > 0, "harvested");
            h.assertValueEqual(essence, CropConfig.tuning().essencePerHarvest(), "Chaos Essence from one harvest");
            h.assertTrue(inv.getResource(fertSlot).is(fert), "fertilizer still there");
            h.assertValueEqual(inv.getAmountAsInt(fertSlot), BEFORE, "no fertilizer used by the harvest");
        });
    }

    private static int insert(ResourceHandler<ItemResource> handler, int slot, ItemResource res, int amount) {
        try (Transaction tx = Transaction.openRoot()) {
            int n = handler.insert(slot, res, amount, tx);
            tx.commit();
            return n;
        }
    }
}
