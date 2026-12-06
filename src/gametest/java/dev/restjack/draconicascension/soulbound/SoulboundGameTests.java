package dev.restjack.draconicascension.soulbound;

import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import com.brandon3055.draconicevolution.init.DEContent;
import com.brandon3055.draconicevolution.init.DEModules;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.List;
import java.util.UUID;

/**
 * Soulbound module (issue #7): death, respawn, cancelled deaths, keepInventory, the End exit and the saved list.
 * <p>
 * NeoForge's FakePlayer never dies ({@code die} does nothing) and never respawns, so the tests post the same events the
 * game posts: {@link CommonHooks#onLivingDeath} with {@code /kill}'s damage (the LivingDeathEvent at the top of
 * {@code LivingEntity.die}), then {@link PlayerEvent.Clone} (which copies the kept list to the new player, as in
 * {@code PlayerList.respawn}) and {@link PlayerEvent.PlayerRespawnEvent}. A real death has the player at 0 health; a
 * player still alive at the end of the tick had the death cancelled. Graves, Curios and the screen are in-game checks.
 */
public final class SoulboundGameTests {
    private SoulboundGameTests() {}

    static final long FULL = 10_000_000L;

    public static List<DAGameTests.Test> tests() {
        String s = DAGameTests.AIR_5x4x5;
        return List.of(
                new DAGameTests.Test("soulbound_keeps_on_death_and_respawn", s, 40, SoulboundGameTests::keepsOnRespawn),
                new DAGameTests.Test("soulbound_drops_without_power", s, 40, SoulboundGameTests::dropsWithoutPower),
                new DAGameTests.Test("soulbound_cancelled_death_costs_nothing", s, 40, SoulboundGameTests::cancelledFirst),
                new DAGameTests.Test("soulbound_late_cancel_gives_back", s, 40, SoulboundGameTests::cancelledLate),
                new DAGameTests.Test("soulbound_keep_inventory_takes_nothing", s, 40, SoulboundGameTests::keepInventory),
                new DAGameTests.Test("soulbound_skips_other_fake_players", s, 40, SoulboundGameTests::otherFakes),
                new DAGameTests.Test("soulbound_end_exit_is_not_a_death", s, 40, SoulboundGameTests::endExit),
                new DAGameTests.Test("soulbound_saved_list_skips_unreadable", s, 40, SoulboundGameTests::savedList));
    }

    // ------------------------------------------------------------------ tests

    /** /kill with a soulbound sword in the hotbar and a chestpiece worn: both kept, paid, back in their slots. */
    static void keepsOnRespawn(GameTestHelper h) {
        ServerPlayer a = player(h, true);
        ItemStack sword = piece(DEContent.SWORD_DRACONIC.get(), FULL, true), chest = piece(DEContent.CHESTPIECE_DRACONIC.get(), FULL, true);
        Inventory inv = a.getInventory();
        inv.setItem(3, sword);
        a.setItemSlot(EquipmentSlot.CHEST, chest);
        int chestSlot = slotOf(inv, chest);
        h.assertTrue(chestSlot >= 0, "chestpiece is not in an inventory slot");
        inv.setItem(5, new ItemStack(Items.DIRT, 7));

        die(h, a);
        h.assertTrue(inv.getItem(3).isEmpty() && inv.getItem(chestSlot).isEmpty(), "soulbound pieces were left to drop");
        h.assertValueEqual(inv.getItem(5).getCount(), 7, "plain items stay to drop");
        h.assertValueEqual(a.getData(Soulbound.KEPT).size(), 2, "kept pieces");

        ServerPlayer b = player(h, true);
        b.getInventory().setItem(3, new ItemStack(Items.STICK)); // the sword's old slot is taken: it goes elsewhere
        respawn(a, b, true);
        Inventory binv = b.getInventory();
        h.assertTrue(b.getData(Soulbound.KEPT).isEmpty(), "kept list not cleared on respawn");
        h.assertTrue(Soulbound.isSoulbound(binv.getItem(chestSlot)), "chestpiece not back in its slot");
        h.assertValueEqual(op(binv.getItem(chestSlot)), FULL - Soulbound.OP_PER_TRIGGER.get(), "chestpiece OP after one death");
        h.assertTrue(binv.getItem(3).is(Items.STICK), "the item in the sword's old slot was replaced");
        int swordSlot = -1;
        for (int i = 0; i < binv.getContainerSize(); i++) if (binv.getItem(i).is(DEContent.SWORD_DRACONIC.get())) swordSlot = i;
        h.assertTrue(swordSlot >= 0, "sword lost when its slot was taken");
        h.assertValueEqual(op(binv.getItem(swordSlot)), FULL - Soulbound.OP_PER_TRIGGER.get(), "sword OP after one death");
        // the dead player stays dead: nothing comes back to it at the end of the tick (no copy)
        h.runAfterDelay(2, () -> {
            h.assertTrue(inv.getItem(3).isEmpty() && inv.getItem(chestSlot).isEmpty(), "pieces also came back to the dead player");
            h.succeed();
        });
    }

    /** A piece with less OP than a trigger costs stays in the inventory (so it drops), with a chat line. */
    static void dropsWithoutPower(GameTestHelper h) {
        ServerPlayer a = player(h, true);
        ItemStack sword = piece(DEContent.SWORD_DRACONIC.get(), 1_000_000L, true);
        a.getInventory().setItem(0, sword);
        die(h, a);
        h.assertTrue(a.getInventory().getItem(0) == sword, "an unpowered piece was taken");
        h.assertValueEqual(op(sword), 1_000_000L, "an unpowered piece was charged");
        h.assertTrue(a.getData(Soulbound.KEPT).isEmpty(), "an unpowered piece was kept");
        h.succeed();
    }

    /** A death cancelled before Soulbound (Undying module, totem: HIGHEST) takes nothing and costs nothing. */
    static void cancelledFirst(GameTestHelper h) {
        ServerPlayer a = player(h, true);
        ItemStack sword = piece(DEContent.SWORD_DRACONIC.get(), FULL, true);
        a.getInventory().setItem(0, sword);
        a.setHealth(0);
        LivingDeathEvent ev = new LivingDeathEvent(a, kill(h));
        ev.setCanceled(true);
        NeoForge.EVENT_BUS.post(ev);
        h.assertTrue(a.getInventory().getItem(0) == sword, "a cancelled death took the piece");
        h.assertValueEqual(op(sword), FULL, "a cancelled death cost OP");
        h.succeed();
    }

    /** A death cancelled after every listener (a mixin, another LOWEST): the player is alive at the end of the tick. */
    static void cancelledLate(GameTestHelper h) {
        ServerPlayer a = player(h, true);
        a.getInventory().setItem(2, piece(DEContent.SWORD_DRACONIC.get(), FULL, true));
        CommonHooks.onLivingDeath(a, kill(h)); // health stays above 0: the death never happens
        h.assertTrue(a.getInventory().getItem(2).isEmpty(), "the piece was not taken");
        h.runAfterDelay(2, () -> {
            ItemStack back = a.getInventory().getItem(2);
            h.assertTrue(Soulbound.isSoulbound(back), "the piece did not come back after the late cancel");
            h.assertValueEqual(op(back), FULL, "the OP was not refunded");
            h.assertTrue(a.getData(Soulbound.KEPT).isEmpty(), "kept list not cleared");
            h.succeed();
        });
    }

    /** keepInventory on: vanilla keeps everything, Soulbound takes nothing and costs nothing. */
    static void keepInventory(GameTestHelper h) {
        ServerPlayer a = player(h, true);
        ItemStack sword = piece(DEContent.SWORD_DRACONIC.get(), FULL, true);
        a.getInventory().setItem(0, sword);
        GameRules rules = h.getLevel().getGameRules();
        boolean was = rules.get(GameRules.KEEP_INVENTORY);
        rules.set(GameRules.KEEP_INVENTORY, true, h.getLevel().getServer());
        try {
            die(h, a);
        } finally {
            rules.set(GameRules.KEEP_INVENTORY, was, h.getLevel().getServer());
        }
        h.assertTrue(a.getInventory().getItem(0) == sword, "keepInventory: the piece was taken");
        h.assertValueEqual(op(sword), FULL, "keepInventory: OP was taken");
        h.succeed();
    }

    /** Another mod's fake player never respawns: its soulbound gear is left to drop, not kept forever. */
    static void otherFakes(GameTestHelper h) {
        ServerPlayer a = player(h, false);
        ItemStack sword = piece(DEContent.SWORD_DRACONIC.get(), FULL, true);
        a.getInventory().setItem(0, sword);
        die(h, a);
        h.assertTrue(a.getInventory().getItem(0) == sword, "a machine's fake player kept a piece");
        h.assertValueEqual(op(sword), FULL, "a machine's fake player paid OP");
        h.succeed();
    }

    /** Leaving the End through the exit portal (a respawn that is not a death) takes, costs and adds nothing. */
    static void endExit(GameTestHelper h) {
        ServerPlayer a = player(h, true), b = player(h, true);
        ItemStack sword = piece(DEContent.SWORD_DRACONIC.get(), FULL, true);
        a.getInventory().setItem(0, sword);
        respawn(a, b, false);
        h.assertValueEqual(op(sword), FULL, "the End exit cost OP");
        for (int i = 0; i < b.getInventory().getContainerSize(); i++)
            h.assertTrue(b.getInventory().getItem(i).isEmpty(), "the End exit put an item in slot " + i);
        h.succeed();
    }

    /** The kept list as saved with the player: it reads back, and an entry that can't be read is skipped, not all. */
    static void savedList(GameTestHelper h) {
        RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, h.getLevel().registryAccess());
        List<Soulbound.Kept> list = List.of(new Soulbound.Kept(3, piece(DEContent.SWORD_DRACONIC.get(), FULL, true)),
                new Soulbound.Kept(-1, new ItemStack(Items.DIAMOND, 2)));
        Tag saved = Soulbound.Kept.LENIENT_LIST.encodeStart(ops, list).getOrThrow();
        List<Soulbound.Kept> back = Soulbound.Kept.LENIENT_LIST.parse(ops, saved).getOrThrow();
        h.assertValueEqual(back.size(), 2, "pieces read back");
        h.assertValueEqual(back.get(0).slot(), 3, "slot read back");
        h.assertTrue(Soulbound.isSoulbound(back.get(0).stack()), "module lost in the save");
        h.assertValueEqual(op(back.get(0).stack()), FULL, "OP lost in the save");

        ListTag broken = ((ListTag) saved).copy();
        CompoundTag gone = new CompoundTag();
        gone.putInt("slot", 7);
        CompoundTag stack = new CompoundTag();
        stack.putString("id", "removedmod:old_sword");
        stack.putInt("count", 1);
        gone.put("stack", stack);
        broken.add(1, gone);
        List<Soulbound.Kept> partial = Soulbound.Kept.LENIENT_LIST.parse(ops, broken).getOrThrow();
        h.assertValueEqual(partial.size(), 2, "readable pieces after one unreadable entry");
        h.assertTrue(partial.get(1).stack().is(Items.DIAMOND), "the entry after the unreadable one was lost");
        h.succeed();
    }

    // ------------------------------------------------------------------ helpers

    /** A fresh fake player; {@code asPlayer} lets Soulbound treat it as a real player. */
    static ServerPlayer player(GameTestHelper h, boolean asPlayer) {
        UUID id = UUID.randomUUID();
        if (asPlayer) Soulbound.allowFakePlayerForTests(id);
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
    }

    static DamageSource kill(GameTestHelper h) {
        return h.getLevel().damageSources().genericKill(); // what /kill uses
    }

    /** A real death as LivingEntity.die starts it: health 0, then the LivingDeathEvent. */
    static void die(GameTestHelper h, ServerPlayer p) {
        p.setHealth(0);
        h.assertFalse(CommonHooks.onLivingDeath(p, kill(h)), "the death was cancelled");
    }

    /** What PlayerList.respawn posts: the clone (copies attachments; wasDeath false for the End exit), then the respawn. */
    static void respawn(ServerPlayer old, ServerPlayer fresh, boolean death) {
        NeoForge.EVENT_BUS.post(new PlayerEvent.Clone(fresh, old, death));
        NeoForge.EVENT_BUS.post(new PlayerEvent.PlayerRespawnEvent(fresh, !death));
    }

    /** Modular gear with a Draconic energy module (16M OP), optionally a Soulbound module, charged to {@code op}. */
    static ItemStack piece(Item item, long op, boolean soulbound) {
        ItemStack stack = new ItemStack(item);
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            install(host, stack, DEModules.DRACONIC_ENERGY.get(), 0, 0);
            if (soulbound) install(host, stack, Soulbound.MODULE.get(), 2, 0);
        }
        IOPStorage storage = EnergyUtils.getStorage(stack);
        storage.modifyEnergyStored(op - storage.getOPStored());
        return stack;
    }

    private static void install(ModuleHost host, ItemStack stack, Module<?> module, int x, int y) {
        ModuleEntity<?> e = module.createEntity();
        e.setPos(x, y);
        host.addModule(e, new StackModuleContext(stack, null, EquipmentSlot.MAINHAND));
    }

    static long op(ItemStack stack) {
        IOPStorage s = EnergyUtils.getStorage(stack);
        return s == null ? -1 : s.getOPStored();
    }

    static int slotOf(Inventory inv, ItemStack stack) {
        for (int i = 0; i < inv.getContainerSize(); i++) if (inv.getItem(i) == stack) return i;
        return -1;
    }
}
