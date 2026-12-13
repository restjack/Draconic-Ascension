package dev.restjack.draconicascension.compat;

import dev.restjack.draconicascension.ui.RedstoneControl;

import java.util.Locale;
import java.util.UUID;
import java.util.function.IntConsumer;

/**
 * #460: the shared rules for what a CC: Tweaked computer may do to a DA machine. Plain Java with no ComputerCraft
 * types, so blocks, GameTests and unit tests use it without CC installed; the {@code Peripheral*} classes turn a
 * refusal into a Lua error.
 * <p>
 * A computer has no player. Like the older peripherals it acts as the block's owner (the computer or its modem had to
 * be placed next to the block, which claims and wards already guard), with two limits:
 * <ul>
 *     <li>it only does what the block's own screen offers the owner (redstone control here; nothing that pays or
 *     refunds a player's XP, nothing that changes a ward);</li>
 *     <li>it never claims a block: a block with no owner (placed by a machine or a command, or an old save) refuses
 *     every computer change until a player owns it ({@link #NO_OWNER}).</li>
 * </ul>
 * A block whose master switch is off in the server config refuses every call, as the Fusion Conductor's peripheral
 * always did ({@link #switchedOff}).
 */
public final class ComputerAccess {
    private ComputerAccess() {}

    /** Refusal: the block has no owner, so a computer may not change it. */
    public static final String NO_OWNER = "This block has no owner yet: a computer may only change a block a player owns";

    /** #494: the refusal for a computer change to a block with no owner ({@link #NO_OWNER}), or null when a player owns it. */
    public static String ownerError(UUID owner) {
        return owner == null ? NO_OWNER : null;
    }

    /** Redstone control words, by saved code ({@link RedstoneControl#STANDARD}): always_on, with_signal, without_signal, always_off. */
    public static String redstoneName(int code) {
        return RedstoneControl.STANDARD.mode(RedstoneControl.STANDARD.load(code)).id();
    }

    /** The saved code of a redstone control word (any case), or -1 for an unknown word. */
    public static int redstoneCode(String name) {
        if (name == null) return -1;
        String n = name.trim().toLowerCase(Locale.ROOT);
        for (int i = 0; i < RedstoneControl.STANDARD.size(); i++) if (RedstoneControl.STANDARD.mode(i).id().equals(n)) return i;
        return -1;
    }

    /** The error for a word that is not a redstone control mode. */
    public static String badRedstone(String name) {
        return "Redstone mode must be always_on, with_signal, without_signal or always_off (got " + name + ")";
    }

    /**
     * A computer sets a block's redstone control: refused (the message) when the block has no owner or the word is
     * unknown; else {@code set} gets the saved code and the result is null.
     */
    public static String setRedstone(UUID owner, String mode, IntConsumer set) {
        if (owner == null) return NO_OWNER;
        int code = redstoneCode(mode);
        if (code < 0) return badRedstone(mode);
        set.accept(code);
        return null;
    }

    /** The error every call gives while a block's master switch is off, e.g. "Repair Stations are turned off in the server config". */
    public static String switchedOff(String blocks) {
        return blocks + " are turned off in the server config";
    }
}
