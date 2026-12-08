package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.List;
import java.util.UUID;

/**
 * #93: the channel log is gone from every screen. Rift data saved with log lines (version 1, or unversioned) loads
 * without errors, keeps every channel with its settings, roles and members, and is saved again without the log.
 * #95: the same for the players' chat alert mutes (version 2).
 */
public final class RiftChannelLogGameTests {
    private RiftChannelLogGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("rift_old_channel_log_is_dropped", DAGameTests.AIR_5x4x5, 20, h -> oldLog(h, 1)),
                new DAGameTests.Test("rift_unversioned_channel_log_is_dropped", DAGameTests.AIR_5x4x5, 20, h -> oldLog(h, 0)),
                new DAGameTests.Test("rift_old_alert_mutes_are_dropped", DAGameTests.AIR_5x4x5, 20, RiftChannelLogGameTests::oldMutes));
    }

    private static final UUID CH = UUID.fromString("1a2b3c4d-0000-4000-8000-000000000001"),
            OWNER = UUID.fromString("1a2b3c4d-0000-4000-8000-000000000002"),
            FRIEND = UUID.fromString("1a2b3c4d-0000-4000-8000-000000000003");

    /** A channel as a build before #93 saved it: settings, one role, one member and three log lines. */
    private static CompoundTag oldChannel() {
        CompoundTag c = new CompoundTag();
        c.putString("id", CH.toString());
        c.putString("name", "Base");
        c.putInt("colour", 0x55AAFF);
        c.putInt("icon", 3);
        c.putString("owner", OWNER.toString());
        c.putString("ownerName", "Owner");
        c.putString("teamName", "");
        c.putInt("vis", RiftLogic.VIS_TEAM);
        c.putInt("bal", 2);
        c.putLong("created", 1_700_000_000_000L);
        ListTag roles = new ListTag();
        CompoundTag r = new CompoundTag();
        r.putString("u", FRIEND.toString());
        r.putString("rk", RiftLogic.Role.MANAGER.key());
        r.putString("n", "Friend");
        roles.add(r);
        c.put("roles", roles);
        ListTag log = new ListTag();
        log.add(StringTag.valueOf("1700000000000|Owner|created"));
        log.add(StringTag.valueOf("1700000001000|Owner|joined|crystal|overworld 1, 64, 2"));
        log.add(StringTag.valueOf("1700000002000|Owner|role|Friend|manager"));
        c.put("log", log);
        ListTag members = new ListTag();
        CompoundTag m = new CompoundTag();
        m.putString("d", "minecraft:overworld");
        m.putLong("p", 42L);
        m.putInt("k", RiftLogic.KIND_CRYSTAL);
        m.putInt("t", 1);
        m.putInt("m", RiftLogic.MODE_OUT);
        m.putString("o", "Owner");
        m.putString("oi", OWNER.toString());
        m.putBoolean("e", true);
        m.putLong("s", 100L);
        members.add(m);
        c.put("members", members);
        return c;
    }

    /**
     * #95: the Rift Crystal's chat alerts are gone. Rift data saved with players' alert mutes (version 2) loads without
     * errors, keeps its channels and parties, and is saved again without the mutes.
     */
    private static void oldMutes(GameTestHelper h) {
        CompoundTag old = new CompoundTag();
        old.putInt("version", 2);
        ListTag chans = new ListTag();
        CompoundTag c = oldChannel();
        c.remove("log"); // version 2 had no log
        chans.add(c);
        old.put("channels", chans);
        ListTag parties = new ListTag();
        CompoundTag p = new CompoundTag();
        p.putString("leader", OWNER.toString());
        p.putString("name", "Crew");
        ListTag pm = new ListTag();
        pm.add(StringTag.valueOf(FRIEND.toString()));
        p.put("m", pm);
        parties.add(p);
        old.put("parties", parties);
        CompoundTag mutes = new CompoundTag();
        mutes.putInt(OWNER.toString(), 15);
        mutes.putInt(FRIEND.toString(), 4);
        old.put("mutes", mutes);
        CompoundTag before = old.copy();

        RiftData d = RiftData.load(old);
        h.assertTrue(old.equals(before), "loading never edits the saved tag it was given");
        h.assertTrue(d.channels.containsKey(CH) && d.channels.get(CH).members.size() == 1, "the channel and its member load");
        h.assertTrue(d.parties.containsKey(OWNER) && d.parties.get(OWNER).contains(FRIEND) && "Crew".equals(d.partyNames.get(OWNER)), "the party loads");
        h.assertTrue(!RiftData.migrate(before, 3).contains("mutes"), "load step 3 drops the mutes");
        CompoundTag saved = d.save();
        h.assertTrue(!saved.contains("mutes"), "saved again without the mutes");
        h.assertTrue(saved.getIntOr("version", 0) == RiftLogic.DATA_VERSION, "saved as the current version");
        h.assertTrue(RiftData.load(saved).channels.containsKey(CH), "the new save loads too");
        h.succeed();
    }

    private static void oldLog(GameTestHelper h, int version) {
        CompoundTag old = new CompoundTag();
        if (version > 0) old.putInt("version", version);
        ListTag chans = new ListTag();
        chans.add(oldChannel());
        old.put("channels", chans);
        CompoundTag before = old.copy();

        RiftData d = RiftData.load(old);
        h.assertTrue(old.equals(before), "loading never edits the saved tag it was given");
        RiftChannel ch = d.channels.get(CH);
        h.assertTrue(ch != null, "the channel loads");
        h.assertTrue("Base".equals(ch.name) && ch.colour == 0x55AAFF && ch.icon == 3, "name, colour and sigil kept");
        h.assertTrue(OWNER.equals(ch.owner) && ch.visibility == RiftLogic.VIS_TEAM && ch.balance == 2, "owner, visibility and balancing kept");
        h.assertTrue(ch.roles.get(FRIEND) == RiftLogic.Role.MANAGER && "Friend".equals(ch.names.get(FRIEND)), "roles kept");
        h.assertTrue(ch.members.size() == 1, "members kept");

        CompoundTag saved = d.save();
        h.assertTrue(saved.getIntOr("version", 0) == RiftLogic.DATA_VERSION, "saved as the current version");
        for (Tag e : saved.getListOrEmpty("channels"))
            h.assertTrue(e instanceof CompoundTag ct && !ct.contains("log") && ct.contains("roles") && ct.contains("members"),
                    "saved again without the log, with roles and members");
        RiftData again = RiftData.load(saved);
        h.assertTrue(again.channels.containsKey(CH) && again.channels.get(CH).members.size() == 1, "the new save loads too");
        h.succeed();
    }
}
