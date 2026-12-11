package dev.restjack.draconicascension.deco;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #298: the parts the crystal deco openings share: the Crystal Doors now, the Crystal Trapdoors later.
 * <p>
 * {@link #BLOCK_SET} says "not by hand", like iron: vanilla reads that flag to let villagers open a door and zombies
 * break it, so they leave these alone. The blocks open by hand themselves through {@link #openByHand}. Sounds: the iron
 * door and trapdoor open / close (docs/ui/SOUNDS.md); place, break and step are the deco stone's deepslate bricks.
 */
public final class CrystalOpenings {
    private CrystalOpenings() {}

    public static final BlockSetType BLOCK_SET = BlockSetType.register(new BlockSetType(MODID + ":crystal",
            false, false, false, BlockSetType.PressurePlateSensitivity.EVERYTHING, SoundType.DEEPSLATE_BRICKS,
            SoundEvents.IRON_DOOR_CLOSE, SoundEvents.IRON_DOOR_OPEN, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundEvents.IRON_TRAPDOOR_OPEN,
            SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF, SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
            SoundEvents.STONE_BUTTON_CLICK_OFF, SoundEvents.STONE_BUTTON_CLICK_ON));

    /** Block properties of a crystal opening: deco stone strength, no occlusion, broken (not pushed) by pistons. */
    public static BlockBehaviour.Properties props() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).strength(2F, 6F).noOcclusion()
                .pushReaction(PushReaction.DESTROY);
    }

    /**
     * Opened or closed by a player's hand: flips {@code open}, plays {@code openSound} / {@code closeSound} like vanilla
     * (pitch 0.9 to 1) and sends the open / close game event. A door's other half follows through the door's own update.
     */
    public static InteractionResult openByHand(BlockState state, Level level, BlockPos pos, Player player, BooleanProperty open,
            SoundEvent openSound, SoundEvent closeSound) {
        BlockState now = state.cycle(open);
        level.setBlock(pos, now, Block.UPDATE_CLIENTS | Block.UPDATE_IMMEDIATE);
        boolean isOpen = now.getValue(open);
        level.playSound(player, pos, isOpen ? openSound : closeSound, SoundSource.BLOCKS, 1.0F, level.getRandom().nextFloat() * 0.1F + 0.9F);
        level.gameEvent(player, isOpen ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos);
        return InteractionResult.SUCCESS;
    }
}
