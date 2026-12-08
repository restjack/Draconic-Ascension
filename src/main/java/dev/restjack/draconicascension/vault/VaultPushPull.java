package dev.restjack.draconicascension.vault;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * The Push / Pull card's rules (job 19, run 2g), no Minecraft types. Out sides push into the block next to them, In
 * sides pull (Both does both); "Here only" (the default: the vault where it was set up) or "Every vault" on the channel.
 * It needs power: each working vault has its own OP store, filled by a cable or from a Rift channel chosen on the card
 * (the owner, 2026-12-05). The numbers are the Rift Magnet's (config): 256 OP/t for each vault while it moves items plus
 * 200 OP per item, 64 items per side every 10 ticks. Without power it stops and waits.
 */
public final class VaultPushPull {
    private VaultPushPull() {}

    /** Power from a Rift channel, or from a cable. */
    public static final int RIFT = 0, CABLE = 1;
    public static final String[] POWER_NAMES = {"rift", "cable"};

    /**
     * A Push / Pull card's setup.
     *
     * @param everyVault every vault on the channel works, not only {@code here}
     * @param here       the vault it works at in "Here only" ("dimension|x|y|z"; "" until it is set at a vault)
     * @param power      {@link #RIFT} or {@link #CABLE}
     * @param channel    the Rift channel it draws from (null: none chosen)
     */
    public record Setup(boolean everyVault, String here, int power, @Nullable UUID channel) {
        public static final Setup DEFAULT = new Setup(false, "", RIFT, null);

        public Setup {
            here = here == null ? "" : here;
            power = power == CABLE ? CABLE : RIFT;
        }

        public Setup withEveryVault(boolean on, String member) {
            return new Setup(on, on ? here : member, power, channel);
        }

        public Setup withPower(int p) {
            return new Setup(everyVault, here, p, channel);
        }

        public Setup withChannel(@Nullable UUID c) {
            return new Setup(everyVault, here, power, c);
        }

        public Setup withHere(String member) {
            return new Setup(everyVault, member, power, channel);
        }
    }

    /** Does the vault at {@code member} work: every vault, or it is the one set as "here". */
    public static boolean works(Setup s, String member) {
        return s != null && (s.everyVault() || !s.here().isEmpty() && s.here().equals(member));
    }

    /** OP a round's upkeep costs: the per-tick upkeep times the ticks the round covers. */
    public static long roundUpkeep(long perTick, int interval) {
        return Math.max(0, perTick) * Math.max(1, interval);
    }

    /** How many of {@code want} items a round may move with {@code stored} OP: none unless the upkeep is there. */
    public static int affordable(long stored, long upkeep, long perItem, int want) {
        if (want <= 0 || stored < upkeep) return 0;
        if (perItem <= 0) return want;
        return (int) Math.max(0, Math.min(want, (stored - upkeep) / perItem));
    }

    /** What a round costs: nothing when nothing moved (the upkeep is only paid while it moves items). */
    public static long cost(long upkeep, long perItem, int moved) {
        return moved <= 0 ? 0 : upkeep + Math.max(0, perItem) * moved;
    }
}
