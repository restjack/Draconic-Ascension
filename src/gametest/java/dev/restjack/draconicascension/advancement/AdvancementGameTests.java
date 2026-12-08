package dev.restjack.draconicascension.advancement;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.chaoscrop.ChaosCrop;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.UUID;

/**
 * Issue #13: the advancement tree loads (every file parses, with the default switches all on) and DA's own triggers
 * and the vanilla criteria complete the right advancements. NeoForge never awards a FakePlayer, and the mock player
 * of makeMockServerPlayerInLevel joins the player list (Brandon's Core then errors, see VaultGameTests), so the player
 * is a bare ServerPlayer: never added to the world or the list, but with its own PlayerAdvancements on the server.
 */
public final class AdvancementGameTests {
    private AdvancementGameTests() {}

    /** Every file in data/draconicascension/advancement. All their switches are on by default. */
    static final List<String> IDS = List.of("root", "tier_drake", "tier_wyvern", "tier_draconic", "tier_chaotic",
            "rift_crystal", "rift_vault", "tablet", "guardian_respawned", "chaos_crop_harvested");

    public static List<DAGameTests.Test> tests() {
        String air = DAGameTests.AIR_5x4x5;
        return List.of(
                new DAGameTests.Test("advancements_all_load", air, 20, AdvancementGameTests::allLoad),
                new DAGameTests.Test("advancement_guardian_respawned", air, 20, AdvancementGameTests::guardian),
                new DAGameTests.Test("advancement_chaos_crop_harvested", air, 20, AdvancementGameTests::chaosCrop),
                new DAGameTests.Test("advancement_inventory_milestones", air, 20, AdvancementGameTests::inventory));
    }

    static ServerPlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(id, "da-adv-" + id.toString().substring(0, 8)),
                ClientInformation.createDefault());
    }

    static AdvancementHolder get(GameTestHelper h, String path) {
        AdvancementHolder a = h.getLevel().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath("draconicascension", path));
        h.assertTrue(a != null, "advancement draconicascension:" + path + " did not load");
        return a;
    }

    static boolean done(ServerPlayer p, AdvancementHolder a) {
        return p.getAdvancements().getOrStartProgress(a).isDone();
    }

    static void allLoad(GameTestHelper h) {
        for (String id : IDS) {
            AdvancementHolder a = get(h, id);
            h.assertTrue(a.value().display().isPresent(), id + " has no display");
            h.assertTrue(id.equals("root") == a.value().parent().isEmpty(), id + ": only the root has no parent");
        }
        h.succeed();
    }

    static void guardian(GameTestHelper h) {
        ServerPlayer p = player(h);
        AdvancementHolder a = get(h, "guardian_respawned");
        h.assertFalse(done(p, a), "done before the trigger");
        DATriggers.GUARDIAN_RESPAWNED.get().trigger(p);
        h.assertTrue(done(p, a), "the guardian_respawned trigger did not complete the advancement");
        h.succeed();
    }

    static void chaosCrop(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("mysticalagriculture") && ChaosCrop.active(), "the GameTest server should load Mystical Agriculture");
        // the break hook's test: only a fully grown Chaos crop counts
        Block crop = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("mysticalagriculture", "chaos_crop"));
        h.assertTrue(crop instanceof CropBlock, "no Chaos crop block");
        CropBlock cb = (CropBlock) crop;
        h.assertTrue(ChaosCrop.isRipe(cb.getStateForAge(cb.getMaxAge())), "a grown Chaos crop is not ripe");
        h.assertFalse(ChaosCrop.isRipe(cb.getStateForAge(0)), "a young Chaos crop counts as ripe");
        h.assertFalse(ChaosCrop.isRipe(Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7)), "wheat counts as a Chaos crop");
        // the custom trigger
        ServerPlayer p = player(h);
        AdvancementHolder a = get(h, "chaos_crop_harvested");
        DATriggers.CHAOS_CROP_HARVESTED.get().trigger(p);
        h.assertTrue(done(p, a), "the chaos_crop_harvested trigger did not complete the advancement");
        // planter users: picking up Chaos Essence counts too
        ServerPlayer q = player(h);
        ItemStack essence = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("mysticalagriculture", "chaos_essence")));
        CriteriaTriggers.INVENTORY_CHANGED.trigger(q, q.getInventory(), essence);
        h.assertTrue(done(q, a), "Chaos Essence did not complete chaos_crop_harvested");
        h.succeed();
    }

    static void inventory(GameTestHelper h) {
        ServerPlayer p = player(h);
        give(p, "draconicevolution", "draconium_ingot");
        h.assertTrue(done(p, get(h, "root")), "a Draconium Ingot did not complete the root");
        give(p, "draconicevolution", "wyvern_core");
        h.assertTrue(done(p, get(h, "tier_wyvern")), "a Wyvern Core did not complete tier_wyvern");
        h.assertFalse(done(p, get(h, "tier_draconic")), "a Wyvern Core completed tier_draconic");
        give(p, "draconicascension", "chaotic_rift_crystal");
        h.assertTrue(done(p, get(h, "rift_crystal")), "a Chaotic Rift Crystal did not complete rift_crystal");
        give(p, "draconicascension", "wyvern_rift_tablet");
        h.assertTrue(done(p, get(h, "tablet")), "a Vault Tablet did not complete tablet");
        // placed_block: the location check reads the block now standing there
        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(2, 1, 2);
        Block vault = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("draconicascension", "drake_rift_vault"));
        h.setBlock(at, vault);
        CriteriaTriggers.PLACED_BLOCK.trigger(p, h.absolutePos(at), new ItemStack(vault.asItem()));
        h.assertTrue(done(p, get(h, "rift_vault")), "placing a Drake Vault did not complete rift_vault");
        h.succeed();
    }

    private static void give(ServerPlayer p, String ns, String path) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(ns, path)));
        CriteriaTriggers.INVENTORY_CHANGED.trigger(p, p.getInventory(), stack);
    }
}
