package dev.restjack.draconicascension.vault;

import dev.restjack.draconicascension.SaveSizeGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** #449 size checks for the Rift Vault's two world files, on fresh copies (never the test world's own data). */
public final class VaultSaveSize {
    private VaultSaveSize() {}

    private static VaultData freshIndex() {
        return VaultData.TYPE.codecFactory().create(null).parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow();
    }

    private static RiftTabletData freshTablets() {
        return RiftTabletData.TYPE.codecFactory().create(null).parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow();
    }

    private static Tag save(VaultData d) {
        return VaultData.TYPE.codecFactory().create(null).encodeStart(NbtOps.INSTANCE, d).getOrThrow();
    }

    private static Tag save(RiftTabletData d) {
        return RiftTabletData.TYPE.codecFactory().create(null).encodeStart(NbtOps.INSTANCE, d).getOrThrow();
    }

    /**
     * The vault index: one entry per channel (no items), removed when the channel's last vault goes and it holds
     * nothing. 200 channels of 4 vaults each, then all removed: back to the empty size.
     */
    public static void index(GameTestHelper h) {
        VaultData d = freshIndex();
        int empty = SaveSizeGameTests.raw(save(d));
        List<VaultData.Channel> made = new ArrayList<>();
        for (int i = 0; i < 200; i++) {
            VaultKey key = new VaultKey(VaultKey.Scope.PERSONAL, UUID.randomUUID(), i % 16, (i / 16) % 16, 3, VaultLogic.DRAKE);
            VaultData.Channel c = d.create(key, 54, "Owner", 0L);
            for (int m = 0; m < 4; m++) c.members.add("minecraft:overworld|" + i + "|64|" + m);
            made.add(c);
        }
        int full = SaveSizeGameTests.record("Rift Vault index", "200 channels x 4 vaults (one entry per channel, no cap: made by placing vaults)", save(d));
        for (VaultData.Channel c : made) d.remove(c);
        int after = SaveSizeGameTests.record("Rift Vault index", "after the 200 channels' vaults are gone", save(d));
        h.assertValueEqual(after, empty, "an index with every channel removed is back to the empty size");
        h.assertTrue(full / 200 < 600, "one channel is " + full / 200 + " bytes");
        h.succeed();
    }

    /**
     * Vault Tablet and Terminal pairings: a tablet claimed but never paired is not saved; a broken terminal's entries go;
     * a removed channel's pairs go. 2000 unpaired tablets, 40 terminals x 10 players x 20 pairs, 100 tablets x 20 pairs.
     */
    public static void tablets(GameTestHelper h) {
        RiftTabletData d = freshTablets();
        int empty = SaveSizeGameTests.raw(save(d));
        for (int i = 0; i < 2000; i++) {
            RiftTabletData.Tablet tb = d.tablet(UUID.randomUUID());
            tb.owner = UUID.randomUUID();
            tb.ownerName = "Player";
        }
        h.assertValueEqual(SaveSizeGameTests.raw(save(d)), empty, "2000 tablets with no pairs add nothing to the save");

        UUID gone = UUID.randomUUID();
        List<BlockPos> terminals = new ArrayList<>();
        for (int t = 0; t < 40; t++) {
            BlockPos pos = new BlockPos(t, 64, 0);
            terminals.add(pos);
            for (int p = 0; p < 10; p++) {
                RiftTabletData.Tablet tb = d.terminal("minecraft:overworld", pos, UUID.randomUUID());
                d.pairOrAdd(tb, gone).favourite = true;
                for (int c = 1; c < 20; c++) d.pairOrAdd(tb, UUID.randomUUID()).lastOpen = c;
            }
        }
        List<UUID> kept = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            UUID id = UUID.randomUUID();
            kept.add(id);
            RiftTabletData.Tablet tb = d.tablet(id);
            tb.owner = UUID.randomUUID();
            tb.ownerName = "Player";
            d.pairOrAdd(tb, gone);
            for (int c = 1; c < 20; c++) d.pairOrAdd(tb, UUID.randomUUID());
        }
        int full = SaveSizeGameTests.record("Vault Tablet / Terminal pairings", "100 tablets + 40 terminals x 10 players, 20 pairs each", save(d));

        int dropped = 0;
        for (BlockPos pos : terminals) dropped += d.forgetTerminal("minecraft:overworld", pos);
        h.assertValueEqual(dropped, 400, "terminal entries dropped when the 40 terminals broke");
        int afterTerminals = SaveSizeGameTests.record("Vault Tablet / Terminal pairings", "after the 40 terminals broke", save(d));
        h.assertValueEqual(d.forgetChannel(gone), 100, "pairs of the removed channel dropped");
        int after = SaveSizeGameTests.record("Vault Tablet / Terminal pairings", "after one channel was removed", save(d));
        h.assertTrue(afterTerminals < full / 2 && after < afterTerminals, "sizes " + full + " -> " + afterTerminals + " -> " + after);
        for (UUID id : kept) h.assertValueEqual(d.find(id).pairs.size(), 19, "a tablet keeps its other pairs");

        // reload: the terminal places come back, so a later break still finds them
        RiftTabletData back = RiftTabletData.TYPE.codecFactory().create(null).parse(NbtOps.INSTANCE, save(d)).getOrThrow();
        RiftTabletData.Tablet tb = back.terminal("minecraft:overworld", new BlockPos(99, 64, 0), UUID.randomUUID());
        back.pairOrAdd(tb, UUID.randomUUID());
        RiftTabletData again = RiftTabletData.TYPE.codecFactory().create(null).parse(NbtOps.INSTANCE, save(back)).getOrThrow();
        h.assertValueEqual(again.forgetTerminal("minecraft:overworld", new BlockPos(99, 64, 0)), 1, "a reloaded terminal entry is found by its place");
        h.succeed();
    }
}
