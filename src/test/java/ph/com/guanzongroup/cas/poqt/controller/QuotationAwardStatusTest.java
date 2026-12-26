package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.ok;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;

/** WI-0023 slice 3: the quotation's side of the award (POQuotation). */
public class QuotationAwardStatusTest extends QuotationTestBase {

    private final List<String> statusChanges = new ArrayList<>();
    private TestQuotation lo;

    @Before
    public void confirmed() throws Exception {
        master.setTransactionStatus(POQuotationStatus.CONFIRMED);
        lo = new TestQuotation(gr, master) {
            @Override
            protected JSONObject statusChange(String fsTable, String fsTransNo, String fsRemarks, String fsStatus,
                    boolean fbConfirm, boolean fbParent) {
                statusChanges.add(fsTransNo + " " + fsStatus + " " + fbParent + " " + fsRemarks);
                return ok();
            }
        };
        lo.line("nEntryNox", 1, "sStockIDx", "ST01", "sDescript", "Helmet", "nQuantity", 2.0);
        lo.line("nEntryNox", 2, "sStockIDx", "ST02", "sDescript", "Gloves", "nQuantity", 1.0);
        lo.line("nEntryNox", 3, "sStockIDx", "ST03", "sDescript", "Boots", "nQuantity", 1.0, "cReversex", "-");
        when(gr.executeQuery(anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(1L);
    }

    @Test
    public void selectedWithTheOtherLinesRemoved() throws Exception {
        JSONObject loJSON = lo.selectForAward(new LinkedHashSet<>(Arrays.asList(1)), "Awarded.");
        assertEquals("success", loJSON.get("result"));
        verify(gr).executeQuery(eq("UPDATE PO_Quotation_Detail SET cReversex = '-' WHERE sTransNox = '" + TRANS_NO
                + "' AND nEntryNox IN (2)"), eq("PO_Quotation_Detail"), eq("M001"), eq(""), eq(""));
        assertTrue(lo.Detail(0).isReverse());
        assertEquals("-", lo.Detail(1).getValue("cReversex"));
        assertEquals("[" + TRANS_NO + " 2 true Awarded.]", statusChanges.toString());
    }

    @Test
    public void everyLineAwardedRemovesNothing() throws Exception {
        lo.selectForAward(new LinkedHashSet<>(Arrays.asList(1, 2)), "Awarded.");
        verify(gr, never()).executeQuery(anyString(), anyString(), anyString(), anyString(), anyString());
        assertEquals(1, statusChanges.size());
    }

    @Test
    public void removingTheLinesFailed() throws Exception {
        when(gr.executeQuery(anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(0L);
        assertEquals("Unable to remove the lines of quotation " + TRANS_NO + " that were not awarded.",
                lo.selectForAward(new LinkedHashSet<>(Arrays.asList(1)), "x").get("message"));
        assertTrue(statusChanges.isEmpty());
    }

    @Test
    public void cancelledWhenNothingWasAwarded() throws Exception {
        assertEquals("success", lo.cancelNotAwarded("Not awarded.").get("result"));
        assertEquals("[" + TRANS_NO + " 3 true Not awarded.]", statusChanges.toString());
    }

    @Test
    public void onlyAConfirmedQuotation() throws Exception {
        master.setTransactionStatus(POQuotationStatus.APPROVED);
        assertEquals("Quotation " + TRANS_NO + " is no longer confirmed.",
                lo.selectForAward(new LinkedHashSet<>(Arrays.asList(1)), "x").get("message"));
        assertEquals("Quotation " + TRANS_NO + " is no longer confirmed.", lo.cancelNotAwarded("x").get("message"));
        assertTrue(statusChanges.isEmpty());
    }

    @Test
    public void aConfirmedQuotationIsSelectedOnlyThroughTheAward() throws Exception {
        assertEquals(POQuotation.AWARD_ONLY, lo.ApproveTransaction("").get("message"));
        assertTrue(statusChanges.isEmpty());
    }
}
