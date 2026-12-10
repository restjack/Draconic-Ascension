package dev.restjack.draconicascension.catalyst;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.NetRate;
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
        return List.of(new DAGameTests.Test("network_map_lists_team_monitors", DAGameTests.AIR_5x4x5, 200, NetworkMapGameTests::listsTeamMonitors),
                new DAGameTests.Test("network_map_answers_tablet_holders", DAGameTests.AIR_5x4x5, 200, NetworkMapGameTests::answersTabletHolders),
                new DAGameTests.Test("network_map_port_blocks_take_links", DAGameTests.AIR_5x4x5, 20, NetworkMapGameTests::portBlocksTakeLinks));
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

    /**
     * #273: a Rift Charger (a CrystalPort block) comes into the snapshot as kind "other" flagged {@code port}, so a link
     * to it is no warning; a chest next to it gets no flag.
     */
    static void portBlocksTakeLinks(GameTestHelper h) {
        BlockPos rel = new BlockPos(2, 1, 2), chest = new BlockPos(1, 1, 2);
        h.setBlock(rel, dev.restjack.draconicascension.riftcharge.RiftCharge.BLOCK_LIST.get(0).get());
        h.setBlock(chest, Blocks.CHEST);
        JsonObject charger = CatalystWalk.node(h.absolutePos(rel), h.getLevel().getBlockEntity(h.absolutePos(rel)));
        h.assertValueEqual(CatalystLogic.kind(charger), CatalystLogic.OTHER, "the Charger stays kind other");
        h.assertTrue(charger.has(CatalystLogic.PORT) && CatalystLogic.takesLinks(charger), "the Charger takes links");
        h.assertTrue(charger.has("max") && charger.has("range"), "with its link numbers");
        JsonObject plain = CatalystWalk.node(h.absolutePos(chest), h.getLevel().getBlockEntity(h.absolutePos(chest)));
        h.assertValueEqual(CatalystLogic.kind(plain), CatalystLogic.OTHER, "a chest is kind other");
        h.assertTrue(!plain.has(CatalystLogic.PORT) && !CatalystLogic.takesLinks(plain), "no flag on a chest: a link to it warns");
        h.succeed();
    }

    /**
     * Slice 3: the Map screen's request ({@link NetworkMapNet#answer}). No Portal Tablet on the player: "no_tablet". With
     * one in the inventory: the summary, the asked-for Monitor picked by its place, with its network. Asking again at
     * once is dropped (rate limit).
     */
    static void answersTabletHolders(GameTestHelper h) {
        ServerPlayer owner = fake(h, "mapper", false);
        BlockPos rel = new BlockPos(2, 1, 2);
        ItemStack stack = new ItemStack(Catalyst.ITEM.get());
        owner.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.placeAt(owner, stack, rel.below(), Direction.UP);
        BlockPos abs = h.absolutePos(rel);
        String dim = h.getLevel().dimension().identifier().toString();
        h.succeedWhen(() -> {
            h.assertTrue(!mine(owner, abs).isEmpty() && mine(owner, abs).get(0).snapshot() != null, "waiting for the Monitor's first walk");
            JsonObject get = new JsonObject();
            get.addProperty("a", "get");
            owner.getInventory().setItem(9, ItemStack.EMPTY); // succeedWhen may run this more than once
            NetRate.SERVER.forget(owner.getUUID());
            JsonObject no = NetworkMapNet.answer(owner, get);
            h.assertTrue(no != null && no.has("err") && no.get("err").getAsString().equals("no_tablet"), "no tablet, no map");
            owner.getInventory().setItem(9, new ItemStack(dev.restjack.draconicascension.tablet.Tablets.ITEM_LIST.get(0).get()));
            JsonObject sel = new JsonObject();
            sel.addProperty("d", dim);
            com.google.gson.JsonArray p = new com.google.gson.JsonArray();
            p.add(abs.getX());
            p.add(abs.getY());
            p.add(abs.getZ());
            sel.add("p", p);
            get.add("sel", sel);
            NetRate.SERVER.forget(owner.getUUID());
            JsonObject yes = NetworkMapNet.answer(owner, get);
            h.assertTrue(yes != null && !yes.has("err"), "a tablet in the inventory is enough");
            int i = yes.get("sel").getAsInt();
            h.assertTrue(i >= 0, "a row is picked");
            JsonObject row = yes.getAsJsonArray("mons").get(i).getAsJsonObject();
            com.google.gson.JsonArray rp = row.getAsJsonArray("p");
            h.assertTrue(rp.get(0).getAsInt() == abs.getX() && rp.get(2).getAsInt() == abs.getZ(), "the asked-for Monitor is picked");
            h.assertTrue(row.has("n") && row.has("lw") && row.has("wc"), "with its network, link warnings and Ward chunks");
            h.assertTrue(NetworkMapNet.answer(owner, get) == null, "asked again at once: dropped");
            NetRate.SERVER.forget(owner.getUUID());
            h.setBlock(rel, Blocks.AIR);
        });
    }
}
