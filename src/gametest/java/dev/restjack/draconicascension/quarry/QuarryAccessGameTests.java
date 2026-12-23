package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.ok;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.player;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/** #584: the quarry's access level (Owner only / Team / Anyone) on the Quarry settings window. */
public final class QuarryAccessGameTests {
    private QuarryAccessGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_access_levels", box, 60, QuarryAccessGameTests::levels),
                new DAGameTests.Test("quarry_access_saved", box, 60, QuarryAccessGameTests::saved));
    }

    /**
     * Team (the default, as before): a stranger can't open or change it. Only the owner changes the level, and the
     * stranger's refusal goes to them alone. Anyone: the stranger may change it (and does not become the owner).
     * Owner only: the stranger is out again.
     */
    static void levels(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        FakePlayer owner = player(h), other = player(h);
        h.assertTrue(t.mayEdit(owner), "the first player claims it");
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertValueEqual((int) t.access.get(), QuarryAccess.TEAM, "Team by default");
                    h.assertTrue(!t.mayUse(other), "Team: a stranger can't open it");
                    h.assertValueEqual(t.setHeads(other, 1), "locked", "Team: a stranger can't change it");
                    t.testReplies = new ArrayList<>();
                    int seq = t.statusSeq.get();
                    String[] r = new String[1];
                    t.testAsPacket(other, () -> r[0] = t.setAccess(other, QuarryAccess.ANYONE));
                    h.assertValueEqual(r[0], "access.owner_only", "only the owner changes the level");
                    h.assertTrue(t.testReplies.equals(List.of("access.owner_only")), "answered to the sender: " + t.testReplies);
                    h.assertTrue(t.statusSeq.get() == seq, "the shared status line did not change");
                    h.assertValueEqual((int) t.access.get(), QuarryAccess.TEAM, "still Team");

                    ok(h, t.setAccess(owner, QuarryAccess.ANYONE), "the owner sets Anyone");
                    h.assertTrue(t.mayUse(other), "Anyone: a stranger can open it");
                    ok(h, t.setHeads(other, 1), "Anyone: a stranger can change it");
                    h.assertValueEqual(t.owner.get(), owner.getUUID(), "the owner stays the owner");

                    ok(h, t.setAccess(owner, QuarryAccess.OWNER), "the owner sets Owner only");
                    h.assertTrue(!t.mayUse(other), "Owner only: a stranger is out");
                    h.assertValueEqual(t.setHeads(other, 1), "locked", "Owner only: refused");
                    h.assertTrue(t.mayUse(owner), "the owner is in");
                    ok(h, t.setHeads(owner, 1), "the owner changes it");
                    ok(h, t.setAccess(null, QuarryAccess.TEAM), "no player (an admin command): not asked");
                })
                .thenSucceed();
    }

    /** The level is saved with the block and on the dropped controller; Team is not written (older saves load as Team). */
    static void saved(GameTestHelper h) {
        Site s = site(h);
        QuarryTile t = build(h, s, QuarryMath.DRAKE, true);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertTrue(!t.save.data(false).contains("access"), "Team is not written");
                    ok(h, t.setAccess(null, QuarryAccess.OWNER), "Owner only");
                    CompoundTag world = t.save.data(false), item = t.save.data(true);
                    t.save.load(new CompoundTag(), false);
                    h.assertValueEqual((int) t.access.get(), QuarryAccess.TEAM, "an older save: Team");
                    t.save.load(world, false);
                    h.assertValueEqual((int) t.access.get(), QuarryAccess.OWNER, "kept in the world");
                    t.save.load(new CompoundTag(), false);
                    t.save.load(item, true);
                    h.assertValueEqual((int) t.access.get(), QuarryAccess.OWNER, "kept on the item");
                })
                .thenSucceed();
    }
}
