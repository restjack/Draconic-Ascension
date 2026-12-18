package dev.restjack.draconicascension.chrono.client;

import codechicken.lib.data.MCDataOutput;
import dev.restjack.draconicascension.chrono.ChronoLogic;
import dev.restjack.draconicascension.chrono.ChronoMenu;
import dev.restjack.draconicascension.chrono.ChronoTile;
import dev.restjack.draconicascension.chrono.Chronos;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Dev screen export (see {@link ScreenExport}) for the Chrono Crystal (#512): a Chaotic one speeding up a furnace row
 * and a wheat field, a Wyvern one short of power, an idle Drake one, the Creative one, and the Settings and Info
 * windows. No world: sample numbers set by hand.
 */
public final class ChronoShots {
    private ChronoShots() {}

    private static final BlockPos POS = new BlockPos(116, 64, -336);

    public static List<Shot> shots() {
        List<Shot> list = new ArrayList<>();
        list.add(new Shot("chrono_running", () -> screen(3, ChronoLogic.RUNNING, 0.6, 12, 40), s -> {}));
        list.add(new Shot("chrono_no_power", () -> screen(1, ChronoLogic.NO_POWER, 0.0, 6, 0), s -> {}));
        list.add(new Shot("chrono_idle", () -> screen(0, ChronoLogic.IDLE, 0.3, 0, 0), s -> {}));
        list.add(new Shot("chrono_creative", () -> screen(4, ChronoLogic.RUNNING, 0, 20, 64), s -> {}));
        list.add(new Shot("chrono_settings", SidePanel.exportOpen("settings", () -> screen(3, ChronoLogic.RUNNING, 0.6, 12, 40)), s -> {}));
        list.add(new Shot("chrono_info", SidePanel.exportOpen("info", () -> screen(3, ChronoLogic.RUNNING, 0.6, 12, 40)), s -> {}));
        return list;
    }

    /** #559: sample list rows: the furnaces (the last one Off at the slower setting shown), a smoker at 2x, the wheat. */
    private static net.minecraft.nbt.CompoundTag rows(int machines, int growth) {
        net.minecraft.nbt.ListTag l = new net.minecraft.nbt.ListTag();
        for (int i = 0; i < Math.min(machines, 4); i++) l.add(row(0, POS.offset(i - 2, 0, 1).asLong(), "minecraft:furnace", 0, 1, 1));
        if (machines > 4) l.add(row(0, POS.offset(2, 0, 1).asLong(), "minecraft:smoker", 2, 1, 1));
        if (machines > 5) l.add(row(0, POS.offset(3, 0, 1).asLong(), "minecraft:blast_furnace", ChronoLogic.SPEED_OFF, 1, 0));
        if (growth > 0) l.add(row(1, 0, "minecraft:wheat", 0, growth, growth));
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.put("l", l);
        t.putInt("more", Math.max(0, machines - 6));
        return t;
    }

    private static net.minecraft.nbt.CompoundTag row(int kind, long pos, String block, int setting, int found, int running) {
        net.minecraft.nbt.CompoundTag t = new net.minecraft.nbt.CompoundTag();
        t.putByte("k", (byte) kind);
        if (kind == 0) t.putLong("p", pos);
        t.putString("b", block);
        t.putInt("s", setting);
        t.putBoolean("t", false);
        t.putInt("n", found);
        t.putInt("r", running);
        t.putBoolean("w", false);
        return t;
    }

    private static Screen screen(int tier, int state, double full, int machines, int growth) {
        var block = Chronos.block(tier);
        ChronoTile tile = new ChronoTile(POS, block.defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        tile.opStorage.modifyEnergyStored(Math.round(tile.opStorage.getMaxOPStored() * full));
        tile.ownerForTest(UUID.nameUUIDFromBytes("Player".getBytes()), "Player");
        tile.state.set((byte) state);
        tile.multiplierNow.set((byte) tile.multiplier());
        tile.machines.set(machines);
        tile.growing.set(growth);
        tile.costNow.set(tile.creative() ? 0 : ChronoLogic.cost(tile.tuning().baseCost(), tile.multiplier(), machines + growth));
        if (growth == 0 && machines > 0) tile.mode.set((byte) ChronoLogic.MODE_MACHINES);
        tile.rows.set(rows(machines, growth)); // #559: the list
        Inventory inv = ScreenExport.noPlayerInventory();
        return new ChronoScreen.Screen(new ChronoMenu(0, inv, tile), inv, block.getName());
    }
}
