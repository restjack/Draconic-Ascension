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

    /** Every owned DA block with an item of its own (the Compact Core and the Core Monitor get their owner differently). */
    static final List<String> OWNED = List.of("drake_ward_crystal", "drake_field_crystal", "drake_solar_crystal", "drake_rift_crystal",
            "rift_meter", "drake_rift_charger", "drake_dislocator_pedestal", "wyvern_celestial_manipulator", "wyvern_mob_grinder",
            "drake_compact_generator", "drake_sensor", "wyvern_rift_magnet", "crystal_catalyst", "fusion_conductor",
            "drake_trophy_pedestal"); // #127

    public static List<DAGameTests.Test> tests() {
        List<DAGameTests.Test> list = new ArrayList<>();
        for (String id : OWNED)
            list.add(new DAGameTests.Test("team_access_" + id, DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> settings(h, c, id))));
        list.add(new DAGameTests.Test("team_access_pedestal_use", DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> pedestalUse(h, c))));
        list.add(new DAGameTests.Test("team_access_celestial_lock", DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> celestialLock(h, c))));
        list.add(new DAGameTests.Test("team_access_grinder_refuses_stranger", DAGameTests.AIR_9x5x9, 60, h -> withCast(h, c -> grinderRefuses(h, c))));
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

    /** A Dislocator Pedestal starts on Team use: owner and team walk through, a stranger does not. */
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
}
