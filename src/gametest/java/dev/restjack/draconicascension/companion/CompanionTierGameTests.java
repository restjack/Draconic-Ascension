package dev.restjack.draconicascension.companion;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.restjack.draconicascension.companion.CompanionGameTests.companions;
import static dev.restjack.draconicascension.companion.CompanionGameTests.floor;
import static dev.restjack.draconicascension.companion.CompanionGameTests.place;
import static dev.restjack.draconicascension.companion.CompanionGameTests.player;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.charger;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.fill;
import static dev.restjack.draconicascension.companion.CompanionLoopGameTests.items;

/**
 * #613 part 5: tiers. The charger upgrades a picked-up companion one tier with the material and power (keeping its id,
 * name, role and chest), and not without either; the crafting upgrade keeps the data, moves the id list on, and an old
 * copy of the item can't be upgraded into a second companion; the size and hitbox per tier; the Draconic knockback and
 * the Chaos chaos damage; the last stand saves once a day; the pouch keeps its items through pick-up and drops them on
 * death. The upgrade recipe files parse. Each test has its own FakePlayer and fresh companion ids.
 */
public final class CompanionTierGameTests {
    private CompanionTierGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("companion_charger_upgrade", DAGameTests.AIR_5x4x5, 100, CompanionTierGameTests::chargerUpgrade),
                new DAGameTests.Test("companion_charger_upgrade_needs", DAGameTests.AIR_9x5x9, 80, CompanionTierGameTests::chargerUpgradeNeeds),
                new DAGameTests.Test("companion_craft_upgrade", DAGameTests.AIR_5x4x5, 40, CompanionTierGameTests::craftUpgrade),
                new DAGameTests.Test("companion_upgrade_recipe_files", DAGameTests.AIR_5x4x5, 20, CompanionTierGameTests::recipeFiles),
                new DAGameTests.Test("companion_tier_sizes", DAGameTests.AIR_5x4x5, 20, CompanionTierGameTests::tierSizes),
                new DAGameTests.Test("companion_tier_bites", DAGameTests.AIR_9x5x9, 40, CompanionTierGameTests::tierBites),
                new DAGameTests.Test("companion_last_stand", DAGameTests.AIR_5x4x5, 100, CompanionTierGameTests::lastStand),
                new DAGameTests.Test("companion_pouch_kept", DAGameTests.AIR_5x4x5, 60, CompanionTierGameTests::pouchKept),
                new DAGameTests.Test("companion_pouch_collector", DAGameTests.AIR_9x5x9, 40, CompanionTierGameTests::pouchCollector));
    }

    private static final BlockPos CHARGER = new BlockPos(2, 1, 2);

    static Item de(String path) {
        return BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("draconicevolution", path));
    }

    /** A picked-up companion's data of {@code tier}, owned by {@code p}, not on the list yet. */
    static CompanionData data(FakePlayer p, int tier, String name, CompanionRules.Role role, Optional<GlobalPos> chest) {
        return new CompanionData(UUID.randomUUID(), tier, 0F, name, Optional.of(p.getUUID()), p.getName().getString(), role, 0L, chest);
    }

    /** The owner's shift-right-click pick-up: the item it went into. */
    static ItemStack pickUp(GameTestHelper h, FakePlayer p, CrystalCompanion c) {
        c.pickUp(p);
        for (ItemStack s : p.getInventory().getNonEquipmentItems())
            if (s.is(Companions.ITEM.get())) {
                ItemStack out = s.copy();
                s.setCount(0);
                return out;
            }
        throw new IllegalStateException("not picked up");
    }

    /** A picked-up companion and a Wyvern Core in a powered charger regrow it one tier up: id, name, role and chest kept. */
    static void chargerUpgrade(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        h.setBlock(new BlockPos(0, 1, 0), Blocks.CHEST);
        GlobalPos chest = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(0, 1, 0)));
        CompanionData d = data(p, 0, "Shardy", CompanionRules.Role.COLLECTOR, Optional.of(chest));
        CompanionChargerTile t = charger(h, CHARGER);
        fill(t);
        ItemStack item = CompanionLoop.stack(CompanionLoop.ITEM, d);
        t.insert(p, item);
        h.assertTrue(item.isEmpty(), "the companion went in");
        h.assertValueEqual(t.kind(), CompanionLoop.ITEM, "held as a picked-up companion");
        ItemStack core = new ItemStack(de("wyvern_core"), 2);
        h.assertTrue(t.addMaterial(p, core), "a Wyvern Core is an upgrade material");
        h.assertValueEqual(core.getCount(), 1, "one core used");
        h.assertValueEqual(t.targetTier(), 1, "it grows one tier up");
        h.assertValueEqual(t.perTick(), CompanionRules.regrowPerTick(CompanionRules.regrowEnergy(CompanionConfig.regrowEnergy(), 1), CompanionChargerTile.regrowTicks()), "at the Wyvern cost");
        t.progressTo(CompanionChargerTile.regrowTicks() - 5);
        long before = t.opStorage.getOPStored();
        h.succeedWhen(() -> {
            List<CrystalCompanion> out = companions(h, 5);
            h.assertValueEqual(out.size(), 1, "regrown companions");
            CrystalCompanion c = out.get(0);
            h.assertValueEqual(c.companionId(), d.id(), "same id");
            h.assertValueEqual(c.tier(), 1, "one tier up");
            h.assertValueEqual(c.getMaxHealth(), CompanionRules.stats(1).health(), "the Wyvern health");
            h.assertValueEqual(c.getHealth(), c.getMaxHealth(), "full health");
            h.assertValueEqual(c.getCustomName() == null ? "" : c.getCustomName().getString(), "Shardy", "same name");
            h.assertValueEqual(c.role(), CompanionRules.Role.COLLECTOR, "same role");
            h.assertValueEqual(c.chest(), chest, "same chest");
            h.assertTrue(c.ownedBy(p), "same owner");
            h.assertTrue(t.held() == null && t.material().isEmpty(), "the charger is empty again");
            h.assertTrue(t.opStorage.getOPStored() < before, "it took power");
            CompanionIdRules.Entry e = CompanionIds.get(h.getLevel().getServer()).entry(d.id());
            h.assertTrue(e != null && e.state() == CompanionIdRules.State.ALIVE && e.gen() == c.gen(), "the list says out");
            c.discard();
        });
    }

    /**
     * No material: a picked-up companion waits and nothing grows; with the material but no power, no progress; the wrong
     * tier's material is refused; a Chaos companion item is refused; taking it out gives back the companion and the core.
     */
    static void chargerUpgradeNeeds(GameTestHelper h) {
        floor(h, 9);
        FakePlayer p = player(h);
        CompanionChargerTile noMat = charger(h, new BlockPos(1, 1, 1)), noPower = charger(h, new BlockPos(7, 1, 7));
        fill(noMat);
        noMat.insert(p, CompanionLoop.stack(CompanionLoop.ITEM, data(p, 0, "", CompanionRules.Role.FOLLOW, Optional.empty())));
        ItemStack wrong = new ItemStack(de("awakened_core"));
        noMat.addMaterial(p, wrong);
        h.assertValueEqual(wrong.getCount(), 1, "an Awakened Core does not make a Draconium companion Wyvern");
        h.assertTrue(noMat.material().isEmpty(), "no material taken");
        noMat.progressTo(CompanionChargerTile.regrowTicks());
        noPower.insert(p, CompanionLoop.stack(CompanionLoop.CORE, data(p, 1, "", CompanionRules.Role.FOLLOW, Optional.empty())));
        h.assertTrue(noPower.addMaterial(p, new ItemStack(de("awakened_core"))), "an Awakened Core upgrades a Wyvern core");
        ItemStack chaos = CompanionLoop.stack(CompanionLoop.ITEM, data(p, 3, "", CompanionRules.Role.FOLLOW, Optional.empty()));
        CompanionChargerTile top = charger(h, new BlockPos(1, 1, 7));
        top.insert(p, chaos);
        h.assertValueEqual(chaos.getCount(), 1, "a Chaos companion item is refused: no tier above");
        h.runAfterDelay(40, () -> {
            h.assertValueEqual(companions(h, 9).size(), 0, "nothing regrown");
            h.assertValueEqual(noMat.status(), CompanionChargerTile.Status.NEEDS_MATERIAL, "waiting for the material");
            h.assertValueEqual(noPower.status(), CompanionChargerTile.Status.NO_POWER, "waiting for power");
            h.assertValueEqual(noPower.progress(), 0, "no progress without power");
            noPower.takeOut(p);
            h.assertTrue(noPower.held() == null, "taken out");
            int cores = 0, mats = 0;
            for (ItemStack s : p.getInventory().getNonEquipmentItems()) {
                if (s.is(Companions.CORE.get())) cores++;
                if (s.is(de("awakened_core"))) mats++;
            }
            h.assertValueEqual(cores, 1, "the core came back as a core");
            h.assertValueEqual(mats, 1, "and the material with it");
            h.succeed();
        });
    }

    static CompanionUpgradeRecipe wyvernRecipe() {
        List<Ingredient> in = new ArrayList<>();
        in.add(Ingredient.of(de("wyvern_core")));
        for (int i = 0; i < 4; i++) in.add(Ingredient.of(de("draconium_ingot")));
        return new CompanionUpgradeRecipe(1, in);
    }

    static CraftingInput grid(ItemStack companion) {
        List<ItemStack> g = new ArrayList<>();
        g.add(new ItemStack(de("draconium_ingot")));
        g.add(new ItemStack(de("wyvern_core")));
        g.add(new ItemStack(de("draconium_ingot")));
        g.add(new ItemStack(de("draconium_ingot")));
        g.add(companion);
        g.add(new ItemStack(de("draconium_ingot")));
        for (int i = 0; i < 3; i++) g.add(ItemStack.EMPTY);
        return CraftingInput.of(3, 3, g);
    }

    /**
     * A picked-up companion with a Wyvern Core and four Draconium ingots crafts into the same companion one tier up;
     * taking the result moves the list on, so a copy of the old item no longer crafts (and can't be placed), while the
     * upgraded one places as a Wyvern companion.
     */
    static void craftUpgrade(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        c.setCustomName(Component.literal("Shardy"));
        c.setRole(CompanionRules.Role.FIGHTER);
        c.setHealth(20F);
        ItemStack item = pickUp(h, p, c);
        CompanionData before = item.get(Companions.DATA.get());
        ItemStack copy = item.copy();
        ServerLevel level = h.getLevel();
        CompanionUpgradeRecipe r = wyvernRecipe();
        h.assertTrue(r.matches(grid(item), level), "the grid matches");
        h.assertFalse(r.matches(grid(new ItemStack(Companions.ITEM.get())), level), "a new, never placed companion item does not");
        ItemStack out = r.assemble(grid(item));
        CompanionData d = out.get(Companions.DATA.get());
        h.assertTrue(d != null && d.id().equals(before.id()), "same id");
        h.assertValueEqual(d.tier(), 1, "one tier up");
        h.assertValueEqual(d.name(), "Shardy", "same name");
        h.assertValueEqual(d.role(), CompanionRules.Role.FIGHTER, "same role");
        h.assertValueEqual(d.health(), before.health(), "same health");
        out.onCraftedBy(p, 1); // taken from the grid
        CompanionData taken = out.get(Companions.DATA.get());
        h.assertTrue(taken.gen() > before.gen(), "the result moved on on the list");
        h.assertFalse(r.matches(grid(copy), level), "a copy of the old item no longer crafts");
        h.assertTrue(CompanionItem.listRefusal(level.getServer(), copy.get(Companions.DATA.get())) != null, "and can't be placed");
        // a second take of a stale result stays stale
        ItemStack again = r.assemble(grid(copy));
        again.onCraftedBy(p, 1);
        h.assertTrue(CompanionItem.listRefusal(level.getServer(), again.get(Companions.DATA.get())) != null, "an upgrade made from the copy is refused too");
        h.assertTrue(CompanionItem.listRefusal(level.getServer(), taken) == null, "the real upgrade places");
        h.assertTrue(CompanionGameTests.use(h, p, out, new BlockPos(2, 0, 2)).consumesAction(), "placed");
        List<CrystalCompanion> all = companions(h, 5).stream().filter(e -> !e.isRemoved()).toList();
        h.assertValueEqual(all.size(), 1, "one companion out");
        h.assertValueEqual(all.get(0).tier(), 1, "a Wyvern companion");
        all.get(0).discard();
        h.succeed();
    }

    /** The three upgrade recipe files parse, each one tier up with its core and four tier materials. */
    static void recipeFiles(GameTestHelper h) {
        RegistryOps<com.google.gson.JsonElement> ops = RegistryOps.create(JsonOps.INSTANCE, h.getLevel().registryAccess());
        String[] files = {"wyvern", "draconic", "chaos"};
        for (int i = 0; i < files.length; i++) {
            String path = "/data/draconicascension/recipe/crystal_companion/upgrade_" + files[i] + ".json";
            var in = CompanionTierGameTests.class.getResourceAsStream(path);
            h.assertTrue(in != null, "found " + path);
            JsonObject json;
            try (var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                json = JsonParser.parseReader(reader).getAsJsonObject();
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            json.remove("neoforge:conditions");
            json.remove("type");
            CompanionUpgradeRecipe r = CompanionUpgradeRecipe.MAP_CODEC.codec().parse(ops, json).getOrThrow();
            h.assertValueEqual(r.tier(), i + 1, files[i] + " tier");
            h.assertValueEqual(r.ingredients().size(), 5, files[i] + " materials");
            ItemStack mat = BuiltInRegistries.ITEM.get(CompanionUpgrade.material(i + 1)).orElseThrow().get(0).value().getDefaultInstance();
            h.assertTrue(r.ingredients().get(0).test(mat), files[i] + " takes its tier's core");
            h.assertValueEqual(CompanionUpgrade.materialTier(mat), i + 1, "the core is that tier's charger material");
        }
        h.succeed();
    }

    /** Each tier's size: the scale attribute grows the hitbox (1, 1.15, 1.3, 1.5 times), and its max health. */
    static void tierSizes(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        float w = Companions.TYPE.get().getWidth(), ht = Companions.TYPE.get().getHeight();
        for (int t = 0; t <= CompanionRules.MAX_TIER; t++) {
            c.setTier(t);
            float s = CompanionRules.stats(t).scale();
            h.assertTrue(Math.abs(c.getScale() - s) < 1e-4, "scale at tier " + t + ": " + c.getScale());
            h.assertTrue(Math.abs(c.getBbHeight() - ht * s) < 1e-3, "height at tier " + t + ": " + c.getBbHeight());
            h.assertTrue(Math.abs(c.getBbWidth() - w * s) < 1e-3, "width at tier " + t + ": " + c.getBbWidth());
            h.assertValueEqual(c.getMaxHealth(), CompanionRules.stats(t).health(), "max health at tier " + t);
        }
        h.assertTrue(c.getBbHeight() >= 1.49F, "Chaos is about 1.5 blocks tall");
        c.discard();
        h.succeed();
    }

    static Zombie zombie(GameTestHelper h, BlockPos rel) {
        Zombie z = EntityType.ZOMBIE.create(h.getLevel(), EntitySpawnReason.MOB_SUMMONED);
        Vec3 at = h.absoluteVec(Vec3.atBottomCenterOf(rel));
        z.snapTo(at.x, at.y, at.z, 0, 0);
        z.setNoAi(true);
        h.getLevel().addFreshEntity(z);
        return z;
    }

    /**
     * The bites: Wyvern slows, Draconic knocks back further than Draconium, Chaos deals chaos damage (DE's chaotic tag)
     * that goes through diamond armour.
     */
    static void tierBites(GameTestHelper h) {
        floor(h, 9);
        FakePlayer p = player(h);
        ServerLevel level = h.getLevel();
        CrystalCompanion c = CompanionGameTests.place(h, p, new BlockPos(4, 0, 4));
        c.setNoAi(true);
        Zombie plain = zombie(h, new BlockPos(1, 1, 1)), back = zombie(h, new BlockPos(7, 1, 1)), slow = zombie(h, new BlockPos(1, 1, 7)),
                chaos = zombie(h, new BlockPos(7, 1, 7));
        c.setTier(0);
        h.assertTrue(c.doHurtTarget(level, plain), "Draconium bites");
        c.setTier(2);
        h.assertTrue(c.doHurtTarget(level, back), "Draconic bites");
        double pushPlain = plain.getDeltaMovement().horizontalDistance(), pushBack = back.getDeltaMovement().horizontalDistance();
        h.assertTrue(pushBack > pushPlain + 0.2, "a Draconic bite knocks back further: " + pushBack + " against " + pushPlain);
        c.setTier(1);
        h.assertTrue(c.doHurtTarget(level, slow), "Wyvern bites");
        h.assertTrue(slow.hasEffect(MobEffects.SLOWNESS), "a Wyvern bite slows");
        h.assertFalse(plain.hasEffect(MobEffects.SLOWNESS), "a Draconium bite does not");
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            chaos.setItemSlot(slot, new ItemStack(slot == EquipmentSlot.HEAD ? Items.DIAMOND_HELMET : slot == EquipmentSlot.CHEST ? Items.DIAMOND_CHESTPLATE
                    : slot == EquipmentSlot.LEGS ? Items.DIAMOND_LEGGINGS : Items.DIAMOND_BOOTS));
        float hp = chaos.getHealth();
        c.setTier(3);
        h.assertTrue(c.doHurtTarget(level, chaos), "Chaos bites");
        var src = chaos.getLastDamageSource();
        h.assertTrue(src != null && src.is(CrystalCompanion.CHAOS_BITE), "chaos damage");
        h.assertTrue(src.is(TagKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("draconicevolution", "chaotic"))), "in DE's chaotic tag");
        h.assertTrue(src.is(DamageTypeTags.BYPASSES_ARMOR), "through armour");
        float dmg = (float) CompanionRules.damage(CompanionConfig.damage(), 3);
        h.assertTrue(hp - chaos.getHealth() >= Math.min(hp, dmg) - 0.01F, "the whole bite went through diamond armour: " + (hp - chaos.getHealth()));
        for (var e : List.of(plain, back, slow, chaos)) e.discard();
        c.discard();
        h.succeed();
    }

    /**
     * A Draconic companion survives a killing blow once (1 health, Resistance, the time saved on it and its data); a
     * second within the day kills it, and its core keeps the time. A Draconium companion just dies.
     */
    static void lastStand(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        ServerLevel level = h.getLevel();
        CrystalCompanion c = place(h, p);
        h.assertTrue(c.deathSoundFor(level.damageSources().generic()) != null, "#618: a Draconium companion has its death sound");
        c.setTier(2);
        c.setHealth(c.getMaxHealth());
        h.assertTrue(c.deathSoundFor(level.damageSources().generic()) == null, "#618: no death sound before a last stand");
        h.assertTrue(c.deathSoundFor(level.damageSources().genericKill()) != null, "#618: /kill has its death sound");
        c.hurtServer(level, level.damageSources().generic(), 1000F);
        h.assertTrue(c.isAlive(), "the last stand saved it");
        h.assertValueEqual(c.getHealth(), 1F, "at 1 health");
        h.assertTrue(c.hasEffect(MobEffects.RESISTANCE), "with a moment of Resistance");
        long used = level.getGameTime();
        h.assertValueEqual(c.lastStand(), used, "the time is kept on the companion");
        h.assertValueEqual(c.toData(0F).lastStand(), used, "and in its data");
        h.assertFalse(CompanionRules.lastStandReady(c.tier(), level.getGameTime(), c.lastStand()), "not ready again today");
        h.assertTrue(c.deathSoundFor(level.damageSources().generic()) != null, "#618: the death sound once it is used");
        UUID id = c.companionId();
        h.runAfterDelay(25, () -> {
            c.removeAllEffects();
            c.hurtServer(level, level.damageSources().generic(), 1000F);
            h.assertFalse(c.isAlive(), "a second killing blow the same day kills it");
            h.succeedWhen(() -> {
                List<ItemEntity> cores = items(h, 5, Companions.CORE.get());
                h.assertValueEqual(cores.size(), 1, "its core");
                CompanionData d = cores.get(0).getItem().get(Companions.DATA.get());
                h.assertTrue(d != null && d.id().equals(id), "same id");
                h.assertValueEqual(d.lastStand(), used, "the core keeps when it was used");
                cores.forEach(ItemEntity::discard);
            });
        });
    }

    /** The pouch of a Wyvern companion keeps its items through a pick-up and a new place; on death they drop with the core. */
    static void pouchKept(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        h.assertValueEqual(c.toPouch(new ItemStack(Items.WHEAT, 5)).getCount(), 5, "Draconium has no pouch");
        c.setTier(1);
        h.assertTrue(c.toPouch(new ItemStack(Items.WHEAT, 70)).isEmpty(), "70 wheat fit in two slots");
        h.assertTrue(c.toPouch(new ItemStack(Items.CARROT, 3)).isEmpty(), "and 3 carrots in the third");
        h.assertValueEqual(c.toPouch(new ItemStack(Items.POTATO, 1)).getCount(), 1, "a fourth kind does not fit in 3 slots");
        ItemStack item = pickUp(h, p, c);
        CompanionData d = item.get(Companions.DATA.get());
        int wheat = 0;
        for (ItemStack s : d.pouchItems()) if (s.is(Items.WHEAT)) wheat += s.getCount();
        h.assertValueEqual(wheat, 70, "the item holds the pouch");
        h.assertTrue(CompanionGameTests.use(h, p, item, new BlockPos(2, 0, 2)).consumesAction(), "placed again");
        CrystalCompanion again = companions(h, 5).stream().filter(e -> !e.isRemoved()).findFirst().orElseThrow();
        h.assertValueEqual(pouchCount(again), 73, "the pouch is back");
        again.kill(h.getLevel());
        h.succeedWhen(() -> {
            int w = 0, carrots = 0;
            for (ItemEntity e : items(h, 5, Items.WHEAT)) w += e.getItem().getCount();
            for (ItemEntity e : items(h, 5, Items.CARROT)) carrots += e.getItem().getCount();
            h.assertValueEqual(w, 70, "the wheat dropped where it died");
            h.assertValueEqual(carrots, 3, "and the carrots");
            List<ItemEntity> cores = items(h, 5, Companions.CORE.get());
            h.assertValueEqual(cores.size(), 1, "with its core");
            h.assertTrue(cores.get(0).getItem().get(Companions.DATA.get()).pouchItems().isEmpty(), "the core's pouch is empty: nothing twice");
            for (Item it : List.of(Items.WHEAT, Items.CARROT, Companions.CORE.get())) items(h, 5, it).forEach(ItemEntity::discard);
        });
    }

    /** A Wyvern Collector with a full chest puts what it picks up into its pouch, and empties it once the chest has room. */
    static void pouchCollector(GameTestHelper h) {
        floor(h, 9);
        FakePlayer p = player(h);
        ServerLevel level = h.getLevel();
        BlockPos chestAt = new BlockPos(4, 1, 4);
        h.setBlock(chestAt, Blocks.CHEST);
        Container chest = (Container) h.getBlockEntity(chestAt, net.minecraft.world.level.block.entity.ChestBlockEntity.class);
        for (int i = 0; i < chest.getContainerSize(); i++) chest.setItem(i, new ItemStack(Blocks.STONE, 64));
        CrystalCompanion c = CompanionGameTests.place(h, p, new BlockPos(3, 0, 3));
        c.setTier(1);
        c.link(GlobalPos.of(level.dimension(), h.absolutePos(chestAt)));
        c.setRole(CompanionRules.Role.COLLECTOR);
        c.setOrderedToSit(true);
        ItemEntity loose = CompanionLoopGameTests.drop(h, new ItemStack(Items.DIAMOND, 3), new Vec3(3.5, 1.2, 2.5));
        h.assertTrue(c.work.collect(level, loose), "picked up");
        h.assertTrue(loose.isRemoved(), "nothing left on the ground");
        h.assertValueEqual(pouchCount(c), 3, "into the pouch, the chest being full");
        chest.setItem(0, ItemStack.EMPTY);
        c.work.unloadPouch(level);
        h.assertValueEqual(pouchCount(c), 0, "emptied into the chest");
        h.assertTrue(chest.getItem(0).is(Items.DIAMOND) && chest.getItem(0).getCount() == 3, "the diamonds are in the chest");
        c.discard();
        h.succeed();
    }

    /** Items in a companion's pouch. */
    static int pouchCount(CrystalCompanion c) {
        int n = 0;
        for (ItemStack s : c.pouch()) n += s.getCount();
        return n;
    }
}
