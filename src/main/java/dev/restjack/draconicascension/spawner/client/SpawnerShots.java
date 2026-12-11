package dev.restjack.draconicascension.spawner.client;

import codechicken.lib.data.MCDataOutput;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.spawner.SoulSpawnerTile;
import dev.restjack.draconicascension.spawner.SoulSpawners;
import dev.restjack.draconicascension.spawner.SpawnerLogic;
import dev.restjack.draconicascension.spawner.SpawnerMenu;
import dev.restjack.draconicascension.spawner.SpawnerUpgrades;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Dev screen export (see {@link ScreenExport}): the Soul Spawner screen (#227). A Wyvern spawner running on zombies
 * (the next spawn 2.5 s away), a Draconic one waiting at its cap, a Chaotic one with no power, and the Settings and
 * Info windows. Default config numbers (no world, so no server config). #314: the card's Mob cap row (the capped one
 * set to 30 by the player, "30 / 30"); the Settings shot shows the cap stepper.
 * <p>
 * #313: every shot now has the Upgrades row (red bars on the slots a tier lacks) and the player inventory; the new
 * {@code soul_spawner_upgrades} shot is a Draconic spawner with Speed, Count and Range cards (faster rates, higher cost).
 */
public final class SpawnerShots {
    private SpawnerShots() {}

    private static final BlockPos POS = new BlockPos(96, 64, -280);
    /** The game time the screen reads while the export runs ({@link ScreenClock}). */
    private static final long NOW = ScreenClock.FIXED_TICKS;

    public static List<Shot> shots() {
        List<Shot> list = new ArrayList<>();
        list.add(new Shot("soul_spawner_running", () -> screen(SpawnerLogic.WYVERN, "minecraft:zombie", 0.55, SpawnerLogic.ST_RUNNING, 50, 0, 14), s -> {}));
        list.add(new Shot("soul_spawner_capped", () -> screen(SpawnerLogic.DRACONIC, "minecraft:cow", 0.8, SpawnerLogic.ST_CAPPED, -1, 30, 30), s -> {}));
        list.add(new Shot("soul_spawner_no_power", () -> screen(SpawnerLogic.CHAOTIC, "minecraft:skeleton", 0, SpawnerLogic.ST_NO_POWER, -1, 0, 3), s -> {}));
        list.add(new Shot("soul_spawner_upgrades", () -> screen(SpawnerLogic.DRACONIC, "minecraft:zombie", 0.7, SpawnerLogic.ST_RUNNING, 22, 0, 9,
                SpawnerUpgrades.Kind.SPEED, SpawnerUpgrades.Kind.COUNT, SpawnerUpgrades.Kind.RANGE), s -> {}));
        for (String w : new String[]{"settings", "info"})
            list.add(new Shot("soul_spawner_" + w, SidePanel.exportOpen(w, () -> screen(SpawnerLogic.WYVERN, "minecraft:zombie", 0.55,
                    SpawnerLogic.ST_RUNNING, 50, 24, 14)), s -> {}));
        return list;
    }

    /** {@code cap}: the player's mob cap (0 = the config's); {@code near}: its mob counted near; {@code cards}: upgrade cards in slot order. */
    private static Screen screen(int t, String mob, double full, int status, int ticksToNext, int cap, int near, SpawnerUpgrades.Kind... cards) {
        var block = SoulSpawners.BLOCK_LIST.get(t).get();
        SoulSpawnerTile tile = new SoulSpawnerTile(POS, block.defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        ItemStack soul = new ItemStack(DEContent.MOB_SOUL.get());
        DEContent.MOB_SOUL.get().setEntity(Identifier.parse(mob), soul);
        tile.setSoul(soul);
        tile.opStorage.modifyEnergyStored(Math.round(tile.opStorage.getMaxOPStored() * full));
        tile.status.set((byte) status);
        tile.nextAt.set(ticksToNext < 0 ? -1L : NOW + ticksToNext);
        for (int i = 0; i < cards.length; i++) tile.upgrades.setStackInSlot(i, new ItemStack(SoulSpawners.card(cards[i])));
        tile.mobCost.set(tile.effect().cost(SpawnerLogic.spawnCost(20F, tile.tuning().opPerHealth()[t])));
        tile.spawned.set(t == SpawnerLogic.WYVERN ? 1_284L : 48_912L);
        tile.capSet.set(cap);
        tile.localCount.set(near);
        Inventory inv = ScreenExport.noPlayerInventory();
        return new SpawnerScreen.Screen(new SpawnerMenu(0, inv, tile), inv, block.getName());
    }
}
