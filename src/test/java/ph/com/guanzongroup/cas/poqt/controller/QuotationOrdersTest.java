package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.row;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.rows;

import java.sql.SQLException;
import java.util.Map;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;

/** WI-0023 slice 4 (SQ-FR-019, SQ-BR-027, SQ-SF-014): awarded, ordered, remaining. */
public class QuotationOrdersTest {

    private static Map<String, Object> line(int fnEntry, String fsStock, String fsReplace, double fnQuantity) {
        return row("nEntryNox", fnEntry, "sStockIDx", fsStock, "sDescript", "Item " + fsStock,
                "sReplacID", fsReplace, "sReplacDs", fsReplace.isEmpty() ? "" : "Sub " + fsReplace, "nQuantity", fnQuantity);
    }

    @SafeVarargs
    private static GRiderCAS driver(Map<String, Object>[] faLines, Map<String, Object>... faOrdered) throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        when(loGRider.executeQuery(contains("FROM PO_Quotation_Detail"))).thenReturn(rows(faLines));
        when(loGRider.executeQuery(contains("FROM PO_Master"))).thenReturn(rows(faOrdered));
        return loGRider;
    }

    @SafeVarargs
    private static Map<String, Object>[] lines(Map<String, Object>... faLines) {
        return faLines;
    }

    @Test
    public void awardedOrderedAndRemaining() throws Exception {
        GRiderCAS loGRider = driver(lines(line(1, "ST01", "", 10), line(2, "ST09", "ST02", 4)),
                row("sStockIDx", "ST01", "nQuantity", 6.0));
        QuotationOrders lo = QuotationOrders.load(loGRider, "Q1", "PO1");

        assertEquals(2, lo.getLines().size());
        assertEquals("ST02", lo.getLines().get(1).getStockId()); //the substitute is what a PO orders
        assertEquals("Sub ST02", lo.getLines().get(1).getDescription());
        assertEquals(6, lo.getLines().get(0).getOrdered(), 0);
        assertEquals(4, lo.getLines().get(0).getRemaining(), 0);
        assertEquals(4, lo.getRemaining("ST02"), 0);
        assertTrue(lo.isAwarded("ST02"));
        assertFalse(lo.isAwarded("ST09"));
        assertFalse(lo.isFullyOrdered());

        lo.add("ST01", 4).add("ST02", 4);
        assertTrue(lo.isFullyOrdered());
        assertEquals(0, lo.getRemaining("ST01"), 0);

        verify(loGRider).executeQuery("SELECT nEntryNox, sStockIDx, sDescript, sReplacID, sReplacDs, nQuantity"
                + " FROM PO_Quotation_Detail WHERE sTransNox = 'Q1' AND cReversex = '+' AND nQuantity > 0"
                + " ORDER BY nEntryNox");
        verify(loGRider).executeQuery("SELECT b.sStockIDx, SUM(b.nQuantity) AS nQuantity FROM PO_Master a"
                + " JOIN PO_Detail b ON b.sTransNox = a.sTransNox WHERE b.sSourceNo = 'Q1' AND b.sSourceCd = 'POQt'"
                + " AND a.cTranStat NOT IN ('3', '4') AND a.sTransNox <> 'PO1' GROUP BY b.sStockIDx");
    }

    @Test
    public void anItemOnTwoLinesIsFilledInLineOrder() throws Exception {
        QuotationOrders lo = QuotationOrders.load(driver(lines(line(1, "ST01", "", 3), line(2, "ST01", "", 5)),
                row("sStockIDx", "ST01", "nQuantity", 4.0)), "Q1", null);
        assertEquals(3, lo.getLines().get(0).getOrdered(), 0);
        assertEquals(1, lo.getLines().get(1).getOrdered(), 0);
        assertEquals(8, lo.getAwarded("ST01"), 0);
        assertEquals(4, lo.getRemaining("ST01"), 0);
    }

    @Test
    public void overOrderedShowsOnTheLastLine() throws Exception {
        QuotationOrders lo = QuotationOrders.load(driver(lines(line(1, "ST01", "", 3)),
                row("sStockIDx", "ST01", "nQuantity", 5.0)), "Q1", "");
        assertEquals(5, lo.getLines().get(0).getOrdered(), 0);
        assertEquals(0, lo.getLines().get(0).getRemaining(), 0);
        assertTrue(lo.isFullyOrdered());
    }

    @Test
    public void nothingAwardedIsNeverFullyOrdered() throws Exception {
        assertFalse(QuotationOrders.load(driver(lines()), "Q1", null).isFullyOrdered());
    }

    @Test
    public void aFailedQueryIsAnError() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        when(loGRider.executeQuery(anyString())).thenReturn(null);
        try {
            QuotationOrders.load(loGRider, "Q1", null);
            fail("expected SQLException");
        } catch (SQLException ex) {
            assertEquals("Unable to load the ordered quantities of the quotation.", ex.getMessage());
        }
    }
}
