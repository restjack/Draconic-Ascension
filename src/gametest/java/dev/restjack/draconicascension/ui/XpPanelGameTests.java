package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.grinder.MobGrinderTile;
import dev.restjack.draconicascension.grinder.MobGrinders;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * #125: Take / Store on both XP blocks go through the same server code: Click 1 level, Shift 10, Ctrl all, never more
 * than the tank holds or has room for, a stranger can't use the tank, and the saved XP stays where it was saved.
 */
public final class XpPanelGameTests {
    private XpPanelGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("xp_panel_grinder_take_store", DAGameTests.AIR_5x4x5, 20, XpPanelGameTests::grinder),
                new DAGameTests.Test("xp_panel_magnet_take_store", DAGameTests.AIR_5x4x5, 20, XpPanelGameTests::magnet));
    }

    private static final BlockPos AT = new BlockPos(2, 1, 2);

    private static FakePlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
    }

    private static void check(GameTestHelper h, boolean ok, String what) {
        if (!ok) h.fail(what);
    }

    static void grinder(GameTestHelper h) {
        h.setBlock(AT, MobGrinders.BLOCK_LIST.getFirst().get());
        MobGrinderTile t = h.getBlockEntity(AT, MobGrinderTile.class);
        CompoundTag mg = new CompoundTag();
        mg.putInt("xp", 1_000);
        CompoundTag tag = new CompoundTag();
        tag.put("mg", mg);
        t.readExtraNBT(tag);
        check(h, t.xp() == 1_000, "loaded XP: " + t.xp());

        FakePlayer p = player(h);
        t.xpRequest(p, XpMath.TAKE, XpMath.CLICK_LEVELS); // level 0 -> 1: 7 points
        check(h, p.experienceLevel == 1 && t.xp() == 1_000 - 7, "take 1: level " + p.experienceLevel + ", tank " + t.xp());
        t.xpRequest(p, XpMath.TAKE, XpMath.SHIFT_LEVELS); // 1 -> 11
        check(h, p.experienceLevel == 11 && t.xp() == 1_000 - XpMath.totalXp(11), "take 10: level " + p.experienceLevel + ", tank " + t.xp());
        t.xpRequest(p, XpMath.STORE, XpMath.CLICK_LEVELS); // 11 -> 10
        check(h, p.experienceLevel == 10 && t.xp() == 1_000 - XpMath.totalXp(10), "store 1: level " + p.experienceLevel + ", tank " + t.xp());
        t.xpRequest(p, XpMath.STORE, XpMath.ALL);
        check(h, p.experienceLevel == 0 && p.experienceProgress == 0F && t.xp() == 1_000, "store all: level " + p.experienceLevel + ", tank " + t.xp());
        t.xpRequest(p, XpMath.TAKE, Integer.MAX_VALUE); // clamped to 10,000 levels: all 1,000 points
        check(h, t.xp() == 0 && p.experienceLevel > 0, "take a huge count: tank " + t.xp());

        // a stranger can't drain or fill it (the first player now owns it)
        t.xpRequest(p, XpMath.STORE, XpMath.ALL);
        FakePlayer stranger = player(h);
        stranger.setExperienceLevels(5);
        t.xpRequest(stranger, XpMath.TAKE, XpMath.ALL);
        t.xpRequest(stranger, XpMath.STORE, XpMath.ALL);
        check(h, t.xp() == 1_000 && stranger.experienceLevel == 5, "stranger: tank " + t.xp() + ", level " + stranger.experienceLevel);

        // saved XP is unchanged: one int "xp" in "mg"
        CompoundTag out = new CompoundTag();
        t.writeExtraNBT(out);
        check(h, out.getCompound("mg").map(c -> c.getIntOr("xp", -1)).orElse(-1) == 1_000, "saved: " + out);
        h.succeed();
    }

    private static JsonObject xp(int op, int n) {
        JsonObject m = new JsonObject();
        m.addProperty("a", "xp");
        m.addProperty("op", op);
        m.addProperty("n", n);
        return m;
    }

    static void magnet(GameTestHelper h) {
        h.setBlock(AT, Gadgets.MAGNETS.get(dev.restjack.draconicascension.riftmagnet.MagnetLogic.WYVERN).get());
        MagnetTile t = h.getBlockEntity(AT, MagnetTile.class);
        CompoundTag tag = new CompoundTag();
        tag.putInt("mg_xp", 50);
        t.readExtraNBT(tag);
        check(h, t.xp() == 50, "loaded XP: " + t.xp());

        FakePlayer p = player(h);
        p.setExperienceLevels(20);
        t.action(p, xp(XpMath.STORE, XpMath.SHIFT_LEVELS)); // 20 -> 10
        long ten = XpMath.totalXp(20) - XpMath.totalXp(10);
        check(h, p.experienceLevel == 10 && t.xp() == 50 + ten, "store 10: level " + p.experienceLevel + ", tank " + t.xp());
        t.action(p, xp(XpMath.TAKE, XpMath.CLICK_LEVELS)); // 10 -> 11
        check(h, p.experienceLevel == 11 && t.xp() == 50 + ten - XpMath.xpForNext(10), "take 1: level " + p.experienceLevel + ", tank " + t.xp());
        t.action(p, xp(XpMath.TAKE, XpMath.ALL));
        check(h, t.xp() == 0, "take all: tank " + t.xp());
        t.action(p, xp(XpMath.TAKE, XpMath.ALL)); // empty: nothing happens
        check(h, t.xp() == 0, "take from empty: tank " + t.xp());

        // the tank never takes more than it has room for
        int tank = MagnetTile.tankSize(t.tier());
        p.setExperienceLevels(2_000);
        t.action(p, xp(XpMath.STORE, XpMath.ALL));
        check(h, t.xp() == tank, "store into a small tank: " + t.xp() + " / " + tank);

        CompoundTag out = new CompoundTag();
        t.writeExtraNBT(out);
        check(h, out.getIntOr("mg_xp", -1) == tank, "saved: mg_xp " + out.getIntOr("mg_xp", -1));
        h.succeed();
    }
}
