package dev.restjack.draconicascension.companion;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/**
 * #613: the Crystal Companion's tail mood, limit, owner rule, place health, glow and idle picks (part 1); the roles,
 * the item that sets each role, the guard chase limit and the target filter (part 2); the regrow cost and the heal
 * rules (part 3); the Farmer and Collector's rules (part 4: ripe, seed source, bone meal pace, pickup filter, the
 * scan order; the id list's rules are in {@code CompanionIdRulesTest}); the tier table, the upgrade step and the last
 * stand's day (part 5). The item data's
 * round trip needs the game's codecs, so it is a GameTest ({@code companion_data_round_trip}).
 */
class CompanionRulesTest {
    @Test
    void tailShowsMood() {
        assertEquals(CompanionRules.Tail.UP, CompanionRules.tail(30, 30, false, true), "healthy and following");
        assertEquals(CompanionRules.Tail.LEVEL, CompanionRules.tail(30, 30, false, false), "healthy and standing");
        assertEquals(CompanionRules.Tail.DOWN, CompanionRules.tail(30, 30, true, false), "sitting");
        assertEquals(CompanionRules.Tail.DOWN, CompanionRules.tail(30, 30, true, true), "sitting beats moving");
        assertEquals(CompanionRules.Tail.DOWN, CompanionRules.tail(11, 30, false, true), "hurt");
        assertEquals(CompanionRules.Tail.UP, CompanionRules.tail(12, 30, false, true), "40% is not hurt yet");
        assertEquals(CompanionRules.Tail.DOWN, CompanionRules.tail(5, 0, false, true), "no max health");
        assertTrue(CompanionRules.Tail.UP.angle > CompanionRules.Tail.LEVEL.angle && CompanionRules.Tail.LEVEL.angle > CompanionRules.Tail.DOWN.angle);
    }

    @Test
    void limitPerPlayer() {
        assertTrue(CompanionRules.mayPlace(0, 3));
        assertTrue(CompanionRules.mayPlace(2, 3));
        assertFalse(CompanionRules.mayPlace(3, 3));
        assertFalse(CompanionRules.mayPlace(4, 3));
        assertTrue(CompanionRules.mayPlace(100, 0), "0 means no limit");
    }

    @Test
    void onlyTheOwnerCommands() {
        java.util.UUID owner = java.util.UUID.randomUUID();
        assertTrue(CompanionRules.mayCommand(owner, owner));
        assertFalse(CompanionRules.mayCommand(owner, java.util.UUID.randomUUID()));
        assertTrue(CompanionRules.mayCommand(null, java.util.UUID.randomUUID()), "a new item: anyone may place it");
    }

    @Test
    void placeHealth() {
        assertEquals(30F, CompanionRules.placeHealth(0F, 30F), "a new item or a death drop: full");
        assertEquals(30F, CompanionRules.placeHealth(-2F, 30F));
        assertEquals(30F, CompanionRules.placeHealth(Float.NaN, 30F));
        assertEquals(12.5F, CompanionRules.placeHealth(12.5F, 30F), "picked up hurt: stays hurt");
        assertEquals(30F, CompanionRules.placeHealth(80F, 30F), "never above max");
    }

    @Test
    void heartGlowIsBrighterAtNight() {
        for (float t = 0; t < 200; t += 3.7F) {
            float day = CompanionRules.heartGlow(t, 0F), night = CompanionRules.heartGlow(t, 1F);
            assertTrue(day > 0.5F && day <= 1F, "day " + day);
            assertTrue(night > day && night <= 1F, "night " + night);
        }
    }

    @Test
    void idleMovesComeAndGo() {
        int sniff = 0, stretch = 0;
        for (int slot = 0; slot < 60; slot++) {
            CompanionRules.Idle i = CompanionRules.idle(17, slot * CompanionRules.IDLE_SLOT + 5);
            if (i == CompanionRules.Idle.SNIFF) sniff++;
            if (i == CompanionRules.Idle.STRETCH) stretch++;
        }
        assertTrue(sniff > 0 && stretch > 0, "both moves turn up");
        assertTrue(sniff + stretch < 60, "and rest between");
        assertEquals(0F, CompanionRules.idleWeight(0));
        assertTrue(CompanionRules.idleWeight(30) > 0.99F);
        assertEquals(0F, CompanionRules.idleWeight(100), "the rest of the slot is still");
    }

    // ---- part 2 ----

    @Test
    void rolesSaveByName() {
        for (CompanionRules.Role r : CompanionRules.Role.values()) assertEquals(r, CompanionRules.Role.fromId(r.id));
        assertEquals(CompanionRules.Role.FOLLOW, CompanionRules.Role.fromId(""), "a part 1 save");
        assertEquals(CompanionRules.Role.FOLLOW, CompanionRules.Role.fromId("baker"), "an unknown role");
        assertFalse(CompanionRules.Role.FOLLOW.fights());
        assertTrue(CompanionRules.Role.FIGHTER.fights());
        assertTrue(CompanionRules.Role.GUARD.fights());
        // part 4: the workers never fight, and only they work at a chest
        assertFalse(CompanionRules.Role.FARMER.fights());
        assertFalse(CompanionRules.Role.COLLECTOR.fights());
        for (CompanionRules.Role r : CompanionRules.Role.values())
            assertEquals(r == CompanionRules.Role.FARMER || r == CompanionRules.Role.COLLECTOR, r.works(), r.id);
    }

    /** One item per role (the issue's "role cycling": a right-click sets a role straight away, no cycle to learn). */
    @Test
    void roleItems() {
        assertEquals(CompanionRules.Role.FIGHTER, CompanionRules.roleFor(CompanionRules.RoleItem.SWORD));
        assertEquals(CompanionRules.Role.GUARD, CompanionRules.roleFor(CompanionRules.RoleItem.SHIELD));
        assertEquals(CompanionRules.Role.FOLLOW, CompanionRules.roleFor(CompanionRules.RoleItem.BONE));
        assertEquals(CompanionRules.Role.FARMER, CompanionRules.roleFor(CompanionRules.RoleItem.HOE));
        assertEquals(CompanionRules.Role.COLLECTOR, CompanionRules.roleFor(CompanionRules.RoleItem.HOPPER));
        assertNull(CompanionRules.roleFor(CompanionRules.RoleItem.OTHER), "other items go on to vanilla");
        // every role can be reached, and setting one twice keeps it
        java.util.Set<CompanionRules.Role> reached = java.util.EnumSet.noneOf(CompanionRules.Role.class);
        for (CompanionRules.RoleItem i : CompanionRules.RoleItem.values()) {
            CompanionRules.Role r = CompanionRules.roleFor(i);
            if (r != null) {
                reached.add(r);
                assertEquals(r, CompanionRules.roleFor(i));
            }
        }
        assertEquals(java.util.EnumSet.allOf(CompanionRules.Role.class), reached);
    }

    @Test
    void guardLetsGoFarOut() {
        assertFalse(CompanionRules.beyondGuard(0, 8));
        assertFalse(CompanionRules.beyondGuard(12 * 12, 8), "the radius plus the slack");
        assertTrue(CompanionRules.beyondGuard(12.1 * 12.1, 8));
        assertTrue(CompanionRules.beyondGuard(7 * 7, 2));
    }

    private static CompanionRules.Target mob() {
        return new CompanionRules.Target(true, false, false, false, false, false, false, false);
    }

    @Test
    void targetFilter() {
        CompanionRules.Target zombie = mob();
        CompanionRules.Target player = new CompanionRules.Target(false, true, false, false, false, false, false, false);
        CompanionRules.Target owner = new CompanionRules.Target(false, true, true, false, false, false, false, false);
        CompanionRules.Target pet = new CompanionRules.Target(true, false, false, true, false, false, false, false);
        CompanionRules.Target villager = new CompanionRules.Target(true, false, false, false, true, false, false, false);
        CompanionRules.Target golem = new CompanionRules.Target(true, false, false, false, false, true, false, false);
        CompanionRules.Target companion = new CompanionRules.Target(true, false, false, true, false, false, true, false);
        CompanionRules.Target creeper = new CompanionRules.Target(true, false, false, false, false, false, false, true);
        CompanionRules.Target armorStand = new CompanionRules.Target(false, false, false, false, false, false, false, false);
        for (CompanionRules.Role r : new CompanionRules.Role[]{CompanionRules.Role.FIGHTER, CompanionRules.Role.GUARD}) {
            assertTrue(CompanionRules.mayTarget(r, zombie), r + ": a mob");
            assertFalse(CompanionRules.mayTarget(r, player), r + ": never a player");
            assertFalse(CompanionRules.mayTarget(r, owner), r + ": never its owner");
            assertFalse(CompanionRules.mayTarget(r, pet), r + ": never a pet");
            assertFalse(CompanionRules.mayTarget(r, villager), r + ": never a villager");
            assertFalse(CompanionRules.mayTarget(r, golem), r + ": never a golem");
            assertFalse(CompanionRules.mayTarget(r, companion), r + ": never another companion");
            assertFalse(CompanionRules.mayTarget(r, creeper), r + ": never a creeper");
            assertFalse(CompanionRules.mayTarget(r, armorStand), r + ": never an armor stand");
        }
        assertFalse(CompanionRules.mayTarget(CompanionRules.Role.FOLLOW, zombie), "Follow never fights");
        // an untamed companion (from /summon) still counts as a companion
        assertFalse(CompanionRules.mayTarget(CompanionRules.Role.FIGHTER, new CompanionRules.Target(true, false, false, false, false, false, true, false)));
    }

    @Test
    void regrowCostRisesFourTimesPerTier() {
        assertEquals(1_000_000L, CompanionRules.regrowEnergy(1_000_000L, 0), "Draconium");
        assertEquals(4_000_000L, CompanionRules.regrowEnergy(1_000_000L, 1), "Wyvern");
        assertEquals(64_000_000L, CompanionRules.regrowEnergy(1_000_000L, 3), "Chaos");
        assertEquals(64_000_000L, CompanionRules.regrowEnergy(1_000_000L, 9), "an unknown tier counts as the top one");
        assertEquals(1_000_000L, CompanionRules.regrowEnergy(1_000_000L, -1), "a negative tier counts as the first");
        assertEquals(0L, CompanionRules.regrowEnergy(0L, 2), "free when the server sets 0");
        assertEquals(Long.MAX_VALUE, CompanionRules.regrowEnergy(Long.MAX_VALUE / 2, 3), "no overflow");
    }

    @Test
    void regrowPerTickCoversTheWholeCost() {
        assertEquals(1667L, CompanionRules.regrowPerTick(1_000_000L, 600), "rounded up");
        assertTrue(CompanionRules.regrowPerTick(1_000_000L, 600) * 600 >= 1_000_000L, "the ticks pay all of it");
        assertEquals(500L, CompanionRules.regrowPerTick(1_000L, 2));
        assertEquals(0L, CompanionRules.regrowPerTick(0L, 600), "free");
        assertEquals(1_000L, CompanionRules.regrowPerTick(1_000L, 0), "no time: all in one tick");
    }

    @Test
    void chargerBufferHoldsOneTickOfEveryTier() {
        // #617: a Chaos upgrade costs 64M; over 2 seconds (40 ticks) that is 1.6M a tick, above the old 1M buffer
        for (int seconds = 1; seconds <= 3600; seconds++) {
            int ticks = seconds * 20;
            long cap = CompanionRules.chargerCapacity(1_000_000L, ticks, 1_000L);
            for (int tier = 0; tier <= CompanionRules.MAX_TIER; tier++)
                assertTrue(cap >= CompanionRules.regrowPerTick(CompanionRules.regrowEnergy(1_000_000L, tier), ticks),
                        "tier " + tier + " at " + seconds + " s fits in the buffer");
        }
        assertEquals(1_600_000L, CompanionRules.chargerCapacity(1_000_000L, 40, 1_000L), "Chaos over 2 s: one tick of it");
        assertEquals(1_000_000L, CompanionRules.chargerCapacity(1_000_000L, 600, 1_000L), "the default: a Draconium regrowth");
        assertEquals(200_000L, CompanionRules.chargerCapacity(0L, 600, 10_000L), "free regrowth: still 20 heals");
        assertEquals(1_000L, CompanionRules.chargerCapacity(0L, 600, 0L), "never below 1,000");
    }

    @Test
    void craftExtraMatchesTheRecipes() throws java.io.IOException {
        // #627: the upgrade tooltip names four of the crafting recipe's extra item
        for (int tier = 1; tier <= CompanionRules.MAX_TIER; tier++) {
            java.nio.file.Path recipe = java.nio.file.Path.of("src/main/resources/data/draconicascension/recipe/crystal_companion/upgrade_"
                    + CompanionRules.TIER_NAMES[tier] + ".json");
            String json = java.nio.file.Files.readString(recipe);
            String extra = "\"" + CompanionRules.CRAFT_EXTRA[tier] + "\"";
            int n = 0;
            for (int i = json.indexOf(extra); i >= 0; i = json.indexOf(extra, i + 1)) n++;
            assertEquals(4, n, recipe + " has four " + CompanionRules.CRAFT_EXTRA[tier]);
            assertTrue(json.contains("\"tier\": " + tier), recipe + " makes tier " + tier);
        }
    }

    @Test
    void chargerHealsFastOnTopSlowlyNear() {
        assertEquals(CompanionRules.HEAL_ON_TOP_TICKS, CompanionRules.healEvery(true, 0), "on top: every second");
        assertEquals(20, CompanionRules.HEAL_ON_TOP_TICKS);
        assertEquals(CompanionRules.HEAL_NEAR_TICKS, CompanionRules.healEvery(false, 7.9 * 7.9), "near: every 5 seconds");
        assertEquals(100, CompanionRules.HEAL_NEAR_TICKS);
        assertEquals(CompanionRules.HEAL_NEAR_TICKS, CompanionRules.healEvery(false, 64), "8 blocks is still near");
        assertEquals(0, CompanionRules.healEvery(false, 8.1 * 8.1), "further out: not at all");
    }

    @Test
    void shardsHealOnlyWhenHurt() {
        assertTrue(CompanionRules.eatsShard(10, 30));
        assertFalse(CompanionRules.eatsShard(30, 30), "a shard is never wasted at full health");
    }

    // ---- part 4 ----

    @Test
    void ripeOnlyAtFullAge() {
        assertTrue(CompanionRules.ripe(7, 7), "wheat at 7");
        assertFalse(CompanionRules.ripe(6, 7), "wheat at 6 is young");
        assertTrue(CompanionRules.ripe(3, 3), "beetroot or nether wart at 3");
        assertFalse(CompanionRules.ripe(0, 0), "no age at all: never");
        assertTrue(CompanionRules.wantsBonemeal(0, 7));
        assertFalse(CompanionRules.wantsBonemeal(7, 7), "a ripe crop gets no bone meal");
        for (int age = 0; age <= 7; age++)
            assertNotEquals(CompanionRules.ripe(age, 7), CompanionRules.wantsBonemeal(age, 7), "a crop is either ripe or young: " + age);
    }

    @Test
    void replantsFromTheChestFirst() {
        assertEquals(CompanionRules.SeedFrom.CHEST, CompanionRules.seedFrom(5, 2));
        assertEquals(CompanionRules.SeedFrom.CHEST, CompanionRules.seedFrom(1, 0));
        assertEquals(CompanionRules.SeedFrom.DROPS, CompanionRules.seedFrom(0, 3), "no seeds in the chest: from the harvest");
        assertEquals(CompanionRules.SeedFrom.NONE, CompanionRules.seedFrom(0, 0), "none at all: the spot stays empty");
    }

    @Test
    void bonemealIsSparing() {
        assertFalse(CompanionRules.bonemealReady(150, 100, CompanionRules.BONEMEAL_EVERY));
        assertTrue(CompanionRules.bonemealReady(200, 100, CompanionRules.BONEMEAL_EVERY));
        assertTrue(CompanionRules.bonemealReady(0, Long.MIN_VALUE / 2, CompanionRules.BONEMEAL_EVERY), "the first one at once");
        assertTrue(CompanionRules.BONEMEAL_EVERY >= 60, "no more than one every few seconds");
    }

    static CompanionRules.Loose loose(boolean delay, boolean thrown, int age, boolean prevent, boolean tag, boolean holder) {
        return new CompanionRules.Loose(delay, thrown, age, prevent, tag, holder, false);
    }

    @Test
    void pickupFilter() {
        assertTrue(CompanionRules.mayCollect(loose(false, false, 0, false, false, false)), "a mob drop, at once");
        assertFalse(CompanionRules.mayCollect(loose(true, false, 500, false, false, false)), "a pickup delay");
        assertFalse(CompanionRules.mayCollect(loose(false, true, 20, false, false, false)), "a player just threw it");
        assertTrue(CompanionRules.mayCollect(loose(false, true, CompanionRules.THROWN_GRACE, false, false, false)), "thrown a while ago");
        assertFalse(CompanionRules.mayCollect(loose(false, false, 500, true, false, false)), "PreventRemoteMovement, as for magnets");
        assertFalse(CompanionRules.mayCollect(loose(false, false, 500, false, true, false)), "in the never-collect tag");
        assertFalse(CompanionRules.mayCollect(loose(false, false, 500, false, false, true)), "a companion's own core or item");
        // #621: another player's thrown item or death drop, however old, is never taken
        assertFalse(CompanionRules.mayCollect(new CompanionRules.Loose(false, true, 100_000, false, false, false, true)), "another player threw it");
        assertFalse(CompanionRules.mayCollect(new CompanionRules.Loose(false, false, 100_000, false, false, false, true)), "another player's death drop");
        assertEquals("PreventRemoteMovement", CompanionRules.PREVENT_REMOTE_MOVEMENT, "the name other mods use");
    }

    @Test
    void xpIsHeldUpToTheLimit() {
        assertEquals(7, CompanionRules.xpTaken(0, 7));
        assertEquals(0, CompanionRules.xpTaken(CompanionRules.XP_MAX - 3, 7), "whole orbs only");
        assertEquals(3, CompanionRules.xpTaken(CompanionRules.XP_MAX - 3, 3));
        assertEquals(0, CompanionRules.xpTaken(0, 0));
    }

    @Test
    void workPlace() {
        assertEquals(CompanionRules.WorkStatus.NO_CHEST, CompanionRules.workStatus(false, true, 0));
        assertEquals(CompanionRules.WorkStatus.WORKING, CompanionRules.workStatus(true, true, 100));
        assertEquals(CompanionRules.WorkStatus.TOO_FAR, CompanionRules.workStatus(true, false, 0), "another dimension");
        int r = CompanionRules.WORK_REACH;
        assertEquals(CompanionRules.WorkStatus.WORKING, CompanionRules.workStatus(true, true, (double) r * r));
        assertEquals(CompanionRules.WorkStatus.TOO_FAR, CompanionRules.workStatus(true, true, (double) r * r + 1));
        for (CompanionRules.WorkStatus s : CompanionRules.WorkStatus.values()) assertEquals(s, CompanionRules.WorkStatus.fromId(s.id));
    }

    /** The scan covers every block of the area once per pass, the chest's level first, at a bounded cost per scan. */
    @Test
    void scanCoversTheAreaOnce() {
        int r = CompanionRules.WORK_RADIUS, h = CompanionRules.FARM_HEIGHT;
        int total = CompanionRules.areaBlocks(r, h);
        assertEquals(17 * 17 * 5, total);
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (int i = 0; i < total; i++) {
            int[] o = CompanionRules.areaOffset(i, r, h);
            assertTrue(Math.abs(o[0]) <= r && Math.abs(o[2]) <= r && Math.abs(o[1]) <= h, java.util.Arrays.toString(o));
            assertTrue(seen.add(o[0] + "," + o[1] + "," + o[2]), "twice: " + java.util.Arrays.toString(o));
            if (i < 17 * 17) assertEquals(0, o[1], "the chest's level first");
        }
        int cursor = 0, scans = 0;
        do {
            cursor = CompanionRules.nextCursor(cursor, CompanionRules.SCAN_MAX, total);
            scans++;
        } while (cursor != 0);
        assertEquals((total + CompanionRules.SCAN_MAX - 1) / CompanionRules.SCAN_MAX, scans, "a full pass in a few scans");
        assertTrue(scans * CompanionRules.SCAN_EVERY <= 200, "a whole pass within 10 seconds at the largest default");
    }

    // ---- part 5: tiers ----

    @Test
    void tierTableRisesEveryTier() {
        assertEquals(4, CompanionRules.TIERS.length, "Draconium, Wyvern, Draconic, Chaos");
        assertEquals(CompanionRules.TIER_NAMES.length, CompanionRules.TIERS.length, "a name per tier");
        assertEquals(CompanionRules.BASE_HEALTH, CompanionRules.stats(0).health(), "the first tier keeps part 1's health");
        assertEquals(1.0, CompanionRules.stats(0).damageMul(), "the first tier bites for the server's damage");
        assertEquals(0, CompanionRules.stats(0).workBonus(), "the first tier works the server's radius");
        float[] scales = {1.0F, 1.15F, 1.3F, 1.5F};
        int[] pouch = {0, 3, 6, 9};
        for (int t = 0; t < 4; t++) {
            assertEquals(scales[t], CompanionRules.stats(t).scale(), 1e-6, "the owner's sizes");
            assertEquals(pouch[t], CompanionRules.pouchSlots(t), "pouch slots");
            if (t == 0) continue;
            CompanionRules.TierStats lo = CompanionRules.stats(t - 1), hi = CompanionRules.stats(t);
            assertTrue(hi.health() > lo.health(), "more health at tier " + t);
            assertTrue(hi.damageMul() > lo.damageMul(), "a harder bite at tier " + t);
            assertTrue(hi.speed() > lo.speed(), "faster at tier " + t);
            assertTrue(hi.workBonus() > lo.workBonus(), "a wider work area at tier " + t);
        }
        assertTrue(CompanionRules.MAX_POUCH >= CompanionRules.pouchSlots(CompanionRules.MAX_TIER), "the creature's pouch holds the biggest tier's");
        assertEquals(7.0, CompanionRules.damage(5.0, 1), 1e-9, "Wyvern: 1.4 times the server's damage");
        assertEquals(14.0, CompanionRules.damage(5.0, 3), 1e-9, "Chaos: 2.8 times");
        assertEquals(14, CompanionRules.workRadius(8, 3), "Chaos works 6 blocks further");
        assertEquals(CompanionRules.stats(3), CompanionRules.stats(9), "an unknown tier reads as the nearest");
        assertEquals(CompanionRules.stats(0), CompanionRules.stats(-1));
        assertEquals("chaos", CompanionRules.tierName(3));
    }

    @Test
    void tierBites() {
        assertEquals(CompanionRules.Bite.PLAIN, CompanionRules.stats(0).bite());
        assertEquals(CompanionRules.Bite.SLOW, CompanionRules.stats(1).bite(), "Wyvern slows");
        assertEquals(CompanionRules.Bite.KNOCKBACK, CompanionRules.stats(2).bite(), "Draconic knocks back");
        assertEquals(CompanionRules.Bite.CHAOS, CompanionRules.stats(3).bite(), "Chaos deals chaos damage");
    }

    @Test
    void upgradeGoesOneTierUp() {
        assertEquals(1, CompanionRules.upgradeTo(0));
        assertEquals(2, CompanionRules.upgradeTo(1));
        assertEquals(3, CompanionRules.upgradeTo(2));
        assertEquals(-1, CompanionRules.upgradeTo(3), "Chaos is the top");
        assertEquals(-1, CompanionRules.upgradeTo(7), "nothing past the top");
        // the charger's cost of an upgrade is the target tier's regrow cost: 4 times per tier
        long base = CompanionRules.REGROW_ENERGY;
        assertEquals(base * 4, CompanionRules.regrowEnergy(base, CompanionRules.upgradeTo(0)));
        assertEquals(base * 64, CompanionRules.regrowEnergy(base, CompanionRules.upgradeTo(2)));
    }

    @Test
    void lastStandOncePerDay() {
        long day = CompanionRules.LAST_STAND_COOLDOWN;
        assertEquals(24_000L, day, "one in-game day");
        assertFalse(CompanionRules.lastStandReady(0, 1000, CompanionRules.NEVER), "Draconium has none");
        assertFalse(CompanionRules.lastStandReady(1, 1000, CompanionRules.NEVER), "Wyvern has none");
        assertTrue(CompanionRules.lastStandReady(2, 1000, CompanionRules.NEVER), "Draconic: never used, ready");
        assertTrue(CompanionRules.lastStandReady(3, 0, CompanionRules.NEVER), "Chaos: ready at the world's first tick");
        assertFalse(CompanionRules.lastStandReady(2, 5000 + day - 1, 5000), "used: not again within the day");
        assertTrue(CompanionRules.lastStandReady(2, 5000 + day, 5000), "ready a day later");
        assertTrue(CompanionRules.lastStandReady(3, 100, 5000), "the clock went back (another world): ready, never stuck");
        assertEquals(day - 10, CompanionRules.lastStandLeft(5010, 5000));
        assertEquals(0, CompanionRules.lastStandLeft(5000 + day + 5, 5000));
        assertEquals(0, CompanionRules.lastStandLeft(10, CompanionRules.NEVER));
    }

    // ---- part 6 ----

    @Test
    void whistleCallsOnlyFollowersThatAreReachable() {
        assertEquals(CompanionRules.Call.CALL, CompanionRules.whistle(CompanionRules.Role.FOLLOW, false, false, true, true));
        assertEquals(CompanionRules.Call.CALL, CompanionRules.whistle(CompanionRules.Role.FIGHTER, false, false, true, true));
        assertEquals(CompanionRules.Call.STAYS, CompanionRules.whistle(CompanionRules.Role.FOLLOW, true, false, true, true), "sitting");
        assertEquals(CompanionRules.Call.STAYS, CompanionRules.whistle(CompanionRules.Role.FOLLOW, false, true, true, true), "on a lead");
        for (CompanionRules.Role r : new CompanionRules.Role[]{CompanionRules.Role.GUARD, CompanionRules.Role.FARMER, CompanionRules.Role.COLLECTOR})
            assertEquals(CompanionRules.Call.STAYS, CompanionRules.whistle(r, false, false, true, true), r + " stays at its place");
        assertEquals(CompanionRules.Call.OTHER_DIMENSION, CompanionRules.whistle(CompanionRules.Role.FOLLOW, false, false, false, true));
        assertEquals(CompanionRules.Call.UNLOADED, CompanionRules.whistle(CompanionRules.Role.FOLLOW, false, false, false, false), "never loads a chunk");
    }

    @Test
    void stemFruitAndCocoa() {
        // a fruit at the origin, the stem east of it (dx +1) facing west (-1): its fruit
        assertTrue(CompanionRules.stemFaces(1, 0, -1, 0));
        assertTrue(CompanionRules.stemFaces(0, -1, 0, 1));
        assertFalse(CompanionRules.stemFaces(1, 0, 1, 0), "the stem faces away: another block's fruit");
        assertFalse(CompanionRules.stemFaces(1, 0, 0, 1), "faces sideways");
        assertFalse(CompanionRules.stemFaces(0, 0, 0, 0));
        assertTrue(CompanionRules.replants(CompanionRules.Harvest.CROP));
        assertTrue(CompanionRules.replants(CompanionRules.Harvest.COCOA), "cocoa is planted again on its log");
        assertFalse(CompanionRules.replants(CompanionRules.Harvest.FRUIT), "a fruit grows back from its stem: nothing planted, the stem kept");
        assertTrue(CompanionRules.ripe(2, CompanionRules.COCOA_MAX_AGE));
        assertFalse(CompanionRules.ripe(1, CompanionRules.COCOA_MAX_AGE));
        assertTrue(CompanionRules.wantsBonemeal(1, CompanionRules.COCOA_MAX_AGE));
    }

    @Test
    void givenXpIsNeverTakenBack() {
        assertTrue(CompanionRules.mayTakeOrb(false), "a mob's orb");
        assertFalse(CompanionRules.mayTakeOrb(true), "an orb a companion gave its owner");
        assertTrue(CompanionRules.receivesXp(false, false));
        assertFalse(CompanionRules.receivesXp(true, false), "never a fake player (a machine)");
        assertFalse(CompanionRules.receivesXp(false, true), "never a spectator");
        assertEquals("draconicascension:companion_given", CompanionRules.GIVEN_XP);
    }

    @Test
    void dyeRules() {
        assertEquals(CompanionRules.NO_DYE, CompanionRules.clampDye(-5));
        assertEquals(CompanionRules.NO_DYE, CompanionRules.clampDye(16), "an unknown colour reads as none");
        assertEquals(15, CompanionRules.clampDye(15));
        assertEquals(4, CompanionRules.dyeAfter(4, false));
        assertEquals(CompanionRules.NO_DYE, CompanionRules.dyeAfter(4, true), "sneaking washes it off");
        assertTrue(CompanionRules.dyeChanges(CompanionRules.NO_DYE, 4, false));
        assertFalse(CompanionRules.dyeChanges(4, 4, false), "the same colour again uses no dye");
        assertFalse(CompanionRules.dyeChanges(CompanionRules.NO_DYE, 4, true), "nothing to wash off");
        assertTrue(CompanionRules.dyeChanges(4, 7, true));
    }
}
