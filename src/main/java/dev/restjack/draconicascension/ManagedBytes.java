package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.lib.datamanager.ManagedByte;

/**
 * #223: sets a Brandon's Core {@link ManagedByte} only when the value changes. Its own {@code set(int)} compares the
 * stored byte with the new value boxed as an Integer, which never matches, so every call marks it dirty and a tile
 * synced value goes to every nearby client again, even when nothing changed. Status bytes that a tick sets every tick
 * sent one packet per block per tick that way.
 */
public final class ManagedBytes {
    private ManagedBytes() {}

    /** {@code data.set(value)} when the stored byte differs; returns the value now held. */
    public static int set(ManagedByte data, int value) {
        return data.get() == (byte) value ? data.get() : data.set(value);
    }
}
