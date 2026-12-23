package dev.restjack.draconicascension.companion;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Crystal Companion's own sound events (#613 polish). Each one points at a vanilla amethyst sound in sounds.json,
 * with its own volume and pitch there; no sound files. The names are {@link CompanionRules#SOUND_NAMES}.
 */
public final class CompanionSounds {
    private CompanionSounds() {}

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent>
            AMBIENT = sound("entity.crystal_companion.ambient"),
            HURT = sound("entity.crystal_companion.hurt"),
            DEATH = sound("entity.crystal_companion.death"),
            SHATTER = sound("entity.crystal_companion.shatter"),
            STEP = sound("entity.crystal_companion.step"),
            PLACE = sound("entity.crystal_companion.place"),
            PICK_UP = sound("entity.crystal_companion.pick_up"),
            EAT = sound("entity.crystal_companion.eat"),
            ROLE = sound("entity.crystal_companion.role"),
            ARRIVE = sound("entity.crystal_companion.arrive"),
            LAST_STAND = sound("entity.crystal_companion.last_stand"),
            FARM = sound("entity.crystal_companion.farm"),
            COLLECT = sound("entity.crystal_companion.collect"),
            WHISTLE = sound("item.companion_whistle.use"),
            SEED = sound("item.companion_core.seed"),
            CHARGER_INSERT = sound("block.companion_charger.insert"),
            CHARGER_REMOVE = sound("block.companion_charger.remove"),
            CHARGER_UPGRADE = sound("block.companion_charger.upgrade"),
            CHARGER_REGROWN = sound("block.companion_charger.regrown"),
            CHARGER_UPGRADED = sound("block.companion_charger.upgraded");

    private static DeferredHolder<SoundEvent, SoundEvent> sound(String name) {
        return SOUNDS.register(name, SoundEvent::createVariableRangeEvent);
    }

    static void register(IEventBus modBus) {
        SOUNDS.register(modBus);
    }
}
