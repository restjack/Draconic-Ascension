import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.freetype.FT_Face;
import org.lwjgl.util.freetype.FT_Vector;
import org.lwjgl.util.freetype.FreeType;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * #327: writes the smooth font's advance widths as the game draws them, for the layout tests ({@code FontWidths}).
 * <p>
 * Roboto has no hinting code of its own, so FreeType's auto-hinter places each glyph, and its advance can be a pixel
 * wider or narrower than the font's own width scaled down. This asks FreeType the same way the game's TrueType provider
 * does (size 9, oversample = GUI scale, so {@code round(9 * scale)} px per em; the same load flags) and writes one line
 * per character: the code point in hex, then the advance in screen pixels at GUI scales 1 to 6.
 * <p>
 * Run it again when the font changes, from the repo root, with the game's LWJGL jars on the class path (lwjgl,
 * lwjgl-freetype and their natives for this system, from the Gradle cache):
 * {@code java -cp <jars> tools/FontAdvances.java}
 */
public class FontAdvances {
    static final Path TTF = Path.of("src/main/resources/assets/draconicascension/font/roboto-medium.ttf");
    static final Path OUT = Path.of("src/test/resources/font/roboto-medium-advances.txt");
    /** The flags the game's TrueTypeGlyphProvider loads glyphs with. */
    static final int LOAD_FLAGS = 4194312;
    static final int SCALES = 6;

    public static void main(String[] args) throws Exception {
        byte[] bytes = Files.readAllBytes(TTF);
        ByteBuffer buf = MemoryUtil.memAlloc(bytes.length).put(bytes).flip();
        List<int[]> rows = new ArrayList<>();
        try (MemoryStack st = MemoryStack.stackPush()) {
            PointerBuffer lib = st.mallocPointer(1);
            check(FreeType.FT_Init_FreeType(lib));
            PointerBuffer fp = st.mallocPointer(1);
            check(FreeType.FT_New_Memory_Face(lib.get(0), buf, 0, fp));
            FT_Face face = FT_Face.create(fp.get(0));
            FT_Vector shift = FT_Vector.malloc(st).x(0).y(0);
            FreeType.FT_Set_Transform(face, null, shift);
            List<Integer> chars = new ArrayList<>();
            IntBuffer gi = st.mallocInt(1);
            for (long c = FreeType.FT_Get_First_Char(face, gi); gi.get(0) != 0; c = FreeType.FT_Get_Next_Char(face, c, gi))
                if (c > 0) chars.add((int) c);
            for (int c : chars) rows.add(new int[SCALES + 1]);
            for (int s = 1; s <= SCALES; s++) {
                int ppem = Math.round(9f * s);
                check(FreeType.FT_Set_Pixel_Sizes(face, ppem, ppem));
                for (int k = 0; k < chars.size(); k++) {
                    int c = chars.get(k);
                    check(FreeType.FT_Load_Glyph(face, FreeType.FT_Get_Char_Index(face, c), LOAD_FLAGS));
                    long adv = face.glyph().advance().x();
                    if (adv % 64 != 0) throw new IllegalStateException("advance not whole: U+" + Integer.toHexString(c));
                    rows.get(k)[0] = c;
                    rows.get(k)[s] = (int) (adv / 64);
                }
            }
            FreeType.FT_Done_Face(face);
            FreeType.FT_Done_FreeType(lib.get(0));
        }
        StringBuilder out = new StringBuilder("# Roboto Medium (font/ui.json) advance widths as the game draws them, from tools/FontAdvances.java (#327).\n"
                + "# code point (hex), then screen pixels at GUI scales 1 to 6 (FreeType at round(9 * scale) px per em, auto-hinted).\n"
                + "# ttf sha256 " + HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)) + "\n");
        for (int[] r : rows) {
            out.append(Integer.toHexString(r[0]));
            for (int s = 1; s <= SCALES; s++) out.append(' ').append(r[s]);
            out.append('\n');
        }
        Files.writeString(OUT, out);
        System.out.println("Wrote " + rows.size() + " characters to " + OUT);
    }

    static void check(int e) {
        if (e != 0) throw new IllegalStateException("FreeType error " + e);
    }
}
