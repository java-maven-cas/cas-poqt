package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.row;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.rows;

import java.sql.Date;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.sf.jasperreports.engine.JasperPrint;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;

/** WI-0023 slice 5 (SQ-FR-022, SQ-FR-024/025, SQ-BR-030): the quotation reports. */
public class QuotationReportsTest {

    private static final String JOINS = " LEFT JOIN Client_Master c ON c.sClientID = a.sSupplier"
            + " LEFT JOIN Industry d ON d.sIndstCdx = a.sIndstCdx"
            + " LEFT JOIN Category j ON j.sCategrCd = a.sCategrCd"
            + " LEFT JOIN Branch g ON g.sBranchCd = a.sBranchCd"
            + " LEFT JOIN Term t ON t.sTermCode = a.sTermCode";

    private static QuotationReports.Filter scoped() {
        return new QuotationReports.Filter("2026-11-01", "2026-11-30").scope("02", "0000003", "M001").supplier("Acme");
    }

    /** A quotation line row as linesSQL returns it. */
    private static Map<String, Object> line(String fsTransNo, String fsSource, String fsStatus, int fnEntry, String fsStock,
            String fsReplace, double fnQuantity, double fnPrice, double fnRate, double fnAmount) {
        return row("sTransNox", fsTransNo, "dTransact", Date.valueOf("2026-11-0" + fnEntry), "sReferNox", "R-" + fsTransNo,
                "sSourceNo", fsSource, "sSourceCd", fsSource.isEmpty() ? "" : "POQR", "sIndstCdx", "02",
                "sCategrCd", "0000003", "sBranchCd", "M001", "dValidity", Date.valueOf("2026-12-31"), "nTranTotl", 1000.0,
                "cTranStat", fsStatus, "xSupplier", "Supplier " + fsTransNo, "xCategory", "Spare Parts", "xBranchNm", "Main",
                "xTermNme", "30 days", "nEntryNox", fnEntry, "sStockIDx", fsStock, "sDescript", "Item " + fsStock,
                "sReplacID", fsReplace, "sReplacDs", fsReplace.isEmpty() ? "" : "Sub " + fsReplace,
                "nQuantity", fnQuantity, "nUnitPrce", fnPrice, "nDiscRate", fnRate, "nDiscAmtx", fnAmount);
    }

    @Test
    public void scopedFilterUsesExactCodesAndNamesOtherwise() {
        String lsScoped = scoped().condition();
        assertEquals("a.dTransact BETWEEN '2026-11-01' AND '2026-11-30' AND a.sIndstCdx = '02'"
                + " AND a.sCategrCd = '0000003' AND a.sBranchCd = 'M001' AND c.sCompnyNm LIKE '%Acme%'", lsScoped);
        String lsNames = new QuotationReports.Filter("2026-11-01", "2026-11-30").names("Moto", "", "Main").condition();
        assertEquals("a.dTransact BETWEEN '2026-11-01' AND '2026-11-30' AND d.sDescript LIKE '%Moto%'"
                + " AND g.sBranchNm LIKE '%Main%'", lsNames);
        assertEquals("", scoped().itemCondition());
        assertEquals(" AND (b.sDescript LIKE '%oil%' OR b.sReplacDs LIKE '%oil%')", scoped().item(" oil ").itemCondition());
    }

    @Test
    public void registerTagsDirectQuotations() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        String lsSQL = "SELECT a.sTransNox, a.dTransact, a.sReferNox, a.sSourceNo, a.sSourceCd, a.sIndstCdx, a.sCategrCd,"
                + " a.sBranchCd, a.dValidity, a.nTranTotl, a.cTranStat, IFNULL(c.sCompnyNm, '') xSupplier,"
                + " IFNULL(j.sDescript, '') xCategory, IFNULL(g.sBranchNm, '') xBranchNm, IFNULL(t.sDescript, '') xTermNme"
                + " FROM PO_Quotation_Master a" + JOINS
                + " WHERE " + scoped().condition() + " ORDER BY a.dTransact, a.sTransNox";
        assertEquals(lsSQL, QuotationReports.registerSQL(scoped()));
        when(loGRider.executeQuery(lsSQL)).thenReturn(rows(
                line("Q1", "RQ1", "2", 1, "ST01", "", 1, 1, 0, 0),
                line("Q2", "", "A", 2, "ST01", "", 1, 1, 0, 0)));

        List<QuotationReports.RegisterLine> laRows = QuotationReports.register(loGRider, scoped());
        assertEquals(2, laRows.size());
        assertEquals("RQ1", laRows.get(0).getSource());
        assertEquals("SELECTED", laRows.get(0).getStatus());
        assertEquals("Direct", laRows.get(1).getSource());
        assertEquals("FOR APPROVAL", laRows.get(1).getStatus());
        assertEquals("11/02/2026", laRows.get(1).getTransactionDate());
        assertEquals("12/31/2026", laRows.get(1).getValidity());

        JasperPrint loPrint = QuotationReports.fillRegister("Company", "Quotations dated", laRows);
        assertEquals(1, loPrint.getPages().size());
    }

    @Test
    public void comparisonMarksTheLowestNetPricePerRequestAndItem() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        String lsSQL = QuotationReports.linesSQL(scoped(), "1");
        assertTrue(lsSQL, lsSQL.contains(" AND a.cTranStat IN ('1')"));
        assertTrue(lsSQL, lsSQL.contains("JOIN PO_Quotation_Detail b ON b.sTransNox = a.sTransNox AND b.cReversex = '+'"
                + " AND b.nQuantity > 0"));
        when(loGRider.executeQuery(lsSQL)).thenReturn(rows(
                line("Q1", "RQ1", "1", 1, "ST01", "", 5, 100, 10, 0), //net 90
                line("Q2", "RQ1", "1", 1, "ST01", "", 5, 95, 0, 0), //net 95
                line("Q3", "", "1", 1, "ST01", "", 5, 99, 0, 0), //direct: its own group
                line("Q2", "RQ1", "1", 2, "ST02", "ST09", 1, 50, 0, 5))); //net 45, substitute

        List<QuotationReports.PriceLine> laRows = QuotationReports.comparison(loGRider, scoped());
        assertEquals(4, laRows.size());
        //direct group sorts before the request ("Direct|..." < "RQ1"), then per item by net price
        assertEquals("Q3", laRows.get(0).getTransactionNo());
        assertEquals("Direct", laRows.get(0).getSource());
        assertTrue(laRows.get(0).isLowest());
        assertEquals("Q1", laRows.get(1).getTransactionNo());
        assertEquals(90, laRows.get(1).getNetPrice(), 0.0001);
        assertEquals("Lowest", laRows.get(1).getLowestText());
        assertEquals("Q2", laRows.get(2).getTransactionNo());
        assertFalse(laRows.get(2).isLowest());
        assertEquals("Item ST02 (substitute: Sub ST09)", laRows.get(3).getItem());
        assertEquals(45, laRows.get(3).getNetPrice(), 0.0001);
        assertTrue(laRows.get(3).isLowest());

        assertNotNull(QuotationReports.fillComparison("Company", "", laRows));
    }

    @Test
    public void awardSummarySpreadsWhatWasOrderedOverTheLines() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        String lsLines = QuotationReports.linesSQL(scoped(), "2", "5");
        String lsOrdered = "SELECT y.sSourceNo, y.sStockIDx, SUM(y.nQuantity) nQuantity FROM PO_Master x"
                + " JOIN PO_Detail y ON y.sTransNox = x.sTransNox WHERE y.sSourceCd = 'POQt'"
                + " AND x.cTranStat NOT IN ('3', '4')"
                + " AND y.sSourceNo IN (SELECT a.sTransNox FROM PO_Quotation_Master a" + JOINS
                + " WHERE " + scoped().condition() + " AND a.cTranStat IN ('2', '5'))"
                + " GROUP BY y.sSourceNo, y.sStockIDx";
        assertEquals(lsOrdered, QuotationReports.orderedSQL(scoped()));
        when(loGRider.executeQuery(lsLines)).thenReturn(rows(
                line("Q1", "RQ1", "2", 1, "ST01", "", 3, 100, 10, 0),
                line("Q1", "RQ1", "2", 2, "ST01", "", 5, 100, 10, 0),
                line("Q2", "", "5", 1, "ST05", "ST06", 2, 20, 0, 0)));
        when(loGRider.executeQuery(lsOrdered)).thenReturn(rows(
                row("sSourceNo", "Q1", "sStockIDx", "ST01", "nQuantity", 4.0),
                row("sSourceNo", "Q2", "sStockIDx", "ST06", "nQuantity", 2.0)));

        List<QuotationReports.AwardLine> laRows = QuotationReports.awardSummary(loGRider, scoped());
        assertEquals(3, laRows.size());
        assertEquals(3, laRows.get(0).getOrdered(), 0);
        assertEquals(0, laRows.get(0).getRemaining(), 0);
        assertEquals(1, laRows.get(1).getOrdered(), 0);
        assertEquals(4, laRows.get(1).getRemaining(), 0);
        assertEquals(450, laRows.get(1).getAmount(), 0.0001); //5 x net 90
        assertEquals(2, laRows.get(2).getOrdered(), 0); //ordered under the substitute
        assertEquals("Direct", laRows.get(2).getSource());
        assertEquals("POSTED", laRows.get(2).getStatus());

        assertNotNull(QuotationReports.fillAwardSummary("Company", "", laRows));
    }

    @Test
    public void awardSummaryWithNoLinesSkipsTheOrderedQuery() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        when(loGRider.executeQuery(contains("JOIN PO_Quotation_Detail"))).thenReturn(rows());
        assertTrue(QuotationReports.awardSummary(loGRider, scoped()).isEmpty());
        verify(loGRider, never()).executeQuery(contains("FROM PO_Master x"));
    }

    @Test
    public void priceHistoryIsPerItemNewestFirst() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        QuotationReports.Filter loFilter = scoped().item("Item");
        String lsSQL = QuotationReports.linesSQL(loFilter, "1", "2", "5", "3");
        assertTrue(lsSQL, lsSQL.contains(" AND a.cTranStat IN ('1', '2', '5', '3')"
                + " AND (b.sDescript LIKE '%Item%' OR b.sReplacDs LIKE '%Item%')"));
        when(loGRider.executeQuery(lsSQL)).thenReturn(rows(
                line("Q1", "RQ1", "3", 1, "ST02", "", 1, 10, 0, 0),
                line("Q2", "RQ1", "2", 2, "ST01", "", 1, 12, 0, 0),
                line("Q3", "", "1", 3, "ST01", "", 1, 11, 0, 0)));

        List<QuotationReports.PriceLine> laRows = QuotationReports.priceHistory(loGRider, loFilter);
        assertEquals("Q3", laRows.get(0).getTransactionNo()); //Item ST01, newest
        assertEquals("Q2", laRows.get(1).getTransactionNo());
        assertEquals("Q1", laRows.get(2).getTransactionNo()); //Item ST02
        assertEquals("CANCELLED", laRows.get(2).getStatus());

        assertNotNull(QuotationReports.fillPriceHistory("Company", "", laRows));
        assertNotNull(QuotationReports.fillPriceHistory("Company", "", new ArrayList<>())); //no data page
    }

    @Test
    public void aFailedQueryIsAnError() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        when(loGRider.executeQuery(anyString())).thenReturn(null);
        try {
            QuotationReports.register(loGRider, scoped());
            fail("expected SQLException");
        } catch (SQLException ex) {
            assertEquals("Unable to load the report.", ex.getMessage());
        }
    }

    @Test
    public void columnsFitTheLandscapePage() {
        for (RequestReports.Column[] laColumns : new RequestReports.Column[][]{QuotationReports.REGISTER_COLUMNS,
            QuotationReports.COMPARISON_COLUMNS, QuotationReports.AWARD_COLUMNS, QuotationReports.PRICE_COLUMNS}) {
            int lnWidth = 0;
            for (RequestReports.Column loColumn : laColumns) {
                lnWidth += loColumn.width;
            }
            assertEquals(802, lnWidth);
        }
    }
}
