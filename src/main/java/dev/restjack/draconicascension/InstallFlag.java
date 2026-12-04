package dev.restjack.draconicascension;

/**
 * Audit L33: the rule behind {@code packInstaller} in {@code config/draconicascension-startup.toml}. No Minecraft or
 * NeoForge types, so the unit test can load it.
 */
public final class InstallFlag {
    private InstallFlag() {}

    public static final String FILE = "draconicascension-startup.toml";

    /**
     * Write the file with {@code packInstaller = true} once, for an instance our pack already set up before 1.8.0
     * (the installer left its backup folder or our quest chapter): only when the file is missing.
     */
    public static boolean migrate(boolean fileExists, boolean backupDir, boolean questChapter) {
        return !fileExists && (backupDir || questChapter);
    }

    /** The file the migration writes; NeoForge adds the comment and keeps the value when it loads it. */
    public static String migratedToml() {
        return "# Written once by Draconic Ascension 1.8.0: this instance was set up by the Draconic Ascension pack.\n"
                + "packInstaller = true\n";
    }
}
