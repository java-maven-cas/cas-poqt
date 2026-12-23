package ph.com.guanzongroup.cas.poqt.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.simple.JSONObject;
import ph.com.guanzongroup.appdriver.agent.ShowDialogFX;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.GuanzonException;
import ph.com.guanzongroup.appdriver.base.LogWrapper;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.appdriver.constant.RecordStatus;
import ph.com.guanzongroup.appdriver.constant.UserRight;
import ph.com.guanzongroup.cas.invx.InvTransCons;
import ph.com.guanzongroup.cas.poqt.services.QuotationControllers;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;
import ph.com.guanzongroup.cas.poqt.utility.Results;

/**
 * WI-0023 slice 3 (rules section 5; D3, D8; SQ-BR-018 to 023, SQ-BR-013,
 * SQ-BR-025, SQ-FR-013 to 016): compare and award supplier quotations.
 *
 * <ul>
 * <li>Request-based: the Confirmed, unexpired quotations of the request.</li>
 * <li>Direct: the Confirmed, unexpired direct quotations of the same industry,
 * category and branch that quote at least one item of the starting
 * quotation.</li>
 * </ul>
 *
 * <p>
 * Approving the award (one step, <b>Proposed</b>): each awarded quotation is
 * Selected (2) with its other lines removed; each compared quotation with no
 * awarded line is Cancelled (3); the request is posted when fully served. All
 * in one database transaction. The approver is a supervisor or higher (or one
 * who enters their credentials) who prepared none of the awarded quotations
 * (D3). <b>NOTE</b>: the approval level by amount from the authorization matrix
 * (D2, SQ-BR-021) is not built: its ranges are UNKNOWN (O3).</p>
 */
public class QuotationAward {

    protected GRiderCAS poGRider;
    protected LogWrapper poLogWrapper;
    protected QuotationComparison poComparison = new QuotationComparison();
    /** The request compared, or "" for direct quotations. */
    protected String psRequestNo = "";
    protected String psStartNo = "";
    private final Map<String, String> paCategory = new LinkedHashMap<>();
    private final Map<String, String> paPrepared = new LinkedHashMap<>();

    public QuotationAward(GRiderCAS foGRider, LogWrapper foLogWrapper) {
        poGRider = foGRider;
        poLogWrapper = foLogWrapper;
    }

    public QuotationComparison getComparison() {
        return poComparison;
    }

    /** The request compared, or "" for direct quotations. */
    public String getRequestNo() {
        return psRequestNo;
    }

    public String getStartNo() {
        return psStartNo;
    }

    // =====================================================================
    // Loading
    // =====================================================================
    private static final String SQL_LINES
            = "SELECT a.sTransNox, a.sSupplier, IFNULL(c.sCompnyNm, '') xSupplier, IFNULL(t.sDescript, '') xTermNme,"
            + " a.nFreightx, a.dValidity, a.nTranTotl, a.sPrepared, a.sCategrCd,"
            + " b.nEntryNox, b.sStockIDx, b.sDescript, b.sReplacID, b.sReplacDs,"
            + " b.nQuantity, b.nUnitPrce, b.nDiscRate, b.nDiscAmtx"
            + " FROM PO_Quotation_Master a"
            + " JOIN PO_Quotation_Detail b ON b.sTransNox = a.sTransNox"
            + " LEFT JOIN Client_Master c ON c.sClientID = a.sSupplier"
            + " LEFT JOIN Term t ON t.sTermCode = a.sTermCode"
            + " WHERE a.cTranStat = " + SQLUtil.toSQL(POQuotationStatus.CONFIRMED)
            + " AND b.cReversex = '+' AND b.nQuantity > 0";

    /**
     * Loads the comparison a Confirmed quotation belongs to, and awards each
     * item to its lowest net price as a starting point.
     */
    public JSONObject loadForQuotation(String fsTransNo) {
        poComparison = new QuotationComparison();
        paCategory.clear();
        paPrepared.clear();
        psRequestNo = "";
        psStartNo = fsTransNo == null ? "" : fsTransNo;
        try {
            String lsSQL = "SELECT sTransNox, cTranStat, dValidity, sSourceNo, sSourceCd, sIndstCdx, sCategrCd, sBranchCd"
                    + " FROM PO_Quotation_Master WHERE sTransNox = " + SQLUtil.toSQL(psStartNo);
            ResultSet loRS = query(lsSQL, "Unable to load quotation " + psStartNo + ".");
            String lsSource, lsSourceCd, lsIndustry, lsCategory, lsBranch;
            try {
                if (!loRS.next()) {
                    return Results.error("Quotation " + psStartNo + " was not found.");
                }
                if (!POQuotationStatus.CONFIRMED.equals(loRS.getString("cTranStat"))) {
                    return Results.error("Only a confirmed quotation can be compared.");
                }
                if (isExpired(loRS.getDate("dValidity"))) {
                    return Results.error("Quotation " + psStartNo + " has expired and can no longer be compared.");
                }
                lsSource = text(loRS.getString("sSourceNo"));
                lsSourceCd = text(loRS.getString("sSourceCd"));
                lsIndustry = text(loRS.getString("sIndstCdx"));
                lsCategory = text(loRS.getString("sCategrCd"));
                lsBranch = text(loRS.getString("sBranchCd"));
            } finally {
                MiscUtil.close(loRS);
            }

            String lsValid = " AND a.dValidity >= " + SQLUtil.toSQL(today());
            List<QuotationComparison.Offer> laOffers;
            if (!lsSource.isEmpty() && InvTransCons.PURCHASE_ORDER_QUOTATION_REQUEST.equals(lsSourceCd)) {
                psRequestNo = lsSource;
                laOffers = readOffers(SQL_LINES + lsValid
                        + " AND a.sSourceNo = " + SQLUtil.toSQL(lsSource)
                        + " AND a.sSourceCd = " + SQLUtil.toSQL(lsSourceCd)
                        + " ORDER BY a.sTransNox, b.nEntryNox");
            } else {
                //SQ-FR-013: direct quotations of the same category quoting the same items
                List<QuotationComparison.Offer> laAll = readOffers(SQL_LINES + lsValid
                        + " AND IFNULL(a.sSourceNo, '') = ''"
                        + " AND a.sIndstCdx = " + SQLUtil.toSQL(lsIndustry)
                        + " AND a.sCategrCd = " + SQLUtil.toSQL(lsCategory)
                        + " AND a.sBranchCd = " + SQLUtil.toSQL(lsBranch)
                        + " ORDER BY a.sTransNox, b.nEntryNox");
                laOffers = relatedTo(psStartNo, laAll);
            }
            for (QuotationComparison.Offer loOffer : laOffers) {
                poComparison.add(loOffer);
            }
            if (poComparison.getLines(psStartNo).isEmpty()) {
                return Results.error("Quotation " + psStartNo + " has no line to compare.");
            }
            poComparison.awardLowest();
            return Results.success();
        } catch (SQLException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
            return Results.error(ex.getMessage());
        }
    }

    /** The direct quotations sharing at least one item with the starting quotation. */
    static List<QuotationComparison.Offer> relatedTo(String fsStartNo, List<QuotationComparison.Offer> faAll) {
        Set<String> laStartItems = new HashSet<>();
        for (QuotationComparison.Offer loOffer : faAll) {
            if (loOffer.transNo.equals(fsStartNo)) {
                laStartItems.add(QuotationComparison.key(loOffer.stockId, loOffer.description));
            }
        }
        Set<String> laRelated = new HashSet<>();
        for (QuotationComparison.Offer loOffer : faAll) {
            if (laStartItems.contains(QuotationComparison.key(loOffer.stockId, loOffer.description))) {
                laRelated.add(loOffer.transNo);
            }
        }
        List<QuotationComparison.Offer> laOffers = new ArrayList<>();
        for (QuotationComparison.Offer loOffer : faAll) {
            if (laRelated.contains(loOffer.transNo)) {
                laOffers.add(loOffer);
            }
        }
        return laOffers;
    }

    private List<QuotationComparison.Offer> readOffers(String fsSQL) throws SQLException {
        ResultSet loRS = query(fsSQL, "Unable to load the quotations to compare.");
        List<QuotationComparison.Offer> laOffers = new ArrayList<>();
        try {
            while (loRS.next()) {
                QuotationComparison.Offer loOffer = new QuotationComparison.Offer();
                loOffer.transNo = text(loRS.getString("sTransNox"));
                loOffer.supplierId = text(loRS.getString("sSupplier"));
                loOffer.supplier = text(loRS.getString("xSupplier"));
                loOffer.term = text(loRS.getString("xTermNme"));
                loOffer.freight = loRS.getDouble("nFreightx");
                loOffer.validity = loRS.getDate("dValidity");
                loOffer.total = loRS.getDouble("nTranTotl");
                loOffer.entryNo = loRS.getInt("nEntryNox");
                loOffer.stockId = text(loRS.getString("sStockIDx"));
                loOffer.description = text(loRS.getString("sDescript"));
                loOffer.replaceId = text(loRS.getString("sReplacID"));
                loOffer.replaceDescription = text(loRS.getString("sReplacDs"));
                loOffer.quantity = loRS.getDouble("nQuantity");
                loOffer.unitPrice = loRS.getDouble("nUnitPrce");
                loOffer.discountRate = loRS.getDouble("nDiscRate");
                loOffer.discountAmount = loRS.getDouble("nDiscAmtx");
                paPrepared.put(loOffer.transNo, text(loRS.getString("sPrepared")));
                paCategory.put(loOffer.transNo, text(loRS.getString("sCategrCd")));
                laOffers.add(loOffer);
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laOffers;
    }

    // =====================================================================
    // Awarding
    // =====================================================================
    /**
     * Awards an item to a quotation. Awarding a line that is not the lowest
     * net price needs remarks (SQ-BR-020); an empty quotation number clears the
     * item's award.
     */
    public JSONObject award(String fsItemKey, String fsTransNo, String fsRemarks) {
        QuotationComparison.Item loItem = poComparison.getItem(fsItemKey);
        if (loItem == null) {
            return Results.error("The item is not in this comparison.");
        }
        if (fsTransNo != null && !fsTransNo.isEmpty()) {
            for (QuotationComparison.Offer loOffer : loItem.getOffers()) {
                if (loOffer.transNo.equals(fsTransNo) && !loOffer.isLowest() && isBlank(fsRemarks)) {
                    return Results.error("Please enter why " + loItem.getDescription()
                            + " is not awarded to the lowest net price.");
                }
            }
        }
        if (!poComparison.award(fsItemKey, fsTransNo, fsRemarks)) {
            return Results.error("Quotation " + fsTransNo + " does not quote " + loItem.getDescription() + ".");
        }
        return Results.success();
    }

    /**
     * Approves the award: checks it, then saves every quotation's new status
     * in one database transaction.
     */
    @SuppressWarnings("unchecked")
    public JSONObject approveAward() {
        boolean lbBegun = false;
        try {
            JSONObject loJSON = checkAward();
            if (!Results.isSuccess(loJSON)) {
                return loJSON;
            }
            //the approver: a supervisor or higher (D2's matrix is not built, O3)
            String lsApprover = poGRider.getUserID();
            boolean lbAsked = false;
            if (poGRider.getUserLevel() <= UserRight.ENCODER) {
                loJSON = askApprover();
                if (!Results.isSuccess(loJSON)) {
                    return loJSON;
                }
                lsApprover = (String) loJSON.get("sUserIDxx");
                lbAsked = true;
            }
            //D3 (SQ-BR-022): the preparer does not approve the award of their quotation
            Set<String> laAwarded = poComparison.getAwardedQuotations();
            for (String lsTransNo : laAwarded) {
                if (isPreparedBy(paPrepared.get(lsTransNo), lsApprover)) {
                    return Results.error("You prepared quotation " + lsTransNo
                            + ". Another approver has to approve this award.");
                }
            }

            poGRider.beginTrans("UPDATE STATUS", "Approve the award", InvTransCons.PURCHASE_ORDER_QUOTATION,
                    psRequestNo.isEmpty() ? psStartNo : psRequestNo);
            lbBegun = true;
            POQuotation loFirst = null;
            int lnCancelled = 0;
            for (String lsTransNo : poComparison.getQuotations()) {
                POQuotation loQuotation = openQuotation(lsTransNo);
                if (loQuotation == null) {
                    poGRider.rollbackTrans();
                    return Results.error("Unable to open quotation " + lsTransNo + ".");
                }
                if (lbAsked) {
                    loQuotation.setApproving(lsApprover);
                }
                if (laAwarded.contains(lsTransNo)) {
                    loJSON = loQuotation.selectForAward(poComparison.getAwardedEntries(lsTransNo), awardRemarks(lsTransNo));
                    if (loFirst == null) {
                        loFirst = loQuotation;
                    }
                } else {
                    loJSON = loQuotation.cancelNotAwarded("Not awarded"
                            + (psRequestNo.isEmpty() ? "." : " on the comparison of request " + psRequestNo + "."));
                    lnCancelled++;
                }
                if (!Results.isSuccess(loJSON)) {
                    poGRider.rollbackTrans();
                    return loJSON;
                }
            }
            poGRider.commitTrans();
            lbBegun = false;

            String lsMessage = "The award was approved: " + laAwarded.size() + " quotation(s) selected, "
                    + lnCancelled + " cancelled.";
            return loFirst == null ? Results.success(lsMessage) : loFirst.afterAward(lsMessage);
        } catch (SQLException | GuanzonException | CloneNotSupportedException ex) {
            Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex);
            if (lbBegun) {
                try {
                    poGRider.rollbackTrans();
                } catch (Exception ex2) {
                    Logger.getLogger(getClass().getName()).log(Level.SEVERE, null, ex2);
                }
            }
            return Results.error(MiscUtil.getException(ex));
        }
    }

    /** The checks before saving: an award, reasons, validity, substitutes. */
    protected JSONObject checkAward() throws SQLException {
        Set<String> laAwarded = poComparison.getAwardedQuotations();
        if (laAwarded.isEmpty()) {
            return Results.error("Please award at least one item.");
        }
        for (QuotationComparison.Item loItem : poComparison.getItems()) {
            QuotationComparison.Offer loOffer = loItem.getAwardedOffer();
            if (loOffer != null && !loOffer.isLowest() && isBlank(loItem.getRemarks())) {
                return Results.error("Please enter why " + loItem.getDescription()
                        + " is not awarded to the lowest net price.");
            }
        }
        //SQ-BR-025: an expired quotation is not approved (it may have expired since loading)
        for (String lsTransNo : poComparison.getQuotations()) {
            QuotationComparison.Offer loHeader = poComparison.getHeader(lsTransNo);
            if (laAwarded.contains(lsTransNo) && isExpired(loHeader.getValidity())) {
                return Results.error("Quotation " + lsTransNo + " has expired. Load the comparison again.");
            }
        }
        return checkSubstitutes();
    }

    /**
     * SQ-BR-013: an awarded substitute must be an active stock item of the
     * quotation's category before the award is approved. Slice 4: an awarded
     * item with no stock ID and no substitute cannot go on a purchase order
     * (PO lines are stock items), so it is refused too.
     */
    protected JSONObject checkSubstitutes() throws SQLException {
        for (String lsTransNo : poComparison.getAwardedQuotations()) {
            for (QuotationComparison.Offer loOffer : poComparison.getLines(lsTransNo)) {
                if (loOffer.isAwarded() && loOffer.stockId.isEmpty()
                        && loOffer.replaceId.isEmpty() && loOffer.replaceDescription.isEmpty()) {
                    return Results.error(loOffer.description + " is not a stock item yet. Add it to stock"
                            + " before approving the award, so it can be ordered.");
                }
                if (!loOffer.isAwarded() || (loOffer.replaceId.isEmpty() && loOffer.replaceDescription.isEmpty())) {
                    continue;
                }
                String lsSubstitute = loOffer.getSubstitute();
                if (loOffer.replaceId.isEmpty()) {
                    return Results.error("The substitute " + lsSubstitute + " for " + loOffer.description
                            + " is not a stock item yet. Add it to stock before approving the award.");
                }
                String lsSQL = "SELECT sStockIDx FROM Inventory"
                        + " WHERE sStockIDx = " + SQLUtil.toSQL(loOffer.replaceId)
                        + " AND sCategCd1 = " + SQLUtil.toSQL(paCategory.get(lsTransNo))
                        + " AND cRecdStat = " + SQLUtil.toSQL(RecordStatus.ACTIVE);
                ResultSet loRS = query(lsSQL, "Unable to check the substitute items.");
                try {
                    if (!loRS.next()) {
                        return Results.error("The substitute " + lsSubstitute + " for " + loOffer.description
                                + " is not an active stock item of the quotation's category.");
                    }
                } finally {
                    MiscUtil.close(loRS);
                }
            }
        }
        return Results.success();
    }

    /** The status history remarks of an awarded quotation: its items and any reason. */
    String awardRemarks(String fsTransNo) {
        StringBuilder lsRemarks = new StringBuilder("Awarded");
        if (!psRequestNo.isEmpty()) {
            lsRemarks.append(" on the comparison of request ").append(psRequestNo);
        }
        lsRemarks.append(".");
        for (QuotationComparison.Item loItem : poComparison.getItems()) {
            if (fsTransNo.equals(loItem.getAwarded()) && !isBlank(loItem.getRemarks())) {
                lsRemarks.append(" ").append(loItem.getDescription()).append(": ").append(loItem.getRemarks());
            }
        }
        return lsRemarks.toString();
    }

    // =====================================================================
    // Seams (overridden in tests)
    // =====================================================================
    /** A quotation opened in the award's database transaction, or null. */
    protected POQuotation openQuotation(String fsTransNo)
            throws SQLException, GuanzonException, CloneNotSupportedException {
        POQuotation loQuotation = new QuotationControllers(poGRider, poLogWrapper).POQuotation();
        loQuotation.InitTransaction();
        loQuotation.setWithParent(true);
        JSONObject loJSON = loQuotation.OpenTransaction(fsTransNo);
        return Results.isSuccess(loJSON) ? loQuotation : null;
    }

    /** A supervisor or higher enters their credentials. */
    protected JSONObject askApprover() throws SQLException, GuanzonException {
        JSONObject loJSON = ShowDialogFX.getUserApproval(poGRider);
        if (loJSON == null || "error".equals((String) loJSON.get("result"))) {
            return loJSON == null ? Results.error("Approval was cancelled.") : loJSON;
        }
        if (Integer.parseInt(String.valueOf(loJSON.get("nUserLevl"))) <= UserRight.ENCODER) {
            return Results.error("User is not an authorized approving officer.");
        }
        return loJSON;
    }

    protected String today() throws SQLException {
        try {
            return new SimpleDateFormat("yyyy-MM-dd").format(poGRider.getServerDate());
        } catch (Exception ex) {
            throw new SQLException("Unable to read the server date.", ex);
        }
    }

    // =====================================================================
    // Helpers
    // =====================================================================
    private boolean isExpired(Date fdValidity) throws SQLException {
        return fdValidity == null || new SimpleDateFormat("yyyy-MM-dd").format(fdValidity).compareTo(today()) < 0;
    }

    private boolean isPreparedBy(String fsPrepared, String fsUserID) {
        if (fsPrepared == null || fsPrepared.isEmpty() || fsUserID == null) {
            return false;
        }
        String lsPrepared = fsPrepared.length() > 10 ? poGRider.Decrypt(fsPrepared) : fsPrepared;
        return fsUserID.equals(lsPrepared);
    }

    private ResultSet query(String fsSQL, String fsError) throws SQLException {
        ResultSet loRS = poGRider.executeQuery(fsSQL);
        if (loRS == null) {
            throw new SQLException(fsError);
        }
        return loRS;
    }

    private static String text(String fsValue) {
        return fsValue == null ? "" : fsValue;
    }

    private static boolean isBlank(String fsValue) {
        return fsValue == null || fsValue.trim().isEmpty();
    }
}
