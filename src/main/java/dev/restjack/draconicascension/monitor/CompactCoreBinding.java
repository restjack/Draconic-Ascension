package dev.restjack.draconicascension.monitor;

import com.brandon3055.brandonscore.lib.ChatHelper;
import com.brandon3055.draconicevolution.api.energy.ICrystalBinder;
import com.brandon3055.draconicevolution.blocks.energynet.tileentity.TileCrystalBase;
import com.brandon3055.draconicevolution.init.ItemData;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * #107: a Monitor can watch a Compact Energy Core. Shift-right-click the core with a Crystal Binder to save it, then
 * right-click a Monitor (the same steps as for an Energy Core; Draconic's binder only saves its own cores). Runs before
 * Draconic's binder handler.
 * <p>
 * #15: the same for a Draconic Reactor: Shift-right-click its core, a stabilizer or an injector (the core is saved).
 */
public final class CompactCoreBinding {
    private CompactCoreBinding() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, CompactCoreBinding::onClick);
    }

    private static void onClick(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getEntity().isShiftKeyDown() || !(e.getItemStack().getItem() instanceof ICrystalBinder)) return;
        BlockEntity be = e.getLevel().getBlockEntity(e.getPos());
        BlockPos save;
        String said;
        if (be instanceof CompactCoreTile) {
            save = e.getPos().immutable();
            said = "msg.draconicascension.core_monitor.compact_saved";
        } else {
            save = DeReactorSource.coreOf(be); // #15: a reactor core, or a stabilizer / injector bound to one
            said = "msg.draconicascension.core_monitor.reactor_saved";
            if (save == null) return;
        }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.getItemStack().set(ItemData.BINDER_POS, GlobalPos.of(e.getLevel().dimension(), save));
        if (e.getLevel().isClientSide()) {
            e.getEntity().swing(e.getHand());
            return;
        }
        ChatHelper.sendIndexed(e.getEntity(), Component.translatable(said).withStyle(ChatFormatting.GREEN), TileCrystalBase.MSG_ID);
    }
}
