package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.UiIcons;

/**
 * #276: the columns of the portal lists, as plain numbers so a test checks them (as {@code NetColumns} does for the Rift
 * network list, #268).
 * <p>
 * Pedestal Portals list (#207, #214): #, icon, Name, Far, State. # holds "20" (#283), State holds its longest words with the state's icon
 * ("✖ Draconic+", "⌛ Low power!") in the pixel font too, so Name gave 8 px and Far moved left; State ends
 * before the scroll mark. Each text column keeps at least 2 px to the next.
 * <p>
 * Tablet Portal page, the open-portal well: an icon on every row (the party portal's, else the portal tab's), the name,
 * the state ("\u2714 Open 1 min 30 s" fits, so State took 12 px from the long Name), the close cross.
 */
final class PortalColumns {
    private PortalColumns() {}

    public static final int N = 0, ICON = 1, NAME = 2, FAR = 3, STATE = 4;
    /** Left x of each Pedestal Portals column inside the list (the header uses the same). */
    static final int[] X = {4, 17, 29, 94, 126};
    /**
     * Width of each: # holds a two-digit spot ("20", 12 px; #283: '10' ran into the icon), the icon is 10 px; Name ends
     * 3 px before Far, Far 2 px before State.
     */
    static final int[] W = {12, 10, 62, 30, 67};
    /** The most spots a pedestal can have (PedestalLogic.MAX_SPOTS), so the widest spot number. */
    static final int MAX_SPOT = 20;
    /** The list's width, and where its scroll mark starts (2 px wide, 4 px in from the right). */
    static final int LIST_W = 199, MARK_X = LIST_W - 4;

    static int x(int col) {
        return X[col];
    }

    static int w(int col) {
        return W[col];
    }

    /** Tablet well row: icon x and size, name x and width, state x and width, the close cross's x. */
    static final int WELL_ICON = 3, WELL_ICON_W = 12, WELL_NAME = 18, WELL_NAME_W = 154, WELL_STATE = 174, WELL_STATE_W = 92,
            WELL_CROSS = 273;

    /** The well row's icon: the party portal's for a party portal, else the portal tab's (#276: no row without one). */
    static String wellIcon(boolean party) {
        return party ? "gadget/party" : UiIcons.TAB_PORTALS.sprite();
    }
}
