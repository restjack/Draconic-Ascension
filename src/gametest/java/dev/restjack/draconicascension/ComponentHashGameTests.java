package dev.restjack.draconicascension;

import com.google.common.hash.HashCode;
import dev.restjack.draconicascension.laserdrill.LaserDrillLink;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.laserdrill.LaserDrillTank;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.riftcharge.LinkCard;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.HashedPatchMap;
import net.minecraft.network.HashedStack;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.HashOps;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #501: every DA data component survives a client container click. On 26.1 the client hashes the slot and carried
 * stacks of every click ({@code HashedStack.create} in {@code MultiPlayerGameMode.handleContainerInput}) with each
 * component's saved codec, through {@code RegistryOps} over {@link HashOps#CRC32C_INSTANCE}; a component without a saved
 * codec throws, and the click fails (the Shield Gauntlet's {@code shield_mode} did). {@link #clickHash} builds the same
 * hash generator as the client's {@code ClientPacketListener} (both classes are common code, so it runs on the server).
 * <p>
 * The test puts a sample of each registered {@code draconicascension:} component on a stack and hashes it. A new
 * component needs a sample in {@link #samples}: the test names any without one.
 */
public final class ComponentHashGameTests {
    private ComponentHashGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("components_hash_like_a_click", DAGameTests.AIR_5x4x5, 20, ComponentHashGameTests::everyComponent));
    }

    /** The client's click hash generator ({@code ClientPacketListener.decoratedHashOpsGenerator}), for this level's registries. */
    public static HashedPatchMap.HashGenerator generator(GameTestHelper h) {
        RegistryOps<HashCode> ops = h.getLevel().registryAccess().createSerializationContext(HashOps.CRC32C_INSTANCE);
        return component -> component.encodeValue(ops)
                .getOrThrow(msg -> new IllegalArgumentException("Failed to hash " + component + ": " + msg))
                .asInt();
    }

    /** Hashes {@code stack} as a client container click does; throws where the client would. */
    public static HashedStack clickHash(GameTestHelper h, ItemStack stack) {
        return HashedStack.create(stack, generator(h));
    }

    /** A sample value for each DA component, by id. */
    static Map<String, Object> samples() {
        CustomData data;
        {
            CompoundTag tag = new CompoundTag();
            tag.putInt("n", 1);
            tag.putString("s", "x");
            data = CustomData.of(tag);
        }
        UUID id = new UUID(1, 2);
        Map<String, Object> m = new HashMap<>();
        for (String s : List.of("weave_card", "weave_thread_clip", "weave_design", "weave_designs", "weave_logic", "field_crystal_settings", // #670: weave_logic
                "rift_charger_settings", "rift_nexus_data", "rift_vault_data", "rift_vault_card", "celestial_data", "rift_settings",
                "compact_generator_data", "soul_spawner_data", "compact_core_data", "rift_magnet_data", "mob_grinder_data",
                "sensor_data", "dislocator_pedestal_data", "rift_tank_data", "rift_tank_card", "solar_crystal_settings",
                "ward_settings", "enchanter_data", "chaos_crop_data", "crystal_catalyst_settings",
                "quarry_data", "quarry_marker", "quarry_module_link", "quarry_remote", // #511
                "chrono_crystal_settings")) // #512
            m.put(s, data);
        m.put("weave_binder", GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 64, -2)));
        m.put("laser_drill_settings", LaserDrillMath.Settings.DEFAULT);
        m.put("laser_drill_link", new LaserDrillLink.Link("minecraft:overworld", BlockPos.asLong(1, 64, -2), "vault", "name"));
        m.put("laser_drill_tank", new LaserDrillTank.TankLink("key", "minecraft:overworld", BlockPos.asLong(1, 64, -2), "name"));
        m.put("laser_drill_filter", LaserFilter.Filter.DEFAULT);
        m.put("laser_drill_off", List.of("minecraft:stone"));
        m.put("laser_drill_restore", LaserRestore.Settings.DEFAULT);
        m.put("laser_drill_restore_store", new LaserRestore.Store(Map.of("minecraft:dirt", 3)));
        m.put("laser_drill_restore_area", LaserRestore.Area.start("minecraft:overworld", new LaserRestore.Corner(0, 60, 0),
                new LaserRestore.Corner(20, 70, 20), 7));
        m.put("lance_op", 1_000L);
        m.put("shield_op", 1_000L);
        m.put("shield_mode", 9); // standby, planted
        m.put("shield_reflect", true);
        m.put("shield_friends", 3);
        m.put("shield_options", new dev.restjack.draconicascension.shield.ShieldOptions(false, 4, false, false, 2, false, false)); // #506, #509
        m.put("chrono_burst", new dev.restjack.draconicascension.chrono.ChronoBurstData(1_200L, 1_800L)); // #513
        m.put("crystal_companion", new dev.restjack.draconicascension.companion.CompanionData(new java.util.UUID(1, 2), 0, 12.5F, "Shardy",
                java.util.Optional.of(new java.util.UUID(3, 4)), "Owner", dev.restjack.draconicascension.companion.CompanionRules.Role.GUARD)); // #613
        m.put("tablet_id", id);
        m.put("tablet_op", 1_000L);
        m.put("rift_card", new LinkCard.Data(id, "name", 42L, 1, "at", 2, false));
        m.put("rift_colour", 5);
        m.put("rift_tablet_id", id);
        m.put("repair_worn", 12);
        return m;
    }

    @SuppressWarnings("unchecked")
    static void everyComponent(GameTestHelper h) {
        Map<String, Object> samples = samples();
        HashedPatchMap.HashGenerator gen = generator(h);
        List<String> missing = new ArrayList<>(), failed = new ArrayList<>();
        int checked = 0;
        for (DataComponentType<?> type : BuiltInRegistries.DATA_COMPONENT_TYPE) {
            Identifier key = BuiltInRegistries.DATA_COMPONENT_TYPE.getKey(type);
            if (key == null || !MODID.equals(key.getNamespace())) continue;
            Object sample = samples.get(key.getPath());
            if (sample == null) {
                missing.add(key.toString());
                continue;
            }
            ItemStack stack = new ItemStack(Items.PAPER);
            stack.set((DataComponentType<Object>) type, sample);
            try {
                HashedStack.create(stack, gen);
                checked++;
            } catch (RuntimeException e) {
                failed.add(key + " (" + e.getMessage() + ")");
            }
        }
        h.assertTrue(missing.isEmpty(), "add a sample to ComponentHashGameTests.samples for " + missing);
        h.assertTrue(failed.isEmpty(), "a container click would fail on " + failed);
        h.assertTrue(checked >= 40, "every DA component was checked: " + checked);
        h.succeed();
    }
}
