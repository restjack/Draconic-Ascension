package dev.restjack.draconicascension.ui;

import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/**
 * The game's language with DA's energy unit filled in (#301). DA's lang values write the unit as a token ("%s {E/t}",
 * {@link EnergyUnit}); this wraps the loaded language so every DA value comes out with one unit (RF or OP). So it works
 * for every way text is shown: screens, tooltips, Jade, JEI's info pages and chat lines the server sent as translatable
 * text (filled in on the player's own game). Only keys of DA's own namespace change; Draconic Evolution's and other
 * mods' text passes through as it is.
 * <p>
 * The client wraps with the player's choice ({@code client.EnergyLanguage}); a dedicated server wraps with the default,
 * only for text it turns into a string itself (its console). Common code: no client classes.
 */
public final class UnitLanguage extends Language {
    private final Language base;
    private final EnergyUnit unit;

    private UnitLanguage(Language base, EnergyUnit unit) {
        this.base = base;
        this.unit = unit;
    }

    /**
     * Makes the game's language fill in {@code unit}: wraps the current language (or re-wraps it when the unit
     * changed). A new wrapper also makes Minecraft's per-language text caches start over. Returns the wrapper, or null
     * when the current one already has this unit.
     */
    public static @Nullable Language apply(EnergyUnit unit) {
        Language now = Language.getInstance();
        if (now instanceof UnitLanguage u) {
            if (u.unit == unit) return null;
            now = u.base;
        }
        UnitLanguage wrapped = new UnitLanguage(now, unit);
        Language.inject(wrapped);
        return wrapped;
    }

    @Override
    public String getOrDefault(String key, String fallback) {
        return unit.expand(key, base.getOrDefault(key, fallback));
    }

    @Override
    public boolean has(String key) {
        return base.has(key);
    }

    @Override
    public boolean isDefaultRightToLeft() {
        return base.isDefaultRightToLeft();
    }

    @Override
    public FormattedCharSequence getVisualOrder(FormattedText text) {
        return base.getVisualOrder(text);
    }

    @Override
    public List<FormattedCharSequence> getVisualOrder(List<FormattedText> lines) {
        return base.getVisualOrder(lines);
    }

    @Override
    public Map<String, String> getLanguageData() {
        return base.getLanguageData();
    }

    @Override
    public @Nullable Component getComponent(String key) {
        return base.getComponent(key);
    }
}
