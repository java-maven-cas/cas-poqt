package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.ok;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.row;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.rows;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.simple.JSONObject;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.constant.EditMode;
import ph.com.guanzongroup.cas.poqt.status.POQuotationRequestStatus;

/** WI-0022 slice 2: served quantity, closing and stock position of a request. */
public class RequestServingTest extends RequestTestBase {

    private static RequestServing.Line line(int fnEntry, String fsStock, double fnRequested, double fnServed) {
        return new RequestServing.Line(fnEntry, fsStock, "Item " + fnEntry, fnRequested, fnServed);
    }

    // ---------------------------------------------------------------------
    // RequestServing
    // ---------------------------------------------------------------------
    @Test
    public void lineArithmetic() {
        RequestServing.Line lo = line(1, "S1", 5, 2);
        assertEquals(3.0, lo.unserved(), 0.001);
        assertFalse(lo.isServed());
        assertEquals(0.0, line(1, "S1", 5, 7).unserved(), 0.001); //older over-served rows
        assertTrue(line(1, "S1", 5, 5).isServed());
    }

    @Test
    public void fullyServed() {
        assertFalse(RequestServing.isFullyServed(new ArrayList<>()));
        assertFalse(RequestServing.isFullyServed(Arrays.asList(line(1, "S1", 5, 5), line(2, "S2", 3, 1))));
        assertTrue(RequestServing.isFullyServed(Arrays.asList(line(1, "S1", 5, 5), line(2, "S2", 3, 4))));
    }

    /** By stock ID; an item without one (older rows) by its description. */
    @Test
    public void matching() {
        RequestServing.Line loStock = line(1, "S1", 1, 0);
        RequestServing.Line loText = new RequestServing.Line(2, null, "Bond paper", 1, 0);
        List<RequestServing.Line> la = Arrays.asList(loStock, loText);
        assertSame(loStock, RequestServing.find(la, "S1", "anything"));
        assertSame(loText, RequestServing.find(la, "", "Bond paper"));
        assertSame(loText, RequestServing.find(la, null, "Bond paper"));
        assertNull(RequestServing.find(la, "S9", "Bond paper"));
        assertNull(RequestServing.find(la, "", "Pen"));
    }

    @Test
    public void servedSql() {
        String ls = RequestServing.servedExpression("r", "POQR", "Q1");
        assertTrue(ls, ls.contains("qm.sSourceNo = r.sTransNox AND qm.sSourceCd = 'POQR'"));
        assertTrue(ls, ls.contains("qm.cTranStat IN ('2', '5')"));
        assertTrue(ls, ls.contains("qm.sTransNox <> 'Q1'"));
        assertTrue(ls, ls.contains("IFNULL(qd.cReversex, '+') = '+'"));
        assertFalse(RequestServing.servedExpression("r", "POQR", "").contains("<>"));
        assertFalse(RequestServing.servedExpression("r", "POQR", null).contains("<>"));
        assertTrue(RequestServing.notFullyServedCondition("b", "POQR").startsWith("EXISTS (SELECT 1 FROM PO_Quotation_Request_Detail rq WHERE rq.sTransNox = b.sTransNox"));
        String lsPosition = RequestServing.stockPositionSQL("S1", "M001", "T1", "POQR");
        assertTrue(lsPosition, lsPosition.contains("i.sStockIDx = 'S1' AND i.sBranchCd = 'M001'"));
        assertTrue(lsPosition, lsPosition.contains("pm.cTranStat IN ('1', '2', '5', '6', '7')"));
        assertTrue(lsPosition, lsPosition.contains("om.sTransNox <> 'T1' AND om.cTranStat IN ('0', 'A', '1')"));
        assertTrue(RequestServing.stockPositionSQL("S1", "M001", null, "POQR").contains("om.sTransNox <> ''"));
    }

    @Test
    public void loadReadsRows() throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(rows(
                row("nEntryNox", 1, "sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 5.0, "nServedxx", 2.0),
                row("nEntryNox", 2, "sStockIDx", null, "sDescript", null, "nQuantity", 1.0, "nServedxx", 0.0)));
        List<RequestServing.Line> la = RequestServing.load(gr, TRANS_NO, "POQR", "");
        assertEquals(2, la.size());
        assertEquals(3.0, la.get(0).unserved(), 0.001);
        assertEquals("", la.get(1).stockId);
        verify(gr).executeQuery(contains("WHERE r.sTransNox = '" + TRANS_NO + "'"));

        when(gr.executeQuery(anyString())).thenReturn(null);
        try {
            RequestServing.load(gr, TRANS_NO, "POQR", "");
            org.junit.Assert.fail("a failed query is an error");
        } catch (SQLException ex) {
            assertTrue(ex.getMessage().contains(TRANS_NO));
        }
    }

    // ---------------------------------------------------------------------
    // POQuotationRequest
    // ---------------------------------------------------------------------
    @Test
    public void servedAndUnservedPerRow() throws Exception {
        req.line("nEntryNox", 1, "sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 5.0);
        req.line("nEntryNox", 2, "sStockIDx", "S2", "sDescript", "Ink", "nQuantity", 4.0);
        req.line("nEntryNox", 3, "sStockIDx", "S3", "sDescript", "Gone", "nQuantity", 4.0, "cReversex", "-");
        //not loaded yet: nothing served
        assertEquals(0.0, req.getServedQuantity(0), 0.001);
        assertEquals(5.0, req.getUnservedQuantity(0), 0.001);
        assertEquals(0.0, req.getUnservedQuantity(2), 0.001);

        when(gr.executeQuery(anyString())).thenReturn(rows(
                row("nEntryNox", 1, "sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 5.0, "nServedxx", 2.0),
                row("nEntryNox", 2, "sStockIDx", "S2", "sDescript", "Ink", "nQuantity", 4.0, "nServedxx", 4.0)));
        assertEquals("success", req.loadServedQuantities().get("result"));
        assertEquals(2.0, req.getServedQuantity(0), 0.001);
        assertEquals(3.0, req.getUnservedQuantity(0), 0.001);
        assertEquals(0.0, req.getUnservedQuantity(1), 0.001);

        when(gr.executeQuery(anyString())).thenThrow(new SQLException("offline"));
        assertEquals("offline", req.loadServedQuantities().get("message"));
        assertEquals(0.0, req.getServedQuantity(0), 0.001);
    }

    /** Records the automatic posting instead of saving it. */
    private class Closing extends TestRequest {

        final List<String> posted = new ArrayList<>();

        Closing() {
            super(gr, master);
        }

        @Override
        protected JSONObject statusChange(String fsTable, String fsTransNo, String fsRemarks, String fsStatus,
                boolean fbConfirmation) {
            posted.add(fsTransNo + "|" + fsStatus + "|" + fsRemarks);
            return ok();
        }
    }

    private void served(double fnServed) throws Exception {
        when(gr.executeQuery(anyString())).thenReturn(rows(
                row("nEntryNox", 1, "sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 5.0, "nServedxx", fnServed)));
    }

    /** IR-BR-021: a confirmed request is posted once fully served. */
    @Test
    public void closesWhenFullyServed() throws Exception {
        master.setTransactionStatus(POQuotationRequestStatus.CONFIRMED);
        Closing lo = new Closing();
        served(3.0);
        JSONObject loJSON = lo.syncServedStatus();
        assertEquals("success", loJSON.get("result"));
        assertEquals(false, loJSON.get("posted"));
        assertTrue(lo.posted.isEmpty());

        served(5.0);
        loJSON = lo.syncServedStatus();
        assertEquals(true, loJSON.get("posted"));
        assertEquals(TRANS_NO + "|2|Fully served by approved supplier quotations.", lo.posted.get(0));
    }

    /** Owner 2026-12-22: a posted request no longer fully served is reopened to Confirmed. */
    @Test
    public void reopensWhenNoLongerServed() throws Exception {
        master.setTransactionStatus(POQuotationRequestStatus.POSTED);
        Closing lo = new Closing();
        served(5.0);
        JSONObject loJSON = lo.syncServedStatus();
        assertEquals(false, loJSON.get("reopened"));
        assertTrue(lo.posted.isEmpty());

        served(3.0);
        loJSON = lo.syncServedStatus();
        assertEquals(true, loJSON.get("reopened"));
        assertEquals(false, loJSON.get("posted"));
        assertEquals(TRANS_NO + "|1|Reopened: a supplier quotation that served it was cancelled.", lo.posted.get(0));
    }

    @Test
    public void closeOnlyAConfirmedRequest() throws Exception {
        Closing lo = new Closing();
        for (String lsStatus : new String[]{POQuotationRequestStatus.OPEN, POQuotationRequestStatus.FOR_APPROVAL,
            POQuotationRequestStatus.CANCELLED, POQuotationRequestStatus.VOID}) {
            master.setTransactionStatus(lsStatus);
            assertEquals(false, lo.syncServedStatus().get("posted"));
        }
        assertTrue(lo.posted.isEmpty());

        lo.mode(EditMode.UNKNOWN);
        assertEquals("No transacton was loaded.", lo.syncServedStatus().get("message"));

        lo.mode(EditMode.READY);
        master.setTransactionStatus(POQuotationRequestStatus.CONFIRMED);
        when(gr.executeQuery(anyString())).thenThrow(new SQLException("offline"));
        assertEquals("offline", lo.syncServedStatus().get("message"));
    }

    /** Posting by hand only once fully served (the system normally does it). */
    @Test
    public void postNeedsFullyServed() throws Exception {
        master.setTransactionStatus(POQuotationRequestStatus.CONFIRMED);
        served(4.0);
        assertEquals("A request is posted automatically once approved supplier quotations serve all its items.",
                req.PostTransaction("").get("message"));
    }

    /** IR-FR-006: on hand, on order and other pending requests at the destination. */
    @Test
    public void stockPosition() throws Exception {
        req.line("nEntryNox", 1, "sStockIDx", "S1", "sDescript", "Pen", "nQuantity", 5.0);
        req.line("nEntryNox", 2, "sStockIDx", "", "sDescript", "", "nQuantity", 0.0);
        when(gr.executeQuery(anyString())).thenReturn(rows(row("nOnHandxx", 7.0, "nOnOrderx", 3.0, "nPendingx", 2.0)));
        JSONObject loJSON = req.getStockPosition(0);
        assertEquals("success", loJSON.get("result"));
        assertEquals(7.0, loJSON.get("nOnHand"));
        assertEquals(3.0, loJSON.get("nOnOrder"));
        assertEquals(2.0, loJSON.get("nPending"));
        verify(gr).executeQuery(contains("i.sStockIDx = 'S1' AND i.sBranchCd = 'M001'"));

        assertEquals("Select an item first.", req.getStockPosition(1).get("message"));
        when(gr.executeQuery(anyString())).thenReturn(rows());
        assertEquals("Unable to load the stock position.", req.getStockPosition(0).get("message"));
        when(gr.executeQuery(anyString())).thenReturn(null);
        assertEquals("Unable to load the stock position.", req.getStockPosition(0).get("message"));
        when(gr.executeQuery(anyString())).thenThrow(new SQLException("offline"));
        assertEquals("offline", req.getStockPosition(0).get("message"));
        master.setDestination("");
        assertEquals("Destination is not set.", req.getStockPosition(0).get("message"));
    }

    // ---------------------------------------------------------------------
    // WI-0022 section 10: linked quotations and the aging alert
    // ---------------------------------------------------------------------
    @Test
    public void linkedQuotations() throws Exception {
        String lsSQL = RequestServing.linkedQuotationsSQL(TRANS_NO, "POQR");
        assertTrue(lsSQL, lsSQL.contains("qm.sSourceNo = 'M00126000001' AND qm.sSourceCd = 'POQR'"));
        assertTrue(lsSQL, lsSQL.contains("IFNULL(qd.cReversex, '+') = '+'"));
        when(gr.executeQuery(lsSQL)).thenReturn(rows(
                row("sTransNox", "Q1", "dTransact", java.sql.Date.valueOf("2026-12-20"), "xSupplier", "Acme",
                        "cTranStat", "2", "dValidity", java.sql.Date.valueOf("2027-01-20"), "xItemDesc", "Pen",
                        "nQuantity", 3.0, "nUnitPrce", 10.5)));
        assertEquals("success", req.loadLinkedQuotations().get("result"));
        LinkedQuotation lo = req.getLinkedQuotations().get(0);
        assertEquals("Q1", lo.getTransactionNo());
        assertEquals("Acme", lo.getSupplier());
        assertEquals("SELECTED", lo.getStatusName()); //WI-0023 (D1)
        assertEquals(3.0, lo.getQuantity(), 0.001);
        assertEquals("FOR APPROVAL", LinkedQuotation.statusName("B"));

        when(gr.executeQuery(lsSQL)).thenReturn(null);
        assertEquals("error", req.loadLinkedQuotations().get("result"));
        assertTrue(req.getLinkedQuotations().isEmpty());
    }

    @Test
    public void overdueOnlyWhenConfirmedAndPastDue() throws Exception {
        //server date 2026-11-26 (RequestTestBase)
        master.setValue("dExpPurch", java.sql.Date.valueOf("2026-11-25"));
        assertFalse(req.isOverdue()); //open
        master.setTransactionStatus(POQuotationRequestStatus.CONFIRMED);
        assertTrue(req.isOverdue());
        master.setValue("dExpPurch", java.sql.Date.valueOf("2026-11-26"));
        assertFalse(req.isOverdue()); //due today
        master.setValue("dExpPurch", null);
        assertFalse(req.isOverdue());
        master.setValue("dExpPurch", java.sql.Date.valueOf("1900-01-01"));
        assertFalse(req.isOverdue());
        master.setValue("dExpPurch", java.sql.Date.valueOf("2026-11-01"));
        master.setTransactionStatus(POQuotationRequestStatus.POSTED);
        assertFalse(req.isOverdue());
    }
}