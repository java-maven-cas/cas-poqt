package ph.com.guanzongroup.cas.poqt.validator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Date;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Arrays;
import org.json.simple.JSONObject;
import org.junit.Before;
import org.junit.Test;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.constant.UserRight;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Request_Detail;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Request_Master;

/** WI-0022: the Internal Request rules of the quotation request validator. */
public class POQuotationRequestValidatorTest {

    private GRiderCAS gr;
    private Model_PO_Quotation_Request_Master master;
    private POQuotationRequestValidator validator;

    @Before
    public void setUp() throws Exception {
        gr = mock(GRiderCAS.class);
        when(gr.getServerDate()).thenReturn(Timestamp.valueOf("2026-12-22 10:00:00"));
        when(gr.getUserLevel()).thenReturn(UserRight.SUPERVISOR);

        master = mock(Model_PO_Quotation_Request_Master.class);
        when(master.getTransactionNo()).thenReturn("M00126000001");
        when(master.getTransactionDate()).thenReturn(Date.valueOf("2026-12-22"));
        when(master.getIndustryId()).thenReturn("01");
        when(master.getCategoryCode()).thenReturn("0001");
        when(master.getBranchCode()).thenReturn("M001");
        when(master.getCategoryLevel2()).thenReturn("0010");
        when(master.getInventoryTypeId()).thenReturn("0002");
        when(master.getDestination()).thenReturn("M001");
        when(master.getDepartmentId()).thenReturn("015");
        when(master.getPrepared()).thenReturn("U001");
        when(master.getModifyingId()).thenReturn("U001");
        when(master.getRemarks()).thenReturn("");
        when(master.getTransactionStatus()).thenReturn("0");

        validator = new POQuotationRequestValidator();
        validator.setApplicationDriver(gr);
        validator.setMaster(master);
        lines(line("S1", 2.0, 10.0, "+"));
    }

    private static Model_PO_Quotation_Request_Detail line(String fsStock, double fnQty, double fnPrice, String fsReverse) {
        Model_PO_Quotation_Request_Detail lo = mock(Model_PO_Quotation_Request_Detail.class);
        when(lo.getStockId()).thenReturn(fsStock);
        when(lo.getQuantity()).thenReturn(fnQty);
        when(lo.getUnitPrice()).thenReturn(fnPrice);
        when(lo.getValue("cReversex")).thenReturn(fsReverse);
        return lo;
    }

    private void lines(Model_PO_Quotation_Request_Detail... faLines) {
        validator.setDetail(new ArrayList<>(Arrays.asList((Object[]) faLines)));
    }

    private String save() {
        validator.setTransactionStatus("0");
        return (String) validator.validate().get("message");
    }

    @Test
    public void validRequestSaves() {
        validator.setTransactionStatus("0");
        assertEquals("success", validator.validate().get("result"));
    }

    /** IR-BR-002: the inventory type is required. */
    @Test
    public void inventoryTypeRequired() {
        when(master.getInventoryTypeId()).thenReturn("");
        assertEquals("Inventory type is not set.", save());
        when(master.getInventoryTypeId()).thenReturn(null);
        assertEquals("Inventory type is not set.", save());
    }

    /** IR-BR-003 and IR-BR-004. */
    @Test
    public void dates() {
        when(master.getTransactionDate()).thenReturn(Date.valueOf("2026-12-23"));
        assertEquals("Future transaction dates are not allowed.", save());

        when(master.getTransactionDate()).thenReturn(Date.valueOf("2026-12-22"));
        when(master.getExpectedPurchaseDate()).thenReturn(Date.valueOf("2026-12-21"));
        assertEquals("The expected purchase date cannot be earlier than the transaction date.", save());

        when(master.getExpectedPurchaseDate()).thenReturn(Date.valueOf("2026-12-22"));
        validator.setTransactionStatus("0");
        assertEquals("success", validator.validate().get("result"));
    }

    /** IR-BR-006 to IR-BR-010; a removed line (cReversex '-') is not checked. */
    @Test
    public void items() {
        lines();
        assertEquals("Please add at least one item to the request.", save());
        lines(line("S1", 1.0, 1.0, "-"));
        assertEquals("Please add at least one item to the request.", save());
        lines(line("", 1.0, 1.0, "+"));
        assertEquals("The item at row 1 is not in the stock master.", save());
        lines(line("S1", 1.0, 1.0, "+"), line("S1", 2.0, 1.0, "+"));
        assertEquals("The item at row 2 is already in the request.", save());
        lines(line("S1", 1.5, 1.0, "+"));
        assertEquals("The quantity at row 1 must be a whole number greater than zero.", save());
        lines(line("S1", 0.0, 1.0, "+"));
        assertEquals("The quantity at row 1 must be a whole number greater than zero.", save());
        lines(line("S1", 1.0, -0.01, "+"));
        assertEquals("The estimated unit price at row 1 cannot be negative.", save());
        lines(line("S1", 1.0, 0.0, null), line("S2", 3.0, 5.0, "+"));
        validator.setTransactionStatus("0");
        assertEquals("success", validator.validate().get("result"));
    }

    @Test
    public void onlyAnOpenRequestIsSaved() {
        when(master.getTransactionStatus()).thenReturn("1");
        assertEquals("Only an open request can be changed.", save());
    }

    /** Owner 2026-12-22: no authorization matrix; confirming or submitting checks the request only. */
    @Test
    public void confirmAndSubmitWithoutMatrix() {
        validator.setTransactionStatus("1");
        JSONObject loJSON = validator.validate();
        assertEquals("success", loJSON.get("result"));
        assertEquals(null, loJSON.get("matrix"));
        validator.setTransactionStatus("A");
        assertEquals("success", validator.validate().get("result"));
        when(master.getTransactionStatus()).thenReturn("A");
        validator.setTransactionStatus("1");
        assertEquals("success", validator.validate().get("result"));
    }

    @Test
    public void submitChecksTheRequestFirst() {
        lines();
        validator.setTransactionStatus("A");
        assertEquals("Please add at least one item to the request.", validator.validate().get("message"));
    }
    @Test
    public void confirmChecksTheRequestFirst() {
        lines();
        validator.setTransactionStatus("1");
        assertEquals("Please add at least one item to the request.", validator.validate().get("message"));
    }
}
