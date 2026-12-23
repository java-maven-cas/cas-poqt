package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.row;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.rows;

import java.sql.Date;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Map;
import net.sf.jasperreports.engine.JasperPrint;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;

/** WI-0023 slice 5 (SQ-FR-021, SQ-BR-035): the quotation printout. */
public class QuotationPrintTest {

    private static final String ENCRYPTED = "0123456789ABCDEF0123456789ABCDEF";

    private static Map<String, Object> master(String fsStatus, String fsSource, String fsPrepared) {
        return row("sTransNox", "Q1", "dTransact", Date.valueOf("2026-11-20"), "sReferNox", "SUP-77",
                "dReferDte", Date.valueOf("1900-01-01"), "dValidity", Date.valueOf("2026-12-31"), "sSourceNo", fsSource,
                "sRemarksx", "Urgent", "cTranStat", fsStatus, "nGrossAmt", 1000.0, "nDiscount", 0.0, "nAddDiscx", 50.0,
                "nVATRatex", 12.0, "nVATAmtxx", 101.79, "cVATAdded", "0", "nFreightx", 0.0, "nTWithHld", 0.0,
                "nTranTotl", 950.0, "sPrepared", fsPrepared, "dPrepared", Timestamp.valueOf("2026-11-20 14:05:00"),
                "xSupplier", "Acme Trading", "xTermNme", "30 days", "xBranchNm", "Main", "xCategory", "Spare Parts",
                "xCompany", "Guanzon Merchandising");
    }

    private static GRiderCAS driver(Map<String, Object> foMaster) throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        when(loGRider.executeQuery(QuotationPrint.masterSQL("Q1"))).thenReturn(rows(foMaster));
        when(loGRider.executeQuery(QuotationPrint.linesSQL("Q1"))).thenReturn(rows(
                row("nEntryNox", 1, "sStockIDx", "ST01", "sDescript", "Oil filter", "sReplacID", "", "sReplacDs", "",
                        "nQuantity", 10.0, "nUnitPrce", 100.0, "nDiscRate", 10.0, "nDiscAmtx", 0.0),
                row("nEntryNox", 2, "sStockIDx", "ST02", "sDescript", "Spark plug", "sReplacID", "ST09",
                        "sReplacDs", "Spark plug B", "nQuantity", 2.0, "nUnitPrce", 50.0, "nDiscRate", 0.0, "nDiscAmtx", 5.0)));
        when(loGRider.Decrypt(ENCRYPTED)).thenReturn("M001111001");
        when(loGRider.executeQuery(QuotationPrint.userSQL("M001111001"))).thenReturn(rows(row("sCompnyNm", "Ana Encoder")));
        when(loGRider.executeQuery(QuotationPrint.userSQL("M001222002"))).thenReturn(rows(row("sCompnyNm", "Ben Supervisor")));
        when(loGRider.executeQuery(QuotationPrint.userSQL("M001333003"))).thenReturn(rows(row("sCompnyNm", "Cid Approver")));
        return loGRider;
    }

    @Test
    public void aSelectedQuotationPrintsEverySignatory() throws Exception {
        GRiderCAS loGRider = driver(master("2", "RQ1", ENCRYPTED));
        when(loGRider.executeQuery(QuotationPrint.historySQL("Q1", "1"))).thenReturn(rows(
                row("sModified", "M001222002", "dModified", Timestamp.valueOf("2026-11-21 09:30:00"))));
        when(loGRider.executeQuery(QuotationPrint.historySQL("Q1", "2"))).thenReturn(rows(
                row("sModified", "M001333003", "dModified", Timestamp.valueOf("2026-11-22 16:45:00"))));

        QuotationPrint loPrint = QuotationPrint.load(loGRider, "Q1");
        assertEquals("Acme Trading", loPrint.getHeader("sSupplier"));
        assertEquals("RQ1", loPrint.getHeader("sSource"));
        assertEquals("SELECTED", loPrint.getHeader("sStatus"));
        assertEquals("", loPrint.getHeader("sReferDate")); //1900-01-01 is no date
        assertEquals("12/31/2026", loPrint.getHeader("sValidity"));
        assertEquals(950.0, (Double) loPrint.getHeader("nTranTotl"), 0); //as saved, not recomputed
        assertEquals("VAT inclusive", loPrint.getHeader("sVATAdded"));

        assertEquals(2, loPrint.getLines().size());
        assertEquals(90, loPrint.getLines().get(0).getNetPrice(), 0.0001);
        assertEquals(900, loPrint.getLines().get(0).getAmount(), 0.0001);
        assertEquals("Spark plug (substitute: Spark plug B)", loPrint.getLines().get(1).getItem());
        assertEquals(90, loPrint.getLines().get(1).getAmount(), 0.0001); //2 x (50 - 5)

        assertEquals("Ana Encoder", loPrint.getEncoder().getName());
        assertEquals("11/20/2026 02:05 PM", loPrint.getEncoder().getWhen());
        assertEquals("Ben Supervisor", loPrint.getConfirmer().getName());
        assertEquals("11/21/2026 09:30 AM", loPrint.getConfirmer().getWhen());
        assertEquals("Cid Approver", loPrint.getApprover().getName());

        JasperPrint loReport = loPrint.fill();
        assertEquals(1, loReport.getPages().size());
    }

    @Test
    public void stepsNotYetDonePrintBlank() throws Exception {
        GRiderCAS loGRider = driver(master("0", "", "M001111001"));
        QuotationPrint loPrint = QuotationPrint.load(loGRider, "Q1");
        assertEquals("Direct", loPrint.getHeader("sSource"));
        assertEquals("Ana Encoder", loPrint.getEncoder().getName()); //a plain user ID is not decrypted
        assertEquals("", loPrint.getConfirmer().getName());
        assertEquals("", loPrint.getApprover().getWhen());
        verify(loGRider, never()).executeQuery(contains("Transaction_Status_History"));
        assertEquals(1, loPrint.fill().getPages().size());
    }

    @Test
    public void aConfirmedQuotationWithoutHistoryPrintsBlank() throws Exception {
        GRiderCAS loGRider = driver(master("1", "RQ1", ""));
        when(loGRider.executeQuery(QuotationPrint.historySQL("Q1", "1"))).thenReturn(rows());
        QuotationPrint loPrint = QuotationPrint.load(loGRider, "Q1");
        assertEquals("", loPrint.getEncoder().getName());
        assertEquals("", loPrint.getConfirmer().getName());
        assertEquals("", loPrint.getConfirmer().getWhen());
        verify(loGRider, never()).executeQuery(QuotationPrint.historySQL("Q1", "2"));
    }

    @Test
    public void historyIsTheLatestActiveChange() {
        assertEquals("SELECT sModified, dModified FROM Transaction_Status_History"
                + " WHERE sTableNme = 'PO_Quotation_Master' AND sSourceNo = 'Q1' AND cRefrStat = '2'"
                + " AND cTranStat = '1' ORDER BY dModified DESC LIMIT 1", QuotationPrint.historySQL("Q1", "2"));
    }

    @Test
    public void anUnknownQuotationIsAnError() throws Exception {
        GRiderCAS loGRider = mock(GRiderCAS.class);
        when(loGRider.executeQuery(QuotationPrint.masterSQL("Q9"))).thenReturn(rows());
        try {
            QuotationPrint.load(loGRider, "Q9");
            fail("expected SQLException");
        } catch (SQLException ex) {
            assertEquals("Quotation Q9 was not found.", ex.getMessage());
        }
    }
}
