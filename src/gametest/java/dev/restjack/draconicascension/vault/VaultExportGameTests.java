package dev.restjack.draconicascension.vault;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.ExportCommand;
import dev.restjack.draconicascension.tank.TankChannels;
import dev.restjack.draconicascension.tank.TankConfig;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * #451: {@code /da export}. Each test makes its own channels (random owners), so parallel tests' channels are never
 * moved; nothing here changes config. Checks: asking changes nothing, confirm moves exactly the channel's items into
 * barrels (boxes named "owner: channel"), the channel is empty after, a Rift Tank's fluid stays and is listed, the
 * all-owners export makes one barrel group per owner, and with no free spot nothing leaves the Vault.
 */
public final class VaultExportGameTests {
    private VaultExportGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("export_own_asks_then_moves", DAGameTests.AIR_5x4x5, 40, VaultExportGameTests::own),
                new DAGameTests.Test("export_all_one_group_per_owner", DAGameTests.AIR_5x4x5, 40, VaultExportGameTests::all),
                new DAGameTests.Test("export_no_room_keeps_items", DAGameTests.AIR_5x4x5, 40, VaultExportGameTests::noRoom));
    }

    /** Records the lines a command sends and their lang keys. */
    static final class Lines implements CommandSource {
        final List<Component> lines = new ArrayList<>();

        @Override public void sendSystemMessage(Component m) { lines.add(m); }
        @Override public boolean acceptsSuccess() { return true; }
        @Override public boolean acceptsFailure() { return true; }
        @Override public boolean shouldInformAdmins() { return false; }

        static void keys(Component c, List<String> out) {
            if (c.getContents() instanceof TranslatableContents t) out.add(t.getKey());
            for (Component s : c.getSiblings()) keys(s, out);
        }

        List<String> keys() {
            List<String> out = new ArrayList<>();
            for (Component c : lines) keys(c, out);
            return out;
        }
    }

    private static final String K = "command.draconicascension.export.";

    private static MinecraftServer server(GameTestHelper h) {
        return h.getLevel().getServer();
    }

    /** A channel of a fresh owner, filled: 3 stacks of stone, 10 diamonds, a sword, and a red shulker box (it can't go in a box). */
    private static VaultData.Channel filled(GameTestHelper h, UUID owner, String ownerName, String name, int c1) {
        MinecraftServer s = server(h);
        VaultData.Channel ch = VaultNetwork.obtain(s, new VaultKey(VaultKey.Scope.PERSONAL, owner, c1, 2, 3, VaultLogic.DRAKE));
        ch.name = name;
        ch.ownerName = ownerName;
        VaultStorage st = VaultGameTests.storage(h, ch.id);
        h.assertValueEqual(VaultGameTests.insert(st, ItemResource.of(Items.STONE), 192), 192, "stone in");
        h.assertValueEqual(VaultGameTests.insert(st, ItemResource.of(Items.DIAMOND), 10), 10, "diamonds in");
        h.assertValueEqual(VaultGameTests.insert(st, ItemResource.of(Items.DIAMOND_SWORD), 1), 1, "sword in");
        h.assertValueEqual(VaultGameTests.insert(st, ItemResource.of(Items.RED_SHULKER_BOX), 1), 1, "shulker box in");
        return ch;
    }

    private static Map<Item, Long> expected() {
        return Map.of(Items.STONE, 192L, Items.DIAMOND, 10L, Items.DIAMOND_SWORD, 1L, Items.RED_SHULKER_BOX, 1L);
    }

    /** The barrels in the test's area. */
    private static List<BarrelBlockEntity> barrels(GameTestHelper h) {
        List<BarrelBlockEntity> out = new ArrayList<>();
        for (int x = 0; x < 5; x++)
            for (int y = 0; y < 4; y++)
                for (int z = 0; z < 5; z++)
                    if (h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(x, y, z))) instanceof BarrelBlockEntity b) out.add(b);
        return out;
    }

    /** Items in barrels by kind, shulker boxes opened (a box with contents counts its contents, not itself). */
    private static Map<Item, Long> contents(List<BarrelBlockEntity> barrels, List<String> boxNames) {
        Map<Item, Long> m = new HashMap<>();
        for (BarrelBlockEntity b : barrels)
            for (int i = 0; i < b.getContainerSize(); i++) {
                ItemStack st = b.getItem(i);
                if (st.isEmpty()) continue;
                ItemContainerContents inside = st.get(DataComponents.CONTAINER);
                if (st.is(Items.SHULKER_BOX) && inside != null) {
                    boxNames.add(st.getHoverName().getString());
                    inside.nonEmptyItemCopyStream().forEach(x -> m.merge(x.getItem(), (long) x.getCount(), Long::sum));
                } else m.merge(st.getItem(), (long) st.getCount(), Long::sum);
            }
        return m;
    }

    private static void forget(GameTestHelper h, VaultData.Channel ch) {
        VaultNetwork.index(server(h)).remove(ch);
    }

    static void own(GameTestHelper h) {
        MinecraftServer s = server(h);
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 6)));
        BlockPos centre = h.absolutePos(new BlockPos(2, 1, 2));
        p.setPos(centre.getX() + 0.5, centre.getY(), centre.getZ() + 0.5);
        VaultData.Channel ch = filled(h, id, p.getGameProfile().name(), "Export test", 1);
        VaultStorage st = VaultGameTests.storage(h, ch.id);
        String tankKey = ch.key.asString();
        TankChannels tanks = TankChannels.get(s);
        TankChannels.Channel tank = tanks.channel(tankKey, 0, TankConfig.tuning());
        h.assertValueEqual(tank.store.fill(FluidResource.of(Fluids.WATER), 4000, false), 4000L, "water in the tank");
        tank.xp = 100;
        try {
            // asking changes nothing
            Lines asked = new Lines();
            CommandSourceStack src = p.createCommandSourceStack().withSource(asked);
            h.assertValueEqual(ExportCommand.ask(src, false, null), 1, "ask result");
            List<String> askKeys = asked.keys();
            for (String k : List.of("ask", "confirm_hint", "tanks", "tank"))
                h.assertTrue(askKeys.contains(K + k), "ask says " + k + ": " + askKeys);
            h.assertValueEqual(st.totalItems(), 204L, "items after asking");
            h.assertTrue(barrels(h).isEmpty(), "no barrel after asking");

            // a confirm from another source finds nothing to confirm
            Lines other = new Lines();
            h.assertValueEqual(ExportCommand.confirm(s.createCommandSourceStack().withSource(other)), 0, "console confirm result");
            h.assertTrue(other.keys().contains(K + "no_pending"), "console has nothing to confirm: " + other.keys());
            h.assertValueEqual(st.totalItems(), 204L, "items after another source's confirm");

            // confirm moves exactly the channel's items
            Lines done = new Lines();
            h.assertValueEqual(ExportCommand.confirm(p.createCommandSourceStack().withSource(done)), 1, "confirm result");
            h.assertTrue(done.keys().contains(K + "done"), "done line: " + done.keys());
            h.assertTrue(done.keys().contains(K + "tank"), "the tank is listed after the export: " + done.keys());
            h.assertValueEqual(st.totalItems(), 0L, "items left in the channel");
            List<BarrelBlockEntity> bs = barrels(h);
            h.assertValueEqual(bs.size(), 1, "barrels placed");
            h.assertTrue(!bs.get(0).getBlockPos().equals(centre) && !bs.get(0).getBlockPos().equals(centre.above()), "a barrel where the player stands");
            List<String> names = new ArrayList<>();
            h.assertValueEqual(contents(bs, names), expected(), "barrel contents");
            h.assertValueEqual(names, List.of(p.getGameProfile().name() + ": Export test"), "box names");

            // the fluid is not exportable: still in the tank
            h.assertValueEqual(tank.store.slot(0).amount, 4000L, "water left in the tank");
            h.assertValueEqual(tank.xp, 100L, "liquid XP left in the tank");

            // a second confirm has nothing to do
            Lines again = new Lines();
            h.assertValueEqual(ExportCommand.confirm(p.createCommandSourceStack().withSource(again)), 0, "second confirm");
            h.assertTrue(again.keys().contains(K + "no_pending"), "second confirm: " + again.keys());
        } finally {
            tanks.all().remove(tankKey);
            forget(h, ch);
        }
        h.succeed();
    }

    static void all(GameTestHelper h) {
        MinecraftServer s = server(h);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        VaultData.Channel a1 = filled(h, a, "da-test-a", "A one", 1), a2 = filled(h, a, "da-test-a", "", 4), b1 = filled(h, b, "da-test-b", "B one", 1);
        Set<UUID> mine = Set.of(a1.id, a2.id, b1.id);
        try {
            List<VaultExport.Group> groups = VaultExport.byOwner(s, ch -> mine.contains(ch.id));
            h.assertValueEqual(groups.size(), 2, "groups");
            VaultExport.Result pre = VaultExport.preview(s, groups);
            h.assertValueEqual(pre.moved, 3 * 204L, "preview items");
            h.assertValueEqual(pre.barrels, 2, "preview barrels (a group per owner)");
            h.assertValueEqual(VaultGameTests.storage(h, a1.id).totalItems(), 204L, "items after the preview");
            h.assertTrue(barrels(h).isEmpty(), "no barrel after the preview");

            BlockPos centre = h.absolutePos(new BlockPos(2, 1, 2));
            VaultExport.Result r = VaultExport.export(h.getLevel(), groups, VaultExport.spotsAround(centre, List.of()));
            h.assertValueEqual(r.moved, 3 * 204L, "items moved");
            h.assertValueEqual(r.left, 0L, "items left");
            h.assertValueEqual(r.barrels, 2, "barrels placed");
            for (VaultData.Channel ch : List.of(a1, a2, b1)) h.assertValueEqual(VaultGameTests.storage(h, ch.id).totalItems(), 0L, "items left in " + ch.name);
            Map<Item, Long> want = new HashMap<>();
            for (Map.Entry<Item, Long> e : expected().entrySet()) want.put(e.getKey(), e.getValue() * 3);
            List<BarrelBlockEntity> bs = barrels(h);
            h.assertValueEqual(contents(bs, new ArrayList<>()), want, "barrel contents");
            for (BarrelBlockEntity barrel : bs) {
                List<String> names = new ArrayList<>();
                contents(List.of(barrel), names);
                h.assertTrue(!names.isEmpty(), "a barrel with no boxes");
                String owner = names.get(0).substring(0, names.get(0).indexOf(':'));
                h.assertTrue(names.stream().allMatch(n -> n.startsWith(owner + ": ")), "one owner per barrel: " + names);
            }
            List<String> names = new ArrayList<>();
            contents(bs, names);
            h.assertTrue(names.contains("da-test-a: A one") && names.contains("da-test-b: B one"), "named boxes: " + names);
            h.assertTrue(names.stream().anyMatch(n -> n.startsWith("da-test-a: Drake ")), "an unnamed channel's box says its tier and colours: " + names);
        } finally {
            for (VaultData.Channel ch : List.of(a1, a2, b1)) forget(h, ch);
        }
        h.succeed();
    }

    static void noRoom(GameTestHelper h) {
        MinecraftServer s = server(h);
        UUID a = UUID.randomUUID();
        VaultData.Channel ch = filled(h, a, "da-test-c", "No room", 1);
        try {
            BlockPos spot = h.absolutePos(new BlockPos(1, 1, 1));
            h.getLevel().setBlock(spot, Blocks.STONE.defaultBlockState(), 3);
            List<VaultExport.Group> groups = VaultExport.byOwner(s, c -> c.id.equals(ch.id));
            VaultExport.Result r = VaultExport.export(h.getLevel(), groups, List.of(spot));
            h.assertValueEqual(r.moved, 0L, "items moved with no free spot");
            h.assertValueEqual(r.left, 204L, "items left");
            h.assertValueEqual(r.barrels, 0, "barrels");
            h.assertValueEqual(VaultGameTests.storage(h, ch.id).totalItems(), 204L, "items still in the channel");
            h.assertTrue(h.getLevel().getBlockState(spot).is(Blocks.STONE), "the block on the spot is untouched");
        } finally {
            forget(h, ch);
        }
        h.succeed();
    }
}
