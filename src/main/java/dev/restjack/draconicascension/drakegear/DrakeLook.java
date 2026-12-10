package dev.restjack.draconicascension.drakegear;

/**
 * How the Drake pickaxe, sword, bow and chestpiece look on this computer (#180), picked in the client config
 * ({@code LookConfig}, {@code [drakeGear] drakeLook}). No Minecraft classes, so common code may read it.
 * <ul>
 *   <li>{@link #OWN} (default): Draconic Ascension's own 3D models, held, on the ground, in a frame and worn
 *       ({@code tools/make_drake_meshes.py}, {@code drakegear/client}).</li>
 *   <li>{@link #DRACONIC}: Draconic Evolution's modular tool models with DA's Drake skins, the look before #180.</li>
 * </ul>
 * In the inventory both show DA's flat Drake icons.
 */
public enum DrakeLook {
    OWN, DRACONIC;

    /** The look a new client config gets (picked for the owner, #180). Saved by name; never rename the values. */
    public static final DrakeLook DEFAULT = OWN;
}
