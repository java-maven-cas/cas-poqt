package ph.com.guanzongroup.cas.poqt.validator;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** WI-0022: the status changes the quotation request allows. */
public class QuotationRequestStatusRulesTest {

    private static String check(String fsCurrent, String fsNew) {
        Object loMessage = QuotationRequestStatusRules.validateStatusChange(fsCurrent, fsNew).get("message");
        return loMessage == null ? "ok" : (String) loMessage;
    }

    @Test
    public void save() {
        assertEquals("ok", check("0", "0"));
        for (String lsCurrent : new String[]{"1", "2", "3", "4", "A", "9", null}) {
            assertEquals("Only an open request can be changed.", check(lsCurrent, "0"));
        }
    }

    @Test
    public void confirm() {
        assertEquals("ok", check("0", "1"));
        assertEquals("ok", check("A", "1"));
        assertEquals("ok", check("a", "1"));
        assertEquals("Transaction was already confirmed.", check("1", "1"));
        for (String lsCurrent : new String[]{"2", "3", "4", "9"}) {
            assertEquals("Transaction confirmation failed! Please check transaction status.", check(lsCurrent, "1"));
        }
    }

    @Test
    public void voidAndDisapprove() {
        assertEquals("ok", check("0", "4"));
        assertEquals("ok", check("A", "4"));
        assertEquals("Transaction was already tagged VOID.", check("4", "4"));
        for (String lsCurrent : new String[]{"1", "2", "3"}) {
            assertEquals("Only an open request can be voided.", check(lsCurrent, "4"));
        }
    }

    @Test
    public void cancelAndPost() {
        assertEquals("ok", check("1", "3"));
        assertEquals("ok", check("1", "2"));
        assertEquals("Transaction was already CANCELLED.", check("3", "3"));
        assertEquals("Transaction was already posted.", check("2", "2"));
        for (String lsCurrent : new String[]{"0", "A", "4"}) {
            assertEquals("Only a confirmed request can be cancelled.", check(lsCurrent, "3"));
            assertEquals("Transaction posting failed! Please check transaction status.", check(lsCurrent, "2"));
        }
    }

    /** An encoder submits an open request for approval. */
    @Test
    public void submit() {
        assertEquals("ok", check("0", "A"));
        assertEquals("Transaction was already submitted for approval.", check("A", "A"));
        for (String lsCurrent : new String[]{"1", "2", "3", "4"}) {
            assertEquals("Only an open request can be submitted for approval.", check(lsCurrent, "A"));
        }
    }

    @Test
    public void unknownStatus() {
        assertEquals("Unknown transaction status.", check("0", "9"));
        assertEquals("Unknown transaction status.", check("0", null));
    }
}
