package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Draws a 16 px item icon in a screen (#382 follow-up, job 382c). A few vanilla items (the compass, the recovery
 * compass, the clock) pick their picture from the live world and player: the needle reads the level's game time. The
 * dev screen export draws screens with stand-in levels that have no level data, so drawing those items there crashes
 * ({@code CompassAngleState}). While an export runs ({@link ScreenExport#running()}) this draws such an item as one
 * fixed frame of its item texture instead. In play it always draws the real item, so the look in game does not change.
 * <p>
 * Use {@link #draw} instead of {@code GuiRender.renderItem} for any icon that may be one of these items.
 */
public final class LiveItemIcon {
    private LiveItemIcon() {}

    /**
     * The items atlas by its texture id ({@code minecraft:textures/atlas/items.png}), the key BC's
     * {@code Material.fromAtlas} looks up in the client's {@code AtlasManager}. Not the atlas definition id
     * ({@code minecraft:items}, the data-gen constant): with that the lookup throws "Invalid atlas texture id" (job 382d).
     * A method, not a field, so plain tests can load this class without Minecraft's client classes.
     */
    public static Identifier atlas() {
        return TextureAtlas.LOCATION_ITEMS;
    }

    /** Draws {@code stack} at (x, y); during the screen export a live-world item is a fixed frame of its texture. */
    public static void draw(GuiRender r, ItemStack stack, double x, double y) {
        if (stack == null || stack.isEmpty()) return;
        String frame = ScreenExport.running() ? frame(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()) : null;
        if (frame != null) r.texRect(Material.fromAtlas(atlas(), frame), x, y, 16, 16);
        else r.renderItem(stack, x, y);
    }

    /**
     * The fixed frame (a sprite of the items atlas) for an item whose picture follows the live world, or null for any
     * other item. Plain Java, so tests can check it.
     */
    public static @Nullable String frame(String itemId) {
        return switch (itemId) {
            case "minecraft:recovery_compass" -> "minecraft:item/recovery_compass_16";
            case "minecraft:compass" -> "minecraft:item/compass_16";
            case "minecraft:clock" -> "minecraft:item/clock_00";
            default -> null;
        };
    }
}
