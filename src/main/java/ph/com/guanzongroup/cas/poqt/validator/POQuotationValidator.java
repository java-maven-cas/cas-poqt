package ph.com.guanzongroup.cas.poqt.validator;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.appdriver.constant.RecordStatus;
import ph.com.guanzongroup.appdriver.iface.GValidator;
import ph.com.guanzongroup.cas.invx.InvTransCons;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Detail;
import ph.com.guanzongroup.cas.poqt.model.Model_PO_Quotation_Master;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;
import ph.com.guanzongroup.cas.poqt.utility.Results;

/**
 * PO Quotation rules shared by all industries.
 *
 * <p>
 * cas-purchasing had one validator per industry (POQuotation_MP, _MC,
 * _Vehicle, _Monarch, _Appliances, _LP); all were the same except LP, so they
 * are this one class. An industry with different rules extends it and
 * overrides a hook (see {@link POQuotation_General}); map it in
 * {@link QuotationValidators}.</p>
 */
public class POQuotationValidator implements GValidator {

    protected static final String SOURCE_CD = InvTransCons.PURCHASE_ORDER_QUOTATION;
    private static final String NULL_DATE = "1900-01-01";

    protected GRiderCAS poGRider;
    protected String psTranStat;
    protected Model_PO_Quotation_Master poMaster;
    protected final List<Model_PO_Quotation_Detail> paDetail = new ArrayList<>();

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
        poMaster = (Model_PO_Quotation_Master) value;
    }

    @Override
    public void setDetail(ArrayList<Object> value) {
        paDetail.clear();
        for (Object loItem : value) {
            paDetail.add((Model_PO_Quotation_Detail) loItem);
        }
    }

    @Override
    public void setOthers(ArrayList<Object> value) {
        throw new UnsupportedOperationException("Not supported yet.");
    }

    @Override
    public final JSONObject validate() {
        JSONObject loJSON = QuotationStatusRules.validateStatusChange(poMaster.getTransactionStatus(), psTranStat);
        if (!Results.isSuccess(loJSON)) {
            return loJSON;
        }
        try {
            switch (psTranStat) {
                case POQuotationStatus.OPEN:
                    return validateNew();
                case POQuotationStatus.CONFIRMED:
                    //WI-0023: the confirm checks, then the industry's confirm hook
                    loJSON = validateConfirmChecks();
                    return Results.isSuccess(loJSON) ? validateConfirmed() : loJSON;
                case POQuotationStatus.FOR_APPROVAL:
                    //an encoder's Confirm: the same checks, no matrix
                    return validateConfirmChecks();
                default:
                    return Results.success();
            }
        } catch (SQLException | GuanzonException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
            return Results.error(ex.getMessage());
        }
    }

    // =====================================================================
    // Saving an OPEN quotation
    // =====================================================================
    protected JSONObject validateNew() throws SQLException {
        Date ldTransact = poMaster.getTransactionDate();
        Date ldValidity = poMaster.getValidityDate();
        Date ldReference = poMaster.getReferenceDate();

        if (ldTransact == null || NULL_DATE.equals(shortDate(ldTransact))) {
            return Results.error("Invalid Transaction Date.");
        }
        if (ldValidity == null || NULL_DATE.equals(shortDate(ldValidity))) {
            return Results.error("Invalid Validity Date.");
        }
        if (ldReference == null || NULL_DATE.equals(shortDate(ldReference))) {
            return Results.error("Invalid Reference Date.");
        }
        if (poMaster.getIndustryId() == null) {
            return Results.error("Industry is not set.");
        }
        if (isEmpty(poMaster.getCompanyId())) {
            return Results.error("Company is not set.");
        }
        if (isEmpty(poMaster.getCategoryCode())) {
            return Results.error("Category Code is not set.");
        }
        if (isEmpty(poMaster.getBranchCode())) {
            return Results.error("Branch is not set.");
        }
        if (isSourceRequired()) {
            if (isEmpty(poMaster.getSourceNo())) {
                return Results.error("Source No is not set.");
            }
            if (isEmpty(poMaster.getSourceCode())) {
                return Results.error("Source Code is not set.");
            }
        }
        if (isEmpty(poMaster.getSupplierId())) {
            return Results.error("Supplier is not set.");
        }
        if (isEmpty(poMaster.getTerm())) {
            return Results.error("Term is not set.");
        }
        //WI-0023 (D7, SQ-BR-012): an Open quotation may be saved before the
        //supplier's prices are in (an invited supplier's quotation starts at
        //0); the totals must be above 0 at Confirm (validateConfirmChecks)
        if (poMaster.getGrossAmount() < 0.0000) {
            return Results.error("Invalid transaction total.");
        }
        if (poMaster.getTransactionTotal() < 0.0000) {
            return Results.error("Invalid net total.");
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
        return validateSaveChecks();
    }

    // =====================================================================
    // WI-0023 (supplier quotation rules, section 6). Removed lines
    // (cReversex '-') are not checked.
    // =====================================================================
    /** Save checks: reference date, unique reference, discounts, direct reason. */
    protected JSONObject validateSaveChecks() throws SQLException {
        //SQ-BR-009: the supplier's reference date is not later than the transaction date
        if (shortDate(poMaster.getReferenceDate()).compareTo(shortDate(poMaster.getTransactionDate())) > 0) {
            return Results.error("The reference date cannot be later than the transaction date.");
        }
        JSONObject loJSON = checkReferenceUnique();
        if (!Results.isSuccess(loJSON)) {
            return loJSON;
        }
        //SQ-BR-012: discount rate 0 to 100; the discount is not more than the unit price
        for (Model_PO_Quotation_Detail loLine : paDetail) {
            if (!isIncluded(loLine)) {
                continue;
            }
            double lnRate = loLine.getDiscountRate();
            if (lnRate < 0 || lnRate > 100) {
                return Results.error("The discount rate of " + itemName(loLine) + " must be from 0 to 100.");
            }
            if (loLine.getDiscountAmount() < 0) {
                return Results.error("The discount of " + itemName(loLine) + " cannot be negative.");
            }
            //the line discount is per unit (POQuotation.getDiscount): rate on the unit price plus the amount
            double lnDiscount = loLine.getUnitPrice() * (lnRate / 100) + loLine.getDiscountAmount();
            if (lnDiscount > loLine.getUnitPrice() + 0.00001) {
                return Results.error("The discount of " + itemName(loLine) + " is more than its unit price.");
            }
        }
        //SQ-BR-031: a direct quotation (no source request) needs a reason in the remarks
        if (isEmpty(poMaster.getSourceNo()) && isBlank(poMaster.getRemarks())) {
            return Results.error("Please enter the reason for this direct quotation in the remarks.");
        }
        //section 6: a direct quotation's stock items are active items of its category
        if (isEmpty(poMaster.getSourceNo())) {
            return checkDirectItems();
        }
        return Results.success();
    }

    /**
     * The stock items of a direct quotation must be active items of the
     * quotation's category (cRecdStat 1, sCategCd1). Lines with only a
     * description are not stock items and are not checked.
     */
    protected JSONObject checkDirectItems() throws SQLException {
        java.util.LinkedHashMap<String, Model_PO_Quotation_Detail> laStock = new java.util.LinkedHashMap<>();
        for (Model_PO_Quotation_Detail loLine : paDetail) {
            if (isIncluded(loLine) && !isBlank(loLine.getStockId())) {
                laStock.putIfAbsent(loLine.getStockId(), loLine);
            }
        }
        if (laStock.isEmpty()) {
            return Results.success();
        }
        StringBuilder lsIDs = new StringBuilder();
        for (String lsStock : laStock.keySet()) {
            lsIDs.append(lsIDs.length() == 0 ? "" : ", ").append(SQLUtil.toSQL(lsStock));
        }
        String lsSQL = "SELECT sStockIDx FROM Inventory"
                + " WHERE sStockIDx IN (" + lsIDs + ")"
                + " AND sCategCd1 = " + SQLUtil.toSQL(poMaster.getCategoryCode())
                + " AND cRecdStat = " + SQLUtil.toSQL(RecordStatus.ACTIVE);
        ResultSet loRS = poGRider.executeQuery(lsSQL);
        if (loRS == null) {
            throw new SQLException("Unable to check the items of this quotation.");
        }
        java.util.Set<String> laFound = new java.util.HashSet<>();
        try {
            while (loRS.next()) {
                laFound.add(loRS.getString("sStockIDx"));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        for (java.util.Map.Entry<String, Model_PO_Quotation_Detail> loItem : laStock.entrySet()) {
            if (!laFound.contains(loItem.getKey())) {
                return Results.error(itemName(loItem.getValue())
                        + " is not an active item of this quotation's category.");
            }
        }
        return Results.success();
    }

    /**
     * Confirm checks (an encoder's submit and a supervisor's confirm):
     * reference no. filled and unique, validity on or after the transaction
     * date, unit price above 0.
     */
    protected JSONObject validateConfirmChecks() throws SQLException {
        //SQ-BR-009
        if (isBlank(poMaster.getReferenceNo())) {
            return Results.error("Please enter the supplier's reference no. before confirming.");
        }
        JSONObject loJSON = checkReferenceUnique();
        if (!Results.isSuccess(loJSON)) {
            return loJSON;
        }
        //SQ-BR-010
        Date ldValidity = poMaster.getValidityDate();
        if (ldValidity == null || NULL_DATE.equals(shortDate(ldValidity))) {
            return Results.error("Invalid Validity Date.");
        }
        if (poMaster.getTransactionDate() != null
                && shortDate(ldValidity).compareTo(shortDate(poMaster.getTransactionDate())) < 0) {
            return Results.error("The validity date cannot be earlier than the transaction date.");
        }
        //SQ-BR-012
        for (Model_PO_Quotation_Detail loLine : paDetail) {
            if (isIncluded(loLine) && loLine.getUnitPrice() <= 0) {
                return Results.error("Please enter the unit price of " + itemName(loLine) + ".");
            }
        }
        //moved from the save checks (WI-0023): the totals are above 0
        if (poMaster.getGrossAmount() == null || poMaster.getGrossAmount() <= 0.0000) {
            return Results.error("Invalid transaction total.");
        }
        if (poMaster.getTransactionTotal() == null || poMaster.getTransactionTotal() <= 0.0000) {
            return Results.error("Invalid net total.");
        }
        return Results.success();
    }

    /**
     * SQ-BR-009: the supplier's reference no., when filled, is not on another
     * quotation of the same supplier that is not cancelled or void.
     */
    protected JSONObject checkReferenceUnique() throws SQLException {
        if (isBlank(poMaster.getReferenceNo()) || isEmpty(poMaster.getSupplierId())) {
            return Results.success();
        }
        String lsSQL = "SELECT sTransNox FROM PO_Quotation_Master"
                + " WHERE sSupplier = " + SQLUtil.toSQL(poMaster.getSupplierId())
                + " AND sReferNox = " + SQLUtil.toSQL(poMaster.getReferenceNo().trim())
                + " AND sTransNox <> " + SQLUtil.toSQL(poMaster.getTransactionNo() == null ? "" : poMaster.getTransactionNo())
                + " AND cTranStat NOT IN (" + SQLUtil.toSQL(POQuotationStatus.CANCELLED)
                + ", " + SQLUtil.toSQL(POQuotationStatus.VOID) + ")"
                + " LIMIT 1";
        ResultSet loRS = poGRider.executeQuery(lsSQL);
        if (loRS == null) {
            throw new SQLException("Unable to check the supplier's reference no.");
        }
        try {
            if (loRS.next()) {
                return Results.error("The supplier's reference no. " + poMaster.getReferenceNo().trim()
                        + " is already on quotation " + loRS.getString("sTransNox") + ".");
            }
            return Results.success();
        } finally {
            MiscUtil.close(loRS);
        }
    }

    /** A line that is not removed (cReversex '+'). */
    private static boolean isIncluded(Model_PO_Quotation_Detail foLine) {
        Object loReverse = foLine.getValue("cReversex");
        return loReverse == null || !POQuotationStatus.Reverse.EXCLUDE.equals(loReverse);
    }

    private static String itemName(Model_PO_Quotation_Detail foLine) {
        String lsName = foLine.getDescription();
        return lsName == null || lsName.trim().isEmpty() ? "line " + foLine.getValue("nEntryNox") : lsName.trim();
    }

    protected static boolean isBlank(String fsValue) {
        return fsValue == null || fsValue.trim().isEmpty();
    }

    /**
     * Whether the quotation must come from a quotation request. WI-0023
     * (SQ-BR-005, SQ-REQ-018): every industry may make a direct quotation, with
     * a reason (SQ-BR-031) and active items of its category (SQ-BR-011). Was
     * yes for every industry but 05 and 09.
     */
    protected boolean isSourceRequired() {
        return false;
    }

    // =====================================================================
    // Confirming
    // =====================================================================
    /** Confirm rules. Default: none. */
    protected JSONObject validateConfirmed() throws SQLException, GuanzonException {
        return Results.success();
    }

    // =====================================================================
    // Helpers
    // =====================================================================
    protected static boolean isEmpty(String fsValue) {
        return fsValue == null || fsValue.isEmpty();
    }

    protected static String shortDate(Date fdValue) {
        return new SimpleDateFormat("yyyy-MM-dd").format(fdValue);
    }
}
