package dev.restjack.draconicascension.scythe;

import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.lib.InstallResult;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Endermite;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * Looting module GameTests (issue 8): the level each tier gives, no stacking with the enchantment, where a module fits,
 * and a real kill. The kill uses a test-only loot table for the Endermite
 * ({@code src/gametest/resources/data/minecraft/loot_table/entities/endermite.json}): one stick plus one per Looting
 * level, through vanilla's own {@code enchanted_count_increase}, so the drop count is the Looting level the kill saw.
 */
public final class LootingGameTests {
    private LootingGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String air = DAGameTests.AIR_5x4x5;
        return List.of(
                new DAGameTests.Test("looting_module_level_per_tier", air, 40, LootingGameTests::levelPerTier),
                new DAGameTests.Test("looting_module_does_not_stack", air, 40, LootingGameTests::noStacking),
                new DAGameTests.Test("looting_module_fits", air, 40, LootingGameTests::fits),
                new DAGameTests.Test("looting_module_kill_drops", air, 60, LootingGameTests::kill));
    }

    static Holder<Enchantment> looting(GameTestHelper h) {
        return h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING);
    }

    static ServerPlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
    }

    /** A scythe of {@code tier} (0 Drake .. 3 Chaotic) with the Looting module of {@code moduleTier} installed (-1: none). */
    static ItemStack scythe(int tier, int moduleTier) {
        ItemStack s = new ItemStack(Scythes.SCYTHES[tier].get());
        if (moduleTier >= 0) install(s, Scythes.LOOTING[moduleTier].get(), 0, 0);
        return s;
    }

    static void install(ItemStack stack, Module<?> module, int x, int y) {
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            ModuleEntity<?> e = module.createEntity();
            e.setPos(x, y);
            host.addModule(e, new StackModuleContext(stack, null, EquipmentSlot.MAINHAND));
        }
    }

    /** What the module grid would say to dropping this module in: tier, category, grid size and the one-per-host rule. */
    static boolean fitsIn(ItemStack stack, Module<?> module) {
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host == null) return false;
            if (host.getHostTechLevel().index < module.getModuleTechLevel().index) return false;
            if (!host.isModuleSupported(module.createEntity())) return false;
            return ModuleHost.checkAddModule(host, module).resultType == InstallResult.InstallResultType.YES;
        }
    }

    /** Drake I, Wyvern II, Draconic III, Chaotic IV, each read as the game reads Looting; no module, no Looting. */
    static void levelPerTier(GameTestHelper h) {
        Holder<Enchantment> l = looting(h);
        for (int t = 0; t < 4; t++) {
            ItemStack s = scythe(t, t);
            h.assertValueEqual(Scythes.moduleLooting(s), ScytheMath.LOOTING[t], "module level, tier " + t);
            h.assertValueEqual(EnchantmentHelper.getItemEnchantmentLevel(l, s), t + 1, "Looting the game sees, tier " + t);
            h.assertValueEqual(EnchantmentHelper.getItemEnchantmentLevel(l, scythe(t, -1)), 0, "no module, tier " + t);
        }
        // the module is not written onto the scythe as an enchantment (it would show twice and survive removal)
        h.assertValueEqual(EnchantmentHelper.getTagEnchantmentLevel(l, scythe(3, 3)), 0, "stored enchantment");
        h.succeed();
    }

    /** A Looting enchantment and a module don't add up: the higher level counts. */
    static void noStacking(GameTestHelper h) {
        Holder<Enchantment> l = looting(h);
        ItemStack a = scythe(2, 0); // Drake module (I) + Looting III
        a.enchant(l, 3);
        h.assertValueEqual(EnchantmentHelper.getItemEnchantmentLevel(l, a), 3, "Looting III + module I");
        ItemStack b = scythe(3, 3); // Chaotic module (IV) + Looting II
        b.enchant(l, 2);
        h.assertValueEqual(EnchantmentHelper.getItemEnchantmentLevel(l, b), 4, "Looting II + module IV");
        ItemStack c = scythe(1, 1); // Wyvern module (II) + Looting II
        c.enchant(l, 2);
        h.assertValueEqual(EnchantmentHelper.getItemEnchantmentLevel(l, c), 2, "Looting II + module II");
        h.succeed();
    }

    /** Scythes only, one per scythe, and no module above the scythe's tier. */
    static void fits(GameTestHelper h) {
        for (int t = 0; t < 4; t++)
            for (int m = 0; m < 4; m++)
                h.assertValueEqual(fitsIn(scythe(t, -1), Scythes.LOOTING[m].get()), m <= t, "module " + m + " in scythe " + t);
        h.assertFalse(fitsIn(scythe(3, 2), Scythes.LOOTING[3].get()), Component.literal("a second Looting module fitted"));
        for (String sword : List.of("draconicevolution:wyvern_sword", "draconicevolution:draconic_sword", "draconicevolution:chaotic_sword")) {
            Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(sword));
            h.assertTrue(item != Items.AIR, "missing " + sword);
            h.assertFalse(fitsIn(new ItemStack(item), Scythes.LOOTING[1].get()), Component.literal("a Looting module fitted " + sword));
        }
        h.succeed();
    }

    /** Kill a mob with the scythe in hand: the drops count the module's Looting (and the enchantment's, if higher). */
    static void kill(GameTestHelper h) {
        Holder<Enchantment> l = looting(h);
        h.assertValueEqual(killDrops(h, new BlockPos(1, 1, 1), scythe(2, -1)), 1, "no module: Looting 0");
        h.assertValueEqual(killDrops(h, new BlockPos(3, 1, 1), scythe(0, 0)), 2, "Drake module: Looting I");
        h.assertValueEqual(killDrops(h, new BlockPos(1, 1, 3), scythe(2, 2)), 4, "Draconic module: Looting III");
        ItemStack enchanted = scythe(3, 3);
        enchanted.enchant(l, 3);
        h.assertValueEqual(killDrops(h, new BlockPos(3, 1, 3), enchanted), 5, "Chaotic module + Looting III: IV, not VII");
        // a scythe in the off hand gives no Looting (Looting reads the main hand only)
        h.assertValueEqual(killDrops(h, new BlockPos(2, 1, 2), scythe(3, 3), InteractionHand.OFF_HAND), 1, "off hand");
        h.succeed();
    }

    static int killDrops(GameTestHelper h, BlockPos at, ItemStack weapon) {
        return killDrops(h, at, weapon, InteractionHand.MAIN_HAND);
    }

    /** Spawns an Endermite at {@code at}, has a fake player holding {@code weapon} kill it, and counts the sticks it drops. */
    static int killDrops(GameTestHelper h, BlockPos at, ItemStack weapon, InteractionHand hand) {
        ServerPlayer p = player(h);
        Vec3 v = h.absoluteVec(at.getCenter());
        p.setPos(v.x + 0.5, v.y, v.z);
        p.setItemInHand(hand, weapon);
        Endermite mob = h.spawnWithNoFreeWill(EntityType.ENDERMITE, at);
        mob.hurtServer(h.getLevel(), h.getLevel().damageSources().playerAttack(p), 10_000f);
        h.assertTrue(mob.isDeadOrDying(), "the mob survived");
        int sticks = 0;
        AABB box = new AABB(h.absolutePos(at)).inflate(0.9);
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, box)) {
            if (e.getItem().is(Items.STICK)) sticks += e.getItem().getCount();
            e.discard();
        }
        return sticks;
    }
}
