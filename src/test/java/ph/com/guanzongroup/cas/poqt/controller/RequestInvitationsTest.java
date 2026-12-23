package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.err;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.ok;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.row;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.rows;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Request_Master;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Request_Supplier;
import ph.com.guanzongroup.cas.poqt.status.POQuotationRequestStatus;

/**
 * WI-0023 slice 2 (D6, D7; SQ-BR-004, SQ-BR-007, SQ-BR-029, SQ-FR-003): the
 * request's invited suppliers, their quotations and Mark as sent.
 */
public class RequestInvitationsTest extends RequestTestBase {

    /** The request with the quotation side replaced. */
    private static class Inviting extends TestRequest {

        final Map<String, String[]> active = new HashMap<>();
        final POQuotation quotation = mock(POQuotation.class);

        Inviting(GRiderCAS foGRider, Model_PO_Quotation_Request_Master foMaster) {
            super(foGRider, foMaster);
        }

        @Override
        protected POQuotation newQuotation() {
            return quotation;
        }

        @Override
        protected String[] findActiveQuotation(String fsSupplierId, String fsCompanyId) {
            return active.get(fsSupplierId + "|" + fsCompanyId);
        }
    }

    private Inviting rq;

    @Before
    public void confirmed() throws Exception {
        master.setTransactionStatus(POQuotationRequestStatus.CONFIRMED);
        rq = new Inviting(gr, master);
        when(rq.quotation.createFromInvitation(any(POQuotationRequest.class), any(Model_PO_Quotation_Request_Supplier.class)))
                .thenReturn(ok());
        when(rq.quotation.voidForRemovedInvitation(anyString(), anyString())).thenReturn(ok());
    }

    private Model_PO_Quotation_Request_Supplier saved(String fsSupplier, String fsReverse, String fsSent) {
        Model_PO_Quotation_Request_Supplier loRow = rq.supplier("sTransNox", TRANS_NO, "sSupplier", fsSupplier,
                "sCompnyID", "C001", "sTermCode", "T001", "cReversex", fsReverse, "cSendStat", fsSent);
        QtKit.edit(loRow, EditMode.READY);
        return loRow;
    }

    // ------------------------------------------------------ which changed
    @Test
    public void invitationChangesComparesWithTheSavedRows() throws Exception {
        when(gr.executeQuery(contains("FROM PO_Quotation_Request_Supplier"))).thenReturn(rows(
                row("sSupplier", "S1", "sCompnyID", "C001", "cReversex", "+"),
                row("sSupplier", "S2", "sCompnyID", "C001", "cReversex", "+"),
                row("sSupplier", "S3", "sCompnyID", "C001", "cReversex", "-")));
        Model_PO_Quotation_Request_Supplier s1 = saved("S1", "+", "0"); //unchanged
        Model_PO_Quotation_Request_Supplier s2 = saved("S2", "-", "0"); //removed now
        Model_PO_Quotation_Request_Supplier s3 = saved("S3", "+", "0"); //invited again
        Model_PO_Quotation_Request_Supplier s4 = rq.supplier("sSupplier", "S4", "sCompnyID", "C001", "cReversex", "+"); //new
        rq.supplier("sSupplier", "", "sCompnyID", "", "cReversex", "+"); //blank row: skipped

        List<Model_PO_Quotation_Request_Supplier> laInvited = new ArrayList<>();
        List<Model_PO_Quotation_Request_Supplier> laRemoved = new ArrayList<>();
        assertEquals("success", rq.invitationChanges(laInvited, laRemoved).get("result"));

        assertEquals(2, laInvited.size());
        assertSame(s3, laInvited.get(0));
        assertSame(s4, laInvited.get(1));
        assertEquals(1, laRemoved.size());
        assertSame(s2, laRemoved.get(0));
        assertFalse(laInvited.contains(s1));
        verify(gr).executeQuery(contains("WHERE sTransNox = '" + TRANS_NO + "'"));
    }

    @Test(expected = java.sql.SQLException.class)
    public void invitationChangesNeedsTheSavedRows() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(null);
        rq.invitationChanges(new ArrayList<>(), new ArrayList<>());
    }

    // ------------------------------------------------------ quotations
    @Test
    public void newInvitationGetsAQuotation() throws Exception {
        Model_PO_Quotation_Request_Supplier s4 = rq.supplier("sSupplier", "S4", "sCompnyID", "C001", "cReversex", "+");
        List<Model_PO_Quotation_Request_Supplier> laInvited = new ArrayList<>();
        laInvited.add(s4);

        JSONObject loJSON = rq.syncInvitedQuotations(laInvited, new ArrayList<>());
        assertEquals("success", loJSON.get("result"));
        assertEquals(1, loJSON.get("created"));
        verify(rq.quotation).createFromInvitation(rq, s4);
    }

    @Test
    public void oneActiveQuotationPerSupplier() throws Exception {
        Model_PO_Quotation_Request_Supplier s4 = rq.supplier("sSupplier", "S4", "sCompnyID", "C001", "cReversex", "+");
        rq.active.put("S4|C001", new String[]{"Q9", "0"});
        List<Model_PO_Quotation_Request_Supplier> laInvited = new ArrayList<>();
        laInvited.add(s4);

        JSONObject loJSON = rq.syncInvitedQuotations(laInvited, new ArrayList<>());
        assertEquals(0, loJSON.get("created"));
        verify(rq.quotation, never()).createFromInvitation(any(POQuotationRequest.class), any(Model_PO_Quotation_Request_Supplier.class));
    }

    @Test
    public void quotationErrorStopsTheSave() throws Exception {
        Model_PO_Quotation_Request_Supplier s4 = rq.supplier("sSupplier", "S4", "sCompnyID", "C001", "cReversex", "+");
        when(rq.quotation.createFromInvitation(any(POQuotationRequest.class), any(Model_PO_Quotation_Request_Supplier.class)))
                .thenReturn(err("Request has no item left to quote."));
        List<Model_PO_Quotation_Request_Supplier> laInvited = new ArrayList<>();
        laInvited.add(s4);

        assertEquals("Request has no item left to quote.", rq.syncInvitedQuotations(laInvited, new ArrayList<>()).get("message"));
    }

    @Test
    public void removedInvitationVoidsItsQuotation() throws Exception {
        Model_PO_Quotation_Request_Supplier s2 = saved("S2", "-", "0");
        rq.active.put("S2|C001", new String[]{"Q2", "0"});
        List<Model_PO_Quotation_Request_Supplier> laRemoved = new ArrayList<>();
        laRemoved.add(s2);

        JSONObject loJSON = rq.syncInvitedQuotations(new ArrayList<>(), laRemoved);
        assertEquals(1, loJSON.get("voided"));
        verify(rq.quotation).voidForRemovedInvitation("Q2", "Supplier removed from request " + TRANS_NO + ".");
    }

    @Test
    public void removedInvitationWithoutQuotation() throws Exception {
        List<Model_PO_Quotation_Request_Supplier> laRemoved = new ArrayList<>();
        laRemoved.add(saved("S2", "-", "0"));

        assertEquals(0, rq.syncInvitedQuotations(new ArrayList<>(), laRemoved).get("voided"));
        verify(rq.quotation, never()).voidForRemovedInvitation(anyString(), anyString());
    }

    @Test
    public void quotationPastOpenKeepsTheSupplier() throws Exception {
        List<Model_PO_Quotation_Request_Supplier> laRemoved = new ArrayList<>();
        laRemoved.add(saved("S2", "-", "0"));
        rq.active.put("S2|C001", new String[]{"Q2", "1"});
        when(rq.quotation.voidForRemovedInvitation(anyString(), anyString()))
                .thenReturn(err("Quotation Q2 of this supplier is already CONFIRMED; the supplier can no longer be removed."));

        assertEquals("Quotation Q2 of this supplier is already CONFIRMED; the supplier can no longer be removed.",
                rq.syncInvitedQuotations(new ArrayList<>(), laRemoved).get("message"));
    }

    @Test
    public void findActiveQuotationQuery() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(rows(row("sTransNox", "Q7", "cTranStat", "0")));
        String[] laFound = req.findActiveQuotation("S1", "C001");
        assertEquals("Q7", laFound[0]);
        assertEquals("0", laFound[1]);
        verify(gr).executeQuery(contains("WHERE sSourceNo = '" + TRANS_NO + "' AND sSourceCd = 'PQRq'"
                + " AND sSupplier = 'S1' AND sCompnyID = 'C001' AND cTranStat NOT IN ('3', '4')"));

        when(gr.executeQuery(anyString())).thenReturn(rows());
        assertEquals(null, req.findActiveQuotation("S1", "C001"));
    }

    // ------------------------------------------------------ saved invitations
    @Test
    public void savedInvitationIsNotChanged() throws Exception {
        saved("S1", "+", "0");
        Model_PO_Quotation_Request_Supplier loNew = rq.supplier("sSupplier", "", "sCompnyID", "", "cReversex", "+");
        assertTrue(rq.isSavedInvitation(0));
        assertFalse(rq.isSavedInvitation(1));
        assertEquals(POQuotationRequest.SAVED_INVITATION, rq.SearchSupplier("X", false, 0).get("message"));
        assertEquals(POQuotationRequest.SAVED_INVITATION, rq.SearchCompany("X", false, 0).get("message"));

        //an open request's rows may still be changed
        master.setTransactionStatus(POQuotationRequestStatus.OPEN);
        assertFalse(rq.isSavedInvitation(0));
        assertEquals(loNew, rq.POQuotationRequestSupplierList(1));
    }

    // ------------------------------------------------------ mark as sent
    @Test
    public void markSent() throws Exception {
        Model_PO_Quotation_Request_Supplier s1 = saved("S1", "+", "0");
        when(gr.executeQuery(anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(1L);

        JSONObject loJSON = rq.markSupplierSent(0);
        assertEquals("The supplier was marked as sent.", loJSON.get("message"));
        assertTrue(s1.isSent());
        verify(gr).beginTrans(eq("UPDATE"), eq("Mark supplier as sent"), eq("PQRq"), eq(TRANS_NO));
        verify(gr).executeQuery(eq("UPDATE PO_Quotation_Request_Supplier SET cSendStat = '1' WHERE sTransNox = '"
                + TRANS_NO + "' AND sSupplier = 'S1' AND sCompnyID = 'C001'"),
                eq("PO_Quotation_Request_Supplier"), eq("M001"), eq(""), eq(""));
        verify(gr).commitTrans();
    }

    @Test
    public void markSentFailureRollsBack() throws Exception {
        Model_PO_Quotation_Request_Supplier s1 = saved("S1", "+", "0");
        when(gr.executeQuery(anyString(), anyString(), anyString(), anyString(), anyString())).thenReturn(0L);

        assertEquals("Unable to mark the supplier as sent.", rq.markSupplierSent(0).get("message"));
        assertFalse(s1.isSent());
        verify(gr).rollbackTrans();
        verify(gr, never()).commitTrans();
    }

    @Test
    public void markSentRefusals() throws Exception {
        saved("S1", "+", "1");
        saved("S2", "-", "0");
        rq.supplier("sSupplier", "S3", "sCompnyID", "C001", "cReversex", "+", "cSendStat", "0"); //not saved yet

        assertEquals("This supplier was already marked as sent.", rq.markSupplierSent(0).get("message"));
        assertEquals("Only a saved, invited supplier can be marked as sent.", rq.markSupplierSent(1).get("message"));
        assertEquals("Only a saved, invited supplier can be marked as sent.", rq.markSupplierSent(2).get("message"));
        assertEquals("Select a supplier first.", rq.markSupplierSent(3).get("message"));

        master.setTransactionStatus(POQuotationRequestStatus.OPEN);
        assertEquals("Only the suppliers of a confirmed request can be marked as sent.", rq.markSupplierSent(0).get("message"));
        rq.mode(EditMode.UPDATE);
        assertEquals("Save the request first.", rq.markSupplierSent(0).get("message"));
        verify(gr, never()).executeQuery(anyString(), anyString(), anyString(), anyString(), anyString());
    }
}
