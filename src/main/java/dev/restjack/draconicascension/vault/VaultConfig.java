package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import dev.restjack.draconicascension.DraconicAscension;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.Arrays;

import static dev.restjack.draconicascension.vault.VaultLogic.TIERS;
import static dev.restjack.draconicascension.vault.VaultLogic.TIER_NAMES;

/**
 * {@code config/draconicascension-server.toml} (a SERVER config, so NeoForge sends the server's numbers to each player).
 * Slots and card slots per tier, the stack cards' multipliers, the Push / Pull card's power, the Compacting card's pace,
 * the Void card's tray, and the data limits. Lowering a number never deletes items: a channel keeps the slots it has,
 * and counts over a lower capacity stay until taken out. The two OP stores (pushPull.store, terminalStore) wait for a
 * world restart (#77).
 * <p>
 * Run 2g: the per-tier {@code stackMultiplier} is gone (upgrade cards replace it); an old file's entry is ignored.
 */
public final class VaultConfig {
    private VaultConfig() {}

    /** The numbers in use. */
    public record Tuning(int[] slots, int[] cardSlots, int[] stackCard, long channelBytes, long itemBytes, PushPull push, int compactTicks,
                         int traySeconds) {
        public static final Tuning DEFAULT = new Tuning(VaultLogic.DEFAULT_SLOTS.clone(), VaultLogic.DEFAULT_CARD_SLOTS.clone(),
                VaultLogic.DEFAULT_STACK_CARD.clone(), VaultLogic.DEFAULT_CHANNEL_BYTES, VaultLogic.DEFAULT_ITEM_BYTES, PushPull.DEFAULT,
                VaultCompacting.DEFAULT_TICKS, VaultVoid.DEFAULT_TRAY_SECONDS);

        public int slots(int tier) {
            return slots[VaultLogic.tier(tier)];
        }

        public int cardSlots(int tier) {
            return Math.max(0, Math.min(VaultLogic.MAX_CARDS, cardSlots[VaultLogic.tier(tier)]));
        }

        /** Stacks per slot with the stack card of {@code tier}. */
        public int stackCard(int tier) {
            return stackCard[VaultLogic.tier(tier)];
        }
    }

    /**
     * The Push / Pull card's power (the owner, 2026-12-05, the Rift Magnet's numbers): upkeep per working vault while it moves
     * items, OP per item, items per side each round, ticks between rounds, and each vault's own OP store.
     */
    public record PushPull(long upkeep, long perItem, int perSide, int interval, long store) {
        public static final PushPull DEFAULT = new PushPull(256, 200, 64, 10, 1_000_000);
    }

    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER;
    private static final ModConfigSpec.IntValue[] SLOTS = new ModConfigSpec.IntValue[TIERS], CARDS = new ModConfigSpec.IntValue[TIERS],
            STACK = new ModConfigSpec.IntValue[TIERS];
    private static final ModConfigSpec.IntValue CHANNEL_KB, ITEM_KB, PP_PER_SIDE, PP_INTERVAL, COMPACT_TICKS, TRAY_SECONDS;
    private static final ModConfigSpec.LongValue PP_UPKEEP, PP_PER_ITEM, PP_STORE;
    // part 2: the Vault Tablet and Vault Terminal
    private static final ModConfigSpec.IntValue[] R_PAIRS = new ModConfigSpec.IntValue[TIERS], R_REACH = new ModConfigSpec.IntValue[TIERS];
    private static final ModConfigSpec.LongValue[] R_CAP = new ModConfigSpec.LongValue[TIERS];
    private static final ModConfigSpec.LongValue R_COST, T_USE, T_STORE;
    private static final ModConfigSpec.IntValue R_CROSS;

    static {
        B.comment("Rift Vault: tiered chests that share an inventory over a channel (scope + 3 colours + tier).",
                "Lowering a number never deletes items: a channel keeps its slots, and counts over a lower capacity stay until taken out.", ConfigFiles.LIVE).push("riftVault");
        for (int t = 0; t < TIERS; t++) {
            B.push(TIER_NAMES[t]);
            SLOTS[t] = B.comment("Slots of a channel of this tier (rounded up to whole rows of " + VaultLogic.COLUMNS + "). A double vault has twice as many.",
                            "A raise reaches placed channels at once (reopen the screen); a channel never loses slots.")
                    .defineInRange("slots", VaultLogic.DEFAULT_SLOTS[t], VaultLogic.COLUMNS, 15 * 40);
            CARDS[t] = B.comment("Upgrade card slots of a channel of this tier. Without a stack card a slot holds one stack.")
                    .defineInRange("cardSlots", VaultLogic.DEFAULT_CARD_SLOTS[t], 0, VaultLogic.MAX_CARDS);
            STACK[t] = B.comment("Stacks per slot with this tier's Stack card. Items that don't stack (tools) stay at 1 a slot.")
                    .defineInRange("stackCard", VaultLogic.DEFAULT_STACK_CARD[t], 1, 1 << 16);
            B.pop();
        }
        CHANNEL_KB = B.comment("Data limit per channel, KB of item data (names, enchantments, contents of shulker boxes...).",
                        "Keeps the screen's packet well under the game's 2 MB limit. A new kind of item over it is refused.")
                .defineInRange("channelDataKB", (int) (VaultLogic.DEFAULT_CHANNEL_BYTES >> 10), 16, 1536);
        ITEM_KB = B.comment("Data limit per item, KB. A single item bigger than this is refused.")
                .defineInRange("itemDataKB", (int) (VaultLogic.DEFAULT_ITEM_BYTES >> 10), 1, 512);
        B.comment("Push / Pull Card: Out sides push into the block next to them, In sides pull. Each working vault pays its own power.").push("pushPull");
        PushPull d = PushPull.DEFAULT;
        PP_UPKEEP = B.comment("OP per tick for each vault while it moves items.").defineInRange("upkeep", d.upkeep(), 0L, 1_000_000L);
        PP_PER_ITEM = B.comment("OP per item moved.").defineInRange("perItem", d.perItem(), 0L, 1_000_000L);
        PP_PER_SIDE = B.comment("Items per side each round.").defineInRange("itemsPerSide", d.perSide(), 1, 4096);
        PP_INTERVAL = B.comment("Ticks between rounds.").defineInRange("interval", d.interval(), 1, 1200);
        PP_STORE = B.comment("Each vault's own OP store (filled by a cable or from a Rift channel).", ConfigFiles.WORLD_RESTART).worldRestart().defineInRange("store", d.store(), 1000L, 1_000_000_000L);
        B.pop();
        COMPACT_TICKS = B.comment("Compacting Card: ticks between rounds (each round turns 9 ingots or gems into a block where it can).")
                .defineInRange("compactingInterval", VaultCompacting.DEFAULT_TICKS, 1, 12000);
        TRAY_SECONDS = B.comment("Void Card: seconds a destroyed item stays in the Recently destroyed tray (never saved).")
                .defineInRange("voidTraySeconds", VaultVoid.DEFAULT_TRAY_SECONDS, 0, 3600);
        B.comment("Vault Tablet (opens paired vaults from afar) and Vault Terminal (a wall block that lists your and your team's channels).").push("remote");
        for (int t = 0; t < TIERS; t++) {
            B.push(TIER_NAMES[t] + "Tablet");
            R_PAIRS[t] = B.comment("Vault channels this tablet can pair.").defineInRange("pairs", RiftTabletLogic.DEFAULT_PAIRS[t], 1, 1000);
            R_CAP[t] = B.comment("OP the tablet holds.").defineInRange("capacity", RiftTabletLogic.DEFAULT_CAPACITY[t], 1L, Long.MAX_VALUE / 4);
            R_REACH[t] = B.comment("Blocks to the nearest vault of the channel. -1 = the whole dimension, -2 = any dimension.")
                    .defineInRange("reach", RiftTabletLogic.DEFAULT_REACH[t], -2, 1_000_000);
            B.pop();
        }
        R_COST = B.comment("OP per remote open from a tablet.").defineInRange("openCost", RiftTabletLogic.DEFAULT_OPEN_COST, 0L, 1_000_000_000L);
        R_CROSS = B.comment("Cost multiplier for opening a vault in another dimension.").defineInRange("crossDimensionMultiplier", RiftTabletLogic.DEFAULT_CROSS_DIM_MULTIPLIER, 1, 1000);
        T_USE = B.comment("Vault Terminal: OP per tick for each screen it has open.").defineInRange("terminalUse", RiftTabletLogic.DEFAULT_TERMINAL_USE, 0L, 1_000_000L);
        T_STORE = B.comment("Vault Terminal: its own OP store (filled by a cable).", ConfigFiles.WORLD_RESTART).worldRestart().defineInRange("terminalStore", RiftTabletLogic.DEFAULT_TERMINAL_STORE, 1000L, 1_000_000_000L);
        B.pop();
        B.pop();
    }


    private static volatile Tuning tuning = Tuning.DEFAULT;

    public static Tuning tuning() {
        return tuning;
    }

    private static volatile RiftTabletLogic.Tuning remote = RiftTabletLogic.Tuning.DEFAULT;

    /** The Vault Tablet's and Vault Terminal's numbers (part 2). */
    public static RiftTabletLogic.Tuning remote() {
        return remote;
    }

    static void onUnload(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.SERVER) return;
        tuning = Tuning.DEFAULT;
        remote = RiftTabletLogic.Tuning.DEFAULT;
    }

    static void onConfig(ModConfigEvent e) {
        if (e.getConfig().getSpec() != ConfigFiles.SERVER) return;
        int[] slots = new int[TIERS], cards = new int[TIERS], stack = new int[TIERS];
        for (int t = 0; t < TIERS; t++) {
            slots[t] = VaultLogic.rows(SLOTS[t].get()) * VaultLogic.COLUMNS;
            cards[t] = CARDS[t].get();
            stack[t] = STACK[t].get();
        }
        PushPull pp = new PushPull(PP_UPKEEP.get(), PP_PER_ITEM.get(), PP_PER_SIDE.get(), PP_INTERVAL.get(), PP_STORE.get());
        tuning = new Tuning(slots, cards, stack, (long) CHANNEL_KB.get() << 10, (long) ITEM_KB.get() << 10, pp, COMPACT_TICKS.get(), TRAY_SECONDS.get());
        int[] pairs = new int[TIERS], reach = new int[TIERS];
        long[] cap = new long[TIERS];
        for (int t = 0; t < TIERS; t++) {
            pairs[t] = R_PAIRS[t].get();
            reach[t] = R_REACH[t].get();
            cap[t] = R_CAP[t].get();
        }
        remote = new RiftTabletLogic.Tuning(pairs, cap, reach, R_COST.get(), R_CROSS.get(), T_USE.get(), T_STORE.get());
        DraconicAscension.LOG.info("Rift Vault config: slots {} card slots {} stack cards {} limits {} KB / {} KB", Arrays.toString(slots),
                Arrays.toString(cards), Arrays.toString(stack), CHANNEL_KB.get(), ITEM_KB.get());
        VaultNetwork.configChanged();
    }
}
