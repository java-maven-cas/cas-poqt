package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.model;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.ok;

import java.util.ArrayList;
import java.util.List;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Request_Detail;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Request_Master;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Request_Supplier;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;

/**
 * WI-0023 slice 2 (D7; SQ-BR-029, SQ-FR-006, SQ-FR-003): the quotation of an
 * invited supplier is created Open, and voided when the invitation is removed.
 */
public class QuotationInvitationTest extends QuotationTestBase {

    private POQuotationRequest request;
    private Model_PO_Quotation_Request_Supplier invite;
    private final List<String> statusChanges = new ArrayList<>();

    @Before
    public void setUpRequest() throws Exception {
        Model_PO_Quotation_Request_Master loRqMaster = model(Model_PO_Quotation_Request_Master.class,
                "sTransNox", "RQ0001", "sIndstCdx", "02", "sCategrCd", "0007", "sBranchCd", "B002");
        request = mock(POQuotationRequest.class);
        when(request.Master()).thenReturn(loRqMaster);
        when(request.getSourceCode()).thenReturn("POQR");
        when(request.loadServedQuantities()).thenReturn(ok());
        when(request.getDetailCount()).thenReturn(3);
        when(request.Detail(0)).thenReturn(model(Model_PO_Quotation_Request_Detail.class,
                "sStockIDx", "ST01", "sDescript", "Helmet"));
        when(request.Detail(1)).thenReturn(model(Model_PO_Quotation_Request_Detail.class,
                "sStockIDx", "ST02", "sDescript", "Gloves")); //fully served
        when(request.Detail(2)).thenReturn(model(Model_PO_Quotation_Request_Detail.class,
                "sStockIDx", "ST03", "sDescript", "Boots", "cReversex", "-")); //removed line
        when(request.getUnservedQuantity(0)).thenReturn(4.0);
        when(request.getUnservedQuantity(1)).thenReturn(0.0);
        when(request.getUnservedQuantity(2)).thenReturn(2.0);

        invite = model(Model_PO_Quotation_Request_Supplier.class, "sTransNox", "RQ0001", "sSupplier", "S1",
                "sCompnyID", "C009", "sAddrssID", "A1", "sContctID", "K1", "sTermCode", "T030");
        qt.mode(ph.com.guanzongroup.appdriver.constant.EditMode.UNKNOWN);
    }

    @Test
    public void invitedSupplierGetsAnOpenQuotation() throws Exception {
        qt.parentless();
        JSONObject loJSON = qt.createFromInvitation(request, invite);

        assertEquals("success", loJSON.get("result"));
        assertEquals(TRANS_NO, loJSON.get("sTransNox"));
        assertEquals("[new, addDetail, addDetail, save]", qt.calls.toString());
        assertTrue("joins the request's save", qt.withParent());
        //the request's industry, category and branch; the invited supplier
        assertEquals("02", qt.industry());
        assertEquals("0007", qt.category());
        assertEquals("C009", master.getCompanyId());
        assertEquals("S1", master.getSupplierId());
        assertEquals("A1", master.getAddressId());
        assertEquals("K1", master.getContactId());
        assertEquals("T030", master.getTerm());
        assertEquals("RQ0001", master.getSourceNo());
        assertEquals("POQR", master.getSourceCode());
        assertEquals("B002", master.getBranchCode());
        //the unserved, included items with the unserved quantity and no price
        assertEquals(2, qt.getDetailCount());
        assertEquals("ST01", qt.Detail(0).getStockId());
        assertEquals("Helmet", qt.Detail(0).getDescription());
        assertEquals(4.0, qt.Detail(0).getQuantity().doubleValue(), 0.0);
        assertEquals("", qt.Detail(1).getStockId()); //the empty last line
    }

    @Test
    public void nothingLeftToQuote() throws Exception {
        when(request.getUnservedQuantity(0)).thenReturn(0.0);
        assertEquals("Request RQ0001 has no item left to quote.",
                qt.createFromInvitation(request, invite).get("message"));
        assertEquals("[new, addDetail]", qt.calls.toString());
    }

    // ------------------------------------------------------ removed invitation
    private TestQuotation voiding() {
        return new TestQuotation(gr, master) {
            @Override
            public void resetMaster() {
                //keep the test's master
            }

            @Override
            protected JSONObject statusChange(String fsTable, String fsTransNo, String fsRemarks, String fsStatus,
                    boolean fbConfirm, boolean fbParent) {
                statusChanges.add(fsTransNo + " " + fsStatus + " " + fbParent + " " + fsRemarks);
                return ok();
            }
        };
    }

    @Test
    public void removedInvitationVoidsTheOpenQuotation() throws Exception {
        TestQuotation lo = voiding();
        JSONObject loJSON = lo.voidForRemovedInvitation(TRANS_NO, "Supplier removed from request RQ0001.");
        assertEquals("success", loJSON.get("result"));
        assertEquals("[open " + TRANS_NO + "]", lo.calls.toString());
        assertEquals("[" + TRANS_NO + " 4 true Supplier removed from request RQ0001.]", statusChanges.toString());
    }

    @Test
    public void quotationPastOpenIsNotVoided() throws Exception {
        for (String lsStatus : new String[]{POQuotationStatus.FOR_APPROVAL, POQuotationStatus.CONFIRMED,
            POQuotationStatus.APPROVED}) {
            master.setTransactionStatus(lsStatus);
            assertEquals("Quotation " + TRANS_NO + " of this supplier is already " + POQuotationStatus.name(lsStatus)
                    + "; the supplier can no longer be removed.",
                    voiding().voidForRemovedInvitation(TRANS_NO, "x").get("message"));
        }
        assertTrue(statusChanges.isEmpty());
    }
}
