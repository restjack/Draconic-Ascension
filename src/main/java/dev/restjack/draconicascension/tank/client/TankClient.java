package dev.restjack.draconicascension.tank.client;

import dev.restjack.draconicascension.tank.Tanks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client half of the Rift Tank (#11): its screen, the fluid renderer and the breaking particles (#30). */
public final class TankClient {
    private TankClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterMenuScreensEvent e) -> e.register(Tanks.MENU.get(), TankScreen.Screen::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Tanks.TILE.get(), TankRenderer::new));
        modBus.addListener((RegisterClientExtensionsEvent e) -> {
            for (int t = 0; t < 4; t++) e.registerBlock(BREAKING, Tanks.block(t));
        });
    }

    /** #30: the colour of the top fluid band of each tank drawn lately, by position (the renderer keeps it). */
    static final Map<BlockPos, Integer> COLOUR = new ConcurrentHashMap<>();

    /** #30: a broken tank sprays dust in its fluid's colour, with the usual block bits. */
    private static final IClientBlockExtensions BREAKING = new IClientBlockExtensions() {
        @Override
        public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos, ParticleEngine manager) {
            Integer c = COLOUR.remove(pos);
            if (c == null) return false;
            DustParticleOptions dust = new DustParticleOptions(c & 0xFFFFFF, 1.2F);
            var r = level.getRandom();
            for (int i = 0; i < 24; i++)
                level.addParticle(dust, pos.getX() + 0.2 + r.nextDouble() * 0.6, pos.getY() + 0.2 + r.nextDouble() * 0.6,
                        pos.getZ() + 0.2 + r.nextDouble() * 0.6, 0, 0, 0);
            return false;
        }
    };
}
