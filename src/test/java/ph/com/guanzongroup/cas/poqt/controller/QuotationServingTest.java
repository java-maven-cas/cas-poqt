package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.err;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.json;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.ok;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.row;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.rows;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.json.simple.JSONObject;
import org.junit.Test;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;
import org.mockito.MockedConstruction;
import ph.com.guanzongroup.cas.invx.InvTransCons;
import ph.com.guanzongroup.cas.poqt.services.QuotationControllers;

/** WI-0022 slice 2: approving a quotation sourced from an internal request. */
public class QuotationServingTest extends QuotationTestBase {

    /** Records the approval and the closing instead of saving them. */
    private class Approving extends TestQuotation {

        final List<String> calls = new ArrayList<>();
        JSONObject approveResult = ok();
        JSONObject closeResult = json("result", "success", "posted", false);

        Approving() {
            super(gr, master);
        }

        @Override
        protected JSONObject changeStatus(String fsStatus, String fsRemarks, String fsEvent, String fsSuccessMessage,
                boolean fbPassParent, boolean fbReturn) {
            calls.add("change " + fsStatus);
            JSONObject loJSON = new JSONObject();
            loJSON.putAll(approveResult);
            if ("success".equals(loJSON.get("result"))) {
                loJSON.put("message", fsSuccessMessage);
            }
            return loJSON;
        }

        /** WI-0023: Disapprove, Void and Cancel save through applyStatus. */
        @Override
        protected JSONObject applyStatus(String fsStatus, String fsRemarks, boolean fbSupervisor, String fsSuccessMessage) {
            calls.add("apply " + fsStatus);
            return json("result", "success", "message", fsSuccessMessage);
        }

        @Override
        protected boolean isUsedByPurchaseOrder() {
            return false;
        }

        @Override
        protected JSONObject syncSourceRequest() {
            calls.add("close");
            return closeResult;
        }
    }

    private Approving fromRequest() {
        master.setSourceNo("RQ1");
        master.setSourceCode(InvTransCons.PURCHASE_ORDER_QUOTATION_REQUEST);
        return new Approving();
    }

    /** The request RQ1 asks 5 of S1; other approved quotations served 2. */
    private void requestNeeds() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(rows(
                row("nEntryNox", 1, "sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 5.0, "nServedxx", 2.0)));
    }

    @Test
    public void notFromARequest() throws Exception {
        Approving lo = new Approving();
        assertFalse(lo.isFromRequest());
        assertEquals("Transaction approved successfully.", lo.ApproveTransaction("").get("message"));
        assertEquals("[change 2]", lo.calls.toString());

        master.setSourceNo("RQ1");
        master.setSourceCode("POQt");
        assertFalse(lo.isFromRequest());
    }

    /** IR-BR-020: no more than the request still needs. */
    @Test
    public void moreThanNeededIsRefused() throws Exception {
        Approving lo = fromRequest();
        lo.line("sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 2.0, "cReversex", "+");
        lo.line("sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 2.0, "cReversex", "+");
        requestNeeds();
        assertEquals("The quantity of Pen (4.0) is more than what request RQ1 still needs (3.0).",
                lo.ApproveTransaction("").get("message"));
        assertTrue(lo.calls.isEmpty());
        verify(gr).executeQuery(contains("qm.sTransNox <> '" + TRANS_NO + "'"));
    }

    @Test
    public void approvedAndClosed() throws Exception {
        Approving lo = fromRequest();
        lo.line("sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 3.0, "cReversex", "+");
        lo.line("sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 9.0, "cReversex", "-"); //excluded
        lo.line("sStockIDx", "S7", "sDescript", "Extra", "nQuantity", 9.0, "cReversex", "+"); //not a request item
        lo.line("sStockIDx", "", "sDescript", "", "nQuantity", 0.0, "cReversex", "+"); //the empty last row
        requestNeeds();
        lo.closeResult = json("result", "success", "posted", true);
        assertEquals("Transaction approved successfully. The request RQ1 is fully served and was posted.",
                lo.ApproveTransaction("").get("message"));
        assertEquals("[change 2, close]", lo.calls.toString());
    }

    @Test
    public void approvedNotYetServed() throws Exception {
        Approving lo = fromRequest();
        lo.line("sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 1.0, "cReversex", "+");
        requestNeeds();
        assertEquals("Transaction approved successfully.", lo.ApproveTransaction("").get("message"));
        assertEquals("[change 2, close]", lo.calls.toString());
    }

    /** The approval is saved; a request that could not be closed is reported, not hidden. */
    @Test
    public void closeErrorIsReported() throws Exception {
        Approving lo = fromRequest();
        requestNeeds();
        lo.closeResult = err("Connection lost");
        JSONObject loJSON = lo.ApproveTransaction("");
        assertEquals("success", loJSON.get("result"));
        assertEquals("Transaction approved successfully. The request RQ1 could not be updated: Connection lost", loJSON.get("message"));
        assertEquals("Connection lost", loJSON.get("warning"));
    }

    /** Waiting for another approval level, refused, or a load error: nothing is closed. */
    @Test
    public void notApprovedNothingClosed() throws Exception {
        Approving lo = fromRequest();
        requestNeeds();
        lo.approveResult = json("result", "matrix");
        assertEquals("matrix", lo.ApproveTransaction("").get("result"));
        lo.approveResult = err("No rights");
        assertEquals("No rights", lo.ApproveTransaction("").get("message"));
        assertEquals("[change 2, change 2]", lo.calls.toString());

        when(gr.executeQuery(anyString())).thenThrow(new SQLException("offline"));
        try {
            lo.ApproveTransaction("");
            org.junit.Assert.fail("a failed check is an error");
        } catch (SQLException ex) {
            assertEquals("offline", ex.getMessage());
        }
    }

    /**
     * Owner 2026-12-22: cancelling, voiding or disapproving a quotation
     * re-checks the request. WI-0023: Return is no longer used.
     */
    @Test
    public void otherStatusChangesReopen() throws Exception {
        Approving lo = fromRequest();
        master.setTransactionStatus(POQuotationStatus.CONFIRMED);
        lo.closeResult = json("result", "success", "posted", false, "reopened", true);
        assertEquals("Transaction cancelled successfully. The request RQ1 is no longer fully served and was reopened.",
                lo.CancelTransaction("Price changed").get("message"));
        lo.closeResult = json("result", "success", "posted", false, "reopened", false);
        assertEquals("Transaction disapproved successfully.", lo.DisApproveTransaction("Too high").get("message"));
        master.setTransactionStatus(POQuotationStatus.OPEN);
        assertEquals("Transaction voided successfully.", lo.VoidTransaction("").get("message"));
        assertEquals("A quotation can no longer be returned. Disapprove it instead.", lo.ReturnTransaction("").get("message"));
        assertEquals("[apply 3, close, apply 3, close, apply 4, close]", lo.calls.toString());
        //not from a request: nothing to re-check
        Approving loPlain = new Approving();
        master.setSourceNo("");
        master.setTransactionStatus(POQuotationStatus.CONFIRMED);
        loPlain.CancelTransaction("x");
        assertEquals("[apply 3]", loPlain.calls.toString());
    }

    @Test
    public void syncSourceRequestOpensTheRequest() throws Exception {
        master.setSourceNo("RQ1");
        POQuotationRequest loRequest = mock(POQuotationRequest.class);
        when(loRequest.OpenTransaction("RQ1")).thenReturn(ok());
        when(loRequest.syncServedStatus()).thenReturn(json("result", "success", "posted", true));
        try (MockedConstruction<QuotationControllers> loCtl = mockConstruction(QuotationControllers.class,
                (m, c) -> when(m.POQuotationRequest()).thenReturn(loRequest))) {
            assertEquals(true, qt.syncSourceRequest().get("posted"));
            verify(loRequest).InitTransaction();

            when(loRequest.OpenTransaction("RQ1")).thenReturn(err("Not found"));
            assertEquals("Not found", qt.syncSourceRequest().get("message"));

            when(loRequest.OpenTransaction("RQ1")).thenThrow(new SQLException("offline"));
            assertEquals("error", qt.syncSourceRequest().get("result"));
        }
    }
}
