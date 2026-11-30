package dev.restjack.draconicascension.picture;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PictureFilesTest {
    private static final String ID = "0b4f2f6e-7f36-4c43-9c6a-0d4b3c2a1f00";

    @Test
    void fileNamesOnlyFromUuids() {
        assertEquals(ID + ".png", PictureFiles.fileName(ID));
        assertEquals(ID + ".png", PictureFiles.fileName(ID.toUpperCase()));
        assertNull(PictureFiles.fileName("../../options.txt"));
        assertNull(PictureFiles.fileName("1-1-1-1-1"), "short forms are refused");
        assertNull(PictureFiles.fileName(""));
        assertNull(PictureFiles.fileName(null));
        assertEquals(ID, PictureFiles.fromFileName(ID + ".png"));
        assertNull(PictureFiles.fromFileName(ID + ".jpg"));
        assertNull(PictureFiles.fromFileName("index.json"));
    }

    @Test
    void serverKeysAreHashes() {
        String a = PictureFiles.serverKey(false, "Play.Example.org");
        assertTrue(a.startsWith("mp-"));
        assertEquals(19, a.length());
        assertEquals(a, PictureFiles.serverKey(false, " play.example.org "), "case and spaces don't matter");
        assertNotEquals(a, PictureFiles.serverKey(true, "play.example.org"), "a world and a server never share");
        assertFalse(a.contains("example"));
        assertTrue(PictureFiles.serverKey(true, "New World").matches("sp-[0-9a-f]{16}"));
    }

    @Test
    void texturePaths() {
        assertEquals("picture/" + ID + "_3", PictureFiles.texturePath(ID, 3));
    }
}
