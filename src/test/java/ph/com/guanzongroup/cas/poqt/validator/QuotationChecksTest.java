package ph.com.guanzongroup.cas.poqt.validator;

import static org.junit.Assert.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Date;
import java.sql.ResultSet;
import java.util.ArrayList;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.iface.GValidator;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Detail;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Master;

/** WI-0023 (supplier quotation rules, section 6): the save and confirm checks. */
public class QuotationChecksTest {

    private GRiderCAS gr;
    private ResultSet noRows;
    private Model_PO_Quotation_Master master;
    private final ArrayList<Object> lines = new ArrayList<>();

    @Before
    public void setUp() throws Exception {
        gr = mock(GRiderCAS.class);
        noRows = mock(ResultSet.class);
        when(gr.executeQuery(anyString())).thenReturn(noRows);

        master = mock(Model_PO_Quotation_Master.class);
        Date ldDate = Date.valueOf("2026-11-18");
        when(master.getTransactionNo()).thenReturn("Q1");
        when(master.getTransactionDate()).thenReturn(ldDate);
        when(master.getValidityDate()).thenReturn(Date.valueOf("2026-12-18"));
        when(master.getReferenceDate()).thenReturn(ldDate);
        when(master.getReferenceNo()).thenReturn("SUP-001");
        when(master.getIndustryId()).thenReturn("02");
        when(master.getCompanyId()).thenReturn("0001");
        when(master.getCategoryCode()).thenReturn("0002");
        when(master.getBranchCode()).thenReturn("M001");
        when(master.getSourceNo()).thenReturn("RQ1");
        when(master.getSourceCode()).thenReturn("POQR");
        when(master.getSupplierId()).thenReturn("C001");
        when(master.getTerm()).thenReturn("T001");
        when(master.getGrossAmount()).thenReturn(100.0);
        when(master.getTransactionTotal()).thenReturn(100.0);
        when(master.getPrepared()).thenReturn("user");
        when(master.getModifyingId()).thenReturn("user");
        when(master.getTransactionStatus()).thenReturn("0");
        lines.add(line("+", "Pen", 10.0, 0.0, 0.0));
    }

    private static Model_PO_Quotation_Detail line(String fsReverse, String fsName, double fnPrice, double fnRate, double fnAmount) {
        Model_PO_Quotation_Detail lo = mock(Model_PO_Quotation_Detail.class);
        when(lo.getValue("cReversex")).thenReturn(fsReverse);
        when(lo.getDescription()).thenReturn(fsName);
        when(lo.getUnitPrice()).thenReturn(fnPrice);
        when(lo.getDiscountRate()).thenReturn(fnRate);
        when(lo.getDiscountAmount()).thenReturn(fnAmount);
        return lo;
    }

    private JSONObject check(String fsIndustry, String fsStatus) {
        GValidator lo = QuotationValidators.quotation(fsIndustry);
        lo.setApplicationDriver(gr);
        lo.setTransactionStatus(fsStatus);
        lo.setMaster(master);
        lo.setDetail(lines);
        return lo.validate();
    }

    private String message(String fsStatus) {
        JSONObject loJSON = check("02", fsStatus);
        return "success".equals(loJSON.get("result")) ? "ok" : (String) loJSON.get("message");
    }

    // ---------------------------------------------------------------- save
    @Test
    public void savePasses() {
        assertEquals("ok", message("0"));
    }

    @Test
    public void referenceDateNotAfterTransactionDate() {
        when(master.getReferenceDate()).thenReturn(Date.valueOf("2026-11-19"));
        assertEquals("The reference date cannot be later than the transaction date.", message("0"));
    }

    @Test
    public void discountRateAndAmount() {
        lines.set(0, line("+", "Pen", 10.0, 101.0, 0.0));
        assertEquals("The discount rate of Pen must be from 0 to 100.", message("0"));
        lines.set(0, line("+", "Pen", 10.0, -1.0, 0.0));
        assertEquals("The discount rate of Pen must be from 0 to 100.", message("0"));
        lines.set(0, line("+", "Pen", 10.0, 50.0, 6.0));
        assertEquals("The discount of Pen is more than its unit price.", message("0"));
        lines.set(0, line("+", "Pen", 10.0, 0.0, -1.0));
        assertEquals("The discount of Pen cannot be negative.", message("0"));
        lines.set(0, line("+", "Pen", 10.0, 50.0, 5.0)); //exactly the unit price
        assertEquals("ok", message("0"));
        //a removed line is not checked
        lines.set(0, line("-", "Pen", 10.0, 150.0, 99.0));
        assertEquals("ok", message("0"));
    }

    @Test
    public void directQuotationNeedsAReason() {
        when(master.getSourceNo()).thenReturn("");
        when(master.getRemarks()).thenReturn(" ");
        assertEquals("Please enter the reason for this direct quotation in the remarks.", check("09", "0").get("message"));
        when(master.getRemarks()).thenReturn("Urgent, no request");
        assertEquals("success", check("09", "0").get("result"));
    }

    @Test
    public void referenceUniquePerSupplier() throws Exception {
        ResultSet loFound = mock(ResultSet.class);
        when(loFound.next()).thenReturn(true);
        when(loFound.getString("sTransNox")).thenReturn("Q0");
        when(gr.executeQuery(anyString())).thenReturn(loFound);
        assertEquals("The supplier's reference no. SUP-001 is already on quotation Q0.", message("0"));
        verify(gr).executeQuery(contains("WHERE sSupplier = 'C001' AND sReferNox = 'SUP-001' AND sTransNox <> 'Q1'"
                + " AND cTranStat NOT IN ('3', '4')"));

        when(gr.executeQuery(anyString())).thenReturn(null);
        assertEquals("Unable to check the supplier's reference no.", message("0"));
    }

    @Test
    public void blankReferenceIsNotLookedUp() throws Exception {
        when(master.getReferenceNo()).thenReturn("");
        assertEquals("ok", message("0"));
        verify(gr, never()).executeQuery(anyString());
    }

    // ------------------------------------------------------------- confirm
    @Test
    public void confirmChecksForBothConfirmAndSubmit() {
        for (String lsStatus : new String[]{"1", "A"}) {
            assertEquals("ok", message(lsStatus));

            when(master.getReferenceNo()).thenReturn(" ");
            assertEquals("Please enter the supplier's reference no. before confirming.", message(lsStatus));
            when(master.getReferenceNo()).thenReturn("SUP-001");

            when(master.getValidityDate()).thenReturn(Date.valueOf("2026-11-17"));
            assertEquals("The validity date cannot be earlier than the transaction date.", message(lsStatus));
            when(master.getValidityDate()).thenReturn(Date.valueOf("1900-01-01"));
            assertEquals("Invalid Validity Date.", message(lsStatus));
            when(master.getValidityDate()).thenReturn(Date.valueOf("2026-11-18")); //same day is fine
            assertEquals("ok", message(lsStatus));

            lines.add(line("+", "Ink", 0.0, 0.0, 0.0));
            assertEquals("Please enter the unit price of Ink.", message(lsStatus));
            lines.remove(1);
            lines.add(line("-", "Ink", 0.0, 0.0, 0.0)); //removed: not checked
            assertEquals("ok", message(lsStatus));
            lines.remove(1);
        }
    }

    // ------------------------------------------------------ WI-0023 slice 2
    @Test
    public void openQuotationSavesWithoutPrices() {
        //an invited supplier's quotation starts with no prices (D7)
        when(master.getGrossAmount()).thenReturn(0.0);
        when(master.getTransactionTotal()).thenReturn(0.0);
        assertEquals("ok", message("0"));
        when(master.getTransactionTotal()).thenReturn(-1.0);
        assertEquals("Invalid net total.", message("0"));
        when(master.getTransactionTotal()).thenReturn(0.0);
        when(master.getGrossAmount()).thenReturn(-1.0);
        assertEquals("Invalid transaction total.", message("0"));
    }

    @Test
    public void confirmNeedsTotalsAboveZero() {
        for (String lsStatus : new String[]{"1", "A"}) {
            when(master.getGrossAmount()).thenReturn(0.0);
            assertEquals("Invalid transaction total.", message(lsStatus));
            when(master.getGrossAmount()).thenReturn(100.0);
            when(master.getTransactionTotal()).thenReturn(0.0);
            assertEquals("Invalid net total.", message(lsStatus));
            when(master.getTransactionTotal()).thenReturn(100.0);
        }
    }

    @Test
    public void everyIndustryMayQuoteDirect() {
        when(master.getSourceNo()).thenReturn("");
        when(master.getSourceCode()).thenReturn("");
        when(master.getRemarks()).thenReturn("Urgent, no request");
        for (String lsIndustry : new String[]{"01", "02", "03", "04", "05", "07", "09", "99"}) {
            assertEquals(lsIndustry, "success", check(lsIndustry, "0").get("result"));
        }
    }

    private Model_PO_Quotation_Detail stock(String fsReverse, String fsStock, String fsName) {
        Model_PO_Quotation_Detail lo = line(fsReverse, fsName, 10.0, 0.0, 0.0);
        when(lo.getStockId()).thenReturn(fsStock);
        return lo;
    }

    @Test
    public void directItemsAreActiveItemsOfTheCategory() throws Exception {
        when(master.getSourceNo()).thenReturn("");
        when(master.getRemarks()).thenReturn("Urgent, no request");
        lines.clear();
        lines.add(stock("+", "ST01", "Helmet"));
        lines.add(stock("+", "ST02", "Gloves"));
        lines.add(stock("+", "ST01", "Helmet")); //asked once
        lines.add(stock("-", "ST09", "Removed")); //removed: not checked
        lines.add(stock("+", "", "Free text")); //no stock item: not checked

        ResultSet loFound = mock(ResultSet.class);
        when(loFound.next()).thenReturn(true, false);
        when(loFound.getString("sStockIDx")).thenReturn("ST01");
        when(gr.executeQuery(contains("FROM Inventory"))).thenReturn(loFound);
        assertEquals("Gloves is not an active item of this quotation's category.", message("0"));
        verify(gr).executeQuery("SELECT sStockIDx FROM Inventory WHERE sStockIDx IN ('ST01', 'ST02')"
                + " AND sCategCd1 = '0002' AND cRecdStat = '1'");

        ResultSet loBoth = mock(ResultSet.class);
        when(loBoth.next()).thenReturn(true, true, false);
        when(loBoth.getString("sStockIDx")).thenReturn("ST01", "ST02");
        when(gr.executeQuery(contains("FROM Inventory"))).thenReturn(loBoth);
        assertEquals("ok", message("0"));

        when(gr.executeQuery(contains("FROM Inventory"))).thenReturn(null);
        assertEquals("Unable to check the items of this quotation.", message("0"));
    }

    @Test
    public void requestItemsAreNotLookedUp() throws Exception {
        lines.clear();
        lines.add(stock("+", "ST01", "Helmet"));
        assertEquals("ok", message("0"));
        verify(gr, never()).executeQuery(contains("FROM Inventory"));
    }

    @Test
    public void submittedOnlyFromOpen() {
        when(master.getTransactionStatus()).thenReturn("1");
        assertEquals("Only an open quotation can be submitted for approval.", message("A"));
    }
}
