package ph.com.guanzongroup.cas.poqt.ui;

import static org.junit.Assert.assertEquals;

import org.json.simple.JSONObject;
import org.junit.Test;

/** WI-0022: the item figures shown under the request screens' item fields. */
public class RequestItemInfoTest {

    @SuppressWarnings("unchecked")
    private static JSONObject json(Object... faPairs) {
        JSONObject lo = new JSONObject();
        for (int lnCtr = 0; lnCtr < faPairs.length; lnCtr += 2) {
            lo.put(faPairs[lnCtr], faPairs[lnCtr + 1]);
        }
        return lo;
    }

    @Test
    public void stockText() {
        assertEquals("On hand: 1,200.00     On order: 3.00     Other requests: 0.00",
                RequestItemInfo.stockText(json("result", "success", "nOnHand", 1200.0, "nOnOrder", 3.0, "nPending", 0.0)));
        assertEquals("", RequestItemInfo.stockText(json("result", "error", "message", "Select an item first.")));
        assertEquals("Stock position: not available (offline)", RequestItemInfo.stockText(json("result", "error", "message", "offline")));
    }

    @Test
    public void servedText() {
        assertEquals("Served: 2.00     Unserved: 3.00", RequestItemInfo.servedText(2, 3));
    }
}
