package dev.restjack.draconicascension.companion;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static dev.restjack.draconicascension.companion.CompanionGameTests.companions;
import static dev.restjack.draconicascension.companion.CompanionGameTests.floor;
import static dev.restjack.draconicascension.companion.CompanionGameTests.place;
import static dev.restjack.draconicascension.companion.CompanionGameTests.player;

/**
 * #671: the Crystal Companion's screen on the server: sneak and right-click opens it (no pick-up), every message is
 * checked (owner, screen open, in reach) and its values clamped, the settings stay through a pick-up, a save, a death
 * and a regrow, and the "players can hurt it" and teleport settings work. No global config is changed.
 */
public final class CompanionScreenGameTests {
    private CompanionScreenGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("companion_screen_sneak_opens", DAGameTests.AIR_5x4x5, 40, CompanionScreenGameTests::sneakOpens),
                new DAGameTests.Test("companion_screen_checks", DAGameTests.AIR_32x4x32, 40, CompanionScreenGameTests::checks),
                new DAGameTests.Test("companion_screen_clamps", DAGameTests.AIR_5x4x5, 40, CompanionScreenGameTests::clamps),
                new DAGameTests.Test("companion_screen_settings_kept", DAGameTests.AIR_5x4x5, 40, CompanionScreenGameTests::settingsKept),
                new DAGameTests.Test("companion_screen_settings_regrow", DAGameTests.AIR_5x4x5, 100, CompanionScreenGameTests::settingsRegrow),
                new DAGameTests.Test("companion_screen_player_hurt", DAGameTests.AIR_9x5x9, 40, CompanionScreenGameTests::playerHurt),
                new DAGameTests.Test("companion_screen_teleport", DAGameTests.AIR_5x4x5, 40, CompanionScreenGameTests::teleport),
                new DAGameTests.Test("companion_screen_actions", DAGameTests.AIR_5x4x5, 40, CompanionScreenGameTests::actions));
    }

    static JsonObject msg(CrystalCompanion c, String a) {
        JsonObject m = new JsonObject();
        m.addProperty("e", c.getId());
        m.addProperty("a", a);
        return m;
    }

    static JsonObject set(CrystalCompanion c, String k, String v) {
        JsonObject m = msg(c, "set");
        m.addProperty("k", k);
        m.addProperty("v", v);
        return m;
    }

    static boolean gone(JsonObject reply) {
        return reply != null && reply.has("gone") && reply.get("gone").getAsBoolean();
    }

    static void sneakClick(CrystalCompanion c, FakePlayer p) {
        p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        p.setShiftKeyDown(true);
        c.mobInteract(p, InteractionHand.MAIN_HAND);
        p.setShiftKeyDown(false);
    }

    /** Sneak and right-click with an empty hand opens the screen and no longer picks it up; Pick up there does. */
    static void sneakOpens(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        sneakClick(c, p);
        h.assertFalse(c.isRemoved(), "sneak and right-click no longer picks it up");
        h.assertTrue(CompanionScreen.isOpen(p, c), "its screen is open");
        h.assertTrue(p.getInventory().getNonEquipmentItems().stream().noneMatch(s -> s.is(Companions.ITEM.get())), "no item yet");
        JsonObject reply = CompanionScreen.handle(p, msg(c, "pick"));
        h.assertTrue(gone(reply), "the screen closes after Pick up");
        h.assertTrue(c.isRemoved(), "Pick up picks it up");
        h.assertTrue(p.getInventory().getNonEquipmentItems().stream().anyMatch(s -> s.is(Companions.ITEM.get())), "the item is in the inventory");
        h.assertFalse(CompanionScreen.isOpen(p, c), "the screen is forgotten");
        h.succeed();
    }

    /** A stranger, a closed screen and a far owner change nothing; the owner with the screen open in reach does. */
    static void checks(GameTestHelper h) {
        floor(h, 9);
        FakePlayer owner = player(h), stranger = player(h);
        CrystalCompanion c = place(h, owner);
        // not open
        h.assertTrue(gone(CompanionScreen.handle(owner, msg(c, "sit"))), "refused while the screen is not open");
        h.assertFalse(c.isOrderedToSit(), "nothing changed");
        h.assertTrue(CompanionScreen.check(owner, c) == CompanionScreen.Refused.NOT_OPEN, "why: not open");
        // a stranger's sneak opens nothing, and their messages are refused
        sneakClick(c, stranger);
        h.assertFalse(CompanionScreen.isOpen(stranger, c), "a stranger can't open it");
        h.assertTrue(gone(CompanionScreen.handle(stranger, msg(c, "sit"))), "a stranger's message is refused");
        h.assertTrue(gone(CompanionScreen.handle(stranger, msg(c, "pick"))), "a stranger can't pick it up");
        h.assertFalse(c.isOrderedToSit() || c.isRemoved(), "nothing changed for the stranger");
        // a stranger can't use the owner's open screen either
        sneakClick(c, owner);
        h.assertTrue(CompanionScreen.isOpen(owner, c), "the owner's screen is open");
        h.assertTrue(gone(CompanionScreen.handle(stranger, set(c, CompanionSettings.TELEPORT, "false"))), "still refused for the stranger");
        h.assertTrue(c.settings().teleport(), "no setting changed");
        // the owner in reach
        JsonObject reply = CompanionScreen.handle(owner, msg(c, "sit"));
        h.assertFalse(gone(reply), "the owner's message goes through");
        h.assertTrue(c.isOrderedToSit(), "it sits");
        h.assertTrue(reply.get("sit").getAsBoolean(), "the reply says so");
        // too far
        Vec3 far = c.position().add(CompanionScreen.REACH + 4, 0, 0);
        owner.snapTo(far.x, far.y, far.z, 0, 0);
        h.assertTrue(CompanionScreen.check(owner, c) == CompanionScreen.Refused.TOO_FAR, "why: too far");
        h.assertTrue(gone(CompanionScreen.handle(owner, msg(c, "sit"))), "refused from too far");
        h.assertTrue(c.isOrderedToSit(), "still sitting");
        // a message for something that is not a companion
        JsonObject bad = new JsonObject();
        bad.addProperty("e", owner.getId());
        bad.addProperty("a", "pick");
        h.assertTrue(gone(CompanionScreen.handle(owner, bad)), "not a companion");
        c.discard();
        h.succeed();
    }

    /** Values come back clamped: too big, too small, unknown keys and bad text change nothing they should not. */
    static void clamps(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        sneakClick(c, p);
        CompanionScreen.handle(p, set(c, CompanionSettings.STAY, "999"));
        h.assertValueEqual(c.settings().stay(), CompanionSettings.STAY_MAX, "stay clamped to the most");
        CompanionScreen.handle(p, set(c, CompanionSettings.STAY, "-5"));
        h.assertValueEqual(c.settings().stay(), CompanionSettings.STAY_MIN, "stay clamped to the least");
        CompanionScreen.handle(p, set(c, CompanionSettings.GUARD_RADIUS, "999"));
        h.assertValueEqual(c.guardRadius(), CompanionConfig.guardRadius(), "the guard radius never beyond the server's");
        CompanionScreen.handle(p, set(c, CompanionSettings.WORK_RADIUS, "999"));
        h.assertValueEqual(c.workRadius(), c.maxWorkRadius(), "the work radius never beyond the server's");
        CompanionScreen.handle(p, set(c, CompanionSettings.TELEPORT_FROM, "nonsense"));
        h.assertValueEqual(c.settings().teleportFrom(), CompanionSettings.DEFAULT.teleportFrom(), "bad text changes nothing");
        CompanionScreen.handle(p, set(c, CompanionSettings.HURT, "everyone_and_more"));
        h.assertValueEqual(c.settings().hurt(), CompanionSettings.DEFAULT.hurt(), "an unknown choice changes nothing");
        CompanionScreen.handle(p, set(c, "no_such_key", "1"));
        CompanionScreen.handle(p, set(c, CompanionSettings.RGB, "16711680"));
        h.assertValueEqual(c.settings().rgb(), CompanionSettings.NO_RGB, "the colour is not set through set");
        JsonObject name = msg(c, "rename");
        name.addProperty("v", "  A very long name that goes on and on and on and on  ");
        CompanionScreen.handle(p, name);
        h.assertTrue(c.getCustomName() != null && c.getCustomName().getString().length() <= CompanionScreen.NAME_MAX, "the name is kept short");
        JsonObject role = msg(c, "role");
        role.addProperty("v", "boss");
        CompanionScreen.handle(p, role);
        h.assertValueEqual(c.role(), CompanionRules.Role.FOLLOW, "an unknown role changes nothing");
        JsonObject crop = msg(c, "crop");
        crop.addProperty("v", "Not An Id!");
        CompanionScreen.handle(p, crop);
        h.assertTrue(c.settings().cropsOff().isEmpty(), "a bad crop id is refused");
        c.discard();
        h.succeed();
    }

    static CompanionSettings changed() {
        return CompanionSettings.DEFAULT.with(CompanionSettings.STAY, "5").with(CompanionSettings.TELEPORT, "false")
                .with(CompanionSettings.HURT, CompanionSettings.HurtBy.NOBODY.id).with(CompanionSettings.GLOW, "1")
                .with(CompanionSettings.COLLAR, "false").with(CompanionSettings.HOSTILES, "true")
                .withList(CompanionSettings.FILTER, List.of("minecraft:diamond")).withColour(0x33CC99, false);
    }

    /** Settings stay through a pick-up and a let-out, a save and a load, and a death (the core). */
    static void settingsKept(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        CompanionSettings s = changed();
        c.setSettings(s);
        ItemStack item = CompanionRoleGameTests.pickUp(h, c, p);
        CompanionData d = item.get(Companions.DATA.get());
        h.assertTrue(d != null && s.equals(d.settings()), "the item keeps the settings");
        CrystalCompanion back = CompanionRoleGameTests.placeItem(h, p, item, new BlockPos(2, 0, 2), 5);
        h.assertTrue(s.equals(back.settings()), "let out with the same settings");
        h.assertValueEqual(back.ownColour(), 0x33CC99, "and its own colour");
        CrystalCompanion loaded = CompanionRoleGameTests.reload(h, back);
        h.assertTrue(s.equals(loaded.settings()), "the same after a save and a load");
        h.assertTrue(s.equals(back.toData(back.getHealth()).withTier(1).settings()), "an upgrade keeps them");
        back.kill(h.getLevel());
        h.succeedWhen(() -> {
            var cores = CompanionLoopGameTests.items(h, 5, Companions.CORE.get());
            h.assertValueEqual(cores.size(), 1, "one core");
            CompanionData cd = cores.get(0).getItem().get(Companions.DATA.get());
            h.assertTrue(cd != null && s.equals(cd.settings()), "the core keeps the settings");
            cores.forEach(net.minecraft.world.entity.Entity::discard);
        });
    }

    /** A seed with settings regrows in a powered charger with the same settings. */
    static void settingsRegrow(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CompanionSettings s = changed();
        CompanionData d = new CompanionData(UUID.randomUUID(), 0, 0F, "Shardy", Optional.of(p.getUUID()), p.getName().getString(),
                CompanionRules.Role.FIGHTER, 0L, Optional.empty(), 0L, net.minecraft.world.item.component.ItemContainerContents.EMPTY,
                CompanionData.NO_DYE, s);
        BlockPos at = new BlockPos(2, 1, 2);
        CompanionChargerTile t = CompanionLoopGameTests.charger(h, at);
        CompanionLoopGameTests.fill(t);
        ItemStack seed = CompanionLoop.stack(CompanionLoop.SEED, d);
        t.insert(p, seed);
        h.assertTrue(seed.isEmpty(), "the seed went in");
        t.progressTo(CompanionChargerTile.regrowTicks() - 5);
        h.succeedWhen(() -> {
            List<CrystalCompanion> out = companions(h, 5);
            h.assertValueEqual(out.size(), 1, "regrown companions");
            CrystalCompanion c = out.get(0);
            h.assertTrue(s.equals(c.settings()), "regrown with the same settings");
            h.assertValueEqual(c.settings().stay(), 5, "how close it stays");
            h.assertFalse(c.settings().teleport(), "teleport off");
            c.discard();
        });
    }

    /** Players can hurt it: Nobody, Not me, Anyone (with PvP for others); mobs always can. */
    static void playerHurt(GameTestHelper h) {
        floor(h, 9);
        FakePlayer owner = player(h), other = player(h);
        CrystalCompanion c = place(h, owner);
        c.setNoAi(true);
        var level = h.getLevel();
        boolean pvp = level.isPvpAllowed();
        var byOwner = level.damageSources().playerAttack(owner);
        var byOther = level.damageSources().playerAttack(other);
        c.setSettings(c.settings().with(CompanionSettings.HURT, CompanionSettings.HurtBy.NOBODY.id));
        h.assertTrue(c.refusesPlayerHurt(level, byOwner), "Nobody: not the owner");
        h.assertTrue(c.refusesPlayerHurt(level, byOther), "Nobody: not another player");
        float before = c.getHealth();
        c.invulnerableTime = 0;
        c.hurtServer(level, byOther, 4F);
        h.assertValueEqual(c.getHealth(), before, "Nobody: a hit does nothing");
        c.setSettings(c.settings().with(CompanionSettings.HURT, CompanionSettings.HurtBy.NOT_OWNER.id));
        h.assertTrue(c.refusesPlayerHurt(level, byOwner), "Not me: not the owner");
        h.assertValueEqual(c.refusesPlayerHurt(level, byOther), !pvp, "Not me: another player only with PvP");
        c.setSettings(c.settings().with(CompanionSettings.HURT, CompanionSettings.HurtBy.ANYONE.id));
        h.assertFalse(c.refusesPlayerHurt(level, byOwner), "Anyone: the owner can");
        h.assertValueEqual(c.refusesPlayerHurt(level, byOther), !pvp, "Anyone never overrides the server's PvP");
        c.invulnerableTime = 0;
        c.hurtServer(level, byOwner, 4F);
        h.assertTrue(c.getHealth() < before, "Anyone: the owner's hit hurts");
        // mobs always can
        c.setSettings(c.settings().with(CompanionSettings.HURT, CompanionSettings.HurtBy.NOBODY.id));
        Zombie z = CompanionRoleGameTests.zombie(h, new BlockPos(6, 1, 6));
        z.setNoAi(true);
        h.assertFalse(c.refusesPlayerHurt(level, level.damageSources().mobAttack(z)), "a mob can always hurt it");
        float mid = c.getHealth();
        c.invulnerableTime = 0;
        c.hurtServer(level, level.damageSources().mobAttack(z), 2F);
        h.assertTrue(c.getHealth() < mid, "the mob's hit hurts");
        z.discard();
        c.discard();
        h.succeed();
    }

    /** Teleport to me: off never, on from the set distance only. */
    static void teleport(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        sneakClick(c, p);
        CompanionScreen.handle(p, set(c, CompanionSettings.TELEPORT_FROM, "20"));
        h.assertValueEqual(c.settings().teleportFrom(), 20, "from 20 blocks");
        h.assertFalse(c.settings().teleportsAt(15 * 15), "not at 15 blocks");
        h.assertTrue(c.settings().teleportsAt(21 * 21), "at 21 blocks");
        CompanionScreen.handle(p, set(c, CompanionSettings.TELEPORT, "false"));
        h.assertFalse(c.settings().teleportsAt(100 * 100), "off: never");
        h.assertFalse(c.shouldTryTeleportToOwner(), "and the companion does not try");
        c.discard();
        h.succeed();
    }

    /** Colour from the screen is free, the item filter takes the held item, reset keeps the colour. */
    static void actions(GameTestHelper h) {
        floor(h, 5);
        FakePlayer p = player(h);
        CrystalCompanion c = place(h, p);
        sneakClick(c, p);
        JsonObject dye = msg(c, "colour");
        dye.addProperty("m", "dye");
        dye.addProperty("v", 14);
        CompanionScreen.handle(p, dye);
        h.assertValueEqual(c.dye(), 14, "a dye colour, with no dye used");
        JsonObject rgb = msg(c, "colour");
        rgb.addProperty("m", "rgb");
        rgb.addProperty("v", 0x123456);
        CompanionScreen.handle(p, rgb);
        h.assertValueEqual(c.ownColour(), 0x123456, "any colour");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND));
        CompanionScreen.handle(p, msg(c, "fadd"));
        h.assertTrue(c.settings().filter().contains("minecraft:diamond"), "the held item is in the filter");
        JsonObject again = CompanionScreen.handle(p, msg(c, "fadd"));
        h.assertTrue(again.has("say"), "a second time says it is there already");
        CompanionScreen.handle(p, set(c, CompanionSettings.STAY, "6"));
        CompanionScreen.handle(p, msg(c, "reset"));
        h.assertValueEqual(c.settings().stay(), CompanionSettings.DEFAULT.stay(), "reset puts settings back");
        h.assertValueEqual(c.ownColour(), 0x123456, "but keeps its colour");
        // a dye by hand still works and takes the screen's colour away
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_DYE));
        c.mobInteract(p, InteractionHand.MAIN_HAND);
        h.assertValueEqual(c.ownColour(), CompanionSettings.NO_RGB, "a dye by hand clears the picked colour");
        h.assertValueEqual(c.dye(), net.minecraft.world.item.DyeColor.RED.getId(), "and dyes it");
        CompanionScreen.handle(p, msg(c, "close"));
        h.assertFalse(CompanionScreen.isOpen(p, c), "closed");
        c.discard();
        h.succeed();
    }
}
