package ph.com.guanzongroup.cas.poqt.ui.utility;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import javafx.scene.input.KeyCode;
import org.junit.Test;

/** User test 2026-12-23, GN-18: only the row keys belong to the detail table. */
public class TableKeysTest {

    @Test
    public void tabDownAndUpMoveTheRow() {
        assertTrue(TableKeys.isRowMove(KeyCode.TAB));
        assertTrue(TableKeys.isRowMove(KeyCode.DOWN));
        assertTrue(TableKeys.isRowMove(KeyCode.UP));
    }

    @Test
    public void shortcutKeysAreLeftToTheScreen() {
        assertFalse(TableKeys.isRowMove(KeyCode.O));
        assertFalse(TableKeys.isRowMove(KeyCode.E));
        assertFalse(TableKeys.isRowMove(KeyCode.S));
        assertFalse(TableKeys.isRowMove(KeyCode.ESCAPE));
        assertFalse(TableKeys.isRowMove(KeyCode.F10));
        assertFalse(TableKeys.isRowMove(null));
    }
}
