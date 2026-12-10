package dev.restjack.draconicascension.nexus.client;

import codechicken.lib.data.MCDataOutput;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.nexus.Nexus;
import dev.restjack.draconicascension.nexus.NexusLogic;
import dev.restjack.draconicascension.nexus.NexusMenu;
import dev.restjack.draconicascension.nexus.NexusTile;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Dev screen export (see {@link ScreenExport}) for the Chaotic Rift Nexus (#12): linked with a team, paused for want of
 * power, standing by, and the Settings and Info windows. No world: sample numbers set by hand.
 */
public final class NexusShots {
    private NexusShots() {}

    private static final BlockPos POS = new BlockPos(116, 64, -336);

    public static List<Shot> shots() {
        List<Shot> list = new ArrayList<>();
        list.add(new Shot("rift_nexus_linked", () -> screen(NexusLogic.LINKED, 0.72, "Builders"), s -> {}));
        list.add(new Shot("rift_nexus_no_power", () -> screen(NexusLogic.NO_POWER, 0.004, ""), s -> {}));
        list.add(new Shot("rift_nexus_standby", () -> screen(NexusLogic.STANDBY, 0.5, ""), s -> {}));
        list.add(new Shot("rift_nexus_settings", SidePanel.exportOpen("settings", () -> screen(NexusLogic.LINKED, 0.72, "Builders")), s -> {}));
        list.add(new Shot("rift_nexus_info", SidePanel.exportOpen("info", () -> screen(NexusLogic.LINKED, 0.72, "Builders")), s -> {}));
        return list;
    }

    private static Screen screen(int state, double full, String team) {
        NexusTile tile = new NexusTile(POS, Nexus.BLOCK.get().defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        tile.opStorage.modifyEnergyStored(Math.round(tile.opStorage.getMaxOPStored() * full));
        tile.ownerForTest(UUID.nameUUIDFromBytes("Player".getBytes()), "Player");
        tile.teamName.set(team);
        tile.state.set((byte) state);
        tile.powerChannels.set(state == NexusLogic.LINKED ? 6 : 2);
        tile.vaultChannels.set(state == NexusLogic.LINKED ? 4 : 1);
        tile.tankChannels.set(state == NexusLogic.LINKED ? 3 : 0);
        Inventory inv = ScreenExport.noPlayerInventory();
        return new NexusScreen.Screen(new NexusMenu(0, inv, tile), inv, Nexus.BLOCK.get().getName());
    }
}
