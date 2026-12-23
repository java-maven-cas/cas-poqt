package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.json;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.ok;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.row;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.rows;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.json.simple.JSONObject;
import org.junit.Test;
import org.mockito.MockedStatic;
import ph.com.guanzongroup.appdriver.agent.ShowDialogFX;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import ph.com.guanzongroup.appdriver.constant.UserRight;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;

/**
 * WI-0023 (supplier quotation rules, section 3): the status procedures of the
 * supplier quotation. The request's procedures: RequestStatusProceduresTest.
 */
public class StatusProceduresTest extends QuotationTestBase {

    /** Records the calls instead of saving. */
    private class Recorder extends TestQuotation {

        final List<String> calls = new ArrayList<>();
        boolean usedByPO;

        Recorder() {
            super(gr, master);
        }

        @Override
        protected JSONObject changeStatus(String fsStatus, String fsRemarks, String fsEvent, String fsSuccessMessage,
                boolean fbPassParent, boolean fbReturn) {
            calls.add("change " + fsStatus + "|" + fsEvent + "|" + fsSuccessMessage + "|" + fbPassParent + "|" + fbReturn);
            return ok();
        }

        @Override
        protected JSONObject applyStatus(String fsStatus, String fsRemarks, boolean fbSupervisor, String fsSuccessMessage) {
            calls.add("apply " + fsStatus + "|" + fsRemarks + "|" + fbSupervisor + "|" + fsSuccessMessage);
            return ok();
        }

        @Override
        protected boolean isUsedByPurchaseOrder() {
            return usedByPO;
        }
    }

    private Recorder recorder(String fsStatus) {
        master.setTransactionStatus(fsStatus);
        return new Recorder();
    }

    /** A supervisor or higher confirms; Post is unchanged. */
    @Test
    public void supervisorConfirmsAndPost() throws Exception {
        Recorder lo = recorder(POQuotationStatus.OPEN);
        lo.ConfirmTransaction("");
        lo.PostTransaction("");
        assertEquals("change 1|Confirm Transaction|Transaction confirmed successfully.|false|false", lo.calls.get(0));
        assertEquals("change 5|Post Transaction|Transaction posted successfully.|true|false", lo.calls.get(1));
    }

    /** D4: an encoder's Confirm submits the quotation for approval. */
    @Test
    public void encoderSubmitsForApproval() throws Exception {
        when(gr.getUserLevel()).thenReturn(UserRight.ENCODER);
        Recorder lo = recorder(POQuotationStatus.OPEN);
        lo.ConfirmTransaction("please");
        assertEquals("apply A|please|false|The quotation was submitted for approval.", lo.calls.get(0));
    }

    /** D4: a submitted quotation is confirmed by a supervisor who is not the preparer. */
    @Test
    public void approveASubmittedQuotation() throws Exception {
        Recorder lo = recorder(POQuotationStatus.FOR_APPROVAL);
        master.setValue("sPrepared", "enc:U0000000009");
        lo.ApproveTransaction("ok");
        assertEquals("change 1|Approve Transaction|Transaction confirmed successfully.|false|false", lo.calls.get(0));

        lo = recorder(POQuotationStatus.FOR_APPROVAL);
        master.setValue("sPrepared", "enc:U0000000001");
        when(gr.getUserID()).thenReturn("U0000000001");
        assertEquals("You prepared this quotation. Another approver has to approve it.", lo.ApproveTransaction("").get("message"));
        assertTrue(lo.calls.isEmpty());
    }

    /** An encoder at the Approval screen: a supervisor enters their credentials. */
    @Test
    public void approveWithSupervisorCredentials() throws Exception {
        when(gr.getUserLevel()).thenReturn(UserRight.ENCODER);
        Recorder lo = recorder(POQuotationStatus.FOR_APPROVAL);
        master.setValue("sPrepared", "enc:U0000000005");
        try (MockedStatic<ShowDialogFX> loDialog = mockStatic(ShowDialogFX.class)) {
            loDialog.when(() -> ShowDialogFX.getUserApproval(any(GRiderCAS.class)))
                    .thenReturn(json("result", "success", "sUserIDxx", "U0000000005", "nUserLevl", "2"));
            assertEquals("You prepared this quotation. Another approver has to approve it.", lo.ApproveTransaction("").get("message"));
            loDialog.when(() -> ShowDialogFX.getUserApproval(any(GRiderCAS.class)))
                    .thenReturn(json("result", "success", "sUserIDxx", "U0000000006", "nUserLevl", "1"));
            assertEquals("User is not an authorized approving officer..", lo.ApproveTransaction("").get("message"));
            assertTrue(lo.calls.isEmpty());
            loDialog.when(() -> ShowDialogFX.getUserApproval(any(GRiderCAS.class)))
                    .thenReturn(json("result", "success", "sUserIDxx", "U0000000007", "nUserLevl", "2"));
            lo.ApproveTransaction("");
            assertEquals("change 1|Approve Transaction|Transaction confirmed successfully.|false|false", lo.calls.get(0));
            assertEquals("U0000000007", lo.psApproved);
        }
    }

    /**
     * WI-0023 slice 3: a Confirmed quotation is selected only through the award
     * (QuotationAwardTest); Approve still reopens a fully ordered one (5 to 2) for
     * the PO, with no preparer check (the system does it).
     */
    @Test
    public void approveAConfirmedQuotation() throws Exception {
        Recorder lo = recorder(POQuotationStatus.CONFIRMED);
        assertEquals(POQuotation.AWARD_ONLY, lo.ApproveTransaction("").get("message"));
        assertTrue(lo.calls.isEmpty());

        lo = recorder(POQuotationStatus.POSTED);
        master.setValue("sPrepared", "U001"); //the current user prepared it
        lo.ApproveTransaction("");
        assertEquals("change 2|Approve Transaction|Transaction approved successfully.|true|false", lo.calls.get(0));
    }

    /** Disapprove needs a reason: a submitted quotation is voided, a confirmed one cancelled. */
    @Test
    public void disapprove() throws Exception {
        Recorder lo = recorder(POQuotationStatus.FOR_APPROVAL);
        assertEquals("Please enter the reason for the disapproval.", lo.DisApproveTransaction(" ").get("message"));
        assertEquals("Please enter the reason for the disapproval.", lo.DisApproveTransaction(null).get("message"));
        lo.DisApproveTransaction("Wrong supplier");
        assertEquals("apply 4|Wrong supplier|true|Transaction disapproved successfully.", lo.calls.get(0));

        lo = recorder(POQuotationStatus.CONFIRMED);
        lo.DisApproveTransaction("Too high");
        assertEquals("apply 3|Too high|true|Transaction disapproved successfully.", lo.calls.get(0));

        lo = recorder(POQuotationStatus.OPEN);
        assertEquals("Only a quotation waiting for approval or a confirmed quotation can be disapproved.",
                lo.DisApproveTransaction("x").get("message"));
        lo.mode(EditMode.UNKNOWN);
        assertEquals("No transacton was loaded.", lo.DisApproveTransaction("x").get("message"));
        assertTrue(lo.calls.isEmpty());
    }

    /** SQ-BR-024: Void from Open only, any user level, no approval. */
    @Test
    public void voidOpenOnly() throws Exception {
        when(gr.getUserLevel()).thenReturn(UserRight.ENCODER);
        Recorder lo = recorder(POQuotationStatus.OPEN);
        lo.VoidTransaction("");
        assertEquals("apply 4||false|Transaction voided successfully.", lo.calls.get(0));

        for (String lsStatus : new String[]{POQuotationStatus.FOR_APPROVAL, POQuotationStatus.CONFIRMED, POQuotationStatus.APPROVED}) {
            lo = recorder(lsStatus);
            assertEquals("Only an open quotation can be voided.", lo.VoidTransaction("").get("message"));
            assertTrue(lo.calls.isEmpty());
        }
    }

    /** SQ-BR-024: Cancel a Confirmed or Selected quotation, with a reason, when no PO uses it. */
    @Test
    public void cancel() throws Exception {
        Recorder lo = recorder(POQuotationStatus.CONFIRMED);
        assertEquals("Please enter the reason for the cancellation.", lo.CancelTransaction("").get("message"));
        lo.usedByPO = true;
        assertEquals("This quotation is used by a purchase order and can no longer be cancelled.",
                lo.CancelTransaction("x").get("message"));
        assertTrue(lo.calls.isEmpty());
        lo.usedByPO = false;
        lo.CancelTransaction("Supplier backed out");
        assertEquals("apply 3|Supplier backed out|true|Transaction cancelled successfully.", lo.calls.get(0));

        lo = recorder(POQuotationStatus.APPROVED);
        lo.CancelTransaction("Price changed");
        assertEquals("apply 3|Price changed|true|Transaction cancelled successfully.", lo.calls.get(0));

        for (String lsStatus : new String[]{POQuotationStatus.OPEN, POQuotationStatus.FOR_APPROVAL, POQuotationStatus.POSTED}) {
            lo = recorder(lsStatus);
            assertEquals("Only a confirmed or selected quotation can be cancelled.", lo.CancelTransaction("x").get("message"));
            assertTrue(lo.calls.isEmpty());
        }
    }

    @Test
    public void returnIsNoLongerUsed() throws Exception {
        Recorder lo = recorder(POQuotationStatus.CONFIRMED);
        assertEquals("A quotation can no longer be returned. Disapprove it instead.", lo.ReturnTransaction("").get("message"));
        assertTrue(lo.calls.isEmpty());
    }

    /** The PO check: PO lines from this quotation on POs not cancelled or void. */
    @Test
    public void usedByPurchaseOrderQuery() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(rows(row("sTransNox", "PO1")));
        assertTrue(qt.isUsedByPurchaseOrder());
        verify(gr).executeQuery(contains("FROM PO_Detail a LEFT JOIN PO_Master b ON a.sTransNox = b.sTransNox"
                + " WHERE a.sSourceNo = '" + TRANS_NO + "' AND a.sSourceCd = 'PQtn'"
                + " AND IFNULL(b.cTranStat, '') NOT IN ('3', '4')"));
        when(gr.executeQuery(anyString())).thenReturn(rows());
        assertFalse(qt.isUsedByPurchaseOrder());
        when(gr.executeQuery(anyString())).thenReturn(null);
        try {
            qt.isUsedByPurchaseOrder();
            org.junit.Assert.fail("expected an error");
        } catch (SQLException ex) {
            assertEquals("Unable to check the purchase orders of this quotation.", ex.getMessage());
        }
    }

    /** The shown status names (D1). */
    @Test
    public void statusNames() {
        assertEquals("SELECTED", POQuotationStatus.name("2"));
        assertEquals("FOR APPROVAL", POQuotationStatus.name("A"));
        assertEquals("POSTED", POQuotationStatus.name("5"));
        assertEquals("", POQuotationStatus.name(null));
        assertEquals("SELECTED", LinkedQuotation.statusName("2"));
        assertEquals(POQuotationStatus.APPROVED, POQuotationStatus.Display.SELECTED);
    }
}
