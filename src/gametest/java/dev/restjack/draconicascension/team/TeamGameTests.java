package dev.restjack.draconicascension.team;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.celestial.CelestialTile;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
import dev.restjack.draconicascension.grinder.MobGrinders;
import dev.restjack.draconicascension.pedestal.PedestalTile;
import dev.restjack.draconicascension.rift.RiftData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;

import dev.restjack.draconicascension.deco.TrophyPedestalTile;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Issue #14: team access on the real blocks, for an owner, a teammate, a stranger and an operator. FTB Teams is not on
 * the GameTest server, so the team comes from the built-in {@code /rift party} list (the last of {@code RiftTeams}'
 * sources); the players are NeoForge {@link FakePlayer}s, the operator one with game-master permissions. Each block is
 * placed through its item, so the owner is set the way it is in play.
 */
public final class TeamGameTests {
    private TeamGameTests() {}

    /** Every owned DA block with an item of its own (the Compact Core gets its owner differently; the Core Monitor joined in #123; the Rift Meter left in #107, it is a Monitor now). */
    static final List<String> OWNED = List.of("drake_ward_crystal", "drake_field_crystal", "drake_solar_crystal", "drake_rift_crystal",
            "drake_rift_charger", "drake_dislocator_pedestal", "wyvern_celestial_manipulator", "wyvern_mob_grinder",
            "drake_compact_generator", "drake_sensor", "wyvern_rift_magnet", "crystal_catalyst", "fusion_conductor",
            "drake_trophy_pedestal", // #127
            "core_monitor"); // #123: the placer owns it, like every other block

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> list = new ArrayList<>();
        for (String id : OWNED)
            list.add(new DAGameTests.Test("team_access_" + id, DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> settings(h, c, id))));
        list.add(new DAGameTests.Test("team_access_pedestal_use", DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> pedestalUse(h, c))));
        list.add(new DAGameTests.Test("team_access_celestial_lock", DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> celestialLock(h, c))));
        list.add(new DAGameTests.Test("team_access_grinder_refuses_stranger", DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> grinderRefuses(h, c))));
        list.add(new DAGameTests.Test("team_access_trophy_stranger_break", DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> trophyStrangerBreak(h, c))));
        list.add(new DAGameTests.Test("team_access_trophy_team_break", DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> trophyTeamBreak(h, c))));
        list.add(new DAGameTests.Test("team_access_trophy_explosion", DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> trophyExplosion(h, c))));
        list.add(new DAGameTests.Test("team_access_core_monitor_relink", DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> monitorRelink(h, c))));
        list.add(new DAGameTests.Test("team_access_who", DAGameTests.AIR_5x4x5, 40, h -> withCast(h, c -> who(h, c))));
        list.add(new DAGameTests.Test("team_access_ward_lock_break", DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> wardLockBreak(h, c))));
        list.add(new DAGameTests.Test("team_access_scythe_ally", DAGameTests.AIR_5x4x5, 40, h -> withCast(h, c -> scytheAlly(h, c))));
        list.add(new DAGameTests.Test("team_access_unowned_is_claimed", DAGameTests.AIR_5x4x5, 40, h -> withCast(h, c -> unownedClaimed(h, c))));
        return list;
    }

    // ------------------------------------------------------------------ players

    /** The four players; the owner and the mate share a /rift party. */
    record Cast(ServerPlayer owner, ServerPlayer mate, ServerPlayer stranger, ServerPlayer op) {}

    static ServerPlayer fake(GameTestHelper h, String role, boolean op) {
        UUID id = UUID.randomUUID();
        GameProfile profile = new GameProfile(id, "da-" + role + "-" + id.toString().substring(0, 6));
        if (!op) return new FakePlayer(h.getLevel(), profile);
        return new FakePlayer(h.getLevel(), profile) {
            @Override
            public PermissionSet permissions() {
                return LevelBasedPermissionSet.GAMEMASTER;
            }
        };
    }

    /** Runs a test with a fresh cast and party, and removes the party again (also when the test fails). */
    static void withCast(GameTestHelper h, Consumer<Cast> test) {
        Cast c = new Cast(fake(h, "owner", false), fake(h, "mate", false), fake(h, "stranger", false), fake(h, "op", true));
        RiftData d = RiftData.get(h.getLevel().getServer());
        UUID leader = c.owner().getUUID();
        d.parties.put(leader, new HashSet<>(Set.of(c.owner().getUUID(), c.mate().getUUID())));
        d.partyNames.put(leader, "test party");
        try {
            h.assertTrue(TeamAccess.sameTeam(c.mate(), leader), "the party makes the owner and the mate one team");
            h.assertFalse(TeamAccess.sameTeam(c.stranger(), leader), "the stranger is in no team");
            test.accept(c);
        } finally {
            d.parties.remove(leader);
            d.partyNames.remove(leader);
        }
        h.succeed();
    }

    static BlockEntity place(GameTestHelper h, ServerPlayer player, String id, BlockPos at) {
        Block block = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(MODID, id));
        h.assertTrue(block != Blocks.AIR, "no block " + id);
        ItemStack stack = new ItemStack(block.asItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.placeAt(player, stack, at.below(), Direction.UP); // clicks the (air) block at `at`, which the new block replaces
        h.assertBlockPresent(block, at);
        BlockEntity be = h.getBlockEntity(at, BlockEntity.class);
        h.assertTrue(be != null, id + " has no block entity");
        return be;
    }

    static Owned placeOwned(GameTestHelper h, Cast c, String id) {
        BlockEntity be = place(h, c.owner(), id, new BlockPos(4, 1, 4));
        h.assertTrue(be instanceof Owned, id + " is not an Owned block");
        Owned o = (Owned) be;
        h.assertValueEqual(o.accessOwner(), c.owner().getUUID(), id + " owner");
        return o;
    }

    // ------------------------------------------------------------------ tests

    /** #135: the one shared check on a real server, with the /rift party as the team (no FTB Teams, so no allies). */
    static void who(GameTestHelper h, Cast c) {
        UUID owner = c.owner().getUUID();
        TeamRules.Who own = TeamAccess.who(owner, c.owner()), mate = TeamAccess.who(owner, c.mate()),
                stranger = TeamAccess.who(owner, c.stranger()), op = TeamAccess.who(owner, c.op());
        h.assertTrue(own.owner() && own.member() && !own.op(), "owner");
        h.assertTrue(!mate.owner() && mate.team() && mate.mayEdit(), "teammate");
        h.assertTrue(!stranger.member() && !stranger.ally() && !stranger.mayEdit(), "stranger");
        h.assertTrue(op.op() && !op.member() && op.mayEdit() && !op.friend(), "op: settings yes, claims and wards no");
        h.assertTrue(TeamAccess.who(null, c.stranger()).mayEdit(), "nobody owns it: open");
        h.assertFalse(TeamAccess.who(h.getLevel().getServer(), owner, c.op().getUUID()).op(), "offline checks never count ops");
        for (ServerPlayer p : List.of(c.owner(), c.mate(), c.stranger(), c.op()))
            h.assertValueEqual(TeamAccess.who(owner, p).mayEdit(), TeamRules.mayEdit(TeamAccess.isOp(p), owner, p.getUUID(), TeamAccess.sameTeam(p, owner)), "same as the old rule");
    }

    /** Settings and breaking on every owned block: owner, teammate and op yes, stranger no. */
    static void settings(GameTestHelper h, Cast c, String id) {
        Owned o = placeOwned(h, c, id);
        BlockEntity be = (BlockEntity) o;
        h.assertTrue(o.allowsEdit(c.owner()), id + ": the owner may change it");
        h.assertTrue(o.allowsEdit(c.mate()), id + ": the owner's team may change it");
        h.assertFalse(o.allowsEdit(c.stranger()), id + ": a stranger may not change it");
        h.assertTrue(o.allowsEdit(c.op()), id + ": an operator may change it");
        // the break switch: off (the default) lets anyone break; on, only who may change it
        h.assertTrue(TeamProtection.mayBreak(false, be, c.stranger()), id + ": switch off, a stranger may break it");
        h.assertFalse(TeamProtection.mayBreak(true, be, c.stranger()), id + ": switch on, a stranger may not break it");
        h.assertTrue(TeamProtection.mayBreak(true, be, c.mate()), id + ": switch on, the team may break it");
        h.assertTrue(TeamProtection.mayBreak(true, be, c.op()), id + ": switch on, an operator may break it");
    }

    /**
     * #161: with the break switch on, breaking follows the Ward Crystal's own lock: Owner lock on, or Sharing on
     * Personal, stops the teammate too; the owner and an op still may.
     */
    static void wardLockBreak(GameTestHelper h, Cast c) {
        dev.restjack.draconicascension.ward.WardCrystalTile w = (dev.restjack.draconicascension.ward.WardCrystalTile) placeOwned(h, c, "drake_ward_crystal");
        h.assertTrue(TeamProtection.mayBreak(true, w, c.mate()), "ward, team sharing: the team may break it");
        net.minecraft.nbt.CompoundTag lock = new net.minecraft.nbt.CompoundTag();
        lock.putBoolean("lock", true);
        w.applySettings(lock, false, true);
        h.assertFalse(TeamProtection.mayBreak(true, w, c.mate()), "ward, owner lock: the team may not break it");
        h.assertTrue(TeamProtection.mayBreak(false, w, c.mate()), "ward, owner lock, switch off: anyone may");
        h.assertTrue(TeamProtection.mayBreak(true, w, c.owner()), "ward, owner lock: the owner may");
        h.assertTrue(TeamProtection.mayBreak(true, w, c.op()), "ward, owner lock: an op may");
        h.assertFalse(TeamProtection.mayBreak(true, w, c.stranger()), "ward, owner lock: a stranger may not");
        net.minecraft.nbt.CompoundTag personal = new net.minecraft.nbt.CompoundTag();
        personal.putBoolean("lock", false);
        personal.putInt("share", dev.restjack.draconicascension.ward.WardLogic.SHARE_PRIVATE);
        w.applySettings(personal, false, true);
        h.assertFalse(TeamProtection.mayBreak(true, w, c.mate()), "ward, Personal: the team may not break it");
        h.assertTrue(TeamProtection.mayBreak(true, w, c.owner()), "ward, Personal: the owner may");
        h.assertValueEqual(w.refusal().getString(), TeamAccess.blockedPersonal(w.accessOwnerName()).getString(), "ward, Personal: the break line names the owner");
    }

    /** #161: the Scythe spares the swinger's team from the shared check (here the /rift party), not only scoreboard teams. */
    static void scytheAlly(GameTestHelper h, Cast c) {
        h.assertTrue(dev.restjack.draconicascension.scythe.ScytheItem.ally(c.owner(), c.mate()), "scythe: the party mate is spared");
        h.assertTrue(dev.restjack.draconicascension.scythe.ScytheItem.ally(c.mate(), c.owner()), "scythe: both ways");
        h.assertFalse(dev.restjack.draconicascension.scythe.ScytheItem.ally(c.owner(), c.stranger()), "scythe: a stranger is not");
        h.assertFalse(dev.restjack.draconicascension.scythe.ScytheItem.ally(c.owner(), c.op()), "scythe: an op is not on the team");
        // #162: pets count by their owner: a mate's dog and the swinger's own dog are spared, a stranger's is not
        h.assertTrue(dev.restjack.draconicascension.scythe.ScytheItem.ally(c.owner(), dog(h, c.mate(), 1)), "scythe: the mate's dog is spared");
        h.assertTrue(dev.restjack.draconicascension.scythe.ScytheItem.ally(c.owner(), dog(h, c.owner(), 2)), "scythe: the swinger's own dog is spared");
        h.assertFalse(dev.restjack.draconicascension.scythe.ScytheItem.ally(c.owner(), dog(h, c.stranger(), 3)), "scythe: a stranger's dog is not");
        h.assertFalse(dev.restjack.draconicascension.scythe.ScytheItem.ally(c.owner(), h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.WOLF, new BlockPos(1, 1, 3))), "scythe: a wild wolf is not");
    }

    /** A wolf tamed by {@code owner} (by id: the fake players are not in the world). */
    static net.minecraft.world.entity.animal.wolf.Wolf dog(GameTestHelper h, ServerPlayer owner, int x) {
        net.minecraft.world.entity.animal.wolf.Wolf w = h.spawnWithNoFreeWill(net.minecraft.world.entity.EntityType.WOLF, new BlockPos(x, 1, 1));
        w.setTame(true, false);
        w.setOwnerReference(net.minecraft.world.entity.EntityReference.of(owner.getUUID()));
        return w;
    }

    /** A Portal Pedestal starts on Team use: owner and team walk through, a stranger does not. */
    static void pedestalUse(GameTestHelper h, Cast c) {
        PedestalTile p = (PedestalTile) placeOwned(h, c, "drake_dislocator_pedestal");
        h.assertTrue(p.mayUse(c.owner().getUUID()), "pedestal: owner");
        h.assertTrue(p.mayUse(c.mate().getUUID()), "pedestal: team (default access Team)");
        h.assertFalse(p.mayUse(c.stranger().getUUID()), "pedestal: stranger");
        h.assertTrue(p.mayEdit(c.op()), "pedestal: an operator may change it");
    }

    /** Celestial Manipulator (Wyvern: Public by default) with the team lock on. */
    static void celestialLock(GameTestHelper h, Cast c) {
        CelestialTile t = (CelestialTile) placeOwned(h, c, "wyvern_celestial_manipulator");
        h.assertTrue(t.mayUse(c.stranger()), "celestial: Public, a stranger may use it");
        t.ownerOnly.set(true);
        h.assertTrue(t.mayUse(c.owner()), "celestial lock: owner");
        h.assertTrue(t.mayUse(c.mate()), "celestial lock: team");
        h.assertFalse(t.mayUse(c.stranger()), "celestial lock: stranger");
        h.assertTrue(t.mayUse(c.op()), "celestial lock: operator");
    }

    /** The Mob Grinder's own setting path refuses a stranger and keeps the owner. */
    static void grinderRefuses(GameTestHelper h, Cast c) {
        MobGrinderTile t = (MobGrinderTile) placeOwned(h, c, "wyvern_mob_grinder");
        h.assertFalse(t.mayEdit(c.stranger()), "grinder: stranger refused");
        h.assertTrue(t.mayEdit(c.mate()), "grinder: team allowed");
        h.assertValueEqual(t.owner.get(), c.owner().getUUID(), "grinder owner after the team edited it");
    }

    /** A machine nobody owns (placed by /setblock or a machine) is open, and the first editor claims it. */
    static void unownedClaimed(GameTestHelper h, Cast c) {
        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at, MobGrinders.BLOCK_LIST.getFirst().get());
        MobGrinderTile t = h.getBlockEntity(at, MobGrinderTile.class);
        h.assertTrue(t.accessOwner() == null, "a /setblock grinder has no owner");
        h.assertTrue(TeamProtection.mayBreak(true, t, c.stranger()), "nobody owns it: anyone may break it");
        h.assertTrue(t.mayEdit(c.stranger()), "nobody owns it: the first editor may change it");
        h.assertValueEqual(t.accessOwner(), c.stranger().getUUID(), "the first editor claimed it");
        h.assertFalse(t.mayEdit(c.owner()), "now the claimer's: the earlier owner's party is not its team");
    }

    /**
     * #123: a Core Monitor keeps its owner when a teammate (or an op) relinks it to a core; a monitor nobody owns (set
     * by /setblock, or from before #123) is claimed by the player who links it.
     */
    static void monitorRelink(GameTestHelper h, Cast c) {
        dev.restjack.draconicascension.monitor.TileCoreMonitor m = (dev.restjack.draconicascension.monitor.TileCoreMonitor) placeOwned(h, c, "core_monitor");
        net.minecraft.core.GlobalPos core = net.minecraft.core.GlobalPos.of(h.getLevel().dimension(), h.absolutePos(new BlockPos(1, 1, 1)));
        m.linkScreen(core, c.mate());
        h.assertValueEqual(m.owner.get(), c.owner().getUUID(), "a teammate's relink keeps the owner");
        h.assertTrue(m.isLinked(), "the teammate linked it");
        m.linkScreen(core, c.op());
        h.assertValueEqual(m.owner.get(), c.owner().getUUID(), "an op's relink keeps the owner");
        h.assertFalse(m.allowsEdit(c.stranger()), "a stranger may not change it");

        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at, dev.restjack.draconicascension.DAContent.CORE_MONITOR.get());
        dev.restjack.draconicascension.monitor.TileCoreMonitor free = h.getBlockEntity(at, dev.restjack.draconicascension.monitor.TileCoreMonitor.class);
        h.assertTrue(free.accessOwner() == null, "a /setblock monitor has no owner");
        free.linkScreen(core, c.stranger());
        h.assertValueEqual(free.accessOwner(), c.stranger().getUUID(), "nobody owned it: the linker does now");
    }

    // ------------------------------------------------------------------ #151 trophy pedestal breaking

    /** The owner places a Drake Trophy Pedestal at {@code at} and puts a diamond sword on it. */
    static TrophyPedestalTile trophy(GameTestHelper h, Cast c, BlockPos at) {
        TrophyPedestalTile t = (TrophyPedestalTile) place(h, c.owner(), "drake_trophy_pedestal", at);
        h.assertTrue(t.mayEdit(c.owner()), "the owner may put an item on");
        t.setItem(new ItemStack(Items.DIAMOND_SWORD));
        return t;
    }

    static List<ItemEntity> itemsNear(GameTestHelper h, BlockPos at, Item item) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(at)).inflate(2), e -> e.getItem().is(item));
    }

    /** A real survival break by {@code p} (break event, block hooks and drops as in play). */
    static void breakAs(GameTestHelper h, ServerPlayer p, BlockPos at) {
        h.assertTrue(p.gameMode.destroyBlock(h.absolutePos(at)), "the break went through");
        h.assertBlockPresent(Blocks.AIR, at);
    }

    /** The one dropped pedestal item that must carry the sword, with no loose sword next to it. */
    static ItemStack carriedPedestal(GameTestHelper h, BlockPos at, Item pedestal, String what) {
        h.assertTrue(itemsNear(h, at, Items.DIAMOND_SWORD).isEmpty(), what + ": the sword must not drop loose");
        List<ItemEntity> drops = itemsNear(h, at, pedestal);
        h.assertValueEqual(drops.size(), 1, what + ": one pedestal item drops");
        ItemStack stack = drops.getFirst().getItem();
        h.assertTrue(TrophyPedestalTile.carriedItem(stack, h.getLevel().registryAccess()).is(Items.DIAMOND_SWORD), what + ": the pedestal item carries the sword");
        return drops.getFirst().getItem().copy();
    }

    /**
     * A stranger breaks an owned pedestal: the sword stays on the pedestal item, never in their hands. They place it:
     * the sword is back, the owner is still the owner, and the stranger can't take it. The carried pedestal item, if
     * burnt, drops the sword instead of losing it. A pedestal nobody owns still drops the sword loose.
     */
    static void trophyStrangerBreak(GameTestHelper h, Cast c) {
        BlockPos at = new BlockPos(4, 1, 4);
        TrophyPedestalTile t = trophy(h, c, at);
        Item pedestal = t.getBlockState().getBlock().asItem();
        breakAs(h, c.stranger(), at);
        ItemStack carried = carriedPedestal(h, at, pedestal, "stranger break");
        h.assertFalse(c.stranger().getInventory().contains(new ItemStack(Items.DIAMOND_SWORD)), "the stranger has no sword");
        itemsNear(h, at, pedestal).forEach(e -> e.discard());

        // the stranger places it back: the sword returns, still the owner's
        BlockPos at2 = new BlockPos(2, 1, 2);
        c.stranger().setItemInHand(InteractionHand.MAIN_HAND, carried);
        h.placeAt(c.stranger(), carried, at2.below(), Direction.UP);
        TrophyPedestalTile back = h.getBlockEntity(at2, TrophyPedestalTile.class);
        h.assertTrue(back.item().is(Items.DIAMOND_SWORD), "placing it back puts the sword back on");
        h.assertValueEqual(back.accessOwner(), c.owner().getUUID(), "the owner is kept, not the stranger who placed it");
        c.stranger().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        BlockPos abs2 = h.absolutePos(at2);
        h.getLevel().getBlockState(abs2).useWithoutItem(h.getLevel(), c.stranger(), new BlockHitResult(Vec3.atCenterOf(abs2), Direction.UP, abs2, false));
        h.assertTrue(back.item().is(Items.DIAMOND_SWORD), "the stranger still can't take it out");
        h.assertFalse(c.stranger().getInventory().contains(new ItemStack(Items.DIAMOND_SWORD)), "and has no sword");

        // a carried pedestal item that gets destroyed (lava, fire) drops the sword, not loses it
        breakAs(h, c.stranger(), at2);
        ItemEntity drop = itemsNear(h, at2, pedestal).getFirst();
        drop.getItem().getItem().onDestroyed(drop);
        h.assertValueEqual(itemsNear(h, at2, Items.DIAMOND_SWORD).size(), 1, "a destroyed carried pedestal drops the sword");
        itemsNear(h, at2, Items.DIAMOND_SWORD).forEach(e -> e.discard());
        itemsNear(h, at2, pedestal).forEach(e -> e.discard());

        // nobody owns it (old save, or set by a machine): unchanged, the sword drops loose
        BlockPos at3 = new BlockPos(6, 1, 6);
        h.setBlock(at3, t.getBlockState().getBlock());
        TrophyPedestalTile unowned = h.getBlockEntity(at3, TrophyPedestalTile.class);
        unowned.setItem(new ItemStack(Items.DIAMOND_SWORD));
        breakAs(h, c.stranger(), at3);
        h.assertValueEqual(itemsNear(h, at3, Items.DIAMOND_SWORD).size(), 1, "unowned: the sword drops loose as before");
    }

    /** The owner, their team or an op breaking it: the sword drops loose next to it, as before #151. */
    static void trophyTeamBreak(GameTestHelper h, Cast c) {
        BlockPos[] spots = {new BlockPos(2, 1, 2), new BlockPos(6, 1, 2), new BlockPos(2, 1, 6)};
        ServerPlayer[] who = {c.owner(), c.mate(), c.op()};
        for (int i = 0; i < spots.length; i++) {
            TrophyPedestalTile t = trophy(h, c, spots[i]);
            Item pedestal = t.getBlockState().getBlock().asItem();
            breakAs(h, who[i], spots[i]);
            String name = who[i].getGameProfile().name();
            h.assertValueEqual(itemsNear(h, spots[i], Items.DIAMOND_SWORD).size(), 1, name + ": the sword drops loose");
            List<ItemEntity> pedestals = itemsNear(h, spots[i], pedestal);
            h.assertValueEqual(pedestals.size(), 1, name + ": the pedestal drops");
            h.assertTrue(TrophyPedestalTile.carriedItem(pedestals.getFirst().getItem(), h.getLevel().registryAccess()).isEmpty(),
                    name + ": a plain pedestal");
        }
    }

    /** An explosion (nobody may take items out) keeps the sword on the pedestal item, which always drops. */
    static void trophyExplosion(GameTestHelper h, Cast c) {
        BlockPos at = new BlockPos(4, 1, 4);
        TrophyPedestalTile t = trophy(h, c, at);
        Item pedestal = t.getBlockState().getBlock().asItem();
        Vec3 centre = Vec3.atCenterOf(h.absolutePos(at));
        h.getLevel().explode(null, centre.x, centre.y, centre.z, 4F, Level.ExplosionInteraction.TNT);
        h.assertBlockPresent(Blocks.AIR, at);
        carriedPedestal(h, at, pedestal, "explosion");
    }
}
