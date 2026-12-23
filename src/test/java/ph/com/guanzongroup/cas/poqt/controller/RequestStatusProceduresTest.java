package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.json;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.ok;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.row;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.rows;

import java.util.ArrayList;
import java.util.List;
import org.json.simple.JSONObject;
import org.junit.Test;
import org.mockito.MockedStatic;
import ph.com.guanzongroup.appdriver.agent.ShowDialogFX;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.constant.UserRight;
import ph.com.guanzongroup.cas.poqt.status.POQuotationRequestStatus;

/**
 * WI-0022 (Internal Request workbook): the status procedures of the quotation
 * request - confirm and approve through changeStatus (authorization matrix),
 * the others through applyStatus.
 */
public class RequestStatusProceduresTest extends RequestTestBase {

    /** Records the calls instead of saving. */
    private class Recorder extends TestRequest {

        final List<String> calls = new ArrayList<>();
        boolean used;

        Recorder() {
            super(gr, master);
        }

        @Override
        protected JSONObject changeStatus(String fsStatus, String fsRemarks, String fsEvent, String fsSuccessMessage,
                boolean fbPassParent, boolean fbReturn) {
            calls.add("change " + fsStatus + "|" + fsEvent + "|" + fbPassParent + "|" + fbReturn);
            return ok();
        }

        @Override
        protected JSONObject applyStatus(String fsStatus, String fsRemarks, boolean fbSupervisor, String fsSuccessMessage) {
            calls.add("apply " + fsStatus + "|" + fsRemarks + "|" + fbSupervisor + "|" + fsSuccessMessage);
            return ok();
        }

        @Override
        protected boolean isUsedByQuotation() {
            return used;
        }
    }

    private Recorder recorder(String fsStatus) {
        master.setTransactionStatus(fsStatus);
        return new Recorder();
    }

    /** Owner 2026-12-22: a supervisor or higher confirms (also their own request), no matrix. */
    @Test
    public void supervisorConfirms() throws Exception {
        when(gr.getUserLevel()).thenReturn(UserRight.SUPERVISOR);
        Recorder lo = recorder(POQuotationRequestStatus.OPEN);
        master.setValue("sPrepared", "U001");
        lo.ConfirmTransaction("");
        assertEquals("change 1|Confirm Transaction|false|false", lo.calls.get(0));
    }

    /** An encoder's Confirm submits the request for a supervisor's approval. */
    @Test
    public void encoderSubmitsForApproval() throws Exception {
        when(gr.getUserLevel()).thenReturn(UserRight.ENCODER);
        Recorder lo = recorder(POQuotationRequestStatus.OPEN);
        lo.ConfirmTransaction("please");
        assertEquals("apply A|please|false|The request was submitted for approval.", lo.calls.get(0));
    }

    @Test
    public void approveOnlyAWaitingConfirmation() throws Exception {
        when(gr.getUserLevel()).thenReturn(UserRight.SUPERVISOR);
        Recorder lo = recorder(POQuotationRequestStatus.OPEN);
        assertEquals("Only a request waiting for approval can be approved.", lo.ApproveTransaction("").get("message"));
        assertTrue(lo.calls.isEmpty());

        lo = recorder(POQuotationRequestStatus.FOR_APPROVAL);
        master.setValue("sPrepared", "U009");
        lo.ApproveTransaction("ok");
        assertEquals("change 1|Approve Transaction|false|false", lo.calls.get(0));
    }

    /** IR-BR-015: the preparer does not approve the same request. */
    @Test
    public void preparerCannotApprove() throws Exception {
        when(gr.getUserLevel()).thenReturn(UserRight.SUPERVISOR);
        Recorder lo = recorder(POQuotationRequestStatus.FOR_APPROVAL);
        master.setValue("sPrepared", "U001");
        assertEquals("You prepared this request. Another approver has to approve it.",
                lo.ApproveTransaction("").get("message"));
        //an encrypted preparer (older rows)
        master.setValue("sPrepared", "enc:U0000000001");
        when(gr.getUserID()).thenReturn("U0000000001");
        assertEquals("error", lo.ApproveTransaction("").get("result"));
        assertTrue(lo.calls.isEmpty());
    }

    /** An encoder at the Approval screen: a supervisor enters their credentials; the preparer is checked against them. */
    @Test
    public void approveWithSupervisorCredentials() throws Exception {
        when(gr.getUserLevel()).thenReturn(UserRight.ENCODER);
        Recorder lo = recorder(POQuotationRequestStatus.FOR_APPROVAL);
        master.setValue("sPrepared", "U005");
        try (MockedStatic<ShowDialogFX> loDialog = mockStatic(ShowDialogFX.class)) {
            loDialog.when(() -> ShowDialogFX.getUserApproval(any(GRiderCAS.class)))
                    .thenReturn(json("result", "success", "sUserIDxx", "U005", "nUserLevl", "2"));
            assertEquals("You prepared this request. Another approver has to approve it.", lo.ApproveTransaction("").get("message"));
            assertEquals("", lo.psApproved);
            loDialog.when(() -> ShowDialogFX.getUserApproval(any(GRiderCAS.class)))
                    .thenReturn(json("result", "success", "sUserIDxx", "U007", "nUserLevl", "2"));
            lo.ApproveTransaction("");
            assertEquals("change 1|Approve Transaction|false|false", lo.calls.get(0));
            assertEquals("U007", lo.psApproved);
        }
    }

    /** IR-BR-016: disapproving a waiting confirmation voids the request, with the reason. */
    @Test
    public void disapproveVoidsWithTheReason() throws Exception {
        Recorder lo = recorder(POQuotationRequestStatus.FOR_APPROVAL);
        assertEquals("Please enter the reason for the disapproval.", lo.DisApprovedTransaction(" ").get("message"));
        assertEquals("Please enter the reason for the disapproval.", lo.DisApprovedTransaction(null).get("message"));
        lo.DisApprovedTransaction("Not needed");
        assertEquals("apply 4|Not needed|true|Transaction disapproved successfully.", lo.calls.get(0));

        lo = recorder(POQuotationRequestStatus.OPEN);
        assertEquals("Only a request waiting for approval can be disapproved.", lo.DisApprovedTransaction("x").get("message"));
        assertTrue(lo.calls.isEmpty());
    }

    /** IR-BR-018: void an open request, any user level. */
    @Test
    public void voidOpenOnly() throws Exception {
        Recorder lo = recorder(POQuotationRequestStatus.OPEN);
        lo.VoidTransaction("");
        assertEquals("apply 4||false|Transaction voided successfully.", lo.calls.get(0));

        lo = recorder(POQuotationRequestStatus.FOR_APPROVAL);
        assertEquals("Only an open request can be voided.", lo.VoidTransaction("").get("message"));
        lo = recorder(POQuotationRequestStatus.CONFIRMED);
        assertEquals("Only an open request can be voided.", lo.VoidTransaction("").get("message"));
        assertTrue(lo.calls.isEmpty());
    }

    /** IR-BR-019: cancel with remarks, supervisor and up, not used by a quotation. */
    @Test
    public void cancelNeedsReasonAndNoQuotation() throws Exception {
        Recorder lo = recorder(POQuotationRequestStatus.CONFIRMED);
        assertEquals("Please enter the reason for the cancellation.", lo.CancelTransaction("").get("message"));
        lo.used = true;
        assertEquals("This request was already used by a supplier quotation and can no longer be cancelled.",
                lo.CancelTransaction("x").get("message"));
        assertTrue(lo.calls.isEmpty());
        lo.used = false;
        lo.CancelTransaction("Budget cut");
        assertEquals("apply 3|Budget cut|true|Transaction cancelled successfully.", lo.calls.get(0));
    }

    @Test
    public void postAndReturn() throws Exception {
        Recorder lo = recorder(POQuotationRequestStatus.CONFIRMED);
        //WI-0022 slice 2: posted only when fully served
        when(gr.executeQuery(anyString())).thenReturn(rows(
                row("nEntryNox", 1, "sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 2.0, "nServedxx", 2.0)));
        lo.PostTransaction("");
        assertEquals("change 2|Post Transaction|false|false", lo.calls.get(0));
        assertEquals("A quotation request can no longer be returned. Disapprove it instead.",
                lo.ReturnTransaction("").get("message"));
    }

    @Test
    public void usedByQuotationQuery() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(rows(row("sTransNox", "Q1")));
        assertTrue(req.isUsedByQuotation());
        org.mockito.Mockito.verify(gr).executeQuery(org.mockito.ArgumentMatchers.contains(
                "WHERE sSourceNo = '" + TRANS_NO + "' AND sSourceCd = 'PQRq' AND cTranStat NOT IN ('3', '4')"));
        when(gr.executeQuery(anyString())).thenReturn(rows());
        assertEquals(false, req.isUsedByQuotation());
    }

    /** A supervisor and up passes; an encoder needs a supervisor's credentials. */
    @Test
    public void seekSupervisor() throws Exception {
        when(gr.getUserLevel()).thenReturn(UserRight.SUPERVISOR);
        assertEquals("success", req.seekSupervisor().get("result"));

        when(gr.getUserLevel()).thenReturn(UserRight.ENCODER);
        try (MockedStatic<ShowDialogFX> loDialog = mockStatic(ShowDialogFX.class)) {
            loDialog.when(() -> ShowDialogFX.getUserApproval(any(GRiderCAS.class)))
                    .thenReturn(json("result", "success", "sUserIDxx", "U002", "nUserLevl", "1"));
            assertEquals("User is not an authorized approving officer..", req.seekSupervisor().get("message"));

            loDialog.when(() -> ShowDialogFX.getUserApproval(any(GRiderCAS.class)))
                    .thenReturn(json("result", "success", "sUserIDxx", "U003", "nUserLevl", "2"));
            assertEquals("success", req.seekSupervisor().get("result"));

            loDialog.when(() -> ShowDialogFX.getUserApproval(any(GRiderCAS.class)))
                    .thenReturn(json("result", "error", "message", "cancelled"));
            assertEquals("cancelled", req.seekSupervisor().get("message"));
        }
    }

    /** applyStatus checks the record, runs the validator and saves through statusChange. */
    @Test
    public void applyStatusNeedsALoadedRecord() throws Exception {
        req.mode(ph.com.guanzongroup.appdriver.constant.EditMode.UNKNOWN);
        assertEquals("No transacton was loaded.", req.applyStatus(POQuotationRequestStatus.VOID, "", false, "x").get("message"));
    }
}
