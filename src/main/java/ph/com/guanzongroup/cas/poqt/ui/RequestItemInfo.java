package ph.com.guanzongroup.cas.poqt.ui;

import java.util.logging.Level;
import java.util.logging.Logger;
import javafx.scene.control.Label;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.poqt.controller.POQuotationRequest;
import ph.com.guanzongroup.cas.poqt.ui.utility.CustomCommonUtil;

/**
 * WI-0022 (IR-FR-006, IR-FR-012, IR-SF-012): the selected request item's
 * stock position and served quantity, shown under the item fields of the
 * request screens.
 */
final class RequestItemInfo {

    private RequestItemInfo() {
    }

    /**
     * Shows the item's figures.
     *
     * @param foServed the served/unserved label, or null on a screen without
     * it (entry)
     */
    static void show(POQuotationRequest foRequest, int fnRow, Label foStock, Label foServed) {
        foStock.setText("");
        if (foServed != null) {
            foServed.setText("");
        }
        if (fnRow < 0 || fnRow >= foRequest.getDetailCount()) {
            return;
        }
        foStock.setText(stockText(foRequest.getStockPosition(fnRow)));
        if (foServed != null) {
            JSONObject loJSON = foRequest.loadServedQuantities();
            if (!"success".equals(loJSON.get("result"))) {
                foServed.setText("Served: not available (" + loJSON.get("message") + ")");
                return;
            }
            foServed.setText(servedText(foRequest.getServedQuantity(fnRow), foRequest.getUnservedQuantity(fnRow)));
        }
    }

    static String stockText(JSONObject foPosition) {
        if (!"success".equals(foPosition.get("result"))) {
            String lsMessage = String.valueOf(foPosition.get("message"));
            //an empty row has no item yet: nothing to show
            if ("Select an item first.".equals(lsMessage)) {
                return "";
            }
            Logger.getLogger(RequestItemInfo.class.getName()).log(Level.WARNING, "Stock position: {0}", lsMessage);
            return "Stock position: not available (" + lsMessage + ")";
        }
        return "On hand: " + qty(foPosition.get("nOnHand"))
                + "     On order: " + qty(foPosition.get("nOnOrder"))
                + "     Other requests: " + qty(foPosition.get("nPending"));
    }

    static String servedText(double fnServed, double fnUnserved) {
        return "Served: " + qty(fnServed) + "     Unserved: " + qty(fnUnserved);
    }

    private static String qty(Object foValue) {
        return CustomCommonUtil.setIntegerValueToDecimalFormat(foValue, false);
    }
}
