package dev.restjack.draconicascension.deco.client;

import dev.restjack.draconicascension.deco.Deco;
import dev.restjack.draconicascension.deco.DecoCrystal;
import dev.restjack.draconicascension.deco.DecoCrystalBlock;
import dev.restjack.draconicascension.deco.LightShapes;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Dev screen export (see {@link ScreenExport}): the crystal light shape picker, the example screen of the shared
 * parts package (#144), for the first light colour with the cube picked; and the Decorative Crystal picker (#361: nine
 * styles, the Look button), Rift style, Drake, Animated. Not Brandon's Core screens, so the shots are the whole window,
 * not cropped.
 */
public final class LightShots {
    private LightShots() {}

    public static List<Shot> shots() {
        return List.of(new Shot("light_shape", () -> new LightShapeScreen(new ItemStack(Deco.LIGHTS.getFirst().get()), null,
                        BlockPos.ZERO, LightShapes.DEFAULT, dev.restjack.draconicascension.deco.LightMode.WITHOUT_SIGNAL), s -> {}),
                new Shot("deco_crystal", () -> new DecoCrystalScreen(new ItemStack(Deco.CRYSTAL.get()), null, BlockPos.ZERO,
                        Deco.CRYSTAL.get().defaultBlockState().setValue(DecoCrystalBlock.MOTION, DecoCrystal.Motion.SPIN)), s -> {}));
    }
}
