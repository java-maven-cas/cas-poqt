package ph.com.guanzongroup.cas.poqt.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;

/**
 * WI-0022 (Internal Request workbook IR-BR-020, IR-BR-021, IR-BR-026,
 * IR-FR-014): how much of each request item approved supplier quotations have
 * served.
 *
 * <p>
 * Served quantity of a request item = the quantity on the included lines
 * (cReversex '+') of the supplier quotations sourced from the request
 * (sSourceNo / sSourceCd) that are approved or posted. A substitute item
 * (sReplacID) counts against the requested item, because the quotation line
 * keeps the requested item in sStockIDx. An item without a stock ID (older
 * rows) is matched by its description.</p>
 *
 * <p>
 * NOTE: the workbook counts the lines of the "selected, approved" quotations
 * (IR-BR-026). The quotation has no selected flag, so approving a quotation
 * is taken as selecting it.</p>
 */
final class RequestServing {

    /** One included request item with its requested and served quantities. */
    static final class Line {

        final int entryNo;
        final String stockId;
        final String description;
        final double requested;
        final double served;

        Line(int fnEntryNo, String fsStockId, String fsDescription, double fnRequested, double fnServed) {
            entryNo = fnEntryNo;
            stockId = fsStockId == null ? "" : fsStockId;
            description = fsDescription == null ? "" : fsDescription;
            requested = fnRequested;
            served = fnServed;
        }

        double unserved() {
            return Math.max(0, requested - served);
        }

        boolean isServed() {
            return served >= requested;
        }

        /** The quotation line is for this request item. */
        boolean matches(String fsStockId, String fsDescription) {
            if (!stockId.isEmpty()) {
                return stockId.equals(fsStockId);
            }
            return (fsStockId == null || fsStockId.isEmpty()) && description.equals(fsDescription);
        }
    }

    private RequestServing() {
    }

    /**
     * The quotation statuses whose lines count as served (approved and
     * posted).
     */
    static String servingStatuses() {
        return SQLUtil.toSQL(POQuotationStatus.APPROVED) + ", " + SQLUtil.toSQL(POQuotationStatus.POSTED);
    }

    /**
     * The served quantity of request item alias {@code fsAlias}, as an SQL
     * expression.
     *
     * @param fsSourceCd the request's source code
     * @param fsExcludeQuotation a quotation left out of the count (the one
     * being approved), or empty
     */
    static String servedExpression(String fsAlias, String fsSourceCd, String fsExcludeQuotation) {
        return "IFNULL((SELECT SUM(qd.nQuantity) FROM PO_Quotation_Master qm"
                + " JOIN PO_Quotation_Detail qd ON qd.sTransNox = qm.sTransNox"
                + " WHERE qm.sSourceNo = " + fsAlias + ".sTransNox"
                + " AND qm.sSourceCd = " + SQLUtil.toSQL(fsSourceCd)
                + " AND qm.cTranStat IN (" + servingStatuses() + ")"
                + (fsExcludeQuotation == null || fsExcludeQuotation.isEmpty()
                        ? "" : " AND qm.sTransNox <> " + SQLUtil.toSQL(fsExcludeQuotation))
                + " AND IFNULL(qd.cReversex, '+') = '+'"
                + " AND IF(IFNULL(" + fsAlias + ".sStockIDx, '') = '',"
                + " IFNULL(qd.sStockIDx, '') = '' AND qd.sDescript = " + fsAlias + ".sDescript,"
                + " qd.sStockIDx = " + fsAlias + ".sStockIDx)), 0)";
    }

    /**
     * The condition "request {@code fsAlias}.sTransNox still has an item not
     * fully served", for the quotation's request pick list (IR-BR-017).
     */
    static String notFullyServedCondition(String fsMasterAlias, String fsSourceCd) {
        return "EXISTS (SELECT 1 FROM PO_Quotation_Request_Detail rq"
                + " WHERE rq.sTransNox = " + fsMasterAlias + ".sTransNox"
                + " AND IFNULL(rq.cReversex, '+') = '+'"
                + " AND rq.nQuantity > " + servedExpression("rq", fsSourceCd, "") + ")";
    }

    /** The included items of a request with their served quantities. */
    static List<Line> load(GRiderCAS foGRider, String fsTransNo, String fsSourceCd, String fsExcludeQuotation)
            throws SQLException {
        String lsSQL = "SELECT r.nEntryNox, r.sStockIDx, r.sDescript, IFNULL(r.nQuantity, 0) nQuantity, "
                + servedExpression("r", fsSourceCd, fsExcludeQuotation) + " nServedxx"
                + " FROM PO_Quotation_Request_Detail r"
                + " WHERE r.sTransNox = " + SQLUtil.toSQL(fsTransNo)
                + " AND IFNULL(r.cReversex, '+') = '+'"
                + " ORDER BY r.nEntryNox";
        ResultSet loRS = foGRider.executeQuery(lsSQL);
        if (loRS == null) {
            throw new SQLException("Unable to load the served quantities of request " + fsTransNo + ".");
        }
        List<Line> laLines = new ArrayList<>();
        try {
            while (loRS.next()) {
                laLines.add(new Line(loRS.getInt("nEntryNox"), loRS.getString("sStockIDx"), loRS.getString("sDescript"),
                        loRS.getDouble("nQuantity"), loRS.getDouble("nServedxx")));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laLines;
    }

    /** Every included item is fully served (a request with no items is not). */
    static boolean isFullyServed(List<Line> faLines) {
        if (faLines.isEmpty()) {
            return false;
        }
        for (Line loLine : faLines) {
            if (!loLine.isServed()) {
                return false;
            }
        }
        return true;
    }

    /**
     * IR-FR-006 / IR-US-016: the stock position of an item at the request's
     * destination branch, as an SQL query returning nOnHandxx, nOnOrderx and
     * nPendingx.
     *
     * <p>
     * Owner confirmed 2026-12-22 (destination branch; PO statuses 1, 2, 5, 6, 7):</p>
     * <ul>
     * <li>"the branch" is the request's destination (sDestinat), where the
     * items go;</li>
     * <li>on hand = Inv_Master.nQtyOnHnd of all its warehouses;</li>
     * <li>on order = quantity not yet received or cancelled on purchase orders
     * to that branch that are confirmed or later (PO status 1, 2, 5, 6, 7;
     * not open, cancelled, void, returned or waiting for approval);</li>
     * <li>other pending requests = the unserved quantity on the other open,
     * waiting or confirmed requests for that branch.</li>
     * </ul>
     */
    static String stockPositionSQL(String fsStockId, String fsDestination, String fsTransNo, String fsSourceCd) {
        String lsStock = SQLUtil.toSQL(fsStockId);
        String lsBranch = SQLUtil.toSQL(fsDestination);
        return "SELECT"
                + " IFNULL((SELECT SUM(i.nQtyOnHnd) FROM Inv_Master i"
                + " WHERE i.sStockIDx = " + lsStock + " AND i.sBranchCd = " + lsBranch + "), 0) nOnHandxx,"
                + " IFNULL((SELECT SUM(GREATEST(0, IFNULL(pd.nQuantity, 0) - IFNULL(pd.nReceived, 0) - IFNULL(pd.nCancelld, 0)))"
                + " FROM PO_Master pm JOIN PO_Detail pd ON pd.sTransNox = pm.sTransNox"
                + " WHERE pd.sStockIDx = " + lsStock + " AND pm.sDestinat = " + lsBranch
                + " AND pm.cTranStat IN ('1', '2', '5', '6', '7')), 0) nOnOrderx,"
                + " IFNULL((SELECT SUM(GREATEST(0, IFNULL(o.nQuantity, 0) - " + servedExpression("o", fsSourceCd, "") + "))"
                + " FROM PO_Quotation_Request_Detail o JOIN PO_Quotation_Request_Master om ON om.sTransNox = o.sTransNox"
                + " WHERE o.sStockIDx = " + lsStock + " AND om.sDestinat = " + lsBranch
                + " AND om.sTransNox <> " + SQLUtil.toSQL(fsTransNo == null ? "" : fsTransNo)
                + " AND om.cTranStat IN ('0', 'A', '1') AND IFNULL(o.cReversex, '+') = '+'), 0) nPendingx";
    }

    /**
     * IR-FR-021: the included lines of every supplier quotation made from the
     * request, whatever their status, oldest first.
     */
    static String linkedQuotationsSQL(String fsTransNo, String fsSourceCd) {
        return "SELECT qm.sTransNox, qm.dTransact, qm.dValidity, qm.cTranStat,"
                + " IFNULL(c.sCompnyNm, '') xSupplier, qd.nEntryNox,"
                + " IF(IFNULL(qd.sReplacDs, '') = '', IFNULL(qd.sDescript, ''),"
                + " CONCAT(IFNULL(qd.sDescript, ''), ' (offered: ', qd.sReplacDs, ')')) xItemDesc,"
                + " IFNULL(qd.nQuantity, 0) nQuantity, IFNULL(qd.nUnitPrce, 0) nUnitPrce"
                + " FROM PO_Quotation_Master qm"
                + " JOIN PO_Quotation_Detail qd ON qd.sTransNox = qm.sTransNox"
                + " LEFT JOIN Client_Master c ON c.sClientID = qm.sSupplier"
                + " WHERE qm.sSourceNo = " + SQLUtil.toSQL(fsTransNo)
                + " AND qm.sSourceCd = " + SQLUtil.toSQL(fsSourceCd)
                + " AND IFNULL(qd.cReversex, '+') = '+'"
                + " ORDER BY qm.dTransact, qm.sTransNox, qd.nEntryNox";
    }

    static List<LinkedQuotation> loadLinkedQuotations(GRiderCAS foGRider, String fsTransNo, String fsSourceCd)
            throws SQLException {
        ResultSet loRS = foGRider.executeQuery(linkedQuotationsSQL(fsTransNo, fsSourceCd));
        if (loRS == null) {
            throw new SQLException("Unable to load the quotations of request " + fsTransNo + ".");
        }
        List<LinkedQuotation> laRows = new ArrayList<>();
        try {
            while (loRS.next()) {
                laRows.add(new LinkedQuotation(loRS.getString("sTransNox"), loRS.getDate("dTransact"),
                        loRS.getString("xSupplier"), loRS.getString("cTranStat"), loRS.getDate("dValidity"),
                        loRS.getString("xItemDesc"), loRS.getDouble("nQuantity"), loRS.getDouble("nUnitPrce")));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laRows;
    }

    /** The request item a quotation line is for, or null. */
    static Line find(List<Line> faLines, String fsStockId, String fsDescription) {
        for (Line loLine : faLines) {
            if (loLine.matches(fsStockId, fsDescription)) {
                return loLine;
            }
        }
        return null;
    }
}
