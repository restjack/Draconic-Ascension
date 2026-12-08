package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.rift.RiftData;
import dev.restjack.draconicascension.ui.StatusState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Issue #10: the Network Map's server side on a real server. A placed Crystal Network Monitor joins the index, shows
 * on its owner's and teammate's map (the team is a {@code /rift party}, as in {@code TeamGameTests}) and not on a
 * stranger's or an op's; its row fills in from the Monitor's own walk; breaking it takes it off the map.
 */
public final class NetworkMapGameTests {
    private NetworkMapGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("network_map_lists_team_monitors", DAGameTests.AIR_5x4x5, 200, NetworkMapGameTests::listsTeamMonitors));
    }

    private static ServerPlayer fake(GameTestHelper h, String role, boolean op) {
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

    private static List<NetworkMap.Entry> mine(ServerPlayer p, BlockPos abs) {
        return NetworkMapService.entries(p).stream().filter(e -> e.x() == abs.getX() && e.y() == abs.getY() && e.z() == abs.getZ()).toList();
    }

    static void listsTeamMonitors(GameTestHelper h) {
        ServerPlayer owner = fake(h, "owner", false), mate = fake(h, "mate", false), stranger = fake(h, "stranger", false), op = fake(h, "op", true);
        RiftData d = RiftData.get(h.getLevel().getServer());
        UUID leader = owner.getUUID();
        d.parties.put(leader, new HashSet<>(Set.of(owner.getUUID(), mate.getUUID())));
        d.partyNames.put(leader, "map test party");
        BlockPos rel = new BlockPos(2, 1, 2);
        ItemStack stack = new ItemStack(Catalyst.ITEM.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.placeAt(owner, stack, rel.below(), Direction.UP);
        h.assertBlockPresent(Catalyst.BLOCK.get(), rel);
        BlockPos abs = h.absolutePos(rel);
        h.succeedWhen(() -> {
            // NeoForge calls onLoad on the tick after placing, so the index check waits too
            h.assertTrue(CatalystIndex.all().stream().anyMatch(t -> t.getBlockPos().equals(abs)), "a placed Monitor joins the index");
            h.assertValueEqual(mine(owner, abs).size(), 1, "the owner's map lists it");
            h.assertValueEqual(mine(mate, abs).size(), 1, "the teammate's map lists it");
            h.assertValueEqual(mine(stranger, abs).size(), 0, "a stranger's map does not");
            h.assertValueEqual(mine(op, abs).size(), 0, "no op-wide list");
            List<NetworkMap.Entry> e = mine(owner, abs);
            h.assertTrue(!e.isEmpty() && e.get(0).snapshot() != null, "waiting for the Monitor's first walk");
            JsonObject r = NetworkMap.summary(e, new NetworkMap.Viewer(e.get(0).dim(), abs.getX(), abs.getY(), abs.getZ()), 0)
                    .getAsJsonArray("mons").get(0).getAsJsonObject();
            h.assertValueEqual(r.get(StatusState.JSON).getAsString(), StatusState.STOPPED.id, "not linked to a crystal: stopped");
            h.assertValueEqual(r.get("lk").getAsInt(), 0, "no links");
            h.setBlock(rel, Blocks.AIR);
            h.assertTrue(CatalystIndex.all().stream().noneMatch(t -> t.getBlockPos().equals(abs)), "a broken Monitor leaves the index");
            h.assertValueEqual(mine(owner, abs).size(), 0, "and the map");
            d.parties.remove(leader);
            d.partyNames.remove(leader);
        });
    }
}
