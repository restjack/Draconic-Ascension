package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.companion.CrystalCompanion;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.jetbrains.annotations.NotNull;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * #671: the companion itself in its screen: the real model through its own renderer (so its tier, crystal colour,
 * glow, collar and pose are what the world shows), on a rune ring with a few crystals drifting up, both in the
 * crystals' colour. It turns slowly; a drag turns it by hand (it goes back to turning a few seconds after). With the
 * client's Distortion Effects at 0 it stands still and nothing drifts.
 * <p>
 * The screen export has no world, so it draws the ring and crystals alone.
 */
final class CompanionPreview extends GuiElement<CompanionPreview> implements BackgroundRender {
    /** Degrees a second while it turns by itself. */
    static final float SPIN = 18F;
    /** After a drag it waits this long before turning again. */
    static final long REST_MS = 3000;
    /** Drifting crystals. */
    static final int SPARKS = 7;

    private final CompanionView view;
    private float yaw = 0F;
    private long lastFrame = -1, draggedAt = -1;
    private boolean dragging;
    private double dragX;

    CompanionPreview(@NotNull GuiParent<?> parent, CompanionView view) {
        super(parent);
        this.view = view;
        setTooltip(() -> List.of(view.tk.translate("preview"), view.tk.translate("preview.info").withStyle(ChatFormatting.GRAY)));
    }

    /** Distortion Effects at 0 (the client's reduced-movement choice): a still preview, no drift, a still health bar. */
    static boolean calm() {
        var mc = Minecraft.getInstance();
        return mc.options != null && mc.options.screenEffectScale().get() <= 0.0;
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (!isMouseOver() || button != 0) return super.mouseClicked(x, y, button);
        dragging = true;
        dragX = x;
        return true;
    }

    @Override
    public void mouseMoved(double x, double y) {
        if (dragging) {
            yaw += (float) (x - dragX) * 2F;
            dragX = x;
            draggedAt = ScreenClock.millis();
        }
        super.mouseMoved(x, y);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        if (dragging) {
            dragging = false;
            draggedAt = ScreenClock.millis();
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override
    public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
        double x = xMin(), y = yMin(), w = xSize(), h = ySize();
        FlatButton.card(r, x, y, w, h);
        long now = ScreenClock.millis();
        boolean calm = calm();
        if (lastFrame >= 0 && !calm && !dragging && (draggedAt < 0 || now - draggedAt > REST_MS))
            yaw += SPIN * Math.min(0.25F, (now - lastFrame) / 1000F);
        lastFrame = now;
        int rgb = view.accent();
        float t = calm ? 0F : now / 1000F;

        // the rune ring: an ellipse of dashes on the floor, turning the other way
        double cx = x + w / 2, cy = y + h - 22;
        double rx = w / 2 - 10, ry = 7;
        int dashes = 28;
        for (int k = 0; k < dashes; k++) {
            double a = k * Math.PI * 2 / dashes - t * 0.5;
            double px = cx + Math.cos(a) * rx, py = cy + Math.sin(a) * ry;
            boolean front = Math.sin(a) > 0;
            int alpha = front ? 0xC0 : 0x60;
            double len = k % 4 == 0 ? 3 : 1.5;
            r.rect(px - len / 2, py - 0.5, len, 1, alpha << 24 | rgb);
        }
        r.rect(cx - rx * 0.55, cy - 0.5, rx * 1.1, 1, 0x40 << 24 | rgb);

        // crystals drifting up from the ring
        for (int k = 0; k < SPARKS; k++) {
            double phase = ((t * 0.35 + k * 0.618) % 1.0 + 1.0) % 1.0;
            double a = k * 2.399;
            double px = cx + Math.cos(a) * rx * 0.8;
            double py = cy - phase * (h - 34);
            int alpha = (int) (0xD0 * Math.sin(phase * Math.PI));
            if (alpha <= 8) continue;
            r.rect(px, py - 1, 1, 3, alpha << 24 | rgb);
            r.rect(px - 1, py, 3, 1, alpha << 24 | rgb);
        }

        CrystalCompanion c = view.companion();
        if (c != null) drawModel(r, c, (int) x + 2, (int) y + 2, (int) (x + w) - 2, (int) (y + h) - 4, partialTicks);

        // the hint, until it has been turned once
        if (draggedAt < 0 && isMouseOver())
            r.drawString(view.tk.translate("preview.drag"), x + 4, y + 3, dev.restjack.draconicascension.ui.ListColours.dim(), false);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private void drawModel(GuiRender r, CrystalCompanion c, int x0, int y0, int x1, int y1, float partialTicks) {
        var dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        EntityRenderer renderer = dispatcher.getRenderer(c);
        if (renderer == null) return;
        EntityRenderState state = renderer.createRenderState(c, partialTicks);
        state.shadowPieces.clear();
        state.outlineColor = 0;
        state.nameTag = null;
        if (state instanceof dev.restjack.draconicascension.companion.client.CompanionRenderState cs) cs.area = null;
        if (state instanceof LivingEntityRenderState ls) {
            ls.bodyRot = 180F + yaw;
            ls.yRot = 0F;
            ls.xRot = 0F;
            ls.boundingBoxWidth = ls.boundingBoxWidth / ls.scale;
            ls.boundingBoxHeight = ls.boundingBoxHeight / ls.scale;
            ls.scale = 1F;
        }
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf tilt = new Quaternionf().rotateX(-14F * (float) (Math.PI / 180.0));
        rotation.mul(tilt);
        float size = Math.min(x1 - x0, (y1 - y0) * 1.1F) / Math.max(0.6F, Math.max(state.boundingBoxWidth, state.boundingBoxHeight) * 1.6F);
        Vector3f translation = new Vector3f(0F, state.boundingBoxHeight / 2F + 0.05F, 0F);
        r.flush();
        r.guiGraphicsWrapper().entity(state, size, translation, rotation, tilt, x0, y0, x1, y1);
        r.flush();
    }
}
