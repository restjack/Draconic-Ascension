package dev.restjack.draconicascension.laserdrill;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #416: the Laser Shears module. While it is on, the blocks the drill breaks that shears would cut drop as if cut with
 * shears (leaves, wool, vines, cobwebs, grass, ferns, seagrass and the like), with no list of drops of our own: the
 * block's own loot table decides, as it does for real shears.
 * <ul>
 *   <li>Which blocks count ({@link #shearable}): the ones vanilla shears' own tool rules are quick on (cobweb, leaves,
 *       wool, vines, glow lichen), plus the {@code draconicascension:laser_shearable} block tag (the vanilla blocks whose
 *       loot asks for shears but the tool rules leave out; packs add their own).</li>
 *   <li>How the loot sees shears: NeoForge's loot tables ask whether the tool can do {@link ItemAbilities#SHEARS_DIG}.
 *       The drill says yes while it breaks a shear-able block ({@link #canShear}). With the drill in the off hand the
 *       loot sees the main hand's item, so for that one block a plain Shears stands in there ({@link #standIn}).</li>
 * </ul>
 * The drops then go the usual way: Filter, Smelt, Junk Filter, the linked container, Ender Collection, Magnet, feet
 * ({@link LaserDrillDrops}). Power: a share of every block like Silk Touch ({@code [laserDrill.moduleCost] shears}).
 */
public final class LaserShears {
    private LaserShears() {}

    /** Blocks the module treats as shear-able besides the ones shears' own tool rules name (vanilla's loot-only ones). */
    public static final TagKey<Block> SHEARABLE = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "laser_shearable"));

    /** Would shears cut this block: vanilla shears' tool rules are quick on it, or it is in {@link #SHEARABLE}. */
    public static boolean shearable(BlockState state) {
        if (shears == null) shears = new ItemStack(Items.SHEARS);
        return LaserDrillMath.shearable(shears.getDestroySpeed(state), state.is(SHEARABLE));
    }

    /** A plain Shears, read only for its tool rules (made on first use: items don't exist while the mod loads). */
    private static ItemStack shears;

    /**
     * The drill's answer to "can you do {@code ability}" ({@link LaserDrillItem#canPerformAction}): yes to
     * {@link ItemAbilities#SHEARS_DIG} only while this drill breaks a block with its Shears module on and that block is
     * shear-able. Anything else, and any other time, no.
     */
    static boolean canShear(ItemInstance stack, ItemAbility ability) {
        if (ability != ItemAbilities.SHEARS_DIG) return false;
        LaserModules.Breaking b = LaserModules.breaking;
        return b != null && b.shear && stack == b.drill;
    }

    /**
     * Off hand: the loot reads the main hand's item, which is not the drill. When the drill is not in the main hand, a
     * plain stand-in goes there for that one break; {@link #restore} puts the item back. With {@code shear} (module on,
     * shear-able block) a plain Shears, else (#681) a plain drill of the same kind, so the main hand's own Fortune or
     * Silk Touch never counts (and it takes no wear either way); the drill's Silk Touch and Fortune modules count on the
     * stand-in ({@link LaserModules}). Returns what was in the main hand, or null when nothing was swapped.
     */
    static ItemStack standIn(Player p, ItemStack drill, boolean shear) {
        if (p.getMainHandItem() == drill) return null;
        ItemStack had = p.getMainHandItem();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(shear ? Items.SHEARS : drill.getItem()));
        return had;
    }

    /** Puts back the main hand's item {@link #standIn} took (nothing when it took none). */
    static void restore(Player p, ItemStack had) {
        if (had != null) p.setItemInHand(InteractionHand.MAIN_HAND, had);
    }
}
