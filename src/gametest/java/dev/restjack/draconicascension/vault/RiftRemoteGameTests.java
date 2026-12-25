package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.tablet.TabletEnergy;
import dev.restjack.draconicascension.tablet.Tablets;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * Vault Tablet and Vault Terminal GameTests (job 19, part 2): pairing and its limit, the remote open's cost and reach,
 * and the terminal's power. Fake players as in {@link VaultGameTests}: their packets go nowhere and they open no menu,
 * but pairing, the charge and the checks run as in play.
 */
public final class RiftRemoteGameTests {
    private RiftRemoteGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String air = DAGameTests.AIR_5x4x5;
        return List.of(
                new DAGameTests.Test("rift_tablet_pair_and_open", air, 100, RiftRemoteGameTests::pairAndOpen),
                new DAGameTests.Test("rift_tablet_pair_limit", air, 100, RiftRemoteGameTests::pairLimit),
                new DAGameTests.Test("rift_tablet_reach_and_charge", air, 100, RiftRemoteGameTests::reachAndCharge),
                new DAGameTests.Test("rift_terminal_needs_power", air, 100, RiftRemoteGameTests::terminal),
                new DAGameTests.Test("rift_list_pin_label_recent_unpair", air, 100, RiftRemoteGameTests::listActions),
                new DAGameTests.Test("rift_terminal_pin_real_channels_capped", air, 100, RiftRemoteGameTests::terminalPins));
    }

    static ItemStack tablet(int tier, long op) {
        ItemStack s = new ItemStack(RiftVaults.TABLETS.get(tier).get());
        RiftTabletItem.ensureId(s);
        s.set(Tablets.OP.get(), op);
        return s;
    }

    static RiftRemote.Source held(ItemStack s) {
        return new RiftRemote.Source(new RiftRemote.Held(s, RiftTabletItem.id(s), () -> {}), null);
    }

    static void standAt(GameTestHelper h, ServerPlayer p, BlockPos rel, double dx) {
        Vec3 v = h.absoluteVec(rel.getCenter());
        p.setPos(v.x + dx, v.y, v.z);
    }

    /** Pair a vault (free), open it from afar: 20,000 OP, a remote vault screen (not at the block), the pair marked recent. */
    static void pairAndOpen(GameTestHelper h) {
        ServerPlayer p = VaultGameTests.player(h);
        MinecraftServer s = h.getLevel().getServer();
        BlockPos at = new BlockPos(2, 1, 2);
        VaultTile t = VaultGameTests.placeFresh(h, p, at);
        ItemStack tab = tablet(VaultLogic.DRAKE, 2_000_000L);
        RiftRemote.pair(p, tab, VaultLogic.DRAKE, t);
        RiftTabletData.Tablet tb = RiftTabletData.get(s).tablet(RiftTabletItem.id(tab));
        h.assertValueEqual(tb.pairs.size(), 1, "paired");
        h.assertValueEqual(TabletEnergy.stored(tab), 2_000_000L, "pairing is free");
        RiftRemote.pair(p, tab, VaultLogic.DRAKE, t);
        h.assertValueEqual(tb.pairs.size(), 1, "pairing the same channel twice is refused");
        standAt(h, p, at, 20);
        h.assertTrue(RiftRemote.open(p, t.channelId(), held(tab)), "open refused");
        h.assertValueEqual(TabletEnergy.stored(tab), 2_000_000L - 20_000L, "one open costs 20,000 OP");
        // a fake player opens no menu (NeoForge's FakePlayer.openMenu does nothing): the screen itself is an in-game check
        h.assertTrue(tb.pair(t.channelId()).lastOpen > 0, "marked as opened");
        var list = RiftRemote.listing(p, held(tab));
        h.assertValueEqual(list.getAsJsonArray("rows").size(), 1, "the list shows the pair");
        h.assertValueEqual(list.getAsJsonArray("rows").get(0).getAsJsonObject().get("why").getAsString(), "", "openable in the list");
        // right-click reopens the vault opened last (another 20,000 OP); sneaking shows the list (free)
        RiftRemote.rightClick(p, tab, VaultLogic.DRAKE, false);
        h.assertValueEqual(TabletEnergy.stored(tab), 2_000_000L - 40_000L, "right-click reopens the last vault");
        RiftRemote.rightClick(p, tab, VaultLogic.DRAKE, true);
        h.assertValueEqual(TabletEnergy.stored(tab), 2_000_000L - 40_000L, "sneak + right-click only lists");
        p.closeContainer();
        h.succeed();
    }

    /** A Drake tablet holds 3 pairs: a 4th is refused. */
    static void pairLimit(GameTestHelper h) {
        ServerPlayer p = VaultGameTests.player(h);
        VaultTile t = VaultGameTests.placeFresh(h, p, new BlockPos(2, 1, 2));
        ItemStack tab = tablet(VaultLogic.DRAKE, 0);
        RiftTabletData.Tablet tb = RiftTabletData.get(h.getLevel().getServer()).tablet(RiftTabletItem.id(tab));
        for (int i = 0; i < 3; i++) tb.pairs.add(new RiftTabletData.Pair(UUID.randomUUID()));
        RiftRemote.pair(p, tab, VaultLogic.DRAKE, t);
        h.assertValueEqual(tb.pairs.size(), 3, "a Drake tablet pairs 3");
        h.assertTrue(tb.pair(t.channelId()) == null, "the 4th was paired");
        h.succeed();
    }

    /** Past 256 blocks a Drake tablet is refused and pays nothing; with too little charge, too. A Chaotic one reaches. */
    static void reachAndCharge(GameTestHelper h) {
        ServerPlayer p = VaultGameTests.player(h);
        BlockPos at = new BlockPos(2, 1, 2);
        VaultTile t = VaultGameTests.placeFresh(h, p, at);
        ItemStack drake = tablet(VaultLogic.DRAKE, 2_000_000L);
        RiftRemote.pair(p, drake, VaultLogic.DRAKE, t);
        standAt(h, p, at, 300);
        h.assertFalse(RiftRemote.open(p, t.channelId(), held(drake)), net.minecraft.network.chat.Component.literal("opened from 300 blocks"));
        h.assertValueEqual(TabletEnergy.stored(drake), 2_000_000L, "a refused open costs nothing");
        ItemStack poor = tablet(VaultLogic.DRAKE, 19_999L);
        RiftRemote.pair(p, poor, VaultLogic.DRAKE, t);
        standAt(h, p, at, 5);
        h.assertFalse(RiftRemote.open(p, t.channelId(), held(poor)), net.minecraft.network.chat.Component.literal("opened with too little charge"));
        h.assertValueEqual(TabletEnergy.stored(poor), 19_999L, "nothing taken");
        ItemStack chaotic = tablet(VaultLogic.CHAOTIC, 1_000_000L);
        RiftRemote.pair(p, chaotic, VaultLogic.CHAOTIC, t);
        standAt(h, p, at, 5000);
        h.assertTrue(RiftRemote.open(p, t.channelId(), held(chaotic)), "a Chaotic tablet reaches anywhere");
        p.closeContainer();
        h.succeed();
    }

    /** A terminal with no power opens nothing; powered, it opens its user's channel, and the screen stays only nearby. */
    static void terminal(GameTestHelper h) {
        ServerPlayer p = VaultGameTests.player(h);
        BlockPos at = new BlockPos(2, 1, 2), termPos = new BlockPos(0, 1, 0);
        VaultTile t = VaultGameTests.placeFresh(h, p, at);
        h.setBlock(termPos, RiftVaults.TERMINAL.get());
        RiftTerminalTile term = h.getBlockEntity(termPos, RiftTerminalTile.class);
        standAt(h, p, termPos, 1);
        RiftRemote.Source src = new RiftRemote.Source(null, term);
        h.assertFalse(RiftRemote.open(p, t.channelId(), src), net.minecraft.network.chat.Component.literal("opened with no power"));
        term.energy.modifyEnergyStored(term.energy.getMaxOPStored());
        var rows = RiftRemote.listing(p, src).getAsJsonArray("rows");
        boolean listed = false;
        for (var r : rows) listed |= r.getAsJsonObject().get("c").getAsString().equals(t.channelId().toString());
        h.assertTrue(listed, "the terminal lists its user's Personal channel");
        h.assertTrue(RiftRemote.open(p, t.channelId(), src), "powered terminal refused");
        h.assertTrue(term.keeps(p), "nearby: stays open");
        standAt(h, p, termPos, 20);
        h.assertFalse(term.keeps(p), net.minecraft.network.chat.Component.literal("20 blocks away: still open"));
        p.closeContainer();
        h.succeed();
    }

    /**
     * A terminal pin is kept only for a real channel the player may use, at most {@link RiftTabletLogic#TERMINAL_PAIRS}
     * per terminal and player; on load an entry over the cap is cut to it.
     */
    static void terminalPins(GameTestHelper h) {
        ServerPlayer p = VaultGameTests.player(h), other = VaultGameTests.player(h);
        BlockPos termPos = new BlockPos(0, 1, 0);
        VaultTile mine = VaultGameTests.placeFresh(h, p, new BlockPos(2, 1, 2));
        VaultTile theirs = VaultGameTests.placeFresh(h, other, new BlockPos(4, 1, 4));
        h.setBlock(termPos, RiftVaults.TERMINAL.get());
        RiftTerminalTile term = h.getBlockEntity(termPos, RiftTerminalTile.class);
        standAt(h, p, termPos, 1);
        RiftRemote.Source src = new RiftRemote.Source(null, term);
        RiftTabletData data = RiftTabletData.get(h.getLevel().getServer());
        RiftTabletData.Tablet tb = RiftRemote.prefs(data, p, src);

        UUID madeUp = UUID.randomUUID();
        RiftRemote.act(p, msg("fav", madeUp, null), "fav", src);
        h.assertTrue(tb.pair(madeUp) == null, "a pin for a channel that does not exist was kept");
        RiftRemote.act(p, msg("fav", theirs.channelId(), null), "fav", src);
        h.assertTrue(tb.pair(theirs.channelId()) == null, "a pin for another player's Personal channel was kept");
        RiftRemote.act(p, msg("fav", mine.channelId(), null), "fav", src);
        h.assertTrue(tb.pair(mine.channelId()) != null && tb.pair(mine.channelId()).favourite, "the player's own channel is pinned");
        RiftRemote.act(p, msg("fav", mine.channelId(), null), "fav", src);
        h.assertTrue(!tb.pair(mine.channelId()).favourite, "a second click unpins");

        // full of pins: a new one is refused; with one unpinned entry, that one makes room
        tb.pairs.removeIf(pr -> pr.channel.equals(mine.channelId()));
        for (int i = 0; i < RiftTabletLogic.TERMINAL_PAIRS; i++) {
            RiftTabletData.Pair pr = new RiftTabletData.Pair(UUID.randomUUID());
            pr.favourite = true;
            tb.pairs.add(pr);
        }
        RiftRemote.act(p, msg("fav", mine.channelId(), null), "fav", src);
        h.assertTrue(tb.pair(mine.channelId()) == null && tb.pairs.size() == RiftTabletLogic.TERMINAL_PAIRS, "a pin past the cap was kept");
        UUID loose = tb.pairs.get(5).channel;
        tb.pairs.get(5).favourite = false;
        RiftRemote.act(p, msg("fav", mine.channelId(), null), "fav", src);
        h.assertTrue(tb.pair(mine.channelId()) != null && tb.pair(loose) == null, "the unpinned entry made room");
        h.assertValueEqual(tb.pairs.size(), RiftTabletLogic.TERMINAL_PAIRS, "still at the cap");

        // on load an entry over the cap is cut to it (pins kept first); tablets and channels are never touched
        for (int i = 0; i < 10; i++) tb.pairs.add(new RiftTabletData.Pair(UUID.randomUUID()));
        RiftTabletData loaded = new RiftTabletData(data.save());
        RiftTabletData.Tablet lt = RiftRemote.prefs(loaded, p, src);
        h.assertValueEqual(lt.pairs.size(), RiftTabletLogic.TERMINAL_PAIRS, "cut to the cap on load");
        h.assertTrue(lt.pair(mine.channelId()) != null && lt.pair(mine.channelId()).favourite, "the real pin stays");
        long pins = tb.pairs.stream().filter(pr -> pr.favourite).count();
        h.assertValueEqual(lt.pairs.stream().filter(pr -> pr.favourite).count(), pins, "every pin stays");
        h.assertTrue(VaultNetwork.index(h.getLevel().getServer()).channel(theirs.channelId()) != null, "channels are never touched");
        tb.pairs.clear();
        data.changed();
        h.succeed();
    }

    static com.google.gson.JsonObject msg(String a, UUID ch, String name) {
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.addProperty("a", a);
        o.addProperty("c", ch.toString());
        if (name != null) o.addProperty("n", name);
        return o;
    }

    static com.google.gson.JsonObject firstRow(ServerPlayer p, RiftRemote.Source src) {
        return RiftRemote.listing(p, src).getAsJsonArray("rows").get(0).getAsJsonObject();
    }

    /**
     * Issue #1: the list's row actions as the screen sends them: pin (star or menu), rename (the channel's shared name, cleaned), the
     * Recent rank after an open, and unpair; the row fields the screen's sections and sort read.
     */
    static void listActions(GameTestHelper h) {
        ServerPlayer p = VaultGameTests.player(h);
        BlockPos at = new BlockPos(2, 1, 2);
        VaultTile t = VaultGameTests.placeFresh(h, p, at);
        ItemStack tab = tablet(VaultLogic.WYVERN, 8_000_000L);
        RiftRemote.pair(p, tab, VaultLogic.WYVERN, t);
        RiftRemote.Source src = held(tab);
        UUID ch = t.channelId();
        var row = firstRow(p, src);
        h.assertFalse(row.get("fav").getAsBoolean(), net.minecraft.network.chat.Component.literal("new pair pinned"));
        h.assertFalse(row.has("recent"), net.minecraft.network.chat.Component.literal("new pair recent"));
        h.assertTrue(row.has("dist") && row.has("used") && row.has("slots") && row.has("tier") && row.has("scope"), "row parts for sort and filter");
        RiftRemote.act(p, msg("fav", ch, null), "fav", src);
        h.assertTrue(firstRow(p, src).get("fav").getAsBoolean(), "pinned");
        RiftRemote.act(p, msg("rename", ch, "  \u00a7cOre room  "), "rename", src);
        h.assertValueEqual(firstRow(p, src).get("name").getAsString(), "Ore room", "channel renamed, cleaned");
        // the name is the channel's own, so every list and the vault itself show it (the owner, 2026-12-06)
        h.assertValueEqual(VaultNetwork.index(p.level().getServer()).channel(ch).name, "Ore room", "shared channel name");
        standAt(h, p, at, 10);
        h.assertTrue(RiftRemote.open(p, ch, src), "open refused");
        h.assertValueEqual(firstRow(p, src).get("recent").getAsInt(), 0, "opened last: recent rank 0");
        RiftRemote.act(p, msg("fav", ch, null), "fav", src);
        h.assertFalse(firstRow(p, src).get("fav").getAsBoolean(), net.minecraft.network.chat.Component.literal("unpin failed"));
        RiftRemote.act(p, msg("unpair", ch, null), "unpair", src);
        h.assertValueEqual(RiftRemote.listing(p, src).getAsJsonArray("rows").size(), 0, "unpaired");
        p.closeContainer();
        h.succeed();
    }
}
