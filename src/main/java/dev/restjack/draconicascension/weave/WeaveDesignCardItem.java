package dev.restjack.draconicascension.weave;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.KeyHints;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * #318: the Weave Design Card, one Weave design to hand to a team mate. A blank card has no data; a written one has the
 * {@link Weave#DESIGN} component (the same as the Crystal Binder's design: a design tag plus its name,
 * {@link WeaveDesignCard#NAME}). Sneak + right-click a Weave I/O or Tap copies its design onto the card; Paste in a
 * crystal's Settings uses a card held in either hand first ({@link Weave#designSource}). Sneak + right-click the air
 * wipes it. Copies are crafted (written card + blank cards, {@link WeaveDesignCopyRecipe}).
 */
public class WeaveDesignCardItem extends Item {
    public WeaveDesignCardItem(Properties properties) {
        super(properties);
    }

    /** A CompoundTag as {@link WeaveDesignCard.Data}. */
    public record Nbt(CompoundTag t) implements WeaveDesignCard.Data {
        @Override public boolean has(String key) { return t.contains(key); }
        @Override public String str(String key, String def) { return t.getStringOr(key, def); }
        @Override public int num(String key, int def) { return t.getIntOr(key, def); }
        @Override public void putStr(String key, String value) { t.putString(key, value); }
        @Override public void remove(String key) { t.remove(key); }
        @Override public Nbt copy() { return new Nbt(t.copy()); }
    }

    public static boolean isCard(ItemStack s) {
        return s.getItem() instanceof WeaveDesignCardItem;
    }

    public static boolean written(ItemStack s) {
        return isCard(s) && s.has(Weave.DESIGN.get());
    }

    /** The design on a card (name included), or null when blank. */
    static @Nullable CompoundTag design(ItemStack card) {
        CustomData d = card.get(Weave.DESIGN.get());
        return d == null ? null : d.copyTag();
    }

    /**
     * Writes {@code data} (a design with its name, {@link WeaveDesignCard#toCard}) onto {@code stack}. A stack of several
     * cards gives one written card to the player (dropped when the inventory is full); the rest stay as they were.
     */
    static void write(Player p, ItemStack stack, CompoundTag data) {
        ItemStack one = stack.getCount() > 1 ? stack.split(1) : stack;
        one.set(Weave.DESIGN.get(), CustomData.of(data));
        if (one != stack && !p.getInventory().add(one)) p.drop(one, false);
    }

    /** #318: the first blank card the player carries (hands first), else a written card in a hand, else empty. */
    static ItemStack cardToWrite(Player p) {
        for (ItemStack s : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) if (isCard(s) && !written(s)) return s;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (isCard(inv.getItem(i)) && !written(inv.getItem(i))) return inv.getItem(i);
        for (ItemStack s : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) if (isCard(s)) return s;
        return ItemStack.EMPTY;
    }

    /** #318: the written card to read (hands first, then the inventory), else empty. */
    static ItemStack cardToRead(Player p) {
        for (ItemStack s : new ItemStack[]{p.getMainHandItem(), p.getOffhandItem()}) if (written(s)) return s;
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (written(inv.getItem(i))) return inv.getItem(i);
        return ItemStack.EMPTY;
    }

    /** The name a card shows: its own, else the network's, else the block's. */
    static Component shownName(CompoundTag d) {
        String n = WeaveDesignCard.shownName(new Nbt(d));
        return n.isEmpty() ? Component.translatable(d.getStringOr("b", "")) : Component.literal(n);
    }

    /**
     * Sneak + right-click a Weave I/O or Tap: copy its design onto the card. (A plain right-click opens the crystal's
     * screen, where Paste uses this card.)
     */
    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null || !player.isSecondaryUseActive() || !(ctx.getLevel().getBlockEntity(ctx.getClickedPos()) instanceof WeaveTile t))
            return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (!Weave.CLICK_GUARD.firstClick(sp.getUUID(), ctx.getClickedPos().asLong(), ctx.getLevel().getGameTime())) return InteractionResult.SUCCESS;
        CompoundTag d = t.designs.copyDesign(sp);
        if (d == null) {
            Feedback.bar(sp, Feedback.Kind.NOTICE, "msg.draconicascension.weave.design." + (t.io() ? "hidden" : "relay"));
            return InteractionResult.FAIL;
        }
        write(sp, ctx.getItemInHand(), d);
        Feedback.bar(sp, Feedback.Kind.DONE, "msg.draconicascension.weave.card.written", shownName(d), d.getIntOr("ns", 0), d.getIntOr("nt", 0));
        return InteractionResult.SUCCESS;
    }

    /** Sneak + right-click the air with a written card: wipe it. */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!player.isSecondaryUseActive() || !written(stack)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) {
            if (stack.getCount() > 1) {
                ItemStack one = stack.split(1);
                one.remove(Weave.DESIGN.get());
                if (!sp.getInventory().add(one)) sp.drop(one, false);
            } else stack.remove(Weave.DESIGN.get());
            Feedback.bar(sp, Feedback.Kind.ROW, "msg.draconicascension.weave.card.wiped");
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        // a written card's design line (name, sides, threads) comes from WeaveClient's tooltip, as on the Binder
        tips.add(Component.translatable(written(stack) ? "tooltip.draconicascension.weave_design_card.written"
                : "tooltip.draconicascension.weave_design_card").withStyle(ChatFormatting.GRAY));
        KeyHints.of().sneakRightClick("tooltip.draconicascension.weave_design_card.use")
                .lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
        tips.into(tip);
    }
}
