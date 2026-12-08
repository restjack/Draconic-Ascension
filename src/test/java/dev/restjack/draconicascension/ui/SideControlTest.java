package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.compactcore.CompactCoreLogic;
import dev.restjack.draconicascension.rift.RiftLogic;
import dev.restjack.draconicascension.vault.VaultLogic;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static dev.restjack.draconicascension.ui.SideControl.Mode.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * #87: one set of side states (Off / In / Out / Both) for every block. Each block's saved ints keep their meaning, so
 * old saves load unchanged; the picker cycles in the same order everywhere; the words are the same everywhere.
 */
class SideControlTest {
    private static final Path LANG = Path.of("src/main/resources/assets/draconicascension/lang/en_us.json");

    @Test
    void savedIntsKeepTheirMeaning() {
        // Rift Vault: 0 off, 1 insert, 2 extract, 3 both
        assertEquals(OFF, SideControl.VAULT.mode(VaultLogic.OFF));
        assertEquals(IN, SideControl.VAULT.mode(VaultLogic.INSERT));
        assertEquals(OUT, SideControl.VAULT.mode(VaultLogic.EXTRACT));
        assertEquals(BOTH, SideControl.VAULT.mode(VaultLogic.BOTH));
        // Rift Crystal: 0 off, 1 push (gives out), 2 pull (takes in)
        assertEquals(OFF, SideControl.RIFT.mode(RiftLogic.FACE_OFF));
        assertEquals(OUT, SideControl.RIFT.mode(RiftLogic.FACE_PUSH));
        assertEquals(IN, SideControl.RIFT.mode(RiftLogic.FACE_PULL));
        // Compact Energy Core: 0 in, 1 out, 2 off
        assertEquals(IN, SideControl.CORE.mode(CompactCoreLogic.SIDE_IN));
        assertEquals(OUT, SideControl.CORE.mode(CompactCoreLogic.SIDE_OUT));
        assertEquals(OFF, SideControl.CORE.mode(CompactCoreLogic.SIDE_OFF));
        // Rift Magnet push faces, Solar Crystal output faces: false / true, a clear / set bit
        assertEquals(OFF, SideControl.OUT_ONLY.mode(0));
        assertEquals(OUT, SideControl.OUT_ONLY.mode(1));
        for (SideControl c : List.of(SideControl.VAULT, SideControl.RIFT, SideControl.CORE, SideControl.OUT_ONLY))
            for (SideControl.Mode m : c.modes()) assertEquals(m, c.mode(c.code(m)), "code and mode round trip");
    }

    @Test
    void brokenValuesLoadAsCodeZero() {
        assertEquals(0, SideControl.RIFT.load(7));
        assertEquals(0, SideControl.RIFT.load(-1));
        assertEquals(2, SideControl.RIFT.load(2));
        assertEquals(OFF, SideControl.VAULT.mode(99));
        assertEquals(IN, SideControl.CORE.mode(-3), "the core's code 0 is In, its default");
        assertEquals(-1, SideControl.RIFT.code(BOTH), "the crystal offers no Both");
    }

    @Test
    void everyBlockCyclesTheSameWay() {
        assertEquals(List.of(OFF, IN, OUT, BOTH), SideControl.VAULT.modes());
        assertEquals(List.of(OFF, IN, OUT), SideControl.RIFT.modes());
        assertEquals(List.of(OFF, IN, OUT), SideControl.CORE.modes());
        assertEquals(List.of(OFF, OUT), SideControl.OUT_ONLY.modes());
        // Rift: Off -> In (pull, 2) -> Out (push, 1) -> Off; right-click goes back
        assertEquals(RiftLogic.FACE_PULL, SideControl.RIFT.next(RiftLogic.FACE_OFF, false));
        assertEquals(RiftLogic.FACE_PUSH, SideControl.RIFT.next(RiftLogic.FACE_PULL, false));
        assertEquals(RiftLogic.FACE_OFF, SideControl.RIFT.next(RiftLogic.FACE_PUSH, false));
        assertEquals(RiftLogic.FACE_PUSH, SideControl.RIFT.next(RiftLogic.FACE_OFF, true));
        // Vault: the order it always had
        for (int m = 0; m < VaultLogic.MODES; m++) {
            assertEquals(VaultLogic.nextMode(m, false), SideControl.VAULT.next(m, false));
            assertEquals(VaultLogic.nextMode(m, true), SideControl.VAULT.next(m, true));
        }
        // Magnet / Solar: a toggle
        assertEquals(1, SideControl.OUT_ONLY.next(0, false));
        assertEquals(0, SideControl.OUT_ONLY.next(1, true));
    }

    /** The core's server steps a side itself ("side", d = +-1): its step must land where the picker says. */
    @Test
    void theCoreServerStepsLikeThePicker() {
        for (int code = 0; code < 3; code++) {
            assertEquals(CompactCoreLogic.nextSide(code, 1), SideControl.CORE.next(code, false), "click from " + code);
            assertEquals(CompactCoreLogic.nextSide(code, -1), SideControl.CORE.next(code, true), "right-click from " + code);
        }
    }

    @Test
    void countsBySide() {
        int[] n = SideControl.RIFT.count(new int[]{0, 1, 2, 2, 0, 9});
        assertEquals(3, n[OFF.ordinal()], "9 is broken: Off");
        assertEquals(2, n[IN.ordinal()]);
        assertEquals(1, n[OUT.ordinal()]);
        assertEquals(0, n[BOTH.ordinal()]);
    }

    @Test
    void tablesRefuseMistakes() {
        assertThrows(IllegalArgumentException.class, () -> new SideControl(OFF));
        assertThrows(IllegalArgumentException.class, () -> new SideControl(OFF, IN, OFF));
    }

    @Test
    void sameWordsAndIconsEverywhere() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(LANG, StandardCharsets.UTF_8)).getAsJsonObject();
        String[] words = {"Off", "In", "Out", "Both"};
        for (SideControl.Mode m : SideControl.Mode.values()) {
            assertEquals(words[m.ordinal()], lang.get(m.key()).getAsString(), m.key());
            assertTrue(lang.has(m.infoKey()), m.infoKey());
            assertTrue(Files.exists(Path.of("src/main/resources/assets/draconicascension/textures/gui/" + m.sprite() + ".png")), m.sprite());
        }
        assertTrue(Files.exists(Path.of("src/main/resources/assets/draconicascension/textures/gui/" + UiIcons.SIDES.sprite() + ".png")));
        // the vault's short words match the shared ones
        for (int v = 0; v < VaultLogic.MODES; v++)
            assertEquals(lang.get(SideControl.VAULT.mode(v).key()).getAsString(),
                    lang.get("vault.draconicascension.mode." + VaultLogic.MODE_NAMES[v] + ".short").getAsString());
        // no side screen says Push / Pull / Input / Output for a side state any more
        for (String k : List.of("screen.draconicascension.rift.faces.info1", "screen.draconicascension.rift.faces.info2",
                "jade.draconicascension.rift.crystal_sides", "screen.draconicascension.compact_core.summary.faces",
                "screen.draconicascension.compact_core.all.0", "screen.draconicascension.compact_core.all.1",
                "screen.draconicascension.rift_magnet.faces", "screen.draconicascension.solar_crystal.sides.order2")) {
            String t = lang.get(k).getAsString();
            assertFalse(t.matches("(?i).*\\b(push|pull|input|output)\\b.*"), k + ": " + t);
        }
    }
}
