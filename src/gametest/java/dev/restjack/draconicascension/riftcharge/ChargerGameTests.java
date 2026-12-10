package dev.restjack.draconicascension.riftcharge;

import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import com.brandon3055.draconicevolution.init.DEContent;
import com.brandon3055.draconicevolution.init.DEModules;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * #108: the Rift Charger's item slots are DE's Energy Transfuser's (four, each Charge or Discharge). An old charger's
 * charge slot and battery slot load into them, nothing lost (copied from {@code MigrationGameTests.removedSlot}).
 */
public final class ChargerGameTests {
    private ChargerGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("rift_charger_old_slots_move", DAGameTests.AIR_5x4x5, 60, ChargerGameTests::oldSlots),
                new DAGameTests.Test("rift_charger_new_slots_stay", DAGameTests.AIR_5x4x5, 40, ChargerGameTests::newSlotsStay),
                new DAGameTests.Test("rift_charger_discharge_slot_fills_buffer", DAGameTests.AIR_5x4x5, 40, ChargerGameTests::dischargeFills),
                new DAGameTests.Test("rift_charger_registry_creative_flag", DAGameTests.AIR_5x4x5, 20, ChargerGameTests::registryCreative),
                new DAGameTests.Test("link_card_names_creative_charger", DAGameTests.AIR_5x4x5, 20, ChargerGameTests::cardCreative));
    }

    private static ChargerTile place(GameTestHelper h, BlockPos pos) {
        h.setBlock(pos, RiftCharge.BLOCK_LIST.get(0).get());
        return h.getBlockEntity(pos, ChargerTile.class);
    }

    /**
     * A save from before #108: three Wyvern capacitors stacked in the old charge slot (0), a Draconic capacitor in the
     * old battery slot (1). The battery goes to the first discharge slot, one capacitor stays, one moves to the free
     * charge slot, the third drops on the block.
     */
    static void oldSlots(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        ChargerTile tile = place(h, pos);
        tile.items.setStackInSlot(ChargeLogic.OLD_CHARGE_SLOT, new ItemStack(DEContent.CAPACITOR_WYVERN.get(), 3));
        tile.items.setStackInSlot(ChargeLogic.OLD_BATTERY_SLOT, new ItemStack(DEContent.CAPACITOR_DRACONIC.get()));
        tile.readExtraNBT(new CompoundTag()); // what an old save reads: no "rc_slots"
        h.succeedWhen(() -> {
            h.assertTrue(tile.items.getStackInSlot(0).is(DEContent.CAPACITOR_WYVERN.get()) && tile.items.getStackInSlot(0).getCount() == 1,
                    "one capacitor stays in slot 1 (Charge)");
            h.assertTrue(tile.items.getStackInSlot(1).is(DEContent.CAPACITOR_WYVERN.get()) && tile.items.getStackInSlot(1).getCount() == 1,
                    "one extra capacitor moves to the free charge slot 2");
            h.assertTrue(tile.items.getStackInSlot(2).is(DEContent.CAPACITOR_DRACONIC.get()), "the battery moves to slot 3 (Discharge)");
            h.assertTrue(tile.mode(2) == ChargeLogic.MODE_DISCHARGE, "slot 3 discharges");
            h.assertTrue(tile.items.getStackInSlot(3).isEmpty(), "slot 4 stays empty");
            int dropped = h.getEntities(EntityType.ITEM).stream().filter(e -> e.getItem().is(DEContent.CAPACITOR_WYVERN.get()))
                    .mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(dropped == 1, "the capacitor that did not fit dropped on the block, got " + dropped);
        });
    }

    /** A charger saved after #108 keeps its items where they are, whatever their mode. */
    static void newSlotsStay(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        ChargerTile tile = place(h, pos);
        tile.items.setStackInSlot(1, new ItemStack(DEContent.CAPACITOR_DRACONIC.get()));
        CompoundTag saved = new CompoundTag();
        tile.writeExtraNBT(saved);
        h.assertTrue(saved.getInt("rc_slots").orElse(0) == ChargeLogic.SLOTS, "a new save marks the four slots");
        tile.readExtraNBT(saved);
        h.runAfterDelay(10, () -> {
            h.assertTrue(tile.items.getStackInSlot(1).is(DEContent.CAPACITOR_DRACONIC.get()), "the item stays in slot 2");
            h.assertTrue(h.getEntities(EntityType.ITEM).isEmpty(), "nothing dropped");
            h.succeed();
        });
    }

    /**
     * A charged DE sword (its power does not come out otherwise) in a discharge slot fills the charger's buffer, as the
     * Transfuser's discharge mode drains DE tools.
     */
    static void dischargeFills(GameTestHelper h) {
        BlockPos pos = new BlockPos(2, 1, 2);
        ChargerTile tile = place(h, pos);
        ItemStack sword = new ItemStack(DEContent.SWORD_DRACONIC.get());
        try (ModuleHost host = DECapabilities.getHost(sword)) {
            ModuleEntity<?> e = DEModules.DRACONIC_ENERGY.get().createEntity();
            e.setPos(0, 0);
            host.addModule(e, new StackModuleContext(sword, null, EquipmentSlot.MAINHAND));
        }
        EnergyUtils.getStorage(sword).modifyEnergyStored(1_000_000);
        long had = EnergyUtils.getEnergyStored(sword);
        h.assertTrue(had > 0, "the test sword holds power");
        h.assertTrue(tile.mode(3) == ChargeLogic.MODE_DISCHARGE, "a new charger's slot 4 discharges");
        tile.items.setStackInSlot(3, sword);
        h.succeedWhen(() -> {
            h.assertTrue(tile.opStorage.getOPStored() > 0, "the buffer filled from the discharge slot");
            h.assertTrue(EnergyUtils.getEnergyStored(tile.items.getStackInSlot(3)) < had, "the sword lost that power");
        });
    }

    /**
     * #193: the charging page's saved charger list keeps the Creative flag (so an offline Creative charger is named
     * Creative), and an entry saved before the flag still loads, as not Creative.
     */
    static void registryCreative(GameTestHelper h) {
        CompoundTag old = new CompoundTag();
        old.putString("at", "minecraft:overworld|0");
        old.store("owner", net.minecraft.core.UUIDUtil.CODEC, new java.util.UUID(0, 1));
        old.putInt("tier", 3);
        ChargerRegistry.Entry e = ChargerRegistry.Entry.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, old).getOrThrow();
        h.assertTrue(e.tier() == 3 && !e.creative(), "an old entry loads as a Chaotic charger");
        ChargerRegistry.Entry c = new ChargerRegistry.Entry("minecraft:overworld|0", new java.util.UUID(0, 1), "", "", 3, false, true, 0, true);
        var tag = ChargerRegistry.Entry.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, c).getOrThrow();
        h.assertTrue(ChargerRegistry.Entry.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow().creative(), "the Creative flag is saved");
        h.succeed();
    }

    /** #215: a Link Card paired at a Creative Rift Charger names it Creative; a card from before #215 reads as not Creative. */
    static void cardCreative(GameTestHelper h) {
        CompoundTag old = new CompoundTag();
        old.store("owner", net.minecraft.core.UUIDUtil.CODEC, new java.util.UUID(0, 1));
        old.putString("name", "x");
        old.putLong("code", 7);
        old.putInt("generation", 0);
        old.putString("at", "minecraft:overworld|0");
        old.putInt("tier", 3);
        LinkCard.Data d = LinkCard.Data.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, old).getOrThrow();
        h.assertTrue(!d.creative(), "an old card reads as not Creative");
        h.assertTrue(key(LinkCard.where(d)).equals("block.draconicascension.chaotic_rift_charger"), "an old card names the Chaotic charger");
        LinkCard.Data c = d.pairedAt("minecraft:overworld|0", 3, true);
        h.assertTrue(key(LinkCard.where(c)).equals("block.draconicascension.creative_rift_charger"), "paired at a Creative charger: Creative");
        var tag = LinkCard.Data.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, c).getOrThrow();
        h.assertTrue(LinkCard.Data.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, tag).getOrThrow().creative(), "the flag is saved");
        var buf = io.netty.buffer.Unpooled.buffer();
        LinkCard.Data.STREAM_CODEC.encode(buf, c);
        h.assertTrue(LinkCard.Data.STREAM_CODEC.decode(buf).equals(c), "the flag goes over the network");
        h.succeed();
    }

    /** The charger name inside the "where" line. */
    private static String key(net.minecraft.network.chat.Component where) {
        Object[] args = ((net.minecraft.network.chat.contents.TranslatableContents) where.getContents()).getArgs();
        return ((net.minecraft.network.chat.contents.TranslatableContents) ((net.minecraft.network.chat.Component) args[args.length - 1]).getContents()).getKey();
    }
}
