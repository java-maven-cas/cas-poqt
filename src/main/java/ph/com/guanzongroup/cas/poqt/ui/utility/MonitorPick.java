package ph.com.guanzongroup.cas.poqt.ui.utility;

import java.lang.reflect.Method;
import javafx.application.Platform;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.scene.control.TableView;

/**
 * For screens that work from a list (Confirmation, Approval): opens the
 * transaction picked in cas-app's system monitor by selecting its row once the
 * list is loaded, then running the screen's own "row picked" code, so the
 * screen behaves exactly as if the user clicked the row.
 */
public final class MonitorPick {

    private MonitorPick() {
    }

    /**
     * @param foTable the main list; its rows have getIndex01() = list position + 1
     * @param fnIndex the transaction's position in the controller's list (-1: not listed)
     * @param foPick the screen's row-picked code (e.g. loadTableDetailFromMain)
     * @param foNotListed told when the transaction is not in this screen's list
     */
    public static void whenListed(TableView<?> foTable, int fnIndex, Runnable foPick, Runnable foNotListed) {
        if (fnIndex < 0) {
            foNotListed.run();
            return;
        }
        String lsRowNo = String.valueOf(fnIndex + 1);
        if (select(foTable, lsRowNo)) {
            foPick.run();
            return;
        }
        ObservableList<?> laItems = foTable.getItems();
        laItems.addListener(new ListChangeListener<Object>() {
            @Override
            public void onChanged(Change<?> foChange) {
                if (find(foTable, lsRowNo) >= 0) {
                    laItems.removeListener(this);
                    //after the rest of the rows are added
                    Platform.runLater(() -> {
                        if (select(foTable, lsRowNo)) {
                            foPick.run();
                        }
                    });
                }
            }
        });
    }

    private static boolean select(TableView<?> foTable, String fsRowNo) {
        int lnRow = find(foTable, fsRowNo);
        if (lnRow < 0) {
            return false;
        }
        foTable.getSelectionModel().clearAndSelect(lnRow);
        foTable.scrollTo(lnRow);
        return true;
    }

    private static int find(TableView<?> foTable, String fsRowNo) {
        for (int lnRow = 0; lnRow < foTable.getItems().size(); lnRow++) {
            Object loItem = foTable.getItems().get(lnRow);
            try {
                Method loGetter = loItem.getClass().getMethod("getIndex01");
                if (fsRowNo.equals(String.valueOf(loGetter.invoke(loItem)))) {
                    return lnRow;
                }
            } catch (ReflectiveOperationException ex) {
                return -1;
            }
        }
        return -1;
    }
}
