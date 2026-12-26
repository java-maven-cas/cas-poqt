package ph.com.guanzongroup.cas.poqt.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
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
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.json;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.ok;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.row;
import static ph.com.guanzongroup.cas.poqt.controller.QtKit.rows;

import java.sql.Date;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.constant.UserRight;

/** WI-0023 slice 3 (rules section 5): compare and award supplier quotations. */
public class QuotationAwardTest {

    private static final Date VALID = Date.valueOf("2026-12-31");

    /** The award with the quotations and the approver prompt replaced. */
    private static class Awarding extends QuotationAward {

        final Map<String, POQuotation> quotations = new HashMap<>();
        JSONObject approver = json("result", "success", "sUserIDxx", "SUP1", "nUserLevl", "4");

        Awarding(GRiderCAS foGRider) {
            super(foGRider, null);
        }

        @Override
        protected POQuotation openQuotation(String fsTransNo) {
            return quotations.computeIfAbsent(fsTransNo, k -> {
                POQuotation lo = mock(POQuotation.class);
                try {
                    when(lo.selectForAward(any(), anyString())).thenReturn(ok());
                    when(lo.cancelNotAwarded(anyString())).thenReturn(ok());
                    when(lo.afterAward(anyString())).thenAnswer(i -> QtKit.json("result", "success", "message", i.getArgument(0)));
                } catch (Exception ex) {
                    throw new IllegalStateException(ex);
                }
                return lo;
            });
        }

        @Override
        protected JSONObject askApprover() {
            return approver;
        }
    }

    private GRiderCAS gr;
    private Awarding aw;

    @Before
    public void setUp() throws Exception {
        gr = mock(GRiderCAS.class);
        when(gr.getUserID()).thenReturn("U009");
        when(gr.getUserLevel()).thenReturn(UserRight.SUPERVISOR);
        when(gr.getBranchCode()).thenReturn("M001");
        when(gr.getServerDate()).thenReturn(Timestamp.valueOf("2026-11-26 10:00:00"));
        when(gr.Decrypt(anyString())).thenAnswer(i -> ((String) i.getArgument(0)).replace("encrypted:", ""));
        aw = new Awarding(gr);
    }

    private static Map<String, Object> start(String fsStatus, Date fdValidity, String fsSource, String fsSourceCd) {
        return row("sTransNox", "Q1", "cTranStat", fsStatus, "dValidity", fdValidity, "sSourceNo", fsSource,
                "sSourceCd", fsSourceCd, "sIndstCdx", "02", "sCategrCd", "0007", "sBranchCd", "M001");
    }

    private static Map<String, Object> line(String fsTrans, String fsSupplier, int fnEntry, String fsStock, String fsName,
            double fnPrice, double fnRate, double fnAmount, String fsPrepared) {
        return row("sTransNox", fsTrans, "sSupplier", "S-" + fsSupplier, "xSupplier", fsSupplier, "xTermNme", "30 days",
                "nFreightx", 100.0, "dValidity", VALID, "nTranTotl", 5000.0, "sPrepared", fsPrepared, "sCategrCd", "0007",
                "nEntryNox", fnEntry, "sStockIDx", fsStock, "sDescript", fsName, "sReplacID", "", "sReplacDs", "",
                "nQuantity", 2.0, "nUnitPrce", fnPrice, "nDiscRate", fnRate, "nDiscAmtx", fnAmount);
    }

    /** Request RQ1: Q1 (A) and Q2 (B) quote the helmet and gloves; Q3 (C) only the helmet. */
    private void requestComparison() throws Exception {
        when(gr.executeQuery(contains("FROM PO_Quotation_Master WHERE sTransNox"))).thenReturn(
                rows(start("1", VALID, "RQ1", "POQR")));
        when(gr.executeQuery(contains("JOIN PO_Quotation_Detail"))).thenReturn(rows(
                line("Q1", "Alpha", 1, "ST01", "Helmet", 1000.0, 10.0, 0.0, "encrypted:U001"), //net 900
                line("Q1", "Alpha", 2, "ST02", "Gloves", 200.0, 0.0, 0.0, "encrypted:U001"), //net 200
                line("Q2", "Beta", 1, "ST01", "Helmet", 950.0, 0.0, 0.0, "encrypted:U002"), //net 950
                line("Q2", "Beta", 2, "ST02", "Gloves", 180.0, 0.0, 5.0, "encrypted:U002"), //net 175
                line("Q3", "Gamma", 1, "ST01", "Helmet", 990.0, 0.0, 0.0, "encrypted:U003"))); //net 990
        assertEquals("success", aw.loadForQuotation("Q1").get("result"));
    }

    // ------------------------------------------------------------ loading
    @Test
    public void loadsTheRequestsQuotationsAndAwardsTheLowest() throws Exception {
        requestComparison();
        assertEquals("RQ1", aw.getRequestNo());
        verify(gr).executeQuery(contains("WHERE a.cTranStat = '1' AND b.cReversex = '+' AND b.nQuantity > 0"
                + " AND a.dValidity >= '2026-11-26' AND a.sSourceNo = 'RQ1' AND a.sSourceCd = 'POQR'"));

        QuotationComparison lo = aw.getComparison();
        assertEquals(Arrays.asList("Q1", "Q2", "Q3"), lo.getQuotations());
        assertEquals(2, lo.getItems().size());
        QuotationComparison.Item loHelmet = lo.getItem("ST01");
        assertEquals(3, loHelmet.getOffers().size());
        assertEquals(900.0, loHelmet.getLowestNetPrice(), 0.0);
        assertEquals("Q1", loHelmet.getAwarded());
        assertEquals("Q2", lo.getItem("ST02").getAwarded());
        assertEquals(175.0, lo.getItem("ST02").getAwardedOffer().getNetPrice(), 0.0);
        assertEquals("Alpha", loHelmet.getOffers().get(0).getSupplier());
        assertEquals("30 days", loHelmet.getOffers().get(0).getTerm());
    }

    @Test
    public void onlyAConfirmedUnexpiredQuotationIsCompared() throws Exception {
        when(gr.executeQuery(contains("FROM PO_Quotation_Master WHERE sTransNox"))).thenReturn(
                rows(start("2", VALID, "RQ1", "POQR")));
        assertEquals("Only a confirmed quotation can be compared.", aw.loadForQuotation("Q1").get("message"));

        when(gr.executeQuery(contains("FROM PO_Quotation_Master WHERE sTransNox"))).thenReturn(
                rows(start("1", Date.valueOf("2026-11-25"), "RQ1", "POQR")));
        assertEquals("Quotation Q1 has expired and can no longer be compared.", aw.loadForQuotation("Q1").get("message"));

        when(gr.executeQuery(contains("FROM PO_Quotation_Master WHERE sTransNox"))).thenReturn(rows());
        assertEquals("Quotation Q1 was not found.", aw.loadForQuotation("Q1").get("message"));

        when(gr.executeQuery(anyString())).thenReturn(null);
        assertEquals("Unable to load quotation Q1.", aw.loadForQuotation("Q1").get("message"));
    }

    @Test
    public void directQuotationsQuotingTheSameItems() throws Exception {
        when(gr.executeQuery(contains("FROM PO_Quotation_Master WHERE sTransNox"))).thenReturn(
                rows(start("1", VALID, "", "")));
        when(gr.executeQuery(contains("JOIN PO_Quotation_Detail"))).thenReturn(rows(
                line("Q1", "Alpha", 1, "ST01", "Helmet", 1000.0, 0.0, 0.0, "U001"),
                line("Q2", "Beta", 1, "ST01", "Helmet", 950.0, 0.0, 0.0, "U002"),
                line("Q2", "Beta", 2, "ST05", "Jacket", 500.0, 0.0, 0.0, "U002"),
                line("Q4", "Delta", 1, "ST09", "Boots", 300.0, 0.0, 0.0, "U004"))); //no shared item
        assertEquals("success", aw.loadForQuotation("Q1").get("result"));
        assertEquals("", aw.getRequestNo());
        assertEquals(Arrays.asList("Q1", "Q2"), aw.getComparison().getQuotations());
        verify(gr).executeQuery(contains("AND IFNULL(a.sSourceNo, '') = '' AND a.sIndstCdx = '02'"
                + " AND a.sCategrCd = '0007' AND a.sBranchCd = 'M001'"));
    }

    // ------------------------------------------------------------ awarding
    @Test
    public void notTheLowestNeedsAReason() throws Exception {
        requestComparison();
        assertEquals("Please enter why Helmet is not awarded to the lowest net price.",
                aw.award("ST01", "Q2", " ").get("message"));
        assertEquals("Q1", aw.getComparison().getItem("ST01").getAwarded());
        assertEquals("success", aw.award("ST01", "Q2", "Faster delivery").get("result"));
        assertEquals("Faster delivery", aw.getComparison().getItem("ST01").getRemarks());
        assertEquals("Quotation Q9 does not quote Helmet.", aw.award("ST01", "Q9", "x").get("message"));
        assertEquals("The item is not in this comparison.", aw.award("ST99", "Q1", "").get("message"));
        //back to the lowest: no reason kept
        assertEquals("success", aw.award("ST01", "Q1", "ignored").get("result"));
        assertEquals("", aw.getComparison().getItem("ST01").getRemarks());
    }

    @Test
    public void approvingSelectsTheAwardedAndCancelsTheRest() throws Exception {
        requestComparison();
        aw.award("ST02", "Q1", "Same supplier as the helmet");

        JSONObject loJSON = aw.approveAward();
        assertEquals("The award was approved: 1 quotation(s) selected, 2 cancelled.", loJSON.get("message"));
        Set<Integer> laEntries = new LinkedHashSet<>(Arrays.asList(1, 2));
        verify(aw.quotations.get("Q1")).selectForAward(laEntries,
                "Awarded on the comparison of request RQ1. Gloves: Same supplier as the helmet");
        verify(aw.quotations.get("Q2")).cancelNotAwarded("Not awarded on the comparison of request RQ1.");
        verify(aw.quotations.get("Q3")).cancelNotAwarded("Not awarded on the comparison of request RQ1.");
        verify(aw.quotations.get("Q1")).afterAward(anyString());
        verify(gr).beginTrans("UPDATE STATUS", "Approve the award", "POQt", "RQ1");
        verify(gr).commitTrans();
        verify(gr, never()).rollbackTrans();
    }

    @Test
    public void splitAward() throws Exception {
        requestComparison(); //helmet Q1, gloves Q2
        assertEquals("The award was approved: 2 quotation(s) selected, 1 cancelled.", aw.approveAward().get("message"));
        verify(aw.quotations.get("Q1")).selectForAward(new LinkedHashSet<>(Arrays.asList(1)), "Awarded on the comparison of request RQ1.");
        verify(aw.quotations.get("Q2")).selectForAward(new LinkedHashSet<>(Arrays.asList(2)), "Awarded on the comparison of request RQ1.");
        verify(aw.quotations.get("Q3")).cancelNotAwarded(anyString());
    }

    @Test
    public void aFailedQuotationRollsBackTheAward() throws Exception {
        requestComparison();
        aw.openQuotation("Q2");
        when(aw.quotations.get("Q2").selectForAward(any(), anyString())).thenReturn(err("Too much for request RQ1"));
        assertEquals("Too much for request RQ1", aw.approveAward().get("message"));
        verify(gr).rollbackTrans();
        verify(gr, never()).commitTrans();
    }

    @Test
    public void approvalRefusals() throws Exception {
        requestComparison();
        aw.award("ST01", "", "");
        aw.award("ST02", "", "");
        assertEquals("Please award at least one item.", aw.approveAward().get("message"));

        //a reason given outside award() is still checked
        aw.getComparison().award("ST01", "Q3", "");
        assertEquals("Please enter why Helmet is not awarded to the lowest net price.", aw.approveAward().get("message"));
        verify(gr, never()).beginTrans(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    public void thePreparerDoesNotApproveTheAward() throws Exception {
        when(gr.getUserID()).thenReturn("U002"); //prepared Q2 (gloves)
        requestComparison();
        assertEquals("You prepared quotation Q2. Another approver has to approve this award.", aw.approveAward().get("message"));
        verify(gr, never()).beginTrans(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    public void anEncoderNeedsASupervisor() throws Exception {
        when(gr.getUserLevel()).thenReturn(UserRight.ENCODER);
        requestComparison();
        aw.approver = err("Approval was cancelled.");
        assertEquals("Approval was cancelled.", aw.approveAward().get("message"));

        aw.approver = json("result", "success", "sUserIDxx", "U001", "nUserLevl", "4"); //prepared Q1
        assertEquals("You prepared quotation Q1. Another approver has to approve this award.", aw.approveAward().get("message"));

        aw.approver = json("result", "success", "sUserIDxx", "SUP1", "nUserLevl", "4");
        assertEquals("success", aw.approveAward().get("result"));
        verify(aw.quotations.get("Q1")).setApproving("SUP1");
    }

    @Test
    public void substitutesMustBeActiveStockItems() throws Exception {
        when(gr.executeQuery(contains("FROM PO_Quotation_Master WHERE sTransNox"))).thenAnswer(
                i -> rows(start("1", VALID, "RQ1", "POQR"))); //loaded twice
        Map<String, Object> loLine = line("Q1", "Alpha", 1, "ST01", "Helmet", 1000.0, 0.0, 0.0, "U001");
        loLine.put("sReplacDs", "Helmet XL");
        when(gr.executeQuery(contains("JOIN PO_Quotation_Detail"))).thenReturn(rows(loLine));
        aw.loadForQuotation("Q1");
        assertEquals("The substitute Helmet XL for Helmet is not a stock item yet. Add it to stock before approving the award.",
                aw.approveAward().get("message"));

        loLine.put("sReplacID", "ST11");
        when(gr.executeQuery(contains("JOIN PO_Quotation_Detail"))).thenReturn(rows(loLine));
        aw.loadForQuotation("Q1");
        when(gr.executeQuery(contains("FROM Inventory"))).thenReturn(rows());
        assertEquals("The substitute Helmet XL for Helmet is not an active stock item of the quotation's category.",
                aw.approveAward().get("message"));
        verify(gr).executeQuery("SELECT sStockIDx FROM Inventory WHERE sStockIDx = 'ST11'"
                + " AND sCategCd1 = '0007' AND cRecdStat = '1'");

        when(gr.executeQuery(contains("FROM Inventory"))).thenReturn(rows(row("sStockIDx", "ST11")));
        assertEquals("success", aw.approveAward().get("result"));
    }

    /** Slice 4: an awarded item with no stock ID and no substitute cannot be ordered. */
    @Test
    public void awardedItemsMustBeStockItems() throws Exception {
        when(gr.executeQuery(contains("FROM PO_Quotation_Master WHERE sTransNox"))).thenAnswer(
                i -> rows(start("1", VALID, "RQ1", "POQR")));
        Map<String, Object> loLine = line("Q1", "Alpha", 1, "", "Safety rope", 1000.0, 0.0, 0.0, "U001");
        when(gr.executeQuery(contains("JOIN PO_Quotation_Detail"))).thenReturn(rows(loLine));
        aw.loadForQuotation("Q1");
        assertEquals("Safety rope is not a stock item yet. Add it to stock before approving the award, so it can be ordered.",
                aw.approveAward().get("message"));
    }

    @Test
    public void anExpiredQuotationIsNotApproved() throws Exception {
        requestComparison();
        when(gr.getServerDate()).thenReturn(Timestamp.valueOf("2027-01-05 08:00:00"));
        assertEquals("Quotation Q1 has expired. Load the comparison again.", aw.approveAward().get("message"));
    }

    @Test
    public void directAwardMessages() throws Exception {
        when(gr.executeQuery(contains("FROM PO_Quotation_Master WHERE sTransNox"))).thenReturn(
                rows(start("1", VALID, "", "")));
        when(gr.executeQuery(contains("JOIN PO_Quotation_Detail"))).thenReturn(rows(
                line("Q1", "Alpha", 1, "ST01", "Helmet", 1000.0, 0.0, 0.0, "U001"),
                line("Q2", "Beta", 1, "ST01", "Helmet", 950.0, 0.0, 0.0, "U002")));
        aw.loadForQuotation("Q1");
        aw.approveAward();
        verify(aw.quotations.get("Q2")).selectForAward(new LinkedHashSet<>(Arrays.asList(1)), "Awarded.");
        verify(aw.quotations.get("Q1")).cancelNotAwarded("Not awarded.");
        verify(gr).beginTrans(eq("UPDATE STATUS"), eq("Approve the award"), eq("POQt"), eq("Q1"));
        assertFalse(aw.getComparison().getItem("ST01").getOffers().get(0).isAwarded());
        assertTrue(aw.getComparison().getItem("ST01").getOffers().get(1).isLowest());
    }

    @Test
    public void descriptionOnlyLinesAreMatchedByDescription() {
        assertEquals("ST01", QuotationComparison.key(" ST01 ", "x"));
        assertEquals("d:paint, white", QuotationComparison.key("", " Paint, White ").toLowerCase());
        assertEquals(QuotationComparison.key(null, "Paint"), QuotationComparison.key("", " paint"));
    }

    @Test
    public void tiesAreAllLowest() throws Exception {
        when(gr.executeQuery(contains("FROM PO_Quotation_Master WHERE sTransNox"))).thenReturn(
                rows(start("1", VALID, "RQ1", "POQR")));
        when(gr.executeQuery(contains("JOIN PO_Quotation_Detail"))).thenReturn(rows(
                line("Q1", "Alpha", 1, "ST01", "Helmet", 1000.0, 10.0, 0.0, "U001"),
                line("Q2", "Beta", 1, "ST01", "Helmet", 950.0, 0.0, 50.0, "U002")));
        aw.loadForQuotation("Q1");
        QuotationComparison.Item lo = aw.getComparison().getItem("ST01");
        assertTrue(lo.getOffers().get(0).isLowest());
        assertTrue(lo.getOffers().get(1).isLowest());
        assertEquals("Q1", lo.getAwarded()); //the first on a tie
        assertEquals("success", aw.award("ST01", "Q2", "").get("result")); //also lowest: no reason needed
    }
}
