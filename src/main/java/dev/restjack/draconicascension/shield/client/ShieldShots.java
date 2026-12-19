package dev.restjack.draconicascension.shield.client;

import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.shield.ShieldEnergy;
import dev.restjack.draconicascension.shield.ShieldGauntlets;
import dev.restjack.draconicascension.shield.ShieldMath;
import dev.restjack.draconicascension.shield.ShieldOptions;
import dev.restjack.draconicascension.shield.ShieldRules;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * #506: screen export shots (dev only, see {@link ScreenExport}) of the Shield Gauntlet's settings screen
 * ({@link ShieldScreen}), with the default config's numbers. Nothing is sent; there is no player.
 */
public final class ShieldShots {
    private ShieldShots() {}

    public static List<ScreenExport.Shot> shots() {
        return List.of(
                new ScreenExport.Shot("shield_settings", () -> ShieldScreen.forExport(worn(ShieldMath.DRACONIC, ShieldOptions.DEFAULT, false,
                        ShieldRules.Friends.BOTH)), s -> {}),
                new ScreenExport.Shot("shield_settings_custom", () -> ShieldScreen.forExport(worn(ShieldMath.CHAOTIC,
                        new ShieldOptions(true, 5, false, false, ShieldMath.DomeLook.FAINT.ordinal(), false), true, ShieldRules.Friends.PETS)), s -> {}),
                // #602: the Drake one, all defaults: size up to 2, reflect greyed (Draconic and Chaotic only)
                new ScreenExport.Shot("shield_settings_drake", () -> ShieldScreen.forExport(worn(ShieldMath.DRAKE, ShieldOptions.DEFAULT, false,
                        ShieldRules.Friends.BOTH)), s -> {}));
    }

    /** A worn gauntlet of {@code tier}, three quarters charged, on standby, with these settings. */
    private static ItemStack worn(int tier, ShieldOptions o, boolean reflect, int friends) {
        ItemStack s = new ItemStack(ShieldGauntlets.ITEM_LIST.get(tier).get());
        s.set(ShieldGauntlets.OP.get(), ShieldEnergy.capacity(s) * 3 / 4);
        s.set(ShieldGauntlets.MODE.get(), ShieldMath.Mode.STANDBY.ordinal());
        s.set(ShieldGauntlets.OPTIONS.get(), o);
        s.set(ShieldGauntlets.REFLECT.get(), reflect);
        s.set(ShieldGauntlets.FRIENDS.get(), friends);
        return s;
    }
}
