package dev.restjack.draconicascension.monitor;

import com.brandon3055.brandonscore.lib.ChatHelper;
import com.brandon3055.draconicevolution.api.energy.ICrystalBinder;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.init.ItemData;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * #107: a Monitor can watch a Compact Energy Core. Shift-right-click the core with a Crystal Binder to save it, then
 * right-click a Monitor (the same steps as for an Energy Core; Draconic's binder only saves its own cores). Runs before
 * Draconic's binder handler.
 */
public final class CompactCoreBinding {
    private CompactCoreBinding() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, CompactCoreBinding::onClick);
    }

    private static void onClick(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getEntity().isShiftKeyDown() || !(e.getItemStack().getItem() instanceof ICrystalBinder)) return;
        if (!(e.getLevel().getBlockEntity(e.getPos()) instanceof CompactCoreTile)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.getItemStack().set(ItemData.BINDER_POS, GlobalPos.of(e.getLevel().dimension(), e.getPos().immutable()));
        if (e.getLevel().isClientSide()) {
            e.getEntity().swing(e.getHand());
            return;
        }
        ChatHelper.sendIndexed(e.getEntity(), Component.translatable("msg.draconicascension.core_monitor.compact_saved").withStyle(ChatFormatting.GREEN), TileCrystalBase.MSG_ID);
    }
}
