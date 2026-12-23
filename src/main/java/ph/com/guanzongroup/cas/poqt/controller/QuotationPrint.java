package ph.com.guanzongroup.cas.poqt.controller;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.text.SimpleDateFormat;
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
import net.sf.jasperreports.engine.type.TextAdjustEnum;
import ph.com.guanzongroup.appdriver.base.GRiderCAS;
import ph.com.guanzongroup.appdriver.base.MiscUtil;
import ph.com.guanzongroup.appdriver.base.SQLUtil;
import ph.com.guanzongroup.cas.poqt.status.POQuotationStatus;

/**
 * WI-0023 slice 5 (SQ-FR-021, SQ-BR-035): the supplier quotation printout.
 *
 * <p>
 * Shows the supplier, the source (the request, or "Direct"), the reference,
 * terms and validity, the included lines (cReversex '+') with their prices,
 * and the totals as saved on the quotation (nothing is recomputed). Below them
 * the encoder with the date and time it was prepared, and the confirmer and
 * approver from the status history (the latest active change to Confirmed and
 * to Selected), each with the date and time. A step not yet done prints
 * blank.</p>
 *
 * <p>
 * The layout is built in code (portrait A4), so no report file has to be
 * deployed.</p>
 */
public final class QuotationPrint {

    private static final String TABLE = "PO_Quotation_Master";
    private static final String DATE_TIME = "MM/dd/yyyy hh:mm a";

    /** One printed line. */
    public static final class Line {

        int entryNo;
        String item = "";
        double quantity;
        double unitPrice;
        double discountRate;
        double discountAmount;

        public Integer getEntryNo() {
            return entryNo;
        }

        public String getItem() {
            return item;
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

        /** As the quotation's cost: unit price less the rate and the amount discount. */
        public Double getNetPrice() {
            return unitPrice - (unitPrice * discountRate / 100 + discountAmount);
        }

        public Double getAmount() {
            return getNetPrice() * quantity;
        }
    }

    /** A signatory: name and when; both empty when the step is not done. */
    public static final class Signatory {

        final String name;
        final String when;

        Signatory(String fsName, String fsWhen) {
            name = fsName == null ? "" : fsName;
            when = fsWhen == null ? "" : fsWhen;
        }

        public String getName() {
            return name;
        }

        public String getWhen() {
            return when;
        }
    }

    private final Map<String, Object> paHeader = new HashMap<>();
    private final List<Line> paLines = new ArrayList<>();
    private Signatory poEncoder = new Signatory("", "");
    private Signatory poConfirmer = new Signatory("", "");
    private Signatory poApprover = new Signatory("", "");

    private QuotationPrint() {
    }

    static String masterSQL(String fsTransNo) {
        return "SELECT a.sTransNox, a.dTransact, a.sReferNox, a.dReferDte, a.dValidity, a.sSourceNo, a.sRemarksx,"
                + " a.cTranStat, a.nGrossAmt, a.nDiscount, a.nAddDiscx, a.nVATRatex, a.nVATAmtxx, a.cVATAdded,"
                + " a.nFreightx, a.nTWithHld, a.nTranTotl, a.sPrepared, a.dPrepared,"
                + " IFNULL(c.sCompnyNm, '') xSupplier, IFNULL(t.sDescript, '') xTermNme,"
                + " IFNULL(g.sBranchNm, '') xBranchNm, IFNULL(j.sDescript, '') xCategory, IFNULL(o.sCompnyNm, '') xCompany"
                + " FROM PO_Quotation_Master a"
                + " LEFT JOIN Client_Master c ON c.sClientID = a.sSupplier"
                + " LEFT JOIN Term t ON t.sTermCode = a.sTermCode"
                + " LEFT JOIN Branch g ON g.sBranchCd = a.sBranchCd"
                + " LEFT JOIN Category j ON j.sCategrCd = a.sCategrCd"
                + " LEFT JOIN Company o ON o.sCompnyID = a.sCompnyID"
                + " WHERE a.sTransNox = " + SQLUtil.toSQL(fsTransNo);
    }

    static String linesSQL(String fsTransNo) {
        return "SELECT nEntryNox, sStockIDx, sDescript, sReplacID, sReplacDs, nQuantity, nUnitPrce, nDiscRate, nDiscAmtx"
                + " FROM PO_Quotation_Detail"
                + " WHERE sTransNox = " + SQLUtil.toSQL(fsTransNo)
                + " AND cReversex = '+'"
                + " ORDER BY nEntryNox";
    }

    /** The latest active status change of the quotation to the status (the user who made it, and when). */
    static String historySQL(String fsTransNo, String fsStatus) {
        return "SELECT sModified, dModified FROM Transaction_Status_History"
                + " WHERE sTableNme = " + SQLUtil.toSQL(TABLE)
                + " AND sSourceNo = " + SQLUtil.toSQL(fsTransNo)
                + " AND cRefrStat = " + SQLUtil.toSQL(fsStatus)
                + " AND cTranStat = '1'"
                + " ORDER BY dModified DESC LIMIT 1";
    }

    /** Statuses from which the quotation has been confirmed (Confirmed and later; Cancelled is from Confirmed or Selected). */
    static boolean isConfirmed(String fsStatus) {
        return POQuotationStatus.CONFIRMED.equals(fsStatus) || POQuotationStatus.APPROVED.equals(fsStatus)
                || POQuotationStatus.POSTED.equals(fsStatus) || POQuotationStatus.CANCELLED.equals(fsStatus);
    }

    /** Statuses from which the quotation has been selected. */
    static boolean isSelected(String fsStatus) {
        return POQuotationStatus.APPROVED.equals(fsStatus) || POQuotationStatus.POSTED.equals(fsStatus);
    }

    /** A user's name (as QuotationTransaction.getSysUser). */
    static String userSQL(String fsUserId) {
        return "SELECT b.sCompnyNm FROM xxxSysUser a"
                + " LEFT JOIN Client_Master b ON b.sClientID = a.sEmployNo"
                + " WHERE a.sUserIDxx = " + SQLUtil.toSQL(fsUserId);
    }

    /** Loads a quotation for printing. */
    public static QuotationPrint load(GRiderCAS foGRider, String fsTransNo) throws SQLException {
        QuotationPrint loPrint = new QuotationPrint();
        String lsStatus;
        ResultSet loRS = query(foGRider, masterSQL(fsTransNo));
        try {
            if (!loRS.next()) {
                throw new SQLException("Quotation " + fsTransNo + " was not found.");
            }
            Map<String, Object> laHeader = loPrint.paHeader;
            laHeader.put("sCompanyName", text(loRS.getString("xCompany")));
            laHeader.put("sTransNox", text(loRS.getString("sTransNox")));
            laHeader.put("sTransact", RequestReports.text(loRS.getDate("dTransact")));
            laHeader.put("sSupplier", text(loRS.getString("xSupplier")));
            laHeader.put("sBranch", text(loRS.getString("xBranchNm")));
            laHeader.put("sCategory", text(loRS.getString("xCategory")));
            laHeader.put("sSource", QuotationReports.source(loRS.getString("sSourceNo")));
            laHeader.put("sReference", text(loRS.getString("sReferNox")));
            laHeader.put("sReferDate", RequestReports.text(realDate(loRS.getDate("dReferDte"))));
            laHeader.put("sTerm", text(loRS.getString("xTermNme")));
            laHeader.put("sValidity", RequestReports.text(realDate(loRS.getDate("dValidity"))));
            lsStatus = text(loRS.getString("cTranStat"));
            laHeader.put("sStatus", POQuotationStatus.name(lsStatus));
            laHeader.put("sRemarks", text(loRS.getString("sRemarksx")));
            laHeader.put("nGrossAmt", loRS.getDouble("nGrossAmt"));
            laHeader.put("nDiscount", loRS.getDouble("nDiscount"));
            laHeader.put("nAddDiscx", loRS.getDouble("nAddDiscx"));
            laHeader.put("nVATRatex", loRS.getDouble("nVATRatex"));
            laHeader.put("nVATAmtxx", loRS.getDouble("nVATAmtxx"));
            laHeader.put("sVATAdded", "1".equals(text(loRS.getString("cVATAdded"))) ? "VAT added" : "VAT inclusive");
            laHeader.put("nFreightx", loRS.getDouble("nFreightx"));
            laHeader.put("nTWithHld", loRS.getDouble("nTWithHld"));
            laHeader.put("nTranTotl", loRS.getDouble("nTranTotl"));
            loPrint.poEncoder = new Signatory(name(foGRider, loRS.getString("sPrepared")),
                    dateTime(loRS.getTimestamp("dPrepared")));
        } finally {
            MiscUtil.close(loRS);
        }

        loRS = query(foGRider, linesSQL(fsTransNo));
        try {
            while (loRS.next()) {
                Line loLine = new Line();
                loLine.entryNo = loRS.getInt("nEntryNox");
                loLine.item = QuotationReports.itemText(loRS.getString("sDescript"), loRS.getString("sReplacID"),
                        loRS.getString("sReplacDs"));
                loLine.quantity = loRS.getDouble("nQuantity");
                loLine.unitPrice = loRS.getDouble("nUnitPrce");
                loLine.discountRate = loRS.getDouble("nDiscRate");
                loLine.discountAmount = loRS.getDouble("nDiscAmtx");
                loPrint.paLines.add(loLine);
            }
        } finally {
            MiscUtil.close(loRS);
        }

        if (isConfirmed(lsStatus)) {
            loPrint.poConfirmer = signatory(foGRider, historySQL(fsTransNo, POQuotationStatus.CONFIRMED));
        }
        if (isSelected(lsStatus)) {
            loPrint.poApprover = signatory(foGRider, historySQL(fsTransNo, POQuotationStatus.APPROVED));
        }
        return loPrint;
    }

    private static Signatory signatory(GRiderCAS foGRider, String fsSQL) throws SQLException {
        ResultSet loRS = query(foGRider, fsSQL);
        try {
            if (!loRS.next()) {
                return new Signatory("", "");
            }
            String lsName = name(foGRider, loRS.getString("sModified"));
            return new Signatory(lsName, lsName.isEmpty() ? "" : dateTime(loRS.getTimestamp("dModified")));
        } finally {
            MiscUtil.close(loRS);
        }
    }

    /** The stored user is encrypted when longer than a user ID (as the request printout reads it). */
    private static String name(GRiderCAS foGRider, String fsStored) throws SQLException {
        String lsStored = text(fsStored);
        if (lsStored.isEmpty()) {
            return "";
        }
        String lsUserId = lsStored.length() > 10 ? foGRider.Decrypt(lsStored) : lsStored;
        ResultSet loRS = query(foGRider, userSQL(text(lsUserId)));
        try {
            return loRS.next() ? text(loRS.getString("sCompnyNm")) : "";
        } finally {
            MiscUtil.close(loRS);
        }
    }

    public List<Line> getLines() {
        return new ArrayList<>(paLines);
    }

    public Object getHeader(String fsKey) {
        return paHeader.get(fsKey);
    }

    public Signatory getEncoder() {
        return poEncoder;
    }

    public Signatory getConfirmer() {
        return poConfirmer;
    }

    public Signatory getApprover() {
        return poApprover;
    }

    // =====================================================================
    // Layout
    // =====================================================================
    private static final String[] TEXT_PARAMS = {"sCompanyName", "sTransNox", "sTransact", "sSupplier", "sBranch",
        "sCategory", "sSource", "sReference", "sReferDate", "sTerm", "sValidity", "sStatus", "sRemarks", "sVATAdded",
        "sEncoder", "sEncoded", "sConfirmer", "sConfirmed", "sApprover", "sApproved"};
    private static final String[] AMOUNT_PARAMS = {"nGrossAmt", "nDiscount", "nAddDiscx", "nVATRatex", "nVATAmtxx",
        "nFreightx", "nTWithHld", "nTranTotl"};

    public JasperPrint fill() throws JRException {
        Map<String, Object> loParams = new HashMap<>(paHeader);
        loParams.put("sEncoder", poEncoder.name);
        loParams.put("sEncoded", poEncoder.when);
        loParams.put("sConfirmer", poConfirmer.name);
        loParams.put("sConfirmed", poConfirmer.when);
        loParams.put("sApprover", poApprover.name);
        loParams.put("sApproved", poApprover.when);
        return JasperFillManager.fillReport(JasperCompileManager.compileReport(design()), loParams,
                new JRBeanCollectionDataSource(paLines));
    }

    static JasperDesign design() throws JRException {
        JasperDesign loDesign = new JasperDesign();
        loDesign.setName("SupplierQuotation");
        loDesign.setPageWidth(595);
        loDesign.setPageHeight(842);
        loDesign.setLeftMargin(30);
        loDesign.setRightMargin(30);
        loDesign.setTopMargin(30);
        loDesign.setBottomMargin(30);
        loDesign.setColumnWidth(535);
        for (String lsName : TEXT_PARAMS) {
            loDesign.addParameter(parameter(lsName, String.class));
        }
        for (String lsName : AMOUNT_PARAMS) {
            loDesign.addParameter(parameter(lsName, Double.class));
        }
        String[][] laFields = {{"entryNo", "java.lang.Integer"}, {"item", "java.lang.String"},
            {"quantity", "java.lang.Double"}, {"unitPrice", "java.lang.Double"}, {"discountRate", "java.lang.Double"},
            {"discountAmount", "java.lang.Double"}, {"netPrice", "java.lang.Double"}, {"amount", "java.lang.Double"}};
        for (String[] laField : laFields) {
            JRDesignField loField = new JRDesignField();
            loField.setName(laField[0]);
            loField.setValueClassName(laField[1]);
            loDesign.addField(loField);
        }

        //title: company, document, header fields in two columns
        JRDesignBand loTitle = new JRDesignBand();
        loTitle.setHeight(150);
        loTitle.addElement(text("$P{sCompanyName}", 0, 0, 535, 16, 12, true, HorizontalTextAlignEnum.CENTER, null));
        loTitle.addElement(label("SUPPLIER QUOTATION", 0, 18, 535, 16, 11, true, HorizontalTextAlignEnum.CENTER));
        String[][] laLeft = {{"Quotation No", "$P{sTransNox}"}, {"Date", "$P{sTransact}"}, {"Supplier", "$P{sSupplier}"},
            {"Branch", "$P{sBranch}"}, {"Category", "$P{sCategory}"}, {"Source", "$P{sSource}"}};
        String[][] laRight = {{"Reference", "$P{sReference}"}, {"Reference date", "$P{sReferDate}"},
            {"Terms", "$P{sTerm}"}, {"Valid until", "$P{sValidity}"}, {"Status", "$P{sStatus}"}};
        for (int lnRow = 0; lnRow < laLeft.length; lnRow++) {
            int lnY = 42 + lnRow * 14;
            loTitle.addElement(label(laLeft[lnRow][0], 0, lnY, 80, 14, 9, true, HorizontalTextAlignEnum.LEFT));
            loTitle.addElement(text(laLeft[lnRow][1], 80, lnY, 200, 14, 9, false, HorizontalTextAlignEnum.LEFT, null));
        }
        for (int lnRow = 0; lnRow < laRight.length; lnRow++) {
            int lnY = 42 + lnRow * 14;
            loTitle.addElement(label(laRight[lnRow][0], 295, lnY, 85, 14, 9, true, HorizontalTextAlignEnum.LEFT));
            loTitle.addElement(text(laRight[lnRow][1], 380, lnY, 155, 14, 9, false, HorizontalTextAlignEnum.LEFT, null));
        }
        loTitle.addElement(label("Remarks", 0, 128, 80, 14, 9, true, HorizontalTextAlignEnum.LEFT));
        loTitle.addElement(text("$P{sRemarks}", 80, 128, 455, 14, 9, false, HorizontalTextAlignEnum.LEFT, null));
        loDesign.setTitle(loTitle);

        //lines
        Object[][] laColumns = {{"entryNo", "No", 24, null}, {"item", "Item", 191, null},
            {"quantity", "Qty", 40, "#,##0.##"}, {"unitPrice", "Unit Price", 58, "#,##0.00"},
            {"discountRate", "Disc %", 36, "#,##0.##"}, {"discountAmount", "Disc Amt", 50, "#,##0.00"},
            {"netPrice", "Net Price", 58, "#,##0.00"}, {"amount", "Amount", 78, "#,##0.00"}};
        JRDesignBand loHeader = new JRDesignBand();
        loHeader.setHeight(16);
        JRDesignBand loDetail = new JRDesignBand();
        loDetail.setHeight(14);
        int lnX = 0;
        for (Object[] laColumn : laColumns) {
            int lnWidth = (Integer) laColumn[2];
            HorizontalTextAlignEnum loAlign = laColumn[3] == null && !"entryNo".equals(laColumn[0])
                    ? HorizontalTextAlignEnum.LEFT : HorizontalTextAlignEnum.RIGHT;
            loHeader.addElement(label((String) laColumn[1], lnX, 0, lnWidth, 16, 8, true, loAlign));
            loDetail.addElement(text("$F{" + laColumn[0] + "}", lnX, 0, lnWidth, 14, 8, false, loAlign,
                    (String) laColumn[3]));
            lnX += lnWidth;
        }
        loDesign.setColumnHeader(loHeader);
        ((JRDesignSection) loDesign.getDetailSection()).addBand(loDetail);

        //totals as saved, then the signatories
        JRDesignBand loSummary = new JRDesignBand();
        loSummary.setHeight(214);
        String[][] laTotals = {{"Gross amount", "$P{nGrossAmt}"}, {"Discount (%)", "$P{nDiscount}"},
            {"Additional discount", "$P{nAddDiscx}"}, {"Freight", "$P{nFreightx}"}, {"VAT rate (%)", "$P{nVATRatex}"},
            {"VAT amount", "$P{nVATAmtxx}"}, {"Withholding tax", "$P{nTWithHld}"}, {"Total", "$P{nTranTotl}"}};
        for (int lnRow = 0; lnRow < laTotals.length; lnRow++) {
            int lnY = 6 + lnRow * 13;
            boolean lbTotal = lnRow == laTotals.length - 1;
            loSummary.addElement(label(laTotals[lnRow][0], 335, lnY, 120, 13, 8, lbTotal, HorizontalTextAlignEnum.LEFT));
            loSummary.addElement(text(laTotals[lnRow][1], 455, lnY, 80, 13, 8, lbTotal, HorizontalTextAlignEnum.RIGHT,
                    "#,##0.00"));
        }
        loSummary.addElement(text("$P{sVATAdded}", 0, 6, 200, 13, 8, false, HorizontalTextAlignEnum.LEFT, null));
        String[][] laSigners = {{"Encoded by", "$P{sEncoder}", "$P{sEncoded}"},
            {"Confirmed by", "$P{sConfirmer}", "$P{sConfirmed}"}, {"Approved by", "$P{sApprover}", "$P{sApproved}"}};
        for (int lnCol = 0; lnCol < laSigners.length; lnCol++) {
            int lnSx = lnCol * 180;
            loSummary.addElement(label(laSigners[lnCol][0], lnSx, 130, 170, 14, 8, false, HorizontalTextAlignEnum.LEFT));
            loSummary.addElement(text(laSigners[lnCol][1], lnSx, 156, 170, 14, 9, true, HorizontalTextAlignEnum.CENTER, null));
            loSummary.addElement(label("______________________________", lnSx, 166, 170, 12, 8, false,
                    HorizontalTextAlignEnum.CENTER));
            loSummary.addElement(text(laSigners[lnCol][2], lnSx, 180, 170, 12, 7, false, HorizontalTextAlignEnum.CENTER, null));
        }
        loDesign.setSummary(loSummary);

        JRDesignBand loFooter = new JRDesignBand();
        loFooter.setHeight(14);
        loFooter.addElement(text("\"Page \" + $V{PAGE_NUMBER}", 0, 0, 535, 14, 7, false, HorizontalTextAlignEnum.RIGHT, null));
        loDesign.setPageFooter(loFooter);
        loDesign.setWhenNoDataType(net.sf.jasperreports.engine.type.WhenNoDataTypeEnum.ALL_SECTIONS_NO_DETAIL);
        return loDesign;
    }

    private static JRDesignParameter parameter(String fsName, Class<?> foType) {
        JRDesignParameter loParam = new JRDesignParameter();
        loParam.setName(fsName);
        loParam.setValueClass(foType);
        return loParam;
    }

    private static JRDesignStaticText label(String fsText, int fnX, int fnY, int fnWidth, int fnHeight, float fnFont,
            boolean fbBold, HorizontalTextAlignEnum foAlign) {
        JRDesignStaticText loLabel = new JRDesignStaticText();
        loLabel.setX(fnX);
        loLabel.setY(fnY);
        loLabel.setWidth(fnWidth);
        loLabel.setHeight(fnHeight);
        loLabel.setText(fsText);
        loLabel.setFontSize(fnFont);
        loLabel.setBold(fbBold);
        loLabel.setHorizontalTextAlign(foAlign);
        return loLabel;
    }

    private static JRDesignTextField text(String fsExpression, int fnX, int fnY, int fnWidth, int fnHeight,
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
        loText.setTextAdjust(TextAdjustEnum.CUT_TEXT);
        loText.setBlankWhenNull(true);
        if (fsPattern != null) {
            loText.setPattern(fsPattern);
        }
        return loText;
    }

    // =====================================================================
    private static ResultSet query(GRiderCAS foGRider, String fsSQL) throws SQLException {
        ResultSet loRS = foGRider.executeQuery(fsSQL);
        if (loRS == null) {
            throw new SQLException("Unable to load the quotation for printing.");
        }
        return loRS;
    }

    /** 1900-01-01 is the database's "no date". */
    private static Date realDate(Date fdValue) {
        if (fdValue == null) {
            return null;
        }
        return new SimpleDateFormat("yyyy").format(fdValue).compareTo("1900") <= 0 ? null : fdValue;
    }

    static String dateTime(Timestamp fdValue) {
        Date ldValue = realDate(fdValue);
        return ldValue == null ? "" : new SimpleDateFormat(DATE_TIME, java.util.Locale.ENGLISH).format(ldValue);
    }

    private static String text(String fsValue) {
        return fsValue == null ? "" : fsValue.trim();
    }
}
