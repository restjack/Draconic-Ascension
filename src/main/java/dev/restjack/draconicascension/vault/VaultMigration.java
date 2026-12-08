package dev.restjack.draconicascension.vault;

import org.jetbrains.annotations.Nullable;

/**
 * Index migration rules (run 2g, index version 1 to 2), no Minecraft types so they can be unit-tested. Version 1 had one
 * channel per scope and colours whose tier grew to its highest vault; version 2 has one channel per scope, colours and
 * tier. A version 1 channel keeps its id, items and slots; its key takes its saved tier, and it is checked once for a
 * free stack card (the owner, 2026-12-05). Old keys were unique, so no two channels can end up with the same key.
 */
public final class VaultMigration {
    private VaultMigration() {}

    /** The index version this mod writes. */
    public static final int INDEX_VERSION = 2;

    /** A saved channel's key: its text, with the saved tier when the text has none (version 1). Null when unreadable. */
    public static @Nullable VaultKey key(String text, int savedTier) {
        return VaultKey.parse(text, VaultLogic.tier(savedTier));
    }

    /** Whether a channel read from an index of {@code version} still needs its free stack card check. */
    public static boolean freeCardCheck(int version, boolean savedFlag) {
        return version < 2 || savedFlag;
    }
}
