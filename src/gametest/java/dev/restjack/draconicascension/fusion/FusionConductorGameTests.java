package dev.restjack.draconicascension.fusion;

import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.List;

/**
 * #114: the Fusion Conductor's lang keys left DE's namespace. A conductor saved before that (its status text is saved
 * with its lang key) loads with today's key and the same arguments, through the real save and load code.
 */
public final class FusionConductorGameTests {
    private FusionConductorGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("fusion_conductor_old_status_key", DAGameTests.AIR_5x4x5, 20, FusionConductorGameTests::oldStatusKey),
                new DAGameTests.Test("fusion_conductor_speed_line_once", DAGameTests.AIR_5x4x5, 20, FusionConductorGameTests::speedLineOnce),
                new DAGameTests.Test("fusion_conductor_keeps_op_without_capacitor", DAGameTests.AIR_5x4x5, 20, FusionConductorGameTests::keepsOp));
    }

    private static final BlockPos AT = new BlockPos(2, 1, 2);

    static void oldStatusKey(GameTestHelper h) {
        var regs = h.getLevel().registryAccess();
        h.setBlock(AT, DAContent.FUSION_CONDUCTOR.get());
        TileFusionConductor old = h.getBlockEntity(AT, TileFusionConductor.class);
        old.status.set(Component.translatable(FusionStatus.OLD_PREFIX + "foreign", 1, 2, 3));
        CompoundTag saved = old.saveCustomOnly(regs);

        h.setBlock(AT, Blocks.AIR);
        h.setBlock(AT, DAContent.FUSION_CONDUCTOR.get());
        TileFusionConductor tile = h.getBlockEntity(AT, TileFusionConductor.class);
        tile.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, regs, saved));
        Component status = tile.status.get();
        h.assertTrue(status != null && status.getContents() instanceof TranslatableContents, "the status loads as a lang text");
        TranslatableContents t = (TranslatableContents) status.getContents();
        h.assertValueEqual(t.getKey(), FusionStatus.PREFIX + "foreign", "the old key loads as today's key");
        h.assertValueEqual(t.getArgs().length, 3, "with its arguments");
        h.assertValueEqual(String.valueOf(t.getArgs()[2]), "3", "in order");
        h.succeed();
    }

    /**
     * #654: the craft status's speed line comes from the lang key (not English in code), and is cut off again after
     * the trip to Jade (saved as a text component), so Jade shows it once; no capacitor, no speed line.
     */
    static void speedLineOnce(GameTestHelper h) {
        h.assertTrue(TileFusionConductor.speedLine(0) == null, "no capacitor: no speed line");
        Component base = Component.translatable("fusion_status.draconicevolution.charging", 40.0);
        h.assertTrue(TileFusionConductor.withSpeed(base, 0) == base, "no capacitor: the status as it is");
        Component s = TileFusionConductor.withSpeed(base, 2);
        Component last = s.getSiblings().get(s.getSiblings().size() - 1);
        h.assertTrue(last.getString().startsWith("\n"), "the speed line is on its own line");
        h.assertTrue(last.getSiblings().stream().anyMatch(c -> c.getContents() instanceof TranslatableContents t
                && t.getKey().equals("screen.draconicascension.fusion_conductor.speed")), "the speed line is the lang text");
        h.assertValueEqual(TileFusionConductor.withoutSpeed(s).getString(), base.getString(), "the status without its speed line");
        var ops = h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Component sent = ComponentSerialization.CODEC.parse(ops, ComponentSerialization.CODEC.encodeStart(ops, s).getOrThrow()).getOrThrow();
        h.assertValueEqual(TileFusionConductor.withoutSpeed(sent).getString(), base.getString(), "cut off after the trip to Jade too");
        h.assertValueEqual(TileFusionConductor.withoutSpeed(base).getString(), base.getString(), "a status with no speed line stays");
        h.succeed();
    }

    /**
     * #647: taking the capacitor out (or placing the conductor again without it) never deletes OP above the smaller
     * buffer: the conductor holds it and takes no more in until it is below the size. Only the owner's side may take the
     * capacitor out of the slot.
     */
    static void keepsOp(GameTestHelper h) {
        var regs = h.getLevel().registryAccess();
        h.setBlock(AT, DAContent.FUSION_CONDUCTOR.get());
        TileFusionConductor tile = h.getBlockEntity(AT, TileFusionConductor.class);
        java.util.UUID ownerId = java.util.UUID.randomUUID(), strangerId = java.util.UUID.randomUUID();
        var owner = new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(ownerId, "da-fc-o"));
        var stranger = new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(), new com.mojang.authlib.GameProfile(strangerId, "da-fc-s"));
        tile.owner.set(ownerId);
        tile.itemHandler.setStackInSlot(TileFusionConductor.CAP_SLOT, new net.minecraft.world.item.ItemStack(
                com.brandon3055.draconicevolution.init.DEContent.CAPACITOR_CHAOTIC.get()));
        long big = TileFusionConductor.bufferSize(3), small = TileFusionConductor.bufferSize(0);
        h.assertValueEqual(tile.opStorage.getMaxOPStored(), big, "the Chaotic capacitor's buffer");
        if (big <= small) { // a server config with no bigger buffer: nothing to lose
            h.succeed();
            return;
        }
        tile.opStorage.modifyEnergyStored(big);
        long held = tile.opStorage.getOPStored();
        h.assertTrue(held > small, "filled above the smaller buffer");

        var menu = new FusionConductorMenu(0, stranger.getInventory(), tile);
        var slot = menu.capacitor.getSlot(0);
        h.assertFalse(slot.mayPickup(stranger), "a stranger can't take the capacitor out");
        h.assertTrue(slot.mayPickup(owner), "the owner can");

        tile.itemHandler.setStackInSlot(TileFusionConductor.CAP_SLOT, net.minecraft.world.item.ItemStack.EMPTY);
        h.assertValueEqual(tile.opStorage.getMaxOPStored(), small, "the buffer follows the capacitor");
        h.assertValueEqual(tile.opStorage.getOPStored(), held, "no OP is deleted");
        h.assertValueEqual(tile.opStorage.receiveOP(1000, false), 0L, "an over-full buffer takes nothing (never a negative amount)");
        h.assertValueEqual(tile.opStorage.modifyEnergyStored(1000), 0L, "and loses nothing to an add");
        h.assertValueEqual(tile.opStorage.getOPStored(), held, "still all there");

        // broken and placed again without the capacitor: the OP comes back and stays on the next load
        CompoundTag saved = tile.saveCustomOnly(regs);
        h.setBlock(AT, Blocks.AIR);
        h.setBlock(AT, DAContent.FUSION_CONDUCTOR.get());
        TileFusionConductor again = h.getBlockEntity(AT, TileFusionConductor.class);
        again.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, regs, saved));
        again.setLevel(h.getLevel());
        h.assertValueEqual(again.opStorage.getOPStored(), held, "the load keeps every OP");
        h.assertValueEqual(again.opStorage.extractOP(1, true) >= 0, true, "taking out still works");
        h.succeed();
    }
}
