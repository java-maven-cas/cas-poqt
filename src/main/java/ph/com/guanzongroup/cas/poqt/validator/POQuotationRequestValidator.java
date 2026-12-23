package ph.com.guanzongroup.cas.poqt.validator;

import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.iface.GValidator;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Request_Detail;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Request_Master;
import ph.com.guanzongroup.cas.poqt.status.POQuotationRequestStatus;
import ph.com.guanzongroup.cas.poqt.utility.Results;

/**
 * PO Quotation Request rules shared by all industries.
 *
 * <p>
 * cas-purchasing had one validator per industry (POQuotationRequest_MP, _MC,
 * _Vehicle, _Monarch, _Appliances, _LP); they were identical, so they are this
 * one class. An industry with different rules extends it and overrides a hook;
 * map it in {@link QuotationValidators}.</p>
 *
 * <p>
 * WI-0022 (Internal Request workbook): status changes follow
 * {@link QuotationRequestStatusRules}; saving and confirming check the dates
 * (IR-BR-003, IR-BR-004) and the items (IR-BR-006 to IR-BR-010).</p>
 */
public class POQuotationRequestValidator implements GValidator {

    private static final String NULL_DATE = "1900-01-01";

    protected GRiderCAS poGRider;
    protected String psTranStat;
    protected Model_PO_Quotation_Request_Master poMaster;
    protected final List<Model_PO_Quotation_Request_Detail> paDetail = new ArrayList<>();

    @Override
    public void setApplicationDriver(Object applicationDriver) {
        poGRider = (GRiderCAS) applicationDriver;
    }

    @Override
    public void setTransactionStatus(String transactionStatus) {
        psTranStat = transactionStatus;
    }

    @Override
    public void setMaster(Object value) {
        poMaster = (Model_PO_Quotation_Request_Master) value;
    }

    @Override
    public void setDetail(ArrayList<Object> value) {
        paDetail.clear();
        for (Object loItem : value) {
            paDetail.add((Model_PO_Quotation_Request_Detail) loItem);
        }
    }

    @Override
    public void setOthers(ArrayList<Object> value) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    @Override
    public final JSONObject validate() {
        JSONObject loJSON = QuotationRequestStatusRules.validateStatusChange(poMaster.getTransactionStatus(), psTranStat);
        if (!Results.isSuccess(loJSON)) {
            return loJSON;
        }
        try {
            return POQuotationRequestStatus.OPEN.equals(psTranStat) ? validateNew() : validateOther(psTranStat);
        } catch (SQLException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
            return Results.error(ex.getMessage());
        }
    }

    /** Saving an OPEN request. */
    protected JSONObject validateNew() throws SQLException {
        Date ldTransact = poMaster.getTransactionDate();
        if (ldTransact == null || NULL_DATE.equals(new SimpleDateFormat("yyyy-MM-dd").format(ldTransact))) {
            return Results.error("Invalid Transaction Date.");
        }
        if (poMaster.getIndustryId() == null) {
            return Results.error("Industry is not set.");
        }
        if (isEmpty(poMaster.getCategoryCode())) {
            return Results.error("Category Code is not set.");
        }
        if (isEmpty(poMaster.getBranchCode())) {
            return Results.error("Branch is not set.");
        }
        if (isEmpty(poMaster.getCategoryLevel2())) {
            return Results.error("Category is not set.");
        }
        //WI-0022 (IR-BR-002): required before saving or confirming
        if (isEmpty(poMaster.getInventoryTypeId())) {
            return Results.error("Inventory type is not set.");
        }
        if (isEmpty(poMaster.getDestination())) {
            return Results.error("Destination is not set.");
        }
        if (isEmpty(poMaster.getDepartmentId())) {
            return Results.error("Department is not set.");
        }
        if (isEmpty(poMaster.getPrepared())) {
            return Results.error("Prepared by is not set.");
        }
        if (isEmpty(poMaster.getModifyingId())) {
            return Results.error("Modified by is not set.");
        }
        if (isEmpty(poMaster.getTransactionStatus())) {
            return Results.error("Transaction Status is not set.");
        }

        JSONObject loJSON = validateDates(ldTransact);
        if (!Results.isSuccess(loJSON)) {
            return loJSON;
        }
        return validateItems();
    }

    /**
     * Rules for the other statuses. Confirming, and an encoder's submitting
     * for approval, check the same details as saving (IR-FR-008); cancel, void
     * and post have no rule of their own here.
     *
     * <p>
     * WI-0022 owner decision 2026-12-22: the request does not use the
     * authorization matrix. An encoder-level user submits the request for
     * approval ('A'); a supervisor-level user or higher confirms it, or
     * approves / disapproves a submitted one (checked in the controller).</p>
     */
    protected JSONObject validateOther(String fsStatus) throws SQLException {
        if (POQuotationRequestStatus.CONFIRMED.equals(fsStatus)
                || POQuotationRequestStatus.FOR_APPROVAL.equals(fsStatus)) {
            return validateNew();
        }
        return Results.success();
    }
    /** IR-BR-003 (no future date) and IR-BR-004 (expected purchase date). */
    private JSONObject validateDates(Date fdTransact) throws SQLException {
        if (poGRider == null) {
            return Results.error("Application driver is not set.");
        }
        LocalDate ldTransact = toLocalDate(fdTransact);
        LocalDate ldServer = toLocalDate(poGRider.getServerDate());
        if (ldServer != null && ldTransact.isAfter(ldServer)) {
            return Results.error("Future transaction dates are not allowed.");
        }
        Date ldExpected = poMaster.getExpectedPurchaseDate();
        if (ldExpected != null && !NULL_DATE.equals(new SimpleDateFormat("yyyy-MM-dd").format(ldExpected))
                && toLocalDate(ldExpected).isBefore(ldTransact)) {
            return Results.error("The expected purchase date cannot be earlier than the transaction date.");
        }
        return Results.success();
    }

    /** IR-BR-006 to IR-BR-010: the lines still in the request. */
    private JSONObject validateItems() {
        Set<String> laStock = new HashSet<>();
        int lnRow = 0;
        for (Model_PO_Quotation_Request_Detail loDetail : paDetail) {
            if (POQuotationRequestStatus.Reverse.EXCLUDE.equals(loDetail.getValue("cReversex"))) {
                continue;
            }
            lnRow++;
            String lsStock = loDetail.getStockId();
            if (isEmpty(lsStock)) {
                return Results.error("The item at row " + lnRow + " is not in the stock master.");
            }
            if (!laStock.add(lsStock)) {
                return Results.error("The item at row " + lnRow + " is already in the request.");
            }
            double lnQuantity = loDetail.getQuantity();
            if (lnQuantity <= 0 || lnQuantity != Math.floor(lnQuantity)) {
                return Results.error("The quantity at row " + lnRow + " must be a whole number greater than zero.");
            }
            if (loDetail.getUnitPrice() < 0) {
                return Results.error("The estimated unit price at row " + lnRow + " cannot be negative.");
            }
        }
        if (lnRow == 0) {
            return Results.error("Please add at least one item to the request.");
        }
        return Results.success();
    }

    private static LocalDate toLocalDate(Date fdDate) {
        if (fdDate == null) {
            return null;
        }
        if (fdDate instanceof java.sql.Date) {
            return ((java.sql.Date) fdDate).toLocalDate();
        }
        return fdDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    protected static boolean isEmpty(String fsValue) {
        return fsValue == null || fsValue.isEmpty();
    }
}
