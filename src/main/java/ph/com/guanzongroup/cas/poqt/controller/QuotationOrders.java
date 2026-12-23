package ph.com.guanzongroup.cas.poqt.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.cas.invx.InvTransCons;

/**
 * WI-0023 (supplier quotation rules, section 7; SQ-FR-019, SQ-BR-026,
 * SQ-BR-027, SQ-SF-014): what a Selected quotation awarded, what purchase
 * orders already ordered from it, and what is left to order.
 *
 * <ul>
 * <li>Awarded: the quotation's included lines ({@code cReversex '+'}) with a
 * quantity; the item ordered is the substitute when there is one.</li>
 * <li>Ordered: the quantity on PO lines with {@code sSourceCd 'POQt'} and
 * {@code sSourceNo} = the quotation, on POs that are not cancelled or void
 * (optionally leaving out one PO, whose lines are then {@link #add added}
 * from memory).</li>
 * <li>An item quoted on two lines is filled in line order.</li>
 * </ul>
 *
 * Used by the quotation screens and by cas-po (lookup, limit, closing).
 */
public final class QuotationOrders {

    /** cas-po's PurchaseOrderStatus CANCELLED and VOID (cas-po depends on this module). */
    private static final String PO_CANCELLED = "3";
    private static final String PO_VOID = "4";
    private static final double EPSILON = 0.00001;

    /** One awarded line. */
    public static final class Line {

        final int entryNo;
        final String stockId;
        final String description;
        final double awarded;
        double ordered;

        Line(int fnEntryNo, String fsStockId, String fsDescription, double fnAwarded) {
            entryNo = fnEntryNo;
            stockId = fsStockId;
            description = fsDescription;
            awarded = fnAwarded;
        }

        public int getEntryNo() {
            return entryNo;
        }

        /** The item a PO orders: the substitute when there is one, otherwise the quoted item. */
        public String getStockId() {
            return stockId;
        }

        public String getDescription() {
            return description;
        }

        public double getAwarded() {
            return awarded;
        }

        public double getOrdered() {
            return ordered;
        }

        public double getRemaining() {
            return Math.max(awarded - ordered, 0);
        }
    }

    private final String psQuotationNo;
    private final List<Line> paLines;
    /** Ordered quantity per item (from the database, plus what was added). */
    private final Map<String, Double> paOrdered;

    QuotationOrders(String fsQuotationNo, List<Line> faLines, Map<String, Double> faOrdered) {
        psQuotationNo = fsQuotationNo;
        paLines = faLines;
        paOrdered = faOrdered;
        allocate();
    }

    /**
     * Loads one quotation's awarded lines and what purchase orders ordered
     * from it.
     *
     * @param fsExcludePO a PO to leave out (its lines are added from memory),
     * or null
     */
    public static QuotationOrders load(GRiderCAS foGRider, String fsQuotationNo, String fsExcludePO) throws SQLException {
        List<Line> laLines = new ArrayList<>();
        ResultSet loRS = query(foGRider, linesSQL(fsQuotationNo));
        try {
            while (loRS.next()) {
                String lsReplace = text(loRS.getString("sReplacID"));
                String lsDescription = lsReplace.isEmpty() ? text(loRS.getString("sDescript"))
                        : text(loRS.getString("sReplacDs"));
                laLines.add(new Line(loRS.getInt("nEntryNox"),
                        lsReplace.isEmpty() ? text(loRS.getString("sStockIDx")) : lsReplace,
                        lsDescription, loRS.getDouble("nQuantity")));
            }
        } finally {
            MiscUtil.close(loRS);
        }

        Map<String, Double> laOrdered = new LinkedHashMap<>();
        loRS = query(foGRider, orderedSQL(fsQuotationNo, fsExcludePO));
        try {
            while (loRS.next()) {
                laOrdered.merge(text(loRS.getString("sStockIDx")), loRS.getDouble("nQuantity"), Double::sum);
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return new QuotationOrders(fsQuotationNo, laLines, laOrdered);
    }

    /** The quotation's awarded lines (included, with a quantity). */
    static String linesSQL(String fsQuotationNo) {
        return "SELECT nEntryNox, sStockIDx, sDescript, sReplacID, sReplacDs, nQuantity"
                + " FROM PO_Quotation_Detail"
                + " WHERE sTransNox = " + SQLUtil.toSQL(fsQuotationNo)
                + " AND cReversex = '+'"
                + " AND nQuantity > 0"
                + " ORDER BY nEntryNox";
    }

    /** What POs that are not cancelled or void ordered from the quotation, per item. */
    static String orderedSQL(String fsQuotationNo, String fsExcludePO) {
        return "SELECT b.sStockIDx, SUM(b.nQuantity) AS nQuantity"
                + " FROM PO_Master a"
                + " JOIN PO_Detail b ON b.sTransNox = a.sTransNox"
                + " WHERE b.sSourceNo = " + SQLUtil.toSQL(fsQuotationNo)
                + " AND b.sSourceCd = " + SQLUtil.toSQL(InvTransCons.PURCHASE_ORDER_QUOTATION)
                + " AND a.cTranStat NOT IN (" + SQLUtil.toSQL(PO_CANCELLED) + ", " + SQLUtil.toSQL(PO_VOID) + ")"
                + (fsExcludePO == null || fsExcludePO.isEmpty() ? "" : " AND a.sTransNox <> " + SQLUtil.toSQL(fsExcludePO))
                + " GROUP BY b.sStockIDx";
    }

    /**
     * SQL condition (for a lookup on {@code PO_Quotation_Detail} aliased
     * {@code fsDetail}, of the quotation {@code fsMaster}): the line still has
     * something left to order.
     */
    public static String hasRemainingCondition(String fsMaster, String fsDetail) {
        return fsDetail + ".cReversex = '+'"
                + " AND " + fsDetail + ".nQuantity > (SELECT IFNULL(SUM(y.nQuantity), 0)"
                + " FROM PO_Detail y JOIN PO_Master x ON x.sTransNox = y.sTransNox"
                + " WHERE y.sSourceNo = " + fsMaster + ".sTransNox"
                + " AND y.sSourceCd = " + SQLUtil.toSQL(InvTransCons.PURCHASE_ORDER_QUOTATION)
                + " AND y.sStockIDx = IF(IFNULL(" + fsDetail + ".sReplacID, '') = '', " + fsDetail + ".sStockIDx, "
                + fsDetail + ".sReplacID)"
                + " AND x.cTranStat NOT IN (" + SQLUtil.toSQL(PO_CANCELLED) + ", " + SQLUtil.toSQL(PO_VOID) + "))";
    }

    /** Adds a quantity ordered by a PO held in memory (the one left out when loading). */
    public QuotationOrders add(String fsStockId, double fnQuantity) {
        paOrdered.merge(text(fsStockId), fnQuantity, Double::sum);
        allocate();
        return this;
    }

    /** Spreads each item's ordered quantity over its lines, in line order. */
    private void allocate() {
        Map<String, Double> laLeft = new LinkedHashMap<>(paOrdered);
        for (Line loLine : paLines) {
            double lnLeft = laLeft.getOrDefault(loLine.stockId, 0.0);
            loLine.ordered = Math.min(lnLeft, loLine.awarded);
            laLeft.put(loLine.stockId, lnLeft - loLine.ordered);
        }
        //more than awarded stays on the item's last line, so it shows as over-ordered
        for (int lnCtr = paLines.size() - 1; lnCtr >= 0; lnCtr--) {
            Line loLine = paLines.get(lnCtr);
            double lnLeft = laLeft.getOrDefault(loLine.stockId, 0.0);
            if (lnLeft > EPSILON) {
                loLine.ordered += lnLeft;
                laLeft.put(loLine.stockId, 0.0);
            }
        }
    }

    public String getQuotationNo() {
        return psQuotationNo;
    }

    public List<Line> getLines() {
        return Collections.unmodifiableList(paLines);
    }

    /** Whether the item is awarded on this quotation. */
    public boolean isAwarded(String fsStockId) {
        for (Line loLine : paLines) {
            if (loLine.stockId.equals(text(fsStockId))) {
                return true;
            }
        }
        return false;
    }

    /** The item's awarded quantity (all its lines). */
    public double getAwarded(String fsStockId) {
        double lnAwarded = 0;
        for (Line loLine : paLines) {
            if (loLine.stockId.equals(text(fsStockId))) {
                lnAwarded += loLine.awarded;
            }
        }
        return lnAwarded;
    }

    /** The item's ordered quantity. */
    public double getOrdered(String fsStockId) {
        return paOrdered.getOrDefault(text(fsStockId), 0.0);
    }

    /** What is left to order of the item (never below zero). */
    public double getRemaining(String fsStockId) {
        return Math.max(getAwarded(fsStockId) - getOrdered(fsStockId), 0);
    }

    /** SQ-BR-027: every awarded line is ordered in full. */
    public boolean isFullyOrdered() {
        if (paLines.isEmpty()) {
            return false;
        }
        for (Line loLine : paLines) {
            if (loLine.awarded - loLine.ordered > EPSILON) {
                return false;
            }
        }
        return true;
    }

    private static ResultSet query(GRiderCAS foGRider, String fsSQL) throws SQLException {
        ResultSet loRS = foGRider.executeQuery(fsSQL);
        if (loRS == null) {
            throw new SQLException("Unable to load the ordered quantities of the quotation.");
        }
        return loRS;
    }

    private static String text(String fsValue) {
        return fsValue == null ? "" : fsValue.trim();
    }
}
