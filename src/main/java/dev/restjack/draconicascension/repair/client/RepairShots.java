package dev.restjack.draconicascension.repair.client;

import codechicken.lib.data.MCDataOutput;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.repair.RepairLogic;
import dev.restjack.draconicascension.repair.RepairMenu;
import dev.restjack.draconicascension.repair.RepairStationTile;
import dev.restjack.draconicascension.repair.RepairStations;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SidesPopup;
import dev.restjack.draconicascension.MachineSides;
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
 * #436: the output slot (Chaotic: the finished elytra waits there), a refused item passed on, and the Sides window.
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
        list.add(new Shot("repair_station_passed", RepairShots::passed, s -> {}));
        list.add(new Shot("repair_station_sides", SidesPopup.exportOpen(() -> screen(RepairLogic.DRACONIC, true)), s -> {}));
        for (String w : new String[]{"settings", "info"})
            list.add(new Shot("repair_station_" + w, SidePanel.exportOpen(w, () -> screen(RepairLogic.CHAOTIC, true)), s -> {}));
        return list;
    }

    /**
     * #602: Drake repairing an iron pickaxe; Wyvern repairing a diamond pickaxe, Draconic waiting for power on netherite
     * (some sides set, for the Sides button and window), Chaotic done with an elytra (#436: waiting in the output, the
     * input free).
     */
    private static Screen screen(int t, boolean item) {
        RepairStationTile tile = tile(t);
        RepairLogic.Tuning u = tile.tuning();
        if (item) {
            boolean drake = t == RepairLogic.DRAKE, wyvern = t == RepairLogic.WYVERN, draconic = t == RepairLogic.DRACONIC;
            boolean chaotic = t == RepairLogic.CHAOTIC;
            ItemStack s = new ItemStack(drake ? Items.IRON_PICKAXE : wyvern ? Items.DIAMOND_PICKAXE : draconic ? Items.NETHERITE_SWORD : Items.ELYTRA);
            int dmg = chaotic ? 0 : s.getMaxDamage() * (draconic ? 2 : 3) / 5;
            s.setDamageValue(dmg);
            State st = draconic ? State.NO_POWER : chaotic ? State.EMPTY : State.REPAIRING;
            if (chaotic) {
                tile.items.setStackInSlot(RepairStationTile.SLOT_OUT, s);
                tile.outState.set((byte) State.DONE.ordinal());
            } else tile.items.setStackInSlot(RepairStationTile.SLOT_IN, s);
            if (draconic) {
                int sides = MachineSides.with(MachineSides.ALL_BOTH, 1, MachineSides.IN); // top In
                sides = MachineSides.with(sides, 0, MachineSides.OUT); // bottom Out
                tile.sides.set(MachineSides.with(sides, 2, MachineSides.OFF)); // north Off
            }
            tile.state.set((byte) st.ordinal());
            if (dmg > 0) {
                tile.cost.set(RepairLogic.pointCost(u, t, dmg, s.getMaxDamage(), 0, 0));
                tile.toFinish.set(RepairLogic.fullCost(u, t, dmg, s.getMaxDamage(), 0, 0));
            }
            if (st == State.REPAIRING) tile.rate.set(RepairLogic.speed(u, t));
            tile.energy.modifyEnergyStored(draconic ? 900 : tile.energy.getMaxOPStored() * 3 / 5);
        }
        return open(tile);
    }

    /** #436: a Wyvern station that passed a netherite pickaxe on (needs a higher tier), the input free. */
    private static Screen passed() {
        RepairStationTile tile = tile(RepairLogic.WYVERN);
        ItemStack s = new ItemStack(Items.NETHERITE_PICKAXE);
        s.setDamageValue(s.getMaxDamage() / 3);
        tile.items.setStackInSlot(RepairStationTile.SLOT_OUT, s);
        tile.outState.set((byte) State.TOO_HARD.ordinal());
        tile.energy.modifyEnergyStored(tile.energy.getMaxOPStored() / 2);
        return open(tile);
    }

    private static RepairStationTile tile(int t) {
        return new RepairStationTile(POS, RepairStations.BLOCK_LIST.get(t).get().defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
    }

    private static Screen open(RepairStationTile tile) {
        Inventory inv = ScreenExport.noPlayerInventory();
        return new RepairScreen.Screen(new RepairMenu(0, inv, tile), inv, tile.getBlockState().getBlock().getName());
    }
}
