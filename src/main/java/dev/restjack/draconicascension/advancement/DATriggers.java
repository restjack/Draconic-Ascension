package dev.restjack.draconicascension.advancement;

import net.minecraft.advancements.CriterionTrigger;
import net.minecraft.advancements.criterion.PlayerTrigger;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * DA's own advancement triggers (issue #13, #444), for the milestones no vanilla trigger can see. Each is vanilla's
 * {@link PlayerTrigger} (no options beyond the usual {@code player} predicate) under our own id, so a criterion is just
 * {@code {"trigger": "draconicascension:guardian_respawned"}}. The rest of the tree uses vanilla triggers
 * ({@code inventory_changed}, {@code placed_block}); the files are in {@code data/draconicascension/advancement/}.
 */
public final class DATriggers {
    private DATriggers() {}

    private static final DeferredRegister<CriterionTrigger<?>> TRIGGERS = DeferredRegister.create(Registries.TRIGGER_TYPE, MODID);

    /** A Chaos Guardian respawn ritual finished; every player within 128 blocks of the island centre gets it. */
    public static final DeferredHolder<CriterionTrigger<?>, PlayerTrigger> GUARDIAN_RESPAWNED =
            TRIGGERS.register("guardian_respawned", PlayerTrigger::new);
    /** A player broke a fully grown Chaos crop (planter users get the milestone from the essence instead). */
    public static final DeferredHolder<CriterionTrigger<?>, PlayerTrigger> CHAOS_CROP_HARVESTED =
            TRIGGERS.register("chaos_crop_harvested", PlayerTrigger::new);
    /** #444: a player linked two Weave crystals with a Crystal Binder (unlinking does not count). */
    public static final DeferredHolder<CriterionTrigger<?>, PlayerTrigger> WEAVE_LINKED =
            TRIGGERS.register("weave_linked", PlayerTrigger::new);

    public static void register(IEventBus modBus) {
        TRIGGERS.register(modBus);
    }

    /** Fires {@code trigger} for this player; fake players (machines) never earn milestones. */
    public static void fire(DeferredHolder<CriterionTrigger<?>, PlayerTrigger> trigger, ServerPlayer player) {
        if (player == null || player instanceof net.neoforged.neoforge.common.util.FakePlayer) return;
        trigger.get().trigger(player);
    }
}
