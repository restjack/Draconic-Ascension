package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.lib.InstallResult;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.cow.Cow;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.aim;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.drill;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.energy;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.install;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.u;

/**
 * #375 part 3: the Laser Drill's own modules and the Rift Link, with the fake player of {@link LaserDrillGameTests}.
 * Range reaches a wall past the tier's range and lets the wheel's range go further; Efficiency pays 15% less a block;
 * Silk Touch drops the ore block; Fortune gives the drill Fortune III and doesn't fit with Silk Touch; Smelt drops an
 * iron ingot; XP goes to the player with no orbs; Magnet fills the inventory (off on the wheel: the floor); the Rift
 * Link sends drops to a linked chest, then the inventory when it is full or out of reach, and unlinks; the beam waits on
 * a chest unless the player sneaks; {@code hurtsMobs} hurts a cow in the beam. #419: the Muffler.
 */
public final class LaserModuleGameTests {
    private LaserModuleGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_module_range", DAGameTests.AIR_32x4x32, 40, LaserModuleGameTests::range),
                new DAGameTests.Test("laser_module_efficiency", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::efficiency),
                new DAGameTests.Test("laser_module_silk", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::silk),
                new DAGameTests.Test("laser_module_fortune", DAGameTests.AIR_5x4x5, 40, LaserModuleGameTests::fortune),
                new DAGameTests.Test("laser_module_smelt", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::smelt),
                new DAGameTests.Test("laser_module_xp", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::xp),
                new DAGameTests.Test("laser_module_magnet", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::magnet),
                new DAGameTests.Test("laser_module_rift_link", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::riftLink),
                new DAGameTests.Test("laser_module_link_fallback", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::linkFallback),
                new DAGameTests.Test("laser_drill_usable_block", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::usableBlock),
                new DAGameTests.Test("laser_drill_hurts_mobs", DAGameTests.AIR_9x5x9, 60, LaserModuleGameTests::hurtsMobs),
                new DAGameTests.Test("laser_module_guide_kinds", DAGameTests.AIR_5x4x5, 20, LaserModuleGameTests::guideKinds),
                new DAGameTests.Test("laser_module_shears", DAGameTests.AIR_9x5x9, 100, LaserModuleGameTests::shears),
                new DAGameTests.Test("laser_module_shears_off_hand", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::shearsOffHand),
                new DAGameTests.Test("laser_off_hand_main_tool_ignored", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::offHandMainToolIgnored),
                new DAGameTests.Test("laser_shears_covers_loot", DAGameTests.AIR_5x4x5, 20, LaserModuleGameTests::shearsCoverLoot),
                new DAGameTests.Test("laser_module_muffler", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::muffler),
                new DAGameTests.Test("laser_aim_shears_plants", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::aimShearsPlants),
                new DAGameTests.Test("laser_aim_stone_unchanged", DAGameTests.AIR_9x5x9, 40, LaserModuleGameTests::aimStoneUnchanged));
    }

    /** The module of item {@code item_<id>}. */
    static Module<?> module(String id) {
        for (var holder : LaserModules.ITEM_LIST)
            if (holder.getId().getPath().equals("item_" + id)) return holder.get().getModule();
        throw new IllegalArgumentException(id);
    }

    static ItemStack drillWith(int tier, String... modules) {
        ItemStack s = drill(tier, LaserDrillMath.capacity(u(), tier), false);
        for (String m : modules) install(s, module(m));
        return s;
    }

    /** One block at (4, 2, 4), aimed at; runs until it breaks (at most 400 ticks of drilling). */
    static int mineOne(GameTestHelper h, FakePlayer p, ItemStack stack, Block block) {
        BlockPos at = new BlockPos(4, 2, 4);
        h.setBlock(at, block);
        aim(h, p, at);
        int broken = 0;
        for (int i = 0; i < 400 && broken == 0; i++) broken = LaserDrillItem.drillTick(p, stack).broken();
        h.assertValueEqual(broken, 1, "the block broke");
        return broken;
    }

    static int floorCount(GameTestHelper h, FakePlayer p, Item item) {
        int n = 0;
        for (ItemEntity e : h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(p.blockPosition()).inflate(2)))
            if (e.getItem().is(item)) n += e.getItem().getCount();
        return n;
    }

    /**
     * #405: the module guide lists what each drill's host really takes, and every one of those kinds has its place in
     * #399's groups: Draconic's energy storage and every kind the drill can switch (Soulbound when it is registered).
     * Range and Efficiency have all four tiers, Fortune Wyvern to Chaotic, Smelt Draconic only; the same on every drill.
     */
    static void guideKinds(GameTestHelper h) {
        boolean soulbound = com.brandon3055.draconicevolution.api.modules.ModuleRegistry.getRegistry().stream()
                .anyMatch(m -> m.getType().getName().equals(LaserModules.SOULBOUND));
        java.util.Set<String> want = new java.util.HashSet<>(LaserDrillMath.SWITCHABLE);
        want.add(LaserModuleGuide.ENERGY);
        if (!soulbound) want.remove(LaserModules.SOULBOUND);
        for (int tier = 0; tier < 4; tier++) {
            ItemStack s = drillWith(tier);
            try (var host = com.brandon3055.draconicevolution.api.capability.DECapabilities.getHost(s)) {
                var by = LaserModules.accepted(host);
                java.util.Map<String, List<Integer>> tiers = new java.util.HashMap<>();
                by.forEach((type, ms) -> tiers.put(type.getName(), ms.stream().map(m -> m.getModuleTechLevel().index).toList()));
                h.assertValueEqual(new java.util.TreeSet<>(tiers.keySet()), new java.util.TreeSet<>(want), "kinds the tier " + tier + " drill takes");
                for (String k : tiers.keySet()) h.assertTrue(LaserModuleGuide.known().contains(k), k + " has a group");
                h.assertValueEqual(tiers.get(LaserModules.RANGE), List.of(0, 1, 2, 3), "Range tiers");
                h.assertValueEqual(tiers.get(LaserModules.EFFICIENCY), List.of(0, 1, 2, 3), "Efficiency tiers");
                h.assertValueEqual(tiers.get(LaserModules.FORTUNE), List.of(1, 2, 3), "Fortune tiers");
                h.assertValueEqual(tiers.get(LaserModules.SMELT), List.of(2), "Smelt tiers");
                h.assertValueEqual(tiers.get(LaserModules.RESTORE), List.of(1), "#437: Restore is one Wyvern module");
            }
        }
        h.succeed();
    }

    /**
     * #419: the Muffler fits every drill, takes no energy (a block costs what it costs without it, and it still plays its
     * break sound), turns the hum others hear down to the holder's hum times its percent, and switches off on the Modules
     * page, after which the holder's own hum counts alone.
     */
    static void muffler(GameTestHelper h) {
        for (int tier = 0; tier < 4; tier++)
            h.assertTrue(LaserModules.fitted(drillWith(tier, "drake_laser_muffler")).muffler(), "fits the tier " + tier + " drill");
        ItemStack stack = drillWith(0, "drake_laser_muffler");
        h.assertTrue(LaserModules.active(stack).muffler(), "on when fitted");
        h.assertValueEqual(LaserModules.perBlock(stack, 0, false), LaserModules.perBlock(drillWith(0), 0, false), "no energy a block");
        FakePlayer p = player(h, stack);
        BlockPos at = new BlockPos(4, 2, 4);
        h.setBlock(at, Blocks.STONE);
        aim(h, p, at);
        long before = energy(stack);
        LaserDrillItem.Tick t = null;
        for (int i = 0; i < 400 && (t == null || t.broken() == 0); i++) t = LaserDrillItem.drillTick(p, stack);
        h.assertValueEqual(t.broken(), 1, "the block broke");
        h.assertTrue(t.sounds() > 0, "a muffled break still plays (quietly)");
        h.assertValueEqual(before - energy(stack), LaserDrillMath.cost(u(), 0, false), "a block costs the plain Drake energy");
        // the hum everyone hears: the holder's 50% times the Muffler's percent; off, the holder's own 50%
        h.assertTrue(LaserDrillNet.set(stack, 0, LaserDrillMath.K_HUM, 50), "hum set");
        int pct = LaserDrillConfig.mufflerPercent();
        h.assertValueEqual(LaserModules.heardHum(stack), LaserDrillMath.muffled(50, true, pct), "muffled hum");
        h.assertTrue(LaserDrillMath.switchable(LaserModules.MUFFLER), "on the Modules page");
        h.assertTrue(LaserModules.setOn(stack, LaserModules.MUFFLER, false), "switches off");
        h.assertTrue(!LaserModules.active(stack).muffler(), "reads off");
        h.assertValueEqual(LaserModules.heardHum(stack), 50, "off: the holder's own hum");
        h.assertTrue(LaserModules.setOn(stack, LaserModules.MUFFLER, true), "switches on again");
        h.succeed();
    }

    /** A Wyvern drill reaches 16 blocks; with a Wyvern Range module 20, so a wall 19.5 blocks away is in reach. */
    static void range(GameTestHelper h) {
        BlockPos wall = new BlockPos(4, 2, 21);
        h.setBlock(wall, Blocks.STONE);
        ItemStack plain = drillWith(1);
        FakePlayer p = player(h, plain);
        aim(h, p, wall);
        h.assertValueEqual(LaserDrillItem.drillTick(p, plain).result(), LaserDrillItem.Result.MISS, "16 blocks don't reach");
        ItemStack ranged = drillWith(1, "wyvern_laser_range");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ranged);
        h.assertValueEqual(LaserDrillItem.drillTick(p, ranged).result(), LaserDrillItem.Result.WORKING, "20 blocks reach");
        h.assertValueEqual(LaserModules.fitted(ranged).rangeBonus(), 4, "a Wyvern Range module adds 4");
        // #473: no Range setting: the beam always has the full reach, the tier's plus the modules'
        h.assertTrue(!LaserDrillNet.set(ranged, 1, LaserDrillMath.K_RANGE, 18), "a Range change is refused");
        h.assertValueEqual(LaserDrills.settings(ranged).range(), 0, "full");
        h.succeed();
    }

    /** A Wyvern Efficiency module: a block costs 15% less (765 of 900 OP). */
    static void efficiency(GameTestHelper h) {
        ItemStack stack = drillWith(1, "wyvern_laser_efficiency");
        FakePlayer p = player(h, stack);
        long before = energy(stack);
        mineOne(h, p, stack, Blocks.STONE);
        long cost = LaserDrillMath.cost(u(), 1, false);
        h.assertValueEqual(before - energy(stack), cost * 85 / 100, "15% less energy");
        h.succeed();
    }

    /** Silk Touch: diamond ore drops itself. */
    static void silk(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_silk");
        FakePlayer p = player(h, stack);
        mineOne(h, p, stack, Blocks.DIAMOND_ORE);
        h.assertValueEqual(floorCount(h, p, Items.DIAMOND_ORE.asItem()), 1, "the ore block itself");
        h.assertValueEqual(floorCount(h, p, Items.DIAMOND), 0, "no diamond");
        h.succeed();
    }

    /**
     * #416: the Shears module. Which blocks count (leaves, wool, cobweb, vines, grass yes; stone, logs, dirt no); with it
     * leaves drop as leaves and wool as wool through the whole drill (to the floor, the usual way), and a cobweb and
     * grass (broken here as the drill breaks a block; #423's aim at them: {@link #aimShearsPlants}) drop as themselves;
     * switched off, the cobweb gives string again and a plain drill's leaves never drop leaves. It costs +5% a block, and
     * the drill is never shears outside a break.
     */
    static void shears(GameTestHelper h) {
        for (Block b : List.of(Blocks.OAK_LEAVES, Blocks.BIRCH_LEAVES, Blocks.WHITE_WOOL, Blocks.COBWEB, Blocks.VINE, Blocks.GLOW_LICHEN,
                Blocks.SHORT_GRASS, Blocks.FERN, Blocks.SEAGRASS, Blocks.DEAD_BUSH, Blocks.HANGING_ROOTS))
            h.assertTrue(LaserShears.shearable(b.defaultBlockState()), b + " is shear-able");
        for (Block b : List.of(Blocks.STONE, Blocks.OAK_LOG, Blocks.DIRT, Blocks.GLASS, Blocks.DIAMOND_ORE, Blocks.WHITE_CARPET))
            h.assertTrue(!LaserShears.shearable(b.defaultBlockState()), b + " is not");

        ItemStack plain = drillWith(0);
        FakePlayer p = player(h, plain);
        mineOne(h, p, plain, Blocks.OAK_LEAVES);
        h.assertValueEqual(floorCount(h, p, Items.OAK_LEAVES), 0, "no Shears module: no leaves");
        h.assertValueEqual(dropsOf(h, p, plain, Blocks.COBWEB), List.of("minecraft:string"), "no Shears module: a cobweb gives string");

        ItemStack stack = drillWith(0, "drake_laser_shears");
        h.assertTrue(LaserModules.active(stack).shears(), "the module is on");
        h.assertTrue(!stack.canPerformAction(net.neoforged.neoforge.common.ItemAbilities.SHEARS_DIG), "not shears outside a break");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
        mineOne(h, p, stack, Blocks.OAK_LEAVES);
        h.assertValueEqual(floorCount(h, p, Items.OAK_LEAVES), 1, "the leaves themselves");
        mineOne(h, p, stack, Blocks.WHITE_WOOL);
        h.assertValueEqual(floorCount(h, p, Items.WHITE_WOOL), 1, "the wool");
        h.assertValueEqual(dropsOf(h, p, stack, Blocks.COBWEB), List.of("minecraft:cobweb"), "the cobweb itself");
        h.assertValueEqual(dropsOf(h, p, stack, Blocks.SHORT_GRASS), List.of("minecraft:short_grass"), "grass (the tag)");
        h.assertValueEqual(dropsOf(h, p, stack, Blocks.STONE), List.of("minecraft:cobblestone"), "stone as before");

        long with = LaserModules.perBlock(stack, 0, false), without = LaserModules.perBlock(plain, 0, false);
        h.assertValueEqual(with, Math.round(without * 1.05), "+5% a block");
        h.assertTrue(LaserModules.setOn(stack, LaserModules.SHEARS, false), "switches off");
        h.assertTrue(!LaserModules.active(stack).shears(), "reads off");
        h.assertValueEqual(LaserModules.perBlock(stack, 0, false), without, "off costs nothing");
        h.assertValueEqual(dropsOf(h, p, stack, Blocks.COBWEB), List.of("minecraft:string"), "off: string again");
        h.succeed();
    }

    /** #416: {@code block} at (4, 2, 4) broken as the drill breaks a block, with its active modules; the drops' ids. */
    static List<String> dropsOf(GameTestHelper h, FakePlayer p, ItemStack drill, Block block) {
        BlockPos at = new BlockPos(4, 2, 4);
        h.setBlock(at, block);
        com.brandon3055.brandonscore.inventory.InventoryDynamic into = new com.brandon3055.brandonscore.inventory.InventoryDynamic();
        h.assertTrue(LaserDrillItem.breakBlock(h.getLevel(), p, drill, LaserModules.active(drill), h.absolutePos(at), h.getBlockState(at), into, 0, false,
                new int[1]), block + " broke");
        List<String> ids = new java.util.ArrayList<>();
        for (ItemStack s : into.getStacks())
            if (!s.isEmpty()) ids.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).toString());
        return ids;
    }

    /**
     * #416: against the game's own block loot tables (vanilla's, with NeoForge's copies): every block whose loot asks
     * for shears counts as shear-able for the module, and every block in {@code draconicascension:laser_shearable} has
     * such loot (the tag holds nothing it doesn't need).
     */
    static void shearsCoverLoot(GameTestHelper h) {
        java.util.Set<String> lootShears = new java.util.TreeSet<>();
        var tables = h.getLevel().getServer().getResourceManager().listResources("loot_table/blocks", id -> id.getPath().endsWith(".json"));
        for (var e : tables.entrySet()) {
            if (!e.getKey().getNamespace().equals("minecraft")) continue;
            try (java.io.InputStream in = e.getValue().open()) {
                String json = new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                String path = e.getKey().getPath();
                if (json.contains("\"minecraft:shears\"") || json.contains("\"shears_dig\""))
                    lootShears.add(path.substring(path.lastIndexOf('/') + 1, path.length() - 5));
            } catch (java.io.IOException x) {
                throw new IllegalStateException(e.getKey().toString(), x);
            }
        }
        h.assertTrue(lootShears.size() >= 30, "vanilla's shear loot tables found: " + lootShears);
        for (String b : lootShears) {
            Block block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getValue(net.minecraft.resources.Identifier.withDefaultNamespace(b));
            h.assertTrue(LaserShears.shearable(block.defaultBlockState()), b + "'s loot asks for shears, so it counts");
        }
        for (Block block : net.minecraft.core.registries.BuiltInRegistries.BLOCK)
            if (block.defaultBlockState().is(LaserShears.SHEARABLE)) {
                String b = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath();
                h.assertTrue(lootShears.contains(b), b + " is in the tag, so its loot should ask for shears");
            }
        h.succeed();
    }

    /** #416: the drill in the off hand: the loot sees a stand-in Shears in the main hand, and the main hand's item comes back. */
    static void shearsOffHand(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_shears");
        FakePlayer p = player(h, new ItemStack(Items.STICK, 3));
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, stack);
        mineOne(h, p, stack, Blocks.OAK_LEAVES);
        h.assertValueEqual(floorCount(h, p, Items.OAK_LEAVES), 1, "the leaves themselves");
        h.assertTrue(p.getMainHandItem().is(Items.STICK) && p.getMainHandItem().getCount() == 3, "the sticks are back in the main hand");
        h.assertTrue(p.getOffhandItem() == stack, "the drill stays in the off hand");
        mineOne(h, p, stack, Blocks.STONE);
        h.assertTrue(p.getMainHandItem().is(Items.STICK), "stone: nothing swapped");
        h.succeed();
    }

    /**
     * #681: the drill in the off hand: the main hand's Silk Touch pickaxe doesn't count (diamond ore gives a diamond),
     * takes no wear and comes back; the drill's own Silk Touch module still counts (stone drops stone).
     */
    static void offHandMainToolIgnored(GameTestHelper h) {
        var silkTouch = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH);
        ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.enchant(silkTouch, 1);
        ItemStack plain = drillWith(0);
        FakePlayer p = player(h, pick);
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, plain);
        mineOne(h, p, plain, Blocks.DIAMOND_ORE);
        h.assertValueEqual(floorCount(h, p, Items.DIAMOND_ORE.asItem()), 0, "the main hand's Silk Touch counted");
        h.assertValueEqual(floorCount(h, p, Items.DIAMOND), 1, "a diamond");
        h.assertTrue(p.getMainHandItem() == pick && pick.getDamageValue() == 0, "the pickaxe is back in the main hand, unworn");
        h.assertTrue(p.getOffhandItem() == plain, "the drill stays in the off hand");

        ItemStack silk = drillWith(0, "drake_laser_silk");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, silk);
        mineOne(h, p, silk, Blocks.STONE);
        h.assertValueEqual(floorCount(h, p, Items.STONE), 1, "the drill's Silk Touch module counts in the off hand");
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 0, "no cobblestone");
        h.assertTrue(p.getMainHandItem().is(Items.STICK), "the stick is back");
        h.succeed();
    }

    /** A Chaotic Fortune module gives the drill Fortune III; Fortune and Silk Touch don't share a grid. */
    static void fortune(GameTestHelper h) {
        ItemStack stack = drillWith(3, "chaotic_laser_fortune");
        var fortune = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FORTUNE);
        h.assertValueEqual(EnchantmentHelper.getItemEnchantmentLevel(fortune, stack), 3, "Fortune III");
        InstallResult r = module("chaotic_laser_fortune").areModulesCompatible(module("drake_laser_silk"));
        h.assertValueEqual(r.resultType, InstallResult.InstallResultType.NO, "Fortune refuses Silk Touch");
        InstallResult r2 = module("drake_laser_silk").areModulesCompatible(module("draconic_laser_smelt"));
        h.assertValueEqual(r2.resultType, InstallResult.InstallResultType.NO, "Silk Touch refuses Smelt");
        h.succeed();
    }

    /** Smelt on a Draconic drill: iron ore comes out as an iron ingot. */
    static void smelt(GameTestHelper h) {
        ItemStack stack = drillWith(2, "draconic_laser_smelt");
        FakePlayer p = player(h, stack);
        mineOne(h, p, stack, Blocks.IRON_ORE);
        h.assertValueEqual(floorCount(h, p, Items.IRON_INGOT), 1, "an iron ingot");
        h.assertValueEqual(floorCount(h, p, Items.RAW_IRON), 0, "no raw iron");
        h.succeed();
    }

    /** XP module: diamond ore's XP (3 to 7) goes to the player, no orbs. */
    static void xp(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_xp");
        FakePlayer p = player(h, stack);
        int before = p.totalExperience;
        mineOne(h, p, stack, Blocks.DIAMOND_ORE);
        h.assertTrue(p.totalExperience - before >= 3, "the ore's XP went to the player: " + (p.totalExperience - before));
        h.assertTrue(h.getLevel().getEntitiesOfClass(ExperienceOrb.class, new AABB(h.absolutePos(BlockPos.ZERO)).inflate(12)).isEmpty(), "no orbs");
        h.succeed();
    }

    /** Magnet: the cobblestone goes into the inventory; with Magnet off on the wheel, at the feet. */
    static void magnet(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_magnet");
        FakePlayer p = player(h, stack);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(p.getInventory().countItem(Items.COBBLESTONE), 1, "in the inventory");
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 0, "none on the floor");
        h.assertTrue(LaserDrillNet.set(stack, 0, LaserDrillMath.K_MAGNET, 0), "Magnet off");
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(p.getInventory().countItem(Items.COBBLESTONE), 1, "still one in the inventory");
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 1, "the second at the feet");
        h.succeed();
    }

    static final BlockPos CHEST = new BlockPos(6, 1, 0);

    static ChestBlockEntity chest(GameTestHelper h) {
        h.setBlock(CHEST, Blocks.CHEST);
        return (ChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(CHEST));
    }

    /** Rift Link: sneak-use links the chest, drops go in; on the same chest again, it unlinks. */
    static void riftLink(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_rift_link");
        FakePlayer p = player(h, stack);
        ChestBlockEntity chest = chest(h);
        h.assertTrue(LaserDrillLink.use(p, stack, h.absolutePos(CHEST), Direction.UP), "linked");
        h.assertTrue(LaserDrillLink.link(stack) != null, "the drill holds the link");
        h.assertTrue(!LaserDrillLink.use(p, stack, h.absolutePos(new BlockPos(3, 0, 1)), Direction.UP), "stone is no container");
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 1, "in the chest");
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 0, "not on the floor");
        h.assertTrue(LaserDrillNet.set(stack, 0, LaserDrillMath.K_CHEST, 0), "Chest off");
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 1, "Chest off: not in the chest");
        h.assertValueEqual(floorCount(h, p, Items.COBBLESTONE), 1, "Chest off: at the feet");
        h.assertTrue(LaserDrillLink.use(p, stack, h.absolutePos(CHEST), Direction.UP), "unlinked");
        h.assertTrue(LaserDrillLink.link(stack) == null, "no link left");
        h.succeed();
    }

    /** A full chest, then a chest out of reach (link range 2): the drops go to the inventory instead. */
    static void linkFallback(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_rift_link");
        FakePlayer p = player(h, stack);
        ChestBlockEntity chest = chest(h);
        LaserDrillLink.use(p, stack, h.absolutePos(CHEST), Direction.UP);
        for (int i = 0; i < chest.getContainerSize(); i++) chest.setItem(i, new ItemStack(Items.DIRT, 64));
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(p.getInventory().countItem(Items.COBBLESTONE), 1, "full chest: to the inventory");
        chest.clearContent();
        LaserDrillMath.Extras d = LaserDrillMath.Extras.DEFAULT;
        // #484: this player's own link range (2), not the shared config
        LaserDrills.of(p).testExtras = new LaserDrillMath.Extras(new int[]{1, 256, 0, -1}, d.crossDimensionFee(), false);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 0, "out of reach: not in the chest");
        h.assertValueEqual(p.getInventory().countItem(Items.COBBLESTONE), 2, "out of reach: to the inventory");
        h.succeed();
    }

    /** Aimed at a chest the beam waits; sneaking, it fires (the chest itself still isn't mined). */
    static void usableBlock(GameTestHelper h) {
        ItemStack stack = drillWith(0);
        FakePlayer p = player(h, stack);
        BlockPos at = new BlockPos(4, 2, 4);
        h.setBlock(at, Blocks.CHEST);
        aim(h, p, at);
        h.assertValueEqual(LaserDrillItem.drillTick(p, stack).result(), LaserDrillItem.Result.USABLE, "waits on a chest");
        h.setBlock(at, Blocks.CRAFTING_TABLE);
        h.assertValueEqual(LaserDrillItem.drillTick(p, stack).result(), LaserDrillItem.Result.USABLE, "waits on a crafting table");
        p.setShiftKeyDown(true);
        h.assertValueEqual(LaserDrillItem.drillTick(p, stack).result(), LaserDrillItem.Result.WORKING, "sneaking, it fires");
        h.succeed();
    }

    /** hurtsMobs on: a cow in the beam gets hurt; off (the default) it would be left alone. */
    static void hurtsMobs(GameTestHelper h) {
        ItemStack stack = drillWith(0);
        FakePlayer p = player(h, stack);
        h.setBlock(new BlockPos(4, 1, 5), Blocks.STONE);
        Cow cow = h.spawn(EntityType.COW, new BlockPos(4, 1, 3));
        cow.setNoAi(true);
        aim(h, p, new BlockPos(4, 1, 5));
        float full = cow.getHealth();
        for (int i = 0; i < 20; i++) LaserDrillItem.hurtMob(h.getLevel(), p, p.getEyePosition(), cow.position().add(0, 0.5, 2));
        h.assertValueEqual(cow.getHealth(), full, "off by default: unhurt");
        LaserDrillMath.Extras d = LaserDrillMath.Extras.DEFAULT;
        LaserDrillMath.Extras on = new LaserDrillMath.Extras(d.linkRange(), d.crossDimensionFee(), true);
        // #484: hurtsMobs on for this player only: the shared config can be reloaded from its file mid-test (#483)
        LaserDrills.of(p).testExtras = on;
        h.succeedWhen(() -> {
            LaserDrillItem.drillTick(p, stack);
            h.assertTrue(cow.getHealth() < full, "the cow is hurt");
        });
    }

    /** #423: the plant at (4, 1, 3) on dirt, stone behind it at (4, 1, 4); the player looks at the plant. */
    static final BlockPos PLANT = new BlockPos(4, 1, 3), BEHIND = new BlockPos(4, 1, 4);

    static void plantBeforeStone(GameTestHelper h, FakePlayer p, net.minecraft.world.level.block.state.BlockState plant) {
        h.setBlock(PLANT.below(), Blocks.DIRT);
        h.setBlock(BEHIND, Blocks.STONE);
        h.setBlock(PLANT, plant);
        aim(h, p, PLANT);
    }

    /** #423: where the drill's look stops now, as the dig sees it (relative). */
    static BlockPos aimed(GameTestHelper h, FakePlayer p, ItemStack stack) {
        int range = LaserDrillMath.range(u(), 0, LaserDrills.settings(stack).range(), LaserModules.active(stack).rangeBonus());
        var hit = LaserDrillAim.clip(h.getLevel(), p, p.getEyePosition(), p.getEyePosition().add(p.getLookAngle().scale(range)),
                LaserModules.active(stack).shears());
        h.assertTrue(hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK, "the look hits a block");
        return hit.getBlockPos().subtract(h.absolutePos(BlockPos.ZERO));
    }

    /**
     * #423: a cobweb, a vine and short grass in front of stone. Shears on: the look stops on the plant and the drill cuts
     * it (dropping itself), the stone behind stays. Shears off: as before, the look goes through to the stone and the drill
     * digs the stone, the plant stays.
     */
    static void aimShearsPlants(GameTestHelper h) {
        var vine = Blocks.VINE.defaultBlockState().setValue(net.minecraft.world.level.block.VineBlock.SOUTH, true);
        List<net.minecraft.world.level.block.state.BlockState> plants = List.of(Blocks.COBWEB.defaultBlockState(), vine,
                Blocks.SHORT_GRASS.defaultBlockState());
        for (var plant : plants) {
            ItemStack stack = drillWith(0, "drake_laser_shears");
            FakePlayer p = player(h, stack);
            plantBeforeStone(h, p, plant);
            h.assertValueEqual(aimed(h, p, stack), PLANT, plant + ", Shears on: the plant is the target");
            int broken = 0;
            for (int i = 0; i < 400 && broken == 0; i++) broken = LaserDrillItem.drillTick(p, stack).broken();
            h.assertTrue(h.getBlockState(PLANT).isAir(), plant + ", Shears on: cut");
            h.assertTrue(h.getBlockState(BEHIND).is(Blocks.STONE), plant + ", Shears on: the stone behind stays");

            h.assertTrue(LaserModules.setOn(stack, LaserModules.SHEARS, false), "switches off");
            p = player(h, stack);
            plantBeforeStone(h, p, plant);
            h.assertValueEqual(aimed(h, p, stack), BEHIND, plant + ", Shears off: through to the stone, as before");
            broken = 0;
            for (int i = 0; i < 400 && broken == 0; i++) broken = LaserDrillItem.drillTick(p, stack).broken();
            h.assertTrue(!h.getBlockState(BEHIND).is(Blocks.STONE), plant + ", Shears off: the stone is dug");
            if (!plant.is(Blocks.VINE)) // a vine hangs on that stone, so it falls with it
                h.assertTrue(h.getBlockState(PLANT).is(plant.getBlock()), plant + ", Shears off: the plant stays");
            h.setBlock(BEHIND, Blocks.AIR);
            h.setBlock(PLANT, Blocks.AIR);
        }
        h.succeed();
    }

    /** #423: aimed straight at stone (and through water), the look lands on the same spot with Shears on or off. */
    static void aimStoneUnchanged(GameTestHelper h) {
        h.assertTrue(LaserDrillAim.shape(true) == net.minecraft.world.level.ClipContext.Block.OUTLINE, "Shears on: by outline");
        h.assertTrue(LaserDrillAim.shape(false) == net.minecraft.world.level.ClipContext.Block.COLLIDER, "Shears off: by collision box");
        h.assertTrue(LaserDrillAim.FLUID == net.minecraft.world.level.ClipContext.Fluid.NONE, "fluids never");
        ItemStack plain = drillWith(0), shears = drillWith(0, "drake_laser_shears");
        FakePlayer p = player(h, plain);
        h.setBlock(BEHIND, Blocks.STONE);
        h.setBlock(PLANT, Blocks.WATER);
        aim(h, p, BEHIND);
        Vec3 from = p.getEyePosition(), to = from.add(p.getLookAngle().scale(16));
        var off = LaserDrillAim.clip(h.getLevel(), p, from, to, false);
        var on = LaserDrillAim.clip(h.getLevel(), p, from, to, true);
        h.assertValueEqual(off.getBlockPos(), h.absolutePos(BEHIND), "Shears off: the stone, through the water");
        h.assertValueEqual(on.getBlockPos(), h.absolutePos(BEHIND), "Shears on: the stone, through the water");
        h.assertValueEqual(on.getLocation(), off.getLocation(), "the same spot on the stone");
        h.assertValueEqual(on.getDirection(), off.getDirection(), "the same face");
        h.assertValueEqual(aimed(h, p, shears), BEHIND, "the drill with Shears aims at the stone");
        h.assertValueEqual(aimed(h, p, plain), BEHIND, "the plain drill aims at the stone");
        h.succeed();
    }
}
