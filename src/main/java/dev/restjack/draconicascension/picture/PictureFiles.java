package dev.restjack.draconicascension.picture;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

/**
 * Job 08: names on disk. Pictures live in {@code <game dir>/draconicascension/pictures/<server key>/<point UUID>.png}.
 * The server key is a hash, so no server address or world name ends up in a folder name. A file name is only ever
 * made from a real UUID (nothing from the network becomes a path).
 */
public final class PictureFiles {
    private PictureFiles() {}

    public static final String ROOT = "draconicascension/pictures", INDEX = "index.json", EXT = ".png";

    /** "sp-" + 16 hex for a single-player world (by folder name), "mp-" + 16 hex for a server (by address). */
    public static String serverKey(boolean local, String name) {
        String n = name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
        return (local ? "sp-" : "mp-") + hash(n);
    }

    static String hash(String s) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d, 0, 8);
        } catch (NoSuchAlgorithmException e) {
            return String.format(Locale.ROOT, "%016x", (long) s.hashCode());
        }
    }

    /** The point id as a canonical UUID string, or null when it isn't one. */
    public static String id(String pointId) {
        if (pointId == null || pointId.length() > 36) return null;
        try {
            UUID u = UUID.fromString(pointId);
            String s = u.toString();
            return s.equals(pointId.toLowerCase(Locale.ROOT)) ? s : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** {@code <uuid>.png}, or null when the id isn't a UUID. */
    public static String fileName(String pointId) {
        String id = id(pointId);
        return id == null ? null : id + EXT;
    }

    /** A point id from a file name ({@code <uuid>.png}), or null. */
    public static String fromFileName(String file) {
        if (file == null || !file.endsWith(EXT)) return null;
        return id(file.substring(0, file.length() - EXT.length()));
    }

    /** The texture path for a loaded picture (a new number each time, so a replaced texture is never one in use). */
    public static String texturePath(String pointId, int n) {
        return "picture/" + id(pointId) + "_" + n;
    }
}
