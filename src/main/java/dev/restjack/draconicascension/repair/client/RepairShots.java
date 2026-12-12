package dev.restjack.draconicascension.repair.client;

import codechicken.lib.data.MCDataOutput;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.repair.RepairLogic;
import dev.restjack.draconicascension.repair.RepairMenu;
import dev.restjack.draconicascension.repair.RepairStationTile;
import dev.restjack.draconicascension.repair.RepairStations;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.repair.RepairLogic.State;

/**
 * Dev screen export (see {@link ScreenExport}): the Repair Station screen (#421), one shot per tier with a different
 * damaged tool and state each, one with the slot empty, and its Settings and Info windows. Default config numbers.
 */
public final class RepairShots {
    private RepairShots() {}

    private static final BlockPos POS = new BlockPos(120, 64, -340);

    public static List<Shot> shots() {
        List<Shot> list = new ArrayList<>();
        for (int t = 0; t < RepairLogic.TIERS; t++) {
            int tier = t;
            list.add(new Shot("repair_station_" + RepairLogic.TIER_NAMES[t], () -> screen(tier, true), s -> {}));
        }
        list.add(new Shot("repair_station_empty", () -> screen(RepairLogic.WYVERN, false), s -> {}));
        for (String w : new String[]{"settings", "info"})
            list.add(new Shot("repair_station_" + w, SidePanel.exportOpen(w, () -> screen(RepairLogic.CHAOTIC, true)), s -> {}));
        return list;
    }

    /** Wyvern repairing a diamond pickaxe, Draconic waiting for power on netherite, Chaotic done with an elytra. */
    private static Screen screen(int t, boolean item) {
        var block = RepairStations.BLOCK_LIST.get(t).get();
        RepairStationTile tile = new RepairStationTile(POS, block.defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        RepairLogic.Tuning u = tile.tuning();
        if (item) {
            ItemStack s = new ItemStack(t == 0 ? Items.DIAMOND_PICKAXE : t == 1 ? Items.NETHERITE_SWORD : Items.ELYTRA);
            int dmg = t == 2 ? 0 : s.getMaxDamage() * (t == 0 ? 3 : 2) / 5;
            s.setDamageValue(dmg);
            tile.items.setStackInSlot(0, s);
            State st = t == 0 ? State.REPAIRING : t == 1 ? State.NO_POWER : State.DONE;
            tile.state.set((byte) st.ordinal());
            if (dmg > 0) {
                tile.cost.set(RepairLogic.pointCost(u, dmg, s.getMaxDamage(), 0, 0));
                tile.toFinish.set(RepairLogic.fullCost(u, dmg, s.getMaxDamage(), 0, 0));
            }
            if (st == State.REPAIRING) tile.rate.set(RepairLogic.speed(u, t));
            tile.energy.modifyEnergyStored(t == 1 ? 900 : tile.energy.getMaxOPStored() * 3 / 5);
        }
        Inventory inv = ScreenExport.noPlayerInventory();
        return new RepairScreen.Screen(new RepairMenu(0, inv, tile), inv, block.getName());
    }
}
