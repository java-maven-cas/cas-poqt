package ph.com.guanzongroup.cas.poqt.ui.utility;

import javafx.scene.input.KeyCode;

/**
 * Keys a detail table handles itself. Every other key is left to the screen, so the button shortcuts
 * (Ctrl+O, Ctrl+E, Ctrl+S, Esc) still work while the table has the focus.
 */
public final class TableKeys {

    private TableKeys() {
    }

    /** Tab, Down and Up move to another row of the table. */
    public static boolean isRowMove(KeyCode foCode) {
        return foCode == KeyCode.TAB || foCode == KeyCode.DOWN || foCode == KeyCode.UP;
    }
}
