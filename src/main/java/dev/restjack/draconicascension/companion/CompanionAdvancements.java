package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.advancement.DATriggers;
import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.criterion.PlayerTrigger;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jspecify.annotations.Nullable;

import java.util.Set;
import java.util.UUID;

/**
 * The Crystal Companion's advancements (#613 part 6), under DA's tree (the files are
 * {@code data/draconicascension/advancement/companion_*.json}, behind the {@code crystalCompanion} switch): the first
 * companion let out, the first regrowth, each tier, a last stand and a Farmer's harvest. Each is a DA trigger
 * ({@link DATriggers}) fired for the companion's owner when they are online; a companion working while its owner is
 * away earns nothing (the next harvest with them online does).
 */
public final class CompanionAdvancements {
    private CompanionAdvancements() {}

    public static final String PLACED = "placed", REGROWN = "regrown", LAST_STAND = "last_stand", HARVEST = "harvest";

    /** GameTests only: when set, every fire is recorded here as "owner-id key" (the switch is off there, so no advancement loads). */
    public static volatile @Nullable Set<String> testFired;

    /** Fires the milestone {@code key} for the owner {@code owner}, when they are online (never a fake player). */
    public static void fire(MinecraftServer server, @Nullable UUID owner, String key) {
        if (owner == null) return;
        Set<String> rec = testFired;
        if (rec != null) rec.add(owner + " " + key);
        ServerPlayer p = server.getPlayerList().getPlayer(owner);
        DeferredHolder<CriterionTrigger<?>, PlayerTrigger> t = trigger(key);
        if (p != null && t != null) DATriggers.fire(t, p);
    }

    /** A companion of {@code tier} is out or was made for {@code owner}: every tier milestone up to it. */
    public static void tier(MinecraftServer server, @Nullable UUID owner, int tier) {
        for (int t = 1; t <= CompanionRules.clampTier(tier); t++) fire(server, owner, tierKey(t));
    }

    /** The key of the milestone for reaching {@code tier} (1 Wyvern to 3 Chaos). */
    public static String tierKey(int tier) {
        return "tier_" + CompanionRules.tierName(tier);
    }

    private static @Nullable DeferredHolder<CriterionTrigger<?>, PlayerTrigger> trigger(String key) {
        return switch (key) {
            case PLACED -> DATriggers.COMPANION_PLACED;
            case REGROWN -> DATriggers.COMPANION_REGROWN;
            case LAST_STAND -> DATriggers.COMPANION_LAST_STAND;
            case HARVEST -> DATriggers.COMPANION_HARVEST;
            case "tier_wyvern" -> DATriggers.COMPANION_TIER_WYVERN;
            case "tier_draconic" -> DATriggers.COMPANION_TIER_DRACONIC;
            case "tier_chaos" -> DATriggers.COMPANION_TIER_CHAOS;
            default -> null;
        };
    }
}
