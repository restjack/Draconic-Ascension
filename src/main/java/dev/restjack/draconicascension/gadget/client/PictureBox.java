package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.UiSounds;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.picture.PictureConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

import static dev.restjack.draconicascension.gadget.client.PointText.ji;
import static dev.restjack.draconicascension.gadget.client.PointText.js;

/**
 * Job 08: the 72x48 picture box of the pedestal's and the tablet's Points pages. The point's picture (cropped to fill,
 * tinted for night) with its age bottom-left and an amber badge top-right ("old", "moved", or ⟳ while Refresh is on);
 * the point's 32 px icon while there is none. An optional click (the tablet's Refresh). The tooltip says how old the
 * picture is and when the next one is taken.
 */
final class PictureBox extends GuiElement<PictureBox> implements BackgroundRender {
    private static final String K = "screen.draconicascension.picture.";
    private final Supplier<String> owner;
    private final Supplier<JsonObject> point;
    private final Function<JsonObject, ItemStack> icon;
    @Nullable private final Runnable click;

    PictureBox(GuiElement<?> parent, Supplier<String> owner, Supplier<JsonObject> point, Function<JsonObject, ItemStack> icon, @Nullable Runnable click) {
        super(parent);
        this.owner = owner;
        this.point = point;
        this.icon = icon;
        this.click = click;
        setTooltip(this::tip);
        setTooltipDelay(5);
    }

    static MutableComponent tr(String key, Object... args) {
        return Component.translatable(K + key, args);
    }

    @Nullable
    private PointPicture.Pic pic(JsonObject p) {
        return p == null ? null : PointPicture.get(owner.get(), js(p, "id"));
    }

    static boolean moved(JsonObject p) {
        return PointPicture.moved(js(p, "id"), js(p, "d"), ji(p, "px"), ji(p, "py"), ji(p, "pz"));
    }

    @Override
    public void renderBackground(GuiRender r, double mx, double my, float pt) {
        JsonObject p = point.get();
        if (p == null) return;
        PointPicture.Pic pic = pic(p);
        String id = js(p, "id");
        if (pic == null) {
            r.renderItem(icon.apply(p), xMin() + (xSize() - 32) / 2, yMin() + (ySize() - 32) / 2, 32);
            if (PointPicture.taking(id)) r.drawString("…", xMin() + 3, yMax() - 10, 0xFFFFD040, true);
            return;
        }
        PointPicture.draw(r, pic, xMin() + 1, yMin() + 1, xSize() - 2, ySize() - 2);
        r.drawString(PointPicture.age(pic), xMin() + 3, yMax() - 10, 0xFFE0E0E0, true);
        String badge = PointPicture.refreshing(id) ? "⟳" : moved(p) ? tr("badge.moved").getString() : pic.old() ? tr("badge.old").getString() : "";
        if (!badge.isEmpty()) r.drawString(badge, xMax() - 3 - r.font().width(badge), yMin() + 3, 0xFFFFB030, true);
    }

    private List<Component> tip() {
        List<Component> tip = new ArrayList<>();
        tip.add(tr("title"));
        JsonObject p = point.get();
        if (!PictureConfig.enabled()) tip.add(tr("off.config").withStyle(ChatFormatting.GRAY));
        else if (!PointPicture.shown(owner.get())) tip.add(tr("off.here").withStyle(ChatFormatting.GRAY));
        else if (p == null) tip.add(tr("pick").withStyle(ChatFormatting.GRAY));
        else {
            String id = js(p, "id");
            PointPicture.Pic pic = pic(p);
            if (pic == null) tip.add(tr("none").withStyle(ChatFormatting.GRAY));
            else {
                tip.add(tr("taken", PointPicture.age(pic)).withStyle(GadgetView.value()));
                if (moved(p)) tip.add(tr("badge.moved.info").withStyle(ChatFormatting.GOLD));
                else if (pic.old()) tip.add(tr("badge.old.info", PictureConfig.staleDays()).withStyle(ChatFormatting.GOLD));
            }
            if (PointPicture.refreshing(id)) tip.add(tr("refresh.on").withStyle(ChatFormatting.YELLOW));
        }
        tip.add(tr("info").withStyle(ChatFormatting.GRAY));
        if (click != null) tip.add(tr("click").withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (click == null || !isMouseOver() || button != 0) return false;
        UiSounds.Client.click();
        click.run();
        return true;
    }

    /**
     * Refresh on / off for a point, with the status message. Shared by the pedestal's Refresh button and the tablet's
     * picture box click.
     */
    static void refresh(GadgetView v, String owner, @Nullable JsonObject p) {
        if (p == null) {
            v.say(tr("msg.pick"));
            return;
        }
        if (!PictureConfig.enabled()) {
            v.say(tr("msg.off.config").withStyle(GadgetView.good(false)));
            return;
        }
        if (!PointPicture.shown(owner)) {
            v.say(tr("msg.off.here").withStyle(GadgetView.good(false)));
            return;
        }
        String id = js(p, "id");
        boolean on = !PointPicture.refreshing(id);
        if (!PointPicture.setRefresh(id, on)) {
            v.say(tr("msg.not_ready").withStyle(GadgetView.good(false)));
            return;
        }
        v.say(on ? tr("msg.refresh.on", js(p, "n")) : tr("msg.refresh.off", js(p, "n")));
    }
}
