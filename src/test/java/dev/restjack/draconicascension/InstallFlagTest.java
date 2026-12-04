package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InstallFlagTest {
    @Test
    void writtenOnceOnlyForAPackInstance() {
        assertFalse(InstallFlag.migrate(false, false, false), "a fresh instance: installer off");
        assertTrue(InstallFlag.migrate(false, true, false), "the installer's backup folder");
        assertTrue(InstallFlag.migrate(false, false, true), "our quest chapter");
        assertFalse(InstallFlag.migrate(true, true, true), "the file is there: never touched");
    }

    @Test
    void migratedFileTurnsItOn() {
        assertTrue(InstallFlag.migratedToml().contains("packInstaller = true"));
        assertEquals("draconicascension-startup.toml", InstallFlag.FILE);
    }
}
