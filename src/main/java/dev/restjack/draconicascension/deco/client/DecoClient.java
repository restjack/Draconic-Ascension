package dev.restjack.draconicascension.deco.client;

import dev.restjack.draconicascension.deco.Deco;
import dev.restjack.draconicascension.deco.DecoCrystal;
import dev.restjack.draconicascension.deco.DecoCrystalNet;
import dev.restjack.draconicascension.deco.LightShapeNet;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import net.minecraft.resources.Identifier;
import dev.restjack.draconicascension.deco.GlyphRules;
import dev.restjack.draconicascension.deco.GlyphTileBlock;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.List;
import java.util.Set;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Client half of the decorative blocks: the trophy pedestal's item renderer, the crystal light shape picker and the
 * inside corners of joined blocks ({@link InnerCornerModel}, #221) and the energy trim corners ({@link TrimCornerModel}, #295);
 * the Decorative Crystal's picker (#224) and its look: block renderer, item renderer and the Chaos style's model (#361),
 * the Still look's static mesh in the chunk mesh and its far draw for Animated crystals (#365);
 * the Glyph Tile's glow brightness (#356) and its rune square slices ({@link GlyphSquareModel}, #363).
 */
public final class DecoClient {
    private DecoClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Deco.PEDESTAL_TILE.get(), TrophyPedestalRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(Deco.CRYSTAL_TILE.get(), DecoCrystalRenderer::new)); // #224, #361
        modBus.addListener((RegisterSpecialModelRendererEvent e) -> e.register(Identifier.fromNamespaceAndPath(MODID, DecoCrystal.ID), DecoCrystalItemRenderer.Unbaked.MAP_CODEC)); // #361
        modBus.addListener(DecoLooks::registerModels); // #361: the Chaos style's prism and tip
        modBus.addListener(DecoStaticMeshes::onModifyBakingResult); // #365: Still crystals in the chunk mesh
        modBus.addListener(DecoStaticMeshes::onBakingCompleted);
        NeoForge.EVENT_BUS.addListener(DecoFarDraw::onAfterOpaqueBlocks); // #365: far Animated crystals from GPU buffers
        NeoForge.EVENT_BUS.addListener(DecoFarDraw::onAfterTranslucentBlocks);
        NeoForge.EVENT_BUS.addListener(DecoFarDraw::onAfterLevel);
        modBus.addListener(InnerCornerModel::registerModels);
        modBus.addListener(InnerCornerModel::wrapModels);
        modBus.addListener(TrimCornerModel::registerModels); // #295
        modBus.addListener(TrimCornerModel::wrapModels);
        modBus.addListener(GlyphSquareModel::wrapModels); // #363: the rune square's slices
        modBus.addListener((RegisterColorHandlersEvent.BlockTintSources e) -> e.register(List.of(GLYPH_GLOW), // #356
                Deco.GLYPHS.stream().map(h -> (Block) h.get()).toArray(Block[]::new)));
        LightShapeNet.opener = (hand, pos, current, mode) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null) return;
            ItemStack icon = hand != null ? mc.player.getItemInHand(hand).copyWithCount(1)
                    : new ItemStack(mc.level.getBlockState(pos).getBlock().asItem());
            mc.setScreen(new LightShapeScreen(icon, hand, pos, current, mode));
        };
        DecoCrystalNet.opener = (hand, pos, current) -> { // #224
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            ItemStack icon = hand != null ? mc.player.getItemInHand(hand).copyWithCount(1) : new ItemStack(Deco.CRYSTAL.get());
            mc.setScreen(new DecoCrystalScreen(icon, hand, pos, current));
        };
    }

    /**
     * #356: the Glyph Tile's glow overlay (tint index 0) is a grey that follows the glow level: dim at signal 1, the
     * texture's full colours at 15. Only the client works it out, when the section is built; the pulse is the texture's.
     */
    static final BlockTintSource GLYPH_GLOW = new BlockTintSource() {
        @Override
        public int color(BlockState state) {
            return GlyphRules.glowTint(GlyphTileBlock.lightOf(state));
        }

        @Override
        public Set<Property<?>> relevantProperties() {
            return Set.of(GlyphTileBlock.POWER, GlyphTileBlock.PRESSED);
        }
    };
}
