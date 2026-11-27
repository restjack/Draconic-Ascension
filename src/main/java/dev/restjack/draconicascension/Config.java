package dev.restjack.draconicascension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Map;
import java.util.function.BooleanSupplier;

/** config/draconicascension-common.toml, plus the recipe condition {"type": "draconicascension:config", "key": "..."}. */
public final class Config {
    private Config() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();
    public static final ModConfigSpec.BooleanValue CRUSHER_ORE_RECIPES = B
            .comment("Draconium ore recipes for other mods' crushers (Ender IO, Energized Power, FTB IC, LTXI, Oritech).")
            .define("crusherOreRecipes", true);
    public static final ModConfigSpec SPEC = B.build();

    private static final Map<String, BooleanSupplier> SWITCHES = Map.of("crusherOreRecipes", CRUSHER_ORE_RECIPES::getAsBoolean);

    public record Condition(String key) implements ICondition {
        public static final MapCodec<Condition> CODEC = RecordCodecBuilder.mapCodec(b ->
                b.group(Codec.STRING.fieldOf("key").forGetter(Condition::key)).apply(b, Condition::new));

        @Override
        public boolean test(IContext context) {
            BooleanSupplier s = SWITCHES.get(key);
            return s == null || s.getAsBoolean();
        }

        @Override
        public MapCodec<? extends ICondition> codec() { return CODEC; }
    }

    private static final DeferredRegister<MapCodec<? extends ICondition>> CONDITIONS =
            DeferredRegister.create(NeoForgeRegistries.Keys.CONDITION_CODECS, DraconicAscension.MODID);

    static {
        CONDITIONS.register("config", () -> Condition.CODEC);
    }

    static void register(IEventBus modBus) { CONDITIONS.register(modBus); }
}
