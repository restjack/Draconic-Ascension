package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;

import static dev.restjack.draconicascension.vault.VaultLogic.TIERS;
import static dev.restjack.draconicascension.vault.VaultLogic.TIER_NAMES;

/**
 * {@code <world>/serverconfig/draconicascension-vault.toml} (a SERVER config, so NeoForge sends the server's numbers to
 * each player). Slots and the stack multiplier per tier, and the data limits. Lowering a number never deletes items:
 * a channel keeps the slots it has, and counts over a lower capacity stay until taken out.
 */
public final class VaultConfig {
    private VaultConfig() {}

    /** The numbers in use. */
    public record Tuning(int[] slots, int[] multiplier, long channelBytes, long itemBytes) {
        public static final Tuning DEFAULT = new Tuning(VaultLogic.DEFAULT_SLOTS.clone(), VaultLogic.DEFAULT_MULTIPLIER.clone(),
                VaultLogic.DEFAULT_CHANNEL_BYTES, VaultLogic.DEFAULT_ITEM_BYTES);

        public int slots(int tier) {
            return slots[VaultLogic.tier(tier)];
        }

        public int multiplier(int tier) {
            return multiplier[VaultLogic.tier(tier)];
        }
    }

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    private static final ModConfigSpec.IntValue[] SLOTS = new ModConfigSpec.IntValue[TIERS], MULT = new ModConfigSpec.IntValue[TIERS];
    private static final ModConfigSpec.IntValue CHANNEL_KB, ITEM_KB;

    static {
        B.comment("Rift Vaults: tiered chests that share an inventory over a channel (scope + 3 colours).",
                "Lowering a number never deletes items: a channel keeps its slots, and counts over a lower capacity stay until taken out.").push("riftVault");
        for (int t = 0; t < TIERS; t++) {
            B.push(TIER_NAMES[t]);
            SLOTS[t] = B.comment("Slots of a channel whose highest vault is this tier (rounded up to whole rows of " + VaultLogic.COLUMNS + ").")
                    .defineInRange("slots", VaultLogic.DEFAULT_SLOTS[t], VaultLogic.COLUMNS, 15 * 40);
            MULT[t] = B.comment("Stack multiplier: a slot holds max stack x this. Items that don't stack (tools) stay at 1 a slot.")
                    .defineInRange("stackMultiplier", VaultLogic.DEFAULT_MULTIPLIER[t], 1, 64);
            B.pop();
        }
        CHANNEL_KB = B.comment("Data limit per channel, KB of item data (names, enchantments, contents of shulker boxes...).",
                        "Keeps the screen's packet well under the game's 2 MB limit. A new kind of item over it is refused.")
                .defineInRange("channelDataKB", (int) (VaultLogic.DEFAULT_CHANNEL_BYTES >> 10), 16, 1536);
        ITEM_KB = B.comment("Data limit per item, KB. A single item bigger than this is refused.")
                .defineInRange("itemDataKB", (int) (VaultLogic.DEFAULT_ITEM_BYTES >> 10), 1, 512);
        B.pop();
    }

    public static final ModConfigSpec SPEC = B.build();

    private static volatile Tuning tuning = Tuning.DEFAULT;

    public static Tuning tuning() {
        return tuning;
    }

    static void onUnload(ModConfigEvent e) {
        if (e.getConfig().getSpec() == SPEC) tuning = Tuning.DEFAULT;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != SPEC) return;
        int[] slots = new int[TIERS], mult = new int[TIERS];
        for (int t = 0; t < TIERS; t++) {
            slots[t] = VaultLogic.rows(SLOTS[t].get()) * VaultLogic.COLUMNS;
            mult[t] = MULT[t].get();
        }
        tuning = new Tuning(slots, mult, (long) CHANNEL_KB.get() << 10, (long) ITEM_KB.get() << 10);
        DraconicAscension.LOG.info("Rift Vault config: slots {} multiplier {} limits {} KB / {} KB", Arrays.toString(slots), Arrays.toString(mult),
                CHANNEL_KB.get(), ITEM_KB.get());
        VaultNetwork.configChanged();
    }
}
