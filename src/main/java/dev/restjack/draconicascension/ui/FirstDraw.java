package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;

import java.util.List;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.dynamic;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.HEIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.LEFT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.TOP;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.WIDTH;

/**
 * #408 (from #405's module guide, #410): runs a job on a Brandon's Core window's first draw. Brandon's Core queues the
 * elements a screen builds until that draw, so at {@code ScreenEvent.Init.Post} the window's parts can't be seen yet.
 * Add one of these to the window's root at the init event; when the window first draws, the queued parts are in place,
 * and it runs the job once and takes itself out (what the job adds shows from the next frame).
 * <p>
 * Its box is 1 x 1 at the window's top left corner, kept on the screen ({@link FirstDrawSpot}): Brandon's Core skips
 * drawing a child whose box misses the screen, and a 0 x 0 box always misses (the #410 bug). The client only; used by
 * {@code DrillModuleGuide} (#405) and {@code DrillConfigHint} (#395).
 */
public final class FirstDraw extends GuiElement<FirstDraw> implements BackgroundRender {
    private final Object owner;
    private final Runnable job;
    private boolean done;

    /** A hook on {@code parent} (the window's root) that runs {@code job} on the first draw; {@code owner} for {@link #removeAll}. */
    public FirstDraw(GuiElement<?> parent, Object owner, Runnable job) {
        super(parent);
        this.owner = owner;
        this.job = job;
        constrain(LEFT, dynamic(() -> FirstDrawSpot.at(parent.xMin(), scaledScreenWidth())))
                .constrain(TOP, dynamic(() -> FirstDrawSpot.at(parent.yMin(), scaledScreenHeight())))
                .constrain(WIDTH, literal(FirstDrawSpot.SIZE)).constrain(HEIGHT, literal(FirstDrawSpot.SIZE));
    }

    /** True for a hook made by {@code owner}. */
    public boolean ownedBy(Object owner) {
        return this.owner == owner;
    }

    /** Takes out the hooks {@code owner} added to {@code parent} that have not run yet (an earlier init, before a resize). */
    public static void removeAll(GuiElement<?> parent, Object owner) {
        for (GuiElement<?> c : List.copyOf(parent.getChildren())) if (c instanceof FirstDraw f && f.ownedBy(owner)) parent.removeChild(c);
    }

    @Override
    public double getBackgroundDepth() {
        return 0;
    }

    @Override
    public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
        if (done) return;
        done = true;
        getParent().removeChild(this);
        job.run();
    }
}
