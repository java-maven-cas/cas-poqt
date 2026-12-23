package ph.com.guanzongroup.cas.poqt.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import net.sf.jasperreports.engine.design.JRDesignBand;
import net.sf.jasperreports.engine.design.JRDesignExpression;
import net.sf.jasperreports.engine.design.JRDesignField;
import net.sf.jasperreports.engine.design.JRDesignParameter;
import net.sf.jasperreports.engine.design.JRDesignSection;
import net.sf.jasperreports.engine.design.JRDesignStaticText;
import net.sf.jasperreports.engine.design.JRDesignTextField;
import net.sf.jasperreports.engine.design.JasperDesign;
import net.sf.jasperreports.engine.type.HorizontalTextAlignEnum;
import net.sf.jasperreports.engine.type.OrientationEnum;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.cas.invx.InvTransCons;
import ph.com.guanzongroup.cas.poqt.status.POQuotationRequestStatus;

/**
 * WI-0022 (IR-FR-018, IR-SF-015): the request reports besides the existing
 * register (POQuotationRequest.loadReport):
 * <ul>
 * <li>Outstanding: the unserved items of confirmed requests, oldest expected
 * purchase date first, with the overdue flag (IR-FR-013);</li>
 * <li>Summary: requests per branch, industry and category, by status, with
 * the estimated amount.</li>
 * </ul>
 *
 * <p>
 * Both use the same filters as the register (the report screen's industry,
 * category, branch, destination and department texts, and the date range on
 * the transaction date), so the register's access scope applies to them too.
 * The layouts are built in code, so no report file has to be deployed.</p>
 */
public final class RequestReports {

    private static final String SOURCE_CD = InvTransCons.PURCHASE_ORDER_QUOTATION_REQUEST;

    /** The report screen's filters; empty text: any. */
    public static final class Filter {

        final String dateFrom;
        final String dateTo;
        final String industry;
        final String category;
        final String branch;
        final String destination;
        final String department;

        /**
         * @param fsDateFrom yyyy-MM-dd
         * @param fsDateTo yyyy-MM-dd
         */
        public Filter(String fsDateFrom, String fsDateTo, String fsIndustry, String fsCategory, String fsBranch,
                String fsDestination, String fsDepartment) {
            dateFrom = fsDateFrom;
            dateTo = fsDateTo;
            industry = fsIndustry;
            category = fsCategory;
            branch = fsBranch;
            destination = fsDestination;
            department = fsDepartment;
        }

        String condition() {
            return "a.dTransact BETWEEN " + SQLUtil.toSQL(dateFrom) + " AND " + SQLUtil.toSQL(dateTo)
                    + like("d.sDescript", industry)
                    + like("j.sDescript", category)
                    + like("g.sBranchNm", branch)
                    + like("h.sBranchNm", destination)
                    + like("f.sDeptName", department);
        }

        private static String like(String fsColumn, String fsValue) {
            return fsValue == null || fsValue.trim().isEmpty()
                    ? "" : " AND " + fsColumn + " LIKE " + SQLUtil.toSQL("%" + fsValue.trim() + "%");
        }
    }

    /** One unserved request item. */
    public static final class OutstandingLine {

        private final String transactionNo;
        private final Date transactionDate;
        private final Date expectedDate;
        private final String branch;
        private final String destination;
        private final String department;
        private final String category;
        private final String item;
        private final double requested;
        private final double served;
        private final boolean overdue;

        OutstandingLine(String fsTransNo, Date fdTransact, Date fdExpected, String fsBranch, String fsDestination,
                String fsDepartment, String fsCategory, String fsItem, double fnRequested, double fnServed,
                boolean fbOverdue) {
            transactionNo = fsTransNo;
            transactionDate = fdTransact;
            expectedDate = fdExpected;
            branch = nvl(fsBranch);
            destination = nvl(fsDestination);
            department = nvl(fsDepartment);
            category = nvl(fsCategory);
            item = nvl(fsItem);
            requested = fnRequested;
            served = fnServed;
            overdue = fbOverdue;
        }

        public String getTransactionNo() {
            return transactionNo;
        }

        public String getTransactionDate() {
            return text(transactionDate);
        }

        public String getExpectedDate() {
            return text(expectedDate);
        }

        public String getBranch() {
            return branch;
        }

        public String getDestination() {
            return destination;
        }

        public String getDepartment() {
            return department;
        }

        public String getCategory() {
            return category;
        }

        public String getItem() {
            return item;
        }

        public Double getRequested() {
            return requested;
        }

        public Double getServed() {
            return served;
        }

        public Double getUnserved() {
            return Math.max(0, requested - served);
        }

        public boolean isOverdue() {
            return overdue;
        }

        public String getOverdueText() {
            return overdue ? "OVERDUE" : "";
        }
    }

    /** Requests of one branch, industry and category. */
    public static final class SummaryLine {

        private final String branch;
        private final String industry;
        private final String category;
        private final int[] counts; //open, for approval, confirmed, posted, cancelled, void
        private final double estimated;

        SummaryLine(String fsBranch, String fsIndustry, String fsCategory, int[] faCounts, double fnEstimated) {
            branch = nvl(fsBranch);
            industry = nvl(fsIndustry);
            category = nvl(fsCategory);
            counts = faCounts.clone();
            estimated = fnEstimated;
        }

        public String getBranch() {
            return branch;
        }

        public String getIndustry() {
            return industry;
        }

        public String getCategory() {
            return category;
        }

        public Integer getOpen() {
            return counts[0];
        }

        public Integer getForApproval() {
            return counts[1];
        }

        public Integer getConfirmed() {
            return counts[2];
        }

        public Integer getPosted() {
            return counts[3];
        }

        public Integer getCancelled() {
            return counts[4];
        }

        public Integer getVoided() {
            return counts[5];
        }

        public Integer getTotal() {
            int lnTotal = 0;
            for (int lnCount : counts) {
                lnTotal += lnCount;
            }
            return lnTotal;
        }

        public Double getEstimated() {
            return estimated;
        }
    }

    private RequestReports() {
    }

    private static final String JOINS = " LEFT JOIN Industry d ON d.sIndstCdx = a.sIndstCdx"
            + " LEFT JOIN Department f ON f.sDeptIDxx = a.sDeptIDxx"
            + " LEFT JOIN Branch g ON g.sBranchCd = a.sBranchCd"
            + " LEFT JOIN Branch h ON h.sBranchCd = a.sDestinat"
            + " LEFT JOIN Category j ON j.sCategrCd = a.sCategrCd"
            + " LEFT JOIN Category_Level2 k ON k.sCategrCd = a.sCategCd2";

    static String outstandingSQL(Filter foFilter) {
        return "SELECT a.sTransNox, a.dTransact, a.dExpPurch, IFNULL(g.sBranchNm, '') xBranchNm,"
                + " IFNULL(h.sBranchNm, '') xDestintn, IFNULL(f.sDeptName, '') xDeptName,"
                + " IFNULL(k.sDescript, '') xCategLv2, IFNULL(b.sDescript, '') xItemDesc,"
                + " IFNULL(b.nQuantity, 0) nQuantity, " + RequestServing.servedExpression("b", SOURCE_CD, "") + " nServedxx"
                + " FROM PO_Quotation_Request_Master a"
                + " JOIN PO_Quotation_Request_Detail b ON b.sTransNox = a.sTransNox AND IFNULL(b.cReversex, '+') = '+'"
                + JOINS
                + " WHERE a.cTranStat = " + SQLUtil.toSQL(POQuotationRequestStatus.CONFIRMED)
                + " AND " + foFilter.condition()
                + " HAVING nQuantity > nServedxx"
                + " ORDER BY a.dExpPurch, a.sTransNox, b.nEntryNox";
    }

    static String summarySQL(Filter foFilter) {
        return "SELECT IFNULL(g.sBranchNm, '') xBranchNm, IFNULL(d.sDescript, '') xIndustry, IFNULL(j.sDescript, '') xCategory,"
                + count("0", "nOpenxxxx") + count("A", "nForAppvl") + count("1", "nConfirmd")
                + count("2", "nPostedxx") + count("3", "nCancelld") + count("4", "nVoidxxxx")
                + " IFNULL(SUM((SELECT SUM(IFNULL(r.nQuantity, 0) * IFNULL(r.nUnitPrce, 0)) FROM PO_Quotation_Request_Detail r"
                + " WHERE r.sTransNox = a.sTransNox AND IFNULL(r.cReversex, '+') = '+')), 0) nEstAmtxx"
                + " FROM PO_Quotation_Request_Master a"
                + JOINS
                + " WHERE " + foFilter.condition()
                + " GROUP BY xBranchNm, xIndustry, xCategory"
                + " ORDER BY xBranchNm, xIndustry, xCategory";
    }

    private static String count(String fsStatus, String fsAlias) {
        return " SUM(IF(UPPER(IFNULL(a.cTranStat, '')) = " + SQLUtil.toSQL(fsStatus) + ", 1, 0)) " + fsAlias + ",";
    }

    public static List<OutstandingLine> outstanding(GRiderCAS foGRider, Filter foFilter) throws SQLException {
        LocalDate ldToday = localDate(foGRider.getServerDate());
        ResultSet loRS = query(foGRider, outstandingSQL(foFilter));
        List<OutstandingLine> laRows = new ArrayList<>();
        try {
            while (loRS.next()) {
                Date ldExpected = loRS.getDate("dExpPurch");
                LocalDate ldDue = ldExpected == null ? null : localDate(ldExpected);
                boolean lbOverdue = ldDue != null && ldDue.getYear() > 1900 && ldToday != null && ldDue.isBefore(ldToday);
                laRows.add(new OutstandingLine(loRS.getString("sTransNox"), loRS.getDate("dTransact"),
                        ldDue == null || ldDue.getYear() <= 1900 ? null : ldExpected,
                        loRS.getString("xBranchNm"), loRS.getString("xDestintn"), loRS.getString("xDeptName"),
                        loRS.getString("xCategLv2"), loRS.getString("xItemDesc"),
                        loRS.getDouble("nQuantity"), loRS.getDouble("nServedxx"), lbOverdue));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laRows;
    }

    /** IR-FR-013: only the overdue lines of the outstanding report. */
    public static List<OutstandingLine> overdueOnly(List<OutstandingLine> faLines) {
        List<OutstandingLine> laRows = new ArrayList<>();
        for (OutstandingLine loLine : faLines) {
            if (loLine.isOverdue()) {
                laRows.add(loLine);
            }
        }
        return laRows;
    }

    public static List<SummaryLine> summary(GRiderCAS foGRider, Filter foFilter) throws SQLException {
        ResultSet loRS = query(foGRider, summarySQL(foFilter));
        List<SummaryLine> laRows = new ArrayList<>();
        try {
            while (loRS.next()) {
                laRows.add(new SummaryLine(loRS.getString("xBranchNm"), loRS.getString("xIndustry"), loRS.getString("xCategory"),
                        new int[]{loRS.getInt("nOpenxxxx"), loRS.getInt("nForAppvl"), loRS.getInt("nConfirmd"),
                            loRS.getInt("nPostedxx"), loRS.getInt("nCancelld"), loRS.getInt("nVoidxxxx")},
                        loRS.getDouble("nEstAmtxx")));
            }
        } finally {
            MiscUtil.close(loRS);
        }
        return laRows;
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
    /** A report column: bean property, heading, width (points), numeric. */
    static final class Column {

        final String property;
        final String heading;
        final int width;
        final Class<?> type;

        Column(String fsProperty, String fsHeading, int fnWidth, Class<?> foType) {
            property = fsProperty;
            heading = fsHeading;
            width = fnWidth;
            type = foType;
        }
    }

    static final Column[] OUTSTANDING_COLUMNS = {
        new Column("transactionNo", "Request No", 72, String.class),
        new Column("transactionDate", "Date", 56, String.class),
        new Column("expectedDate", "Expected", 56, String.class),
        new Column("branch", "Branch", 90, String.class),
        new Column("department", "Department", 80, String.class),
        new Column("category", "Category", 70, String.class),
        new Column("item", "Item", 170, String.class),
        new Column("requested", "Requested", 50, Double.class),
        new Column("served", "Served", 50, Double.class),
        new Column("unserved", "Unserved", 50, Double.class),
        new Column("overdueText", "", 58, String.class)};

    static final Column[] SUMMARY_COLUMNS = {
        new Column("branch", "Branch", 130, String.class),
        new Column("industry", "Industry", 100, String.class),
        new Column("category", "Category", 110, String.class),
        new Column("open", "Open", 46, Integer.class),
        new Column("forApproval", "For Appr.", 50, Integer.class),
        new Column("confirmed", "Confirmed", 54, Integer.class),
        new Column("posted", "Posted", 46, Integer.class),
        new Column("cancelled", "Cancelled", 54, Integer.class),
        new Column("voided", "Void", 40, Integer.class),
        new Column("total", "Total", 44, Integer.class),
        new Column("estimated", "Est. Amount", 128, Double.class)};

    /**
     * Fills a tabular landscape report.
     *
     * @param fsTitle report title
     * @param fsSubtitle date range and filters line
     */
    public static JasperPrint fill(String fsTitle, String fsCompany, String fsSubtitle, Column[] faColumns, List<?> faRows)
            throws JRException {
        Map<String, Object> loParams = new HashMap<>();
        loParams.put("sCompanyName", nvl(fsCompany));
        loParams.put("sTitle", nvl(fsTitle));
        loParams.put("sSubtitle", nvl(fsSubtitle));
        return JasperFillManager.fillReport(JasperCompileManager.compileReport(design(faColumns)), loParams,
                new JRBeanCollectionDataSource(faRows));
    }

    public static JasperPrint fillOutstanding(String fsCompany, String fsSubtitle, List<OutstandingLine> faRows)
            throws JRException {
        return fill("Outstanding Purchase Quotation Requests", fsCompany, fsSubtitle, OUTSTANDING_COLUMNS, faRows);
    }

    public static JasperPrint fillSummary(String fsCompany, String fsSubtitle, List<SummaryLine> faRows)
            throws JRException {
        return fill("Purchase Quotation Request Summary", fsCompany, fsSubtitle, SUMMARY_COLUMNS, faRows);
    }

    static JasperDesign design(Column[] faColumns) throws JRException {
        JasperDesign loDesign = new JasperDesign();
        loDesign.setName("RequestReport");
        loDesign.setOrientation(OrientationEnum.LANDSCAPE);
        loDesign.setPageWidth(842);
        loDesign.setPageHeight(595);
        loDesign.setLeftMargin(20);
        loDesign.setRightMargin(20);
        loDesign.setTopMargin(20);
        loDesign.setBottomMargin(20);
        loDesign.setColumnWidth(802);
        for (String lsName : new String[]{"sCompanyName", "sTitle", "sSubtitle"}) {
            JRDesignParameter loParam = new JRDesignParameter();
            loParam.setName(lsName);
            loParam.setValueClass(String.class);
            loDesign.addParameter(loParam);
        }
        for (Column loColumn : faColumns) {
            JRDesignField loField = new JRDesignField();
            loField.setName(loColumn.property);
            loField.setValueClass(loColumn.type);
            loDesign.addField(loField);
        }

        JRDesignBand loTitle = new JRDesignBand();
        loTitle.setHeight(54);
        loTitle.addElement(textField("$P{sCompanyName}", 0, 0, 802, 16, 12, true, HorizontalTextAlignEnum.LEFT, null));
        loTitle.addElement(textField("$P{sTitle}", 0, 17, 802, 16, 11, true, HorizontalTextAlignEnum.LEFT, null));
        loTitle.addElement(textField("$P{sSubtitle}", 0, 34, 802, 14, 8, false, HorizontalTextAlignEnum.LEFT, null));
        loDesign.setTitle(loTitle);

        JRDesignBand loHeader = new JRDesignBand();
        loHeader.setHeight(16);
        JRDesignBand loDetail = new JRDesignBand();
        loDetail.setHeight(14);
        int lnX = 0;
        for (Column loColumn : faColumns) {
            boolean lbNumber = Number.class.isAssignableFrom(loColumn.type);
            HorizontalTextAlignEnum loAlign = lbNumber ? HorizontalTextAlignEnum.RIGHT : HorizontalTextAlignEnum.LEFT;
            JRDesignStaticText loHeading = new JRDesignStaticText();
            loHeading.setX(lnX);
            loHeading.setY(0);
            loHeading.setWidth(loColumn.width);
            loHeading.setHeight(16);
            loHeading.setText(loColumn.heading);
            loHeading.setFontSize(8f);
            loHeading.setBold(true);
            loHeading.setHorizontalTextAlign(loAlign);
            loHeader.addElement(loHeading);
            String lsPattern = Double.class.equals(loColumn.type) ? "#,##0.00" : null;
            loDetail.addElement(textField("$F{" + loColumn.property + "}", lnX, 0, loColumn.width, 14, 8, false, loAlign, lsPattern));
            lnX += loColumn.width;
        }
        loDesign.setColumnHeader(loHeader);
        ((JRDesignSection) loDesign.getDetailSection()).addBand(loDetail);

        JRDesignBand loFooter = new JRDesignBand();
        loFooter.setHeight(14);
        loFooter.addElement(textField("\"Page \" + $V{PAGE_NUMBER}", 0, 0, 802, 14, 8, false, HorizontalTextAlignEnum.RIGHT, null));
        loDesign.setPageFooter(loFooter);

        JRDesignBand loEmpty = new JRDesignBand();
        loEmpty.setHeight(16);
        JRDesignStaticText loNone = new JRDesignStaticText();
        loNone.setWidth(802);
        loNone.setHeight(16);
        loNone.setText("No records.");
        loNone.setFontSize(9f);
        loEmpty.addElement(loNone);
        loDesign.setNoData(loEmpty);
        loDesign.setWhenNoDataType(net.sf.jasperreports.engine.type.WhenNoDataTypeEnum.ALL_SECTIONS_NO_DETAIL);
        return loDesign;
    }

    private static JRDesignTextField textField(String fsExpression, int fnX, int fnY, int fnWidth, int fnHeight,
            float fnFont, boolean fbBold, HorizontalTextAlignEnum foAlign, String fsPattern) {
        JRDesignTextField loText = new JRDesignTextField();
        loText.setX(fnX);
        loText.setY(fnY);
        loText.setWidth(fnWidth);
        loText.setHeight(fnHeight);
        loText.setExpression(new JRDesignExpression(fsExpression));
        loText.setFontSize(fnFont);
        loText.setBold(fbBold);
        loText.setHorizontalTextAlign(foAlign);
        loText.setTextAdjust(net.sf.jasperreports.engine.type.TextAdjustEnum.CUT_TEXT);
        loText.setBlankWhenNull(true);
        if (fsPattern != null) {
            loText.setPattern(fsPattern);
        }
        return loText;
    }

    // =====================================================================
    static String text(Date fdDate) {
        return fdDate == null ? "" : new SimpleDateFormat("MM/dd/yyyy").format(fdDate);
    }

    private static LocalDate localDate(Date fdDate) {
        if (fdDate == null) {
            return null;
        }
        if (fdDate instanceof java.sql.Date) {
            return ((java.sql.Date) fdDate).toLocalDate();
        }
        return fdDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static String nvl(String fsValue) {
        return fsValue == null ? "" : fsValue;
    }
}
