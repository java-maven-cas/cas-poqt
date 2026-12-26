package ph.com.guanzongroup.cas.poqt.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperPrint;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.cas.invx.InvTransCons;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;

/**
 * WI-0023 slice 5 (supplier quotation rules, section 9; SQ-FR-022, D12): the
 * quotation reports.
 * <ul>
 * <li>Register: one row per quotation.</li>
 * <li>Comparison: the lines of Confirmed quotations (waiting for the award),
 * per request (or direct group) and item, lowest net price first and
 * marked.</li>
 * <li>Award summary: the awarded lines of Selected and Posted quotations,
 * with what POs ordered and what is left.</li>
 * <li>Supplier price history: the confirmed prices per item, newest
 * first.</li>
 * </ul>
 *
 * <p>
 * Direct quotations (no source request) show "Direct" in the Source column
 * (SQ-FR-024, SQ-FR-025). The date range is on the quotation date. The access
 * scope (SQ-BR-030) is the report screen's: an exact industry, category and
 * branch when the menu is not the main or general industry, as the request
 * report. The layouts are built in code, so no report file has to be
 * deployed.</p>
 */
public final class QuotationReports {

    static final String DIRECT = "Direct";
    private static final String PO_CANCELLED = "3";
    private static final String PO_VOID = "4";

    private QuotationReports() {
    }

    /** The report screen's filters; an empty value: any. */
    public static final class Filter {

        final String dateFrom;
        final String dateTo;
        String industryCode = "";
        String categoryCode = "";
        String branchCode = "";
        String industry = "";
        String category = "";
        String branch = "";
        String supplier = "";
        String item = "";

        /**
         * @param fsDateFrom yyyy-MM-dd
         * @param fsDateTo yyyy-MM-dd
         */
        public Filter(String fsDateFrom, String fsDateTo) {
            dateFrom = fsDateFrom;
            dateTo = fsDateTo;
        }

        /** SQ-BR-030: the menu's industry and category and the user's branch (exact codes). */
        public Filter scope(String fsIndustryCode, String fsCategoryCode, String fsBranchCode) {
            industryCode = nvl(fsIndustryCode);
            categoryCode = nvl(fsCategoryCode);
            branchCode = nvl(fsBranchCode);
            return this;
        }

        /** Name filters (contains); used when the screen is not scoped. */
        public Filter names(String fsIndustry, String fsCategory, String fsBranch) {
            industry = nvl(fsIndustry);
            category = nvl(fsCategory);
            branch = nvl(fsBranch);
            return this;
        }

        public Filter supplier(String fsSupplier) {
            supplier = nvl(fsSupplier);
            return this;
        }

        /** Item description (contains); the comparison, award and price reports. */
        public Filter item(String fsItem) {
            item = nvl(fsItem);
            return this;
        }

        String condition() {
            return "a.dTransact BETWEEN " + SQLUtil.toSQL(dateFrom) + " AND " + SQLUtil.toSQL(dateTo)
                    + equal("a.sIndstCdx", industryCode)
                    + equal("a.sCategrCd", categoryCode)
                    + equal("a.sBranchCd", branchCode)
                    + like("d.sDescript", industry)
                    + like("j.sDescript", category)
                    + like("g.sBranchNm", branch)
                    + like("c.sCompnyNm", supplier);
        }

        String itemCondition() {
            return item.trim().isEmpty() ? ""
                    : " AND (b.sDescript LIKE " + SQLUtil.toSQL("%" + item.trim() + "%")
                    + " OR b.sReplacDs LIKE " + SQLUtil.toSQL("%" + item.trim() + "%") + ")";
        }

        private static String equal(String fsColumn, String fsValue) {
            return fsValue == null || fsValue.trim().isEmpty()
                    ? "" : " AND " + fsColumn + " = " + SQLUtil.toSQL(fsValue.trim());
        }

        private static String like(String fsColumn, String fsValue) {
            return fsValue == null || fsValue.trim().isEmpty()
                    ? "" : " AND " + fsColumn + " LIKE " + SQLUtil.toSQL("%" + fsValue.trim() + "%");
        }
    }

    // =====================================================================
    // Rows (bean properties are the report columns)
    // =====================================================================
    /** One quotation. */
    public static final class RegisterLine {

        String transactionNo = "";
        Date transactionDate;
        String reference = "";
        String branch = "";
        String category = "";
        String supplier = "";
        String source = "";
        String term = "";
        Date validity;
        double total;
        String status = "";

        public String getTransactionNo() {
            return transactionNo;
        }

        public String getTransactionDate() {
            return RequestReports.text(transactionDate);
        }

        public String getReference() {
            return reference;
        }

        public String getBranch() {
            return branch;
        }

        public String getCategory() {
            return category;
        }

        public String getSupplier() {
            return supplier;
        }

        public String getSource() {
            return source;
        }

        public String getTerm() {
            return term;
        }

        public String getValidity() {
            return RequestReports.text(validity);
        }

        public Double getTotal() {
            return total;
        }

        public String getStatus() {
            return status;
        }
    }

    /** One quoted line, for the comparison and the price history. */
    public static final class PriceLine {

        String group = "";
        String source = "";
        String itemKey = "";
        String item = "";
        String transactionNo = "";
        Date transactionDate;
        String supplier = "";
        double quantity;
        double unitPrice;
        double discountRate;
        double discountAmount;
        Date validity;
        String status = "";
        boolean lowest;

        public String getSource() {
            return source;
        }

        public String getItem() {
            return item;
        }

        public String getTransactionNo() {
            return transactionNo;
        }

        public String getTransactionDate() {
            return RequestReports.text(transactionDate);
        }

        public String getSupplier() {
            return supplier;
        }

        public Double getQuantity() {
            return quantity;
        }

        public Double getUnitPrice() {
            return unitPrice;
        }

        public Double getDiscountRate() {
            return discountRate;
        }

        public Double getDiscountAmount() {
            return discountAmount;
        }

        /** As the comparison screen: unit price less the rate and the amount discount. */
        public Double getNetPrice() {
            return unitPrice - (unitPrice * discountRate / 100 + discountAmount);
        }

        public String getValidity() {
            return RequestReports.text(validity);
        }

        public String getStatus() {
            return status;
        }

        public boolean isLowest() {
            return lowest;
        }

        public String getLowestText() {
            return lowest ? "Lowest" : "";
        }
    }

    /** One awarded line with what POs ordered. */
    public static final class AwardLine {

        String transactionNo = "";
        Date transactionDate;
        String source = "";
        String supplier = "";
        int entryNo;
        String stockId = "";
        String item = "";
        double awarded;
        double netPrice;
        double ordered;
        String status = "";

        public String getTransactionNo() {
            return transactionNo;
        }

        public String getTransactionDate() {
            return RequestReports.text(transactionDate);
        }

        public String getSource() {
            return source;
        }

        public String getSupplier() {
            return supplier;
        }

        public String getItem() {
            return item;
        }

        public Double getAwarded() {
            return awarded;
        }

        public Double getNetPrice() {
            return netPrice;
        }

        public Double getAmount() {
            return awarded * netPrice;
        }

        public Double getOrdered() {
            return ordered;
        }

        public Double getRemaining() {
            return Math.max(awarded - ordered, 0);
        }

        public String getStatus() {
            return status;
        }
    }

    // =====================================================================
    // SQL
    // =====================================================================
    private static final String JOINS
            = " LEFT JOIN Client_Master c ON c.sClientID = a.sSupplier"
            + " LEFT JOIN Industry d ON d.sIndstCdx = a.sIndstCdx"
            + " LEFT JOIN Category j ON j.sCategrCd = a.sCategrCd"
            + " LEFT JOIN Branch g ON g.sBranchCd = a.sBranchCd"
            + " LEFT JOIN Term t ON t.sTermCode = a.sTermCode";

    private static final String MASTER_COLUMNS
            = "a.sTransNox, a.dTransact, a.sReferNox, a.sSourceNo, a.sSourceCd, a.sIndstCdx, a.sCategrCd, a.sBranchCd,"
            + " a.dValidity, a.nTranTotl, a.cTranStat, IFNULL(c.sCompnyNm, '') xSupplier, IFNULL(j.sDescript, '') xCategory,"
            + " IFNULL(g.sBranchNm, '') xBranchNm, IFNULL(t.sDescript, '') xTermNme";

    private static final String LINE_COLUMNS
            = ", b.nEntryNox, b.sStockIDx, b.sDescript, b.sReplacID, b.sReplacDs, b.nQuantity, b.nUnitPrce,"
            + " b.nDiscRate, b.nDiscAmtx";

    static String registerSQL(Filter foFilter) {
        return "SELECT " + MASTER_COLUMNS
                + " FROM PO_Quotation_Master a" + JOINS
                + " WHERE " + foFilter.condition()
                + " ORDER BY a.dTransact, a.sTransNox";
    }

    /** Included quoted lines (cReversex '+', quantity above 0) of quotations at the given statuses. */
    static String linesSQL(Filter foFilter, String... faStatus) {
        return "SELECT " + MASTER_COLUMNS + LINE_COLUMNS
                + " FROM PO_Quotation_Master a"
                + " JOIN PO_Quotation_Detail b ON b.sTransNox = a.sTransNox AND b.cReversex = '+' AND b.nQuantity > 0"
                + JOINS
                + " WHERE " + foFilter.condition()
                + " AND a.cTranStat IN (" + list(faStatus) + ")"
                + foFilter.itemCondition()
                + " ORDER BY a.dTransact, a.sTransNox, b.nEntryNox";
    }

    /** What POs that are not cancelled or void ordered from the Selected and Posted quotations of the filter. */
    static String orderedSQL(Filter foFilter) {
        return "SELECT y.sSourceNo, y.sStockIDx, SUM(y.nQuantity) nQuantity"
                + " FROM PO_Master x"
                + " JOIN PO_Detail y ON y.sTransNox = x.sTransNox"
                + " WHERE y.sSourceCd = " + SQLUtil.toSQL(InvTransCons.PURCHASE_ORDER_QUOTATION)
                + " AND x.cTranStat NOT IN (" + list(PO_CANCELLED, PO_VOID) + ")"
                + " AND y.sSourceNo IN (SELECT a.sTransNox FROM PO_Quotation_Master a" + JOINS
                + " WHERE " + foFilter.condition()
                + " AND a.cTranStat IN (" + list(POQuotationStatus.APPROVED, POQuotationStatus.POSTED) + "))"
                + " GROUP BY y.sSourceNo, y.sStockIDx";
    }

    private static String list(String... faValues) {
        StringBuilder loList = new StringBuilder();
        for (String lsValue : faValues) {
            loList.append(loList.length() == 0 ? "" : ", ").append(SQLUtil.toSQL(lsValue));
        }
        return loList.toString();
    }

    // =====================================================================
    // Loading
    // =====================================================================
    public static List<RegisterLine> register(GRiderCAS foGRider, Filter foFilter) throws SQLException {
        List<RegisterLine> laRows = new ArrayList<>();
        ResultSet loRS = query(foGRider, registerSQL(foFilter));
        try {
            while (loRS.next()) {
                RegisterLine loRow = new RegisterLine();
                loRow.transactionNo = text(loRS.getString("sTransNox"));
                loRow.transactionDate = loRS.getDate("dTransact");
                loRow.reference = text(loRS.getString("sReferNox"));
                loRow.branch = text(loRS.getString("xBranchNm"));
                loRow.category = text(loRS.getString("xCategory"));
                loRow.supplier = text(loRS.getString("xSupplier"));
                loRow.source = source(loRS.getString("sSourceNo"));
                loRow.term = text(loRS.getString("xTermNme"));
                loRow.validity = loRS.getDate("dValidity");
                loRow.total = loRS.getDouble("nTranTotl");
                loRow.status = POQuotationStatus.name(text(loRS.getString("cTranStat")));
                laRows.add(loRow);
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laRows;
    }

    /**
     * The Confirmed quotations' lines, grouped as the comparison screen
     * groups them: the request, or (direct) the industry, category and
     * branch; then the item (the quoted stock item, or the description).
     * Sorted by group, item and net price; the lowest net price of each item
     * is marked.
     */
    public static List<PriceLine> comparison(GRiderCAS foGRider, Filter foFilter) throws SQLException {
        List<PriceLine> laRows = readPrices(foGRider, linesSQL(foFilter, POQuotationStatus.CONFIRMED));
        markLowest(laRows);
        laRows.sort((a, b) -> {
            int lnOrder = a.group.compareTo(b.group);
            if (lnOrder == 0) {
                lnOrder = a.item.compareToIgnoreCase(b.item);
            }
            if (lnOrder == 0) {
                lnOrder = a.itemKey.compareTo(b.itemKey);
            }
            if (lnOrder == 0) {
                lnOrder = Double.compare(a.getNetPrice(), b.getNetPrice());
            }
            return lnOrder;
        });
        return laRows;
    }

    /** Marks the lowest net price of each group and item (every line on a tie). */
    static void markLowest(List<PriceLine> faRows) {
        Map<String, Double> laLowest = new LinkedHashMap<>();
        for (PriceLine loRow : faRows) {
            laLowest.merge(loRow.group + "|" + loRow.itemKey, loRow.getNetPrice(), Math::min);
        }
        for (PriceLine loRow : faRows) {
            loRow.lowest = Math.abs(loRow.getNetPrice() - laLowest.get(loRow.group + "|" + loRow.itemKey)) < 0.00001;
        }
    }

    /**
     * The confirmed prices: lines of Confirmed, Selected, Posted and Cancelled
     * quotations (a quotation is cancelled only from Confirmed or Selected),
     * per item, newest first.
     */
    public static List<PriceLine> priceHistory(GRiderCAS foGRider, Filter foFilter) throws SQLException {
        List<PriceLine> laRows = readPrices(foGRider, linesSQL(foFilter, POQuotationStatus.CONFIRMED,
                POQuotationStatus.APPROVED, POQuotationStatus.POSTED, POQuotationStatus.CANCELLED));
        laRows.sort((a, b) -> {
            int lnOrder = a.item.compareToIgnoreCase(b.item);
            if (lnOrder == 0) {
                lnOrder = a.itemKey.compareTo(b.itemKey);
            }
            if (lnOrder == 0) {
                lnOrder = compareDates(b.transactionDate, a.transactionDate);
            }
            if (lnOrder == 0) {
                lnOrder = b.transactionNo.compareTo(a.transactionNo);
            }
            return lnOrder;
        });
        return laRows;
    }

    private static List<PriceLine> readPrices(GRiderCAS foGRider, String fsSQL) throws SQLException {
        List<PriceLine> laRows = new ArrayList<>();
        ResultSet loRS = query(foGRider, fsSQL);
        try {
            while (loRS.next()) {
                PriceLine loRow = new PriceLine();
                String lsSourceNo = text(loRS.getString("sSourceNo"));
                loRow.source = source(lsSourceNo);
                loRow.group = lsSourceNo.isEmpty()
                        ? DIRECT + "|" + text(loRS.getString("sIndstCdx")) + "|" + text(loRS.getString("sCategrCd"))
                        + "|" + text(loRS.getString("sBranchCd"))
                        : lsSourceNo;
                String lsDescription = text(loRS.getString("sDescript"));
                loRow.itemKey = QuotationComparison.key(text(loRS.getString("sStockIDx")), lsDescription);
                loRow.item = itemText(lsDescription, loRS.getString("sReplacID"), loRS.getString("sReplacDs"));
                loRow.transactionNo = text(loRS.getString("sTransNox"));
                loRow.transactionDate = loRS.getDate("dTransact");
                loRow.supplier = text(loRS.getString("xSupplier"));
                loRow.quantity = loRS.getDouble("nQuantity");
                loRow.unitPrice = loRS.getDouble("nUnitPrce");
                loRow.discountRate = loRS.getDouble("nDiscRate");
                loRow.discountAmount = loRS.getDouble("nDiscAmtx");
                loRow.validity = loRS.getDate("dValidity");
                loRow.status = POQuotationStatus.name(text(loRS.getString("cTranStat")));
                laRows.add(loRow);
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laRows;
    }

    /**
     * The awarded lines of Selected and Posted quotations, with the ordered
     * quantity spread over the lines as the quotation's tracker does
     * ({@link QuotationOrders}).
     */
    public static List<AwardLine> awardSummary(GRiderCAS foGRider, Filter foFilter) throws SQLException {
        List<AwardLine> laRows = new ArrayList<>();
        ResultSet loRS = query(foGRider, linesSQL(foFilter, POQuotationStatus.APPROVED, POQuotationStatus.POSTED));
        try {
            while (loRS.next()) {
                AwardLine loRow = new AwardLine();
                loRow.transactionNo = text(loRS.getString("sTransNox"));
                loRow.transactionDate = loRS.getDate("dTransact");
                loRow.source = source(loRS.getString("sSourceNo"));
                loRow.supplier = text(loRS.getString("xSupplier"));
                loRow.entryNo = loRS.getInt("nEntryNox");
                String lsReplace = text(loRS.getString("sReplacID"));
                loRow.stockId = lsReplace.isEmpty() ? text(loRS.getString("sStockIDx")) : lsReplace;
                loRow.item = itemText(loRS.getString("sDescript"), lsReplace, loRS.getString("sReplacDs"));
                loRow.awarded = loRS.getDouble("nQuantity");
                double lnPrice = loRS.getDouble("nUnitPrce");
                loRow.netPrice = lnPrice - (lnPrice * loRS.getDouble("nDiscRate") / 100 + loRS.getDouble("nDiscAmtx"));
                loRow.status = POQuotationStatus.name(text(loRS.getString("cTranStat")));
                laRows.add(loRow);
            }
        } finally {
            MiscUtil.close(loRS);
        }
        if (laRows.isEmpty()) {
            return laRows;
        }

        Map<String, Map<String, Double>> laOrdered = new LinkedHashMap<>();
        loRS = query(foGRider, orderedSQL(foFilter));
        try {
            while (loRS.next()) {
                laOrdered.computeIfAbsent(text(loRS.getString("sSourceNo")), k -> new LinkedHashMap<>())
                        .merge(text(loRS.getString("sStockIDx")), loRS.getDouble("nQuantity"), Double::sum);
            }
        } finally {
            MiscUtil.close(loRS);
        }
        applyOrdered(laRows, laOrdered);
        return laRows;
    }

    /** Spreads each quotation's ordered quantities over its lines (QuotationOrders' rule). */
    static void applyOrdered(List<AwardLine> faRows, Map<String, Map<String, Double>> faOrdered) {
        Map<String, List<AwardLine>> laByQuotation = new LinkedHashMap<>();
        for (AwardLine loRow : faRows) {
            laByQuotation.computeIfAbsent(loRow.transactionNo, k -> new ArrayList<>()).add(loRow);
        }
        for (Map.Entry<String, List<AwardLine>> loEntry : laByQuotation.entrySet()) {
            List<QuotationOrders.Line> laLines = new ArrayList<>();
            for (AwardLine loRow : loEntry.getValue()) {
                laLines.add(new QuotationOrders.Line(loRow.entryNo, loRow.stockId, loRow.item, loRow.awarded));
            }
            Map<String, Double> laItems = faOrdered.get(loEntry.getKey());
            QuotationOrders loOrders = new QuotationOrders(loEntry.getKey(), laLines,
                    laItems == null ? new LinkedHashMap<>() : new LinkedHashMap<>(laItems));
            for (int lnCtr = 0; lnCtr < laLines.size(); lnCtr++) {
                loEntry.getValue().get(lnCtr).ordered = loOrders.getLines().get(lnCtr).getOrdered();
            }
        }
    }

    private static ResultSet query(GRiderCAS foGRider, String fsSQL) throws SQLException {
        ResultSet loRS = foGRider.executeQuery(fsSQL);
        if (loRS == null) {
            throw new SQLException("Unable to load the report.");
        }
        return loRS;
    }

    // =====================================================================
    // Layouts
    // =====================================================================
    static final RequestReports.Column[] REGISTER_COLUMNS = {
        new RequestReports.Column("transactionNo", "Quotation No", 72, String.class),
        new RequestReports.Column("transactionDate", "Date", 52, String.class),
        new RequestReports.Column("reference", "Reference", 70, String.class),
        new RequestReports.Column("branch", "Branch", 90, String.class),
        new RequestReports.Column("category", "Category", 80, String.class),
        new RequestReports.Column("supplier", "Supplier", 130, String.class),
        new RequestReports.Column("source", "Source", 72, String.class),
        new RequestReports.Column("term", "Term", 60, String.class),
        new RequestReports.Column("validity", "Validity", 52, String.class),
        new RequestReports.Column("total", "Total", 70, Double.class),
        new RequestReports.Column("status", "Status", 54, String.class)};

    static final RequestReports.Column[] COMPARISON_COLUMNS = {
        new RequestReports.Column("source", "Source", 72, String.class),
        new RequestReports.Column("item", "Item", 170, String.class),
        new RequestReports.Column("transactionNo", "Quotation No", 72, String.class),
        new RequestReports.Column("supplier", "Supplier", 130, String.class),
        new RequestReports.Column("quantity", "Qty", 44, Double.class),
        new RequestReports.Column("unitPrice", "Unit Price", 64, Double.class),
        new RequestReports.Column("discountRate", "Disc %", 40, Double.class),
        new RequestReports.Column("discountAmount", "Disc Amt", 54, Double.class),
        new RequestReports.Column("netPrice", "Net Price", 64, Double.class),
        new RequestReports.Column("validity", "Validity", 52, String.class),
        new RequestReports.Column("lowestText", "", 40, String.class)};

    static final RequestReports.Column[] AWARD_COLUMNS = {
        new RequestReports.Column("transactionNo", "Quotation No", 72, String.class),
        new RequestReports.Column("transactionDate", "Date", 52, String.class),
        new RequestReports.Column("source", "Source", 72, String.class),
        new RequestReports.Column("supplier", "Supplier", 110, String.class),
        new RequestReports.Column("item", "Item", 150, String.class),
        new RequestReports.Column("awarded", "Awarded", 50, Double.class),
        new RequestReports.Column("netPrice", "Net Price", 64, Double.class),
        new RequestReports.Column("amount", "Amount", 74, Double.class),
        new RequestReports.Column("ordered", "Ordered", 50, Double.class),
        new RequestReports.Column("remaining", "Remaining", 54, Double.class),
        new RequestReports.Column("status", "Status", 54, String.class)};

    static final RequestReports.Column[] PRICE_COLUMNS = {
        new RequestReports.Column("item", "Item", 150, String.class),
        new RequestReports.Column("transactionDate", "Date", 52, String.class),
        new RequestReports.Column("transactionNo", "Quotation No", 72, String.class),
        new RequestReports.Column("supplier", "Supplier", 140, String.class),
        new RequestReports.Column("source", "Source", 72, String.class),
        new RequestReports.Column("quantity", "Qty", 44, Double.class),
        new RequestReports.Column("unitPrice", "Unit Price", 64, Double.class),
        new RequestReports.Column("discountRate", "Disc %", 40, Double.class),
        new RequestReports.Column("discountAmount", "Disc Amt", 54, Double.class),
        new RequestReports.Column("netPrice", "Net Price", 64, Double.class),
        new RequestReports.Column("status", "Status", 50, String.class)};

    public static JasperPrint fillRegister(String fsCompany, String fsSubtitle, List<RegisterLine> faRows)
            throws JRException {
        return RequestReports.fill("Supplier Quotation Register", fsCompany, fsSubtitle, REGISTER_COLUMNS, faRows);
    }

    public static JasperPrint fillComparison(String fsCompany, String fsSubtitle, List<PriceLine> faRows)
            throws JRException {
        return RequestReports.fill("Supplier Quotation Comparison (confirmed, not yet awarded)", fsCompany, fsSubtitle,
                COMPARISON_COLUMNS, faRows);
    }

    public static JasperPrint fillAwardSummary(String fsCompany, String fsSubtitle, List<AwardLine> faRows)
            throws JRException {
        return RequestReports.fill("Supplier Quotation Award Summary", fsCompany, fsSubtitle, AWARD_COLUMNS, faRows);
    }

    public static JasperPrint fillPriceHistory(String fsCompany, String fsSubtitle, List<PriceLine> faRows)
            throws JRException {
        return RequestReports.fill("Supplier Price History by Item", fsCompany, fsSubtitle, PRICE_COLUMNS, faRows);
    }

    // =====================================================================
    static String source(String fsSourceNo) {
        String lsSource = text(fsSourceNo);
        return lsSource.isEmpty() ? DIRECT : lsSource;
    }

    /** The quoted item, and the substitute when there is one. */
    static String itemText(String fsDescription, String fsReplaceId, String fsReplaceDescription) {
        String lsItem = text(fsDescription);
        if (text(fsReplaceId).isEmpty() && text(fsReplaceDescription).isEmpty()) {
            return lsItem;
        }
        return lsItem + " (substitute: " + text(fsReplaceDescription) + ")";
    }

    private static int compareDates(Date fdA, Date fdB) {
        if (fdA == null || fdB == null) {
            return fdA == null ? (fdB == null ? 0 : -1) : 1;
        }
        return fdA.compareTo(fdB);
    }

    private static String text(String fsValue) {
        return fsValue == null ? "" : fsValue.trim();
    }

    private static String nvl(String fsValue) {
        return fsValue == null ? "" : fsValue;
    }
}
