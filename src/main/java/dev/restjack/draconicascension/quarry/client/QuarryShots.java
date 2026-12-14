package dev.restjack.draconicascension.quarry.client;

import codechicken.lib.data.MCDataOutput;
import dev.restjack.draconicascension.ManagedBytes;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.quarry.Quarries;
import dev.restjack.draconicascension.quarry.QuarryMath;
import dev.restjack.draconicascension.quarry.QuarryMenu;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.quarry.QuarryMath.State;

/**
 * Dev screen export (see {@link ScreenExport}): the Quarry Controller screen (#511 part 1). Default config numbers; the
 * export has no world, so the depth row counts from Y -64.
 */
public final class QuarryShots {
    private QuarryShots() {}

    private static final BlockPos POS = new BlockPos(-212, 70, 388);

    public static List<Shot> shots() {
        List<Shot> list = new ArrayList<>();
        list.add(new Shot("quarry_idle", () -> idle(QuarryMath.DRAKE), s -> {}));
        list.add(new Shot("quarry_running", () -> running(QuarryMath.DRACONIC, State.RUNNING, 0), s -> {}));
        list.add(new Shot("quarry_output_full", () -> running(QuarryMath.CHAOTIC, State.OUTPUT_FULL, 1_408), s -> {}));
        list.add(new Shot("quarry_not_formed", QuarryShots::notFormed, s -> {}));
        list.add(new Shot("quarry_creative", () -> running(QuarryMath.CREATIVE, State.RUNNING, 0), s -> {}));
        for (String w : new String[]{"settings", "info"})
            list.add(new Shot("quarry_" + w, SidePanel.exportOpen(w, () -> idle(QuarryMath.WYVERN)), s -> {}));
        return list;
    }

    /** Formed, no job: the lane settings (East, 8 chunks, down to Y 0, Turn on), a third of its OP. */
    private static Screen idle(int tier) {
        QuarryTile t = tile(tier);
        t.dir.set((byte) QuarryMath.EAST);
        t.length.set(8);
        t.floor.set(0);
        t.turn.set(tier == QuarryMath.WYVERN);
        ManagedBytes.set(t.state, State.IDLE.ordinal());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() / 3);
        return open(t);
    }

    /** A job running North, 6 chunks long: chunk 5 of 12 (Draconic, 2 wide), layer Y 42. {@code held}: items waiting for room. */
    private static Screen running(int tier, State st, int held) {
        QuarryTile t = tile(tier);
        QuarryMath.Lane lane = new QuarryMath.Lane(QuarryMath.NORTH, QuarryMath.width(QuarryMath.Tuning.DEFAULT, tier), 6, false);
        t.length.set(6);
        t.jobOn.set(true);
        t.running.set(true);
        t.total.set(lane.total());
        t.index.set(4);
        t.layer.set(42);
        t.chunkX.set(-14);
        t.chunkZ.set(21);
        t.mined.set(183_204);
        t.costNow.set(QuarryMath.cost(QuarryMath.Tuning.DEFAULT, tier, 3));
        t.held.set(held);
        ManagedBytes.set(t.state, st.ordinal());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored() * 3 / 5);
        return open(t);
    }

    /** A Drake controller with its casings not all in place: "Not formed". */
    private static Screen notFormed() {
        QuarryTile t = tile(QuarryMath.DRAKE);
        t.formed.set(false);
        ManagedBytes.set(t.state, State.NOT_FORMED.ordinal());
        return open(t);
    }

    private static QuarryTile tile(int tier) {
        QuarryTile t = new QuarryTile(POS, Quarries.CONTROLLERS.get(tier).get().defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        t.formed.set(true);
        return t;
    }

    private static Screen open(QuarryTile tile) {
        Inventory inv = ScreenExport.noPlayerInventory();
        return new QuarryScreen.Screen(new QuarryMenu(0, inv, tile), inv, tile.getBlockState().getBlock().getName());
    }
}
