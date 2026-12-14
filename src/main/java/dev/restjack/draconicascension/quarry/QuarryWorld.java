package dev.restjack.draconicascension.quarry;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.pedestal.PedestalTravel;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;

/**
 * The Crystal Quarry's world rules (#511): where it must wait, what it leaves alone, and the drops of a block.
 * <ul>
 *   <li><b>Waits</b> (never skips): outside the world border; inside spawn protection; in a chunk claimed by another
 *       team (FTB Chunks, the same check as the Portal Pedestal and the Weave threads); in a chunk an active Ward Crystal
 *       of someone who is not the owner, their team or an ally guards; and where another mod cancels the break (the
 *       break event, sent as the owner).</li>
 *   <li><b>Leaves alone</b> (steps over): air, liquids, blocks that can't be broken (bedrock, barriers), blocks with a
 *       block entity (chests, spawners, machines: their contents would spill), and the quarry's own blocks.</li>
 * </ul>
 */
public final class QuarryWorld {
    private QuarryWorld() {}

    /** Why the quarry waits at a block (the state it shows), or null when it may mine there. */
    public static @Nullable QuarryMath.State waitAt(ServerLevel level, BlockPos pos, @Nullable UUID owner, @Nullable FakePlayer as) {
        if (!level.getWorldBorder().isWithinBounds(pos)) return QuarryMath.State.BORDER;
        if (as != null && level.getServer().isUnderSpawnProtection(level, pos, as)) return QuarryMath.State.PROTECTED;
        if (chunkGuarded(level, pos, owner)) return QuarryMath.State.PROTECTED;
        return null;
    }

    /** A claim of another team, or an active Ward Crystal of a stranger, over this block's chunk. */
    public static boolean chunkGuarded(ServerLevel level, BlockPos pos, @Nullable UUID owner) {
        if (owner != null && PedestalTravel.blocked(level, pos, owner, true, false)) return true;
        for (WardCrystalTile w : WardIndex.at(level, pos.getX() >> 4, pos.getZ() >> 4)) {
            if (!w.active()) continue;
            if (owner == null || !TeamAccess.who(level.getServer(), w.owner(), owner).friend()) return true;
        }
        return false;
    }

    /** True when another mod (a claim or protection mod) cancels this break, sent as the owner. */
    public static boolean cancelled(ServerLevel level, BlockPos pos, BlockState state, FakePlayer as) {
        return NeoForge.EVENT_BUS.post(new BreakBlockEvent(level, pos, state, as)).isCanceled();
    }

    /** True for a block the quarry steps over: air, liquid, unbreakable, or one with a block entity. */
    public static boolean skipped(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) return true;
        if (state.getDestroySpeed(level, pos) < 0) return true;
        return state.hasBlockEntity();
    }

    /** What the block drops when the quarry mines it (as a netherite pickaxe would, no enchantments). */
    public static List<ItemStack> drops(ServerLevel level, BlockPos pos, BlockState state, FakePlayer as) {
        return Block.getDrops(state, level, pos, null, as, TOOL);
    }

    private static final ItemStack TOOL = new ItemStack(Items.NETHERITE_PICKAXE);

    /** Part 4a: what the block drops when mined with {@code tool} ({@link #tool}). */
    public static List<ItemStack> drops(ServerLevel level, BlockPos pos, BlockState state, FakePlayer as, ItemStack tool) {
        return Block.getDrops(state, level, pos, null, as, tool);
    }

    /**
     * Part 4a: the tool the loot sees with the quarry's modules: a netherite pickaxe with Silk Touch or Fortune
     * {@code fortune}, or Shears ({@code shear}: the Shears module on and a shear-able block, {@link
     * dev.restjack.draconicascension.laserdrill.LaserShears#shearable}). No module: the plain pickaxe.
     */
    public static ItemStack tool(ServerLevel level, int fortune, boolean silk, boolean shear) {
        if (fortune <= 0 && !silk && !shear) return TOOL;
        ItemStack t = new ItemStack(shear ? Items.SHEARS : Items.NETHERITE_PICKAXE);
        var lookup = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        if (silk) lookup.get(Enchantments.SILK_TOUCH).ifPresent(h -> EnchantmentHelper.updateEnchantments(t, m -> m.upgrade(h, 1)));
        else if (fortune > 0) lookup.get(Enchantments.FORTUNE).ifPresent(h -> EnchantmentHelper.updateEnchantments(t, m -> m.upgrade(h, fortune)));
        return t;
    }

    /** The owner's stand-in for events and spawn protection (a fake player with the owner's id). */
    public static FakePlayer as(ServerLevel level, @Nullable UUID owner, String name) {
        UUID id = owner != null ? owner : NOBODY;
        String n = name == null || name.isBlank() ? "[DA Quarry]" : name;
        return FakePlayerFactory.get(level, new GameProfile(id, n.length() > 16 ? n.substring(0, 16) : n));
    }

    private static final UUID NOBODY = UUID.fromString("3d9a8c3e-5b1f-4f61-9a2c-511000000000");
}
